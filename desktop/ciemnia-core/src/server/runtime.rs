use std::{
    cell::RefCell,
    collections::{HashMap, HashSet, VecDeque},
    io,
    net::{Ipv4Addr, SocketAddr},
    rc::Rc,
    sync::{Arc, Mutex, mpsc as std_mpsc},
    thread,
    time::{Duration, Instant},
};

use hyper::{server::conn::http1, service::service_fn};
use hyper_util::rt::{TokioIo, TokioTimer};
use tokio::{
    net::{TcpListener, TcpStream},
    sync::{Notify, mpsc, oneshot},
    task::{JoinSet, LocalSet},
};
use tokio_rustls::TlsAcceptor;

use super::{
    EventSink, ListenerFailure, Pairing, PairingCode, SecretStore, ServerEvent, ServerIdentity,
    Storage, StorageResult, allowed_peer,
    storage_worker::StorageWorker,
    stream::{BufferedRead, TimeoutWrite},
};
use crate::{
    discovery::{Advertisement, Discovery, NoDiscovery},
    protocol::ErrorCode,
};

pub const CHUNK_MAX_BYTES: u64 = 8 * 1024 * 1024;
pub const MAX_PARALLEL_UPLOADS: u32 = 2;
const MAX_CONNECTIONS: usize = 16;
const MAX_PRE_AUTH_CONNECTIONS: usize = 8;
const WRITE_TIMEOUT: Duration = Duration::from_secs(30);

#[cfg(feature = "test-faults")]
#[derive(Default, Clone)]
pub struct TestFaults {
    pub fail: Option<ErrorCode>,
    pub drop_after: Option<u64>,
    pub slow: Duration,
    pub pairing_lifetime: Option<Duration>,
}

pub struct ServerConfig {
    pub name: String,
    pub app_version: String,
    pub bind_address: Ipv4Addr,
    pub preferred_port: u16,
    pub receiving: bool,
    pub max_file_bytes: u64,
    #[cfg(feature = "test-faults")]
    pub test_faults: TestFaults,
}

impl Default for ServerConfig {
    fn default() -> Self {
        Self {
            name: "Ciemnia".into(),
            app_version: env!("CARGO_PKG_VERSION").into(),
            bind_address: Ipv4Addr::UNSPECIFIED,
            preferred_port: 50850,
            receiving: true,
            max_file_bytes: 4 * 1024 * 1024 * 1024,
            #[cfg(feature = "test-faults")]
            test_faults: TestFaults::default(),
        }
    }
}

pub(crate) struct State {
    pub config: ServerConfig,
    pub identity: ServerIdentity,
    pub pairing: Pairing,
    pub storage: StorageWorker,
    pub events: Arc<dyn EventSink>,
    pub changed: Arc<Notify>,
    pub batch_changed: Arc<Notify>,
    pub interrupted: Arc<Notify>,
    pub uploads: HashSet<String>,
    pub uploads_changed: Arc<Notify>,
    pub write_connections: HashMap<String, u64>,
    pub pre_auth: VecDeque<(u64, Arc<Notify>)>,
    pub generation: u64,
    pub receiving_generation: u64,
    pub failure: Option<ListenerFailure>,
    pub connections_closing: Arc<Notify>,
}

pub(crate) type Shared = Rc<RefCell<State>>;

#[derive(Clone, Copy)]
pub(super) struct ConnectionId(pub u64);

struct ConnectionGuard {
    state: Shared,
    id: u64,
}

impl Drop for ConnectionGuard {
    fn drop(&mut self) {
        let mut state = self.state.borrow_mut();
        state.pre_auth.retain(|(id, _)| *id != self.id);
        let files: Vec<_> = state
            .write_connections
            .iter()
            .filter(|(_, owner)| **owner == self.id)
            .map(|(id, _)| id.clone())
            .collect();
        for id in files {
            state.write_connections.remove(&id);
            state.storage.enqueue(move |storage| {
                let _ = storage.close_session(&id);
            });
        }
    }
}

#[derive(Debug, Clone)]
pub struct ServerSnapshot {
    pub address: Option<SocketAddr>,
    pub pairing_open: bool,
    pub device_name: Option<String>,
    pub receiving: bool,
    pub failure: Option<ListenerFailure>,
}

pub struct PairingSession {
    pub code: PairingCode,
    pub address: SocketAddr,
}

pub enum ServerCommand {
    Configure(
        crate::config::Config,
        oneshot::Sender<Result<(), ErrorCode>>,
    ),
    Pair(bool, oneshot::Sender<Result<PairingSession, ErrorCode>>),
    Cancel(oneshot::Sender<Result<(), ErrorCode>>),
    Forget(oneshot::Sender<Result<(), ErrorCode>>),
    Receiving(bool, oneshot::Sender<Result<(), ErrorCode>>),
    Snapshot(oneshot::Sender<ServerSnapshot>),
    PrepareUpdate(oneshot::Sender<bool>),
    Stop,
}

pub struct PendingResponse<T>(oneshot::Receiver<T>);

impl<T> PendingResponse<T> {
    pub fn try_take(&mut self) -> Result<Option<T>, ErrorCode> {
        match self.0.try_recv() {
            Ok(value) => Ok(Some(value)),
            Err(oneshot::error::TryRecvError::Empty) => Ok(None),
            Err(oneshot::error::TryRecvError::Closed) => Err(ErrorCode::X1),
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum CommandSendError {
    Full,
    Closed,
}

#[derive(Clone)]
pub struct NetworkRefresh {
    forced: Arc<Notify>,
    interface: Arc<Notify>,
}

impl NetworkRefresh {
    fn new() -> Self {
        Self {
            forced: Arc::new(Notify::new()),
            interface: Arc::new(Notify::new()),
        }
    }

    pub fn request(&self) {
        self.forced.notify_one();
    }

    pub fn request_interface_change(&self) {
        self.interface.notify_one();
    }
}

pub struct ServerHandle {
    sender: mpsc::Sender<ServerCommand>,
    network_refresh: NetworkRefresh,
    worker: Arc<Mutex<Option<thread::JoinHandle<()>>>>,
    pub certificate_der: Vec<u8>,
    pub fingerprint: [u8; 32],
    pub ciemnia_id: String,
    pub qr_fingerprint: String,
}

impl ServerHandle {
    pub fn request_prepare_update(&self) -> Result<PendingResponse<bool>, ErrorCode> {
        let (tx, rx) = oneshot::channel();
        self.try_command(ServerCommand::PrepareUpdate(tx))?;
        Ok(PendingResponse(rx))
    }

    pub fn request_configure(
        &self,
        config: crate::config::Config,
    ) -> Result<PendingResponse<Result<(), ErrorCode>>, ErrorCode> {
        let (tx, rx) = oneshot::channel();
        self.try_command(ServerCommand::Configure(config, tx))?;
        Ok(PendingResponse(rx))
    }

    pub fn request_snapshot(&self) -> Result<PendingResponse<ServerSnapshot>, ErrorCode> {
        self.try_snapshot().map_err(|_| ErrorCode::X1)
    }

    pub fn try_snapshot(&self) -> Result<PendingResponse<ServerSnapshot>, CommandSendError> {
        let (tx, rx) = oneshot::channel();
        self.try_command_status(ServerCommand::Snapshot(tx))?;
        Ok(PendingResponse(rx))
    }

    pub fn request_forget(&self) -> Result<PendingResponse<Result<(), ErrorCode>>, ErrorCode> {
        let (tx, rx) = oneshot::channel();
        self.try_command(ServerCommand::Forget(tx))?;
        Ok(PendingResponse(rx))
    }

    pub fn request_pairing(
        &self,
        confirmed: bool,
    ) -> Result<PendingResponse<Result<PairingSession, ErrorCode>>, ErrorCode> {
        let (tx, rx) = oneshot::channel();
        self.try_command(ServerCommand::Pair(confirmed, tx))?;
        Ok(PendingResponse(rx))
    }

    pub fn request_cancel_pairing(
        &self,
    ) -> Result<PendingResponse<Result<(), ErrorCode>>, ErrorCode> {
        self.try_cancel_pairing().map_err(|_| ErrorCode::X1)
    }

    pub fn try_cancel_pairing(
        &self,
    ) -> Result<PendingResponse<Result<(), ErrorCode>>, CommandSendError> {
        let (tx, rx) = oneshot::channel();
        self.try_command_status(ServerCommand::Cancel(tx))?;
        Ok(PendingResponse(rx))
    }

    pub fn spawn(
        config: ServerConfig,
        secrets: Box<dyn SecretStore>,
        storage: Box<dyn Storage>,
        events: Arc<dyn EventSink>,
    ) -> io::Result<Self> {
        Self::spawn_with_discovery(config, secrets, storage, events, Box::new(NoDiscovery))
    }

    pub fn spawn_with_discovery(
        config: ServerConfig,
        mut secrets: Box<dyn SecretStore>,
        storage: Box<dyn Storage>,
        events: Arc<dyn EventSink>,
        discovery: Box<dyn Discovery>,
    ) -> io::Result<Self> {
        let identity = ServerIdentity::load_or_create(secrets.as_mut())?;
        let pairing = Pairing::load(secrets)?;
        let certificate_der = identity.certificate_der.clone();
        let fingerprint = identity.fingerprint;
        let ciemnia_id = identity.ciemnia_id.clone();
        let qr_fingerprint = identity.qr_fingerprint();
        let (sender, receiver) = mpsc::channel(16);
        let network_refresh = NetworkRefresh::new();
        let refresh = network_refresh.clone();
        let (ready_tx, ready_rx) = std_mpsc::sync_channel(1);
        let worker = thread::Builder::new()
            .name("ciemnia-network".into())
            .spawn(move || {
                let runtime = match tokio::runtime::Builder::new_current_thread()
                    .enable_all()
                    .build()
                {
                    Ok(runtime) => runtime,
                    Err(error) => {
                        let _ = ready_tx.send(Err(error));
                        return;
                    }
                };
                let state = Rc::new(RefCell::new(State {
                    config,
                    identity,
                    pairing,
                    storage: StorageWorker::new(storage),
                    events,
                    changed: Arc::new(Notify::new()),
                    batch_changed: Arc::new(Notify::new()),
                    interrupted: Arc::new(Notify::new()),
                    uploads: HashSet::new(),
                    uploads_changed: Arc::new(Notify::new()),
                    write_connections: HashMap::new(),
                    pre_auth: VecDeque::new(),
                    generation: 0,
                    receiving_generation: 0,
                    failure: None,
                    connections_closing: Arc::new(Notify::new()),
                }));
                LocalSet::new()
                    .block_on(&runtime, run(state, receiver, ready_tx, discovery, refresh));
            })?;
        ready_rx.recv().map_err(io::Error::other)??;
        Ok(Self {
            sender,
            network_refresh,
            worker: Arc::new(Mutex::new(Some(worker))),
            certificate_der,
            fingerprint,
            ciemnia_id,
            qr_fingerprint,
        })
    }

    pub fn try_command(&self, command: ServerCommand) -> Result<(), ErrorCode> {
        self.try_command_status(command).map_err(|_| ErrorCode::X1)
    }

    pub fn try_command_status(&self, command: ServerCommand) -> Result<(), CommandSendError> {
        self.sender.try_send(command).map_err(|error| match error {
            mpsc::error::TrySendError::Full(_) => CommandSendError::Full,
            mpsc::error::TrySendError::Closed(_) => CommandSendError::Closed,
        })
    }

    pub fn network_refresh(&self) -> NetworkRefresh {
        self.network_refresh.clone()
    }

    pub fn shutdown_handle(&self) -> ServerShutdown {
        ServerShutdown {
            sender: self.sender.clone(),
            worker: self.worker.clone(),
        }
    }

    fn send(&self, command: ServerCommand) -> Result<(), ErrorCode> {
        self.sender
            .blocking_send(command)
            .map_err(|_| ErrorCode::X1)
    }

    pub fn begin_pairing(&self, replace_confirmed: bool) -> Result<PairingSession, ErrorCode> {
        let (tx, rx) = oneshot::channel();
        self.send(ServerCommand::Pair(replace_confirmed, tx))?;
        rx.blocking_recv().map_err(|_| ErrorCode::X1)?
    }

    pub fn cancel_pairing(&self) -> Result<(), ErrorCode> {
        let (tx, rx) = oneshot::channel();
        self.send(ServerCommand::Cancel(tx))?;
        rx.blocking_recv().map_err(|_| ErrorCode::X1)?
    }

    pub fn forget_device(&self) -> Result<(), ErrorCode> {
        let (tx, rx) = oneshot::channel();
        self.send(ServerCommand::Forget(tx))?;
        rx.blocking_recv().map_err(|_| ErrorCode::X1)?
    }

    pub fn set_receiving(&self, receiving: bool) -> Result<(), ErrorCode> {
        let (tx, rx) = oneshot::channel();
        self.send(ServerCommand::Receiving(receiving, tx))?;
        rx.blocking_recv().map_err(|_| ErrorCode::X1)?
    }

    pub fn snapshot(&self) -> Result<ServerSnapshot, ErrorCode> {
        let (tx, rx) = oneshot::channel();
        self.send(ServerCommand::Snapshot(tx))?;
        rx.blocking_recv().map_err(|_| ErrorCode::X1)
    }
}

impl Drop for ServerHandle {
    fn drop(&mut self) {
        self.shutdown_handle().stop();
    }
}

#[derive(Clone)]
pub struct ServerShutdown {
    sender: mpsc::Sender<ServerCommand>,
    worker: Arc<Mutex<Option<thread::JoinHandle<()>>>>,
}

impl ServerShutdown {
    pub fn stop(&self) {
        let mut worker = self
            .worker
            .lock()
            .unwrap_or_else(|error| error.into_inner());
        if let Some(worker) = worker.take() {
            let _ = self.sender.blocking_send(ServerCommand::Stop);
            let _ = worker.join();
        }
    }
}

fn listening_wanted(state: &State) -> bool {
    state.config.receiving
        && (state.pairing.device().is_some() || state.pairing.is_open(Instant::now()))
}

pub(super) async fn run_storage<T: Send + 'static>(
    state: &Shared,
    action: impl FnOnce(&mut (dyn Storage + 'static)) -> StorageResult<T> + Send + 'static,
) -> StorageResult<T> {
    let reply = state.borrow_mut().storage.submit(action);
    match reply.await {
        Ok((result, expiry)) => {
            let mut state = state.borrow_mut();
            if state.storage.set_batch_expiry(expiry) {
                state.batch_changed.notify_one();
            }
            result
        }
        Err(_) => Err(ErrorCode::X1.into()),
    }
}

pub(super) async fn close_write_sessions(state: &Shared) {
    let skip = {
        let mut state = state.borrow_mut();
        let active = !state.write_connections.is_empty() || !state.uploads.is_empty();
        state.write_connections.clear();
        state.storage.is_idle() && !active
    };
    if !skip {
        let _ = run_storage(state, |storage| storage.close_sessions()).await;
    }
}

fn mark_receiving_stopped(state: &mut State) {
    state.config.receiving = false;
    state.receiving_generation += 1;
    state.interrupted.notify_waiters();
}

fn report_failure(state: &Shared, failure: ListenerFailure) {
    let mut state = state.borrow_mut();
    if state.failure.as_ref() != Some(&failure) {
        state
            .events
            .emit(ServerEvent::ListenerFailed(failure.clone()));
        state.events.emit(ServerEvent::Failed);
    }
    state.failure = Some(failure);
}

async fn close_listener(
    state: &Shared,
    listener: &mut Option<TcpListener>,
    discovery: &mut dyn Discovery,
) -> io::Result<()> {
    let was_open = listener.take().is_some();
    if was_open {
        state.borrow().connections_closing.notify_waiters();
        close_write_sessions(state).await;
    }
    let result = tokio::time::timeout(Duration::from_secs(1), discovery.withdraw())
        .await
        .map_err(io::Error::other)
        .and_then(|result| result);
    if was_open {
        state.borrow().events.emit(ServerEvent::Listening(None));
    }
    result
}

async fn reconcile(
    state: &Shared,
    listener: &mut Option<TcpListener>,
    discovery: &mut dyn Discovery,
) -> io::Result<()> {
    let wanted = listening_wanted(&state.borrow());
    if wanted && state.borrow().failure.is_some() {
        // The failure is already reported and waits for an explicit retry; it must not fail
        // unrelated commands such as cancelling the pairing.
        return Ok(());
    }
    if wanted && listener.is_none() {
        let (address, port) = {
            let state = state.borrow();
            (state.config.bind_address, state.config.preferred_port)
        };
        let mut last_error = None;
        for port in port..=port.saturating_add(19) {
            match TcpListener::bind((address, port)).await {
                Ok(bound) => {
                    let address = bound.local_addr()?;
                    let advertisement = {
                        let state = state.borrow();
                        Advertisement {
                            name: state.config.name.clone(),
                            ciemnia_id: state.identity.ciemnia_id.clone(),
                            port: address.port(),
                        }
                    };
                    if let Err(error) = discovery.publish(&advertisement) {
                        drop(bound);
                        let _ = close_listener(state, listener, discovery).await;
                        report_failure(state, ListenerFailure::DiscoveryUnavailable);
                        return Err(error);
                    }
                    state
                        .borrow()
                        .events
                        .emit(ServerEvent::Listening(Some(address)));
                    *listener = Some(bound);
                    return Ok(());
                }
                Err(error) => last_error = Some(error),
            }
        }
        report_failure(state, ListenerFailure::PortUnavailable);
        return Err(last_error.unwrap_or_else(|| io::Error::other("no listening port")));
    }
    if !wanted && let Err(error) = close_listener(state, listener, discovery).await {
        report_failure(state, ListenerFailure::DiscoveryUnavailable);
        return Err(error);
    }
    Ok(())
}

async fn refresh_network(
    state: &Shared,
    listener: &mut Option<TcpListener>,
    discovery: &mut dyn Discovery,
    force: bool,
) -> io::Result<bool> {
    if !force && state.borrow().failure.is_none() {
        let wanted = listening_wanted(&state.borrow());
        if wanted && let Some(bound) = listener.as_ref() {
            let advertisement = {
                let state = state.borrow();
                Advertisement {
                    name: state.config.name.clone(),
                    ciemnia_id: state.identity.ciemnia_id.clone(),
                    port: bound.local_addr()?.port(),
                }
            };
            if matches!(discovery.needs_refresh(&advertisement), Ok(false)) {
                return Ok(false);
            }
        }
    }
    state.borrow_mut().failure = None;
    if !listening_wanted(&state.borrow()) || listener.is_none() {
        reconcile(state, listener, discovery).await?;
        return Ok(true);
    }
    let advertisement = {
        let state = state.borrow();
        Advertisement {
            name: state.config.name.clone(),
            ciemnia_id: state.identity.ciemnia_id.clone(),
            port: listener.as_ref().unwrap().local_addr()?.port(),
        }
    };
    let result = tokio::time::timeout(Duration::from_secs(1), discovery.withdraw())
        .await
        .map_err(io::Error::other)
        .and_then(|result| result);
    let result = match result {
        Ok(()) => {
            if !listening_wanted(&state.borrow()) {
                reconcile(state, listener, discovery).await?;
                return Ok(true);
            }
            discovery.publish(&advertisement)
        }
        Err(error) => Err(error),
    };
    if let Err(error) = result {
        let _ = close_listener(state, listener, discovery).await;
        report_failure(state, ListenerFailure::DiscoveryUnavailable);
        return Err(error);
    }
    Ok(true)
}

async fn serve_connection(
    state: Shared,
    stream: TcpStream,
    generation: (u64, u64),
    id: u64,
    evict: Arc<Notify>,
) {
    let _guard = ConnectionGuard {
        state: state.clone(),
        id,
    };
    let evicted = evict.notified();
    tokio::pin!(evicted);
    evicted.as_mut().enable();
    // Separate TLS records for HTTP headers and content must not wait for delayed ACKs.
    if super::socket::configure_socket(socket2::SockRef::from(&stream)).is_err() {
        return;
    }
    {
        let state = state.borrow();
        if generation != (state.generation, state.receiving_generation)
            || state.failure.is_some()
            || !listening_wanted(&state)
        {
            return;
        }
    }
    let closing = state.borrow().connections_closing.clone();
    let closed = closing.notified();
    tokio::pin!(closed);
    closed.as_mut().enable();
    let serving = async {
        let tls = TlsAcceptor::from(state.borrow().identity.tls.clone());
        let stream = BufferedRead::new(stream);
        if let Ok(Ok(stream)) =
            tokio::time::timeout(Duration::from_secs(10), tls.accept(stream)).await
        {
            #[cfg(feature = "test-faults")]
            let disconnect = Arc::new(Notify::new());
            #[cfg(feature = "test-faults")]
            let signal = disconnect.clone();
            let service = service_fn(move |mut request: hyper::Request<hyper::body::Incoming>| {
                request.extensions_mut().insert(ConnectionId(id));
                super::http::handle(
                    state.clone(),
                    request,
                    #[cfg(feature = "test-faults")]
                    signal.clone(),
                )
            });
            let mut builder = http1::Builder::new();
            builder
                .keep_alive(true)
                .max_buf_size(64 * 1024)
                .timer(TokioTimer::new())
                .header_read_timeout(Duration::from_secs(30));
            let stream = TimeoutWrite::new(stream, WRITE_TIMEOUT);
            #[cfg(feature = "resource-profile")]
            let stream = crate::resource_profile::Tls(stream);
            let connection = builder.serve_connection(TokioIo::new(stream), service);
            #[cfg(feature = "resource-profile")]
            let connection = crate::resource_profile::polled(
                crate::resource_profile::Metric::ConnectionPoll,
                connection,
            );
            #[cfg(feature = "test-faults")]
            tokio::select! { _ = connection => {}, _ = disconnect.notified() => {} }
            #[cfg(not(feature = "test-faults"))]
            let _ = connection.await;
        }
    };
    tokio::select! {
        _ = serving => {},
        _ = evicted => {},
        _ = async { closed.await; tokio::time::sleep(Duration::from_secs(2)).await; } => {},
    }
}

async fn handle_command(
    state: &Shared,
    listener: &mut Option<TcpListener>,
    discovery: &mut dyn Discovery,
    command: ServerCommand,
) -> bool {
    match command {
        ServerCommand::Configure(config, reply) => {
            let next = config.clone();
            let result = run_storage(state, move |storage| storage.configure(&next)).await;
            match result {
                Ok(()) => {
                    let stop = {
                        let mut state = state.borrow_mut();
                        let stop = state.config.receiving && !config.receiving;
                        if stop {
                            mark_receiving_stopped(&mut state);
                        } else {
                            state.config.receiving = config.receiving;
                        }
                        state.config.max_file_bytes = config.max_file_bytes;
                        state.failure = None;
                        stop
                    };
                    if stop {
                        close_write_sessions(state).await;
                    }
                    let _ = reconcile(state, listener, discovery).await;
                    let _ = reply.send(Ok(()));
                }
                Err(super::StorageError::Protocol(code)) => {
                    let _ = reply.send(Err(code));
                }
                Err(_) => {
                    let _ = reply.send(Err(ErrorCode::X1));
                }
            }
        }
        ServerCommand::Pair(confirmed, reply) => {
            state.borrow_mut().failure = None;
            let result = if state.borrow().config.receiving {
                let result = state.borrow_mut().pairing.begin(Instant::now(), confirmed);
                #[cfg(feature = "test-faults")]
                let result = result.map(|mut code| {
                    let lifetime = state.borrow().config.test_faults.pairing_lifetime;
                    if let Some(lifetime) = lifetime {
                        state.borrow_mut().pairing.set_lifetime(&mut code, lifetime);
                    }
                    code
                });
                result
            } else {
                Err(ErrorCode::C1)
            };
            let result = match result {
                Ok(code) => {
                    let address = match reconcile(state, listener, discovery).await {
                        Ok(()) => listener
                            .as_ref()
                            .and_then(|socket| socket.local_addr().ok()),
                        Err(_) => None,
                    };
                    match address {
                        Some(address) => Ok(PairingSession { code, address }),
                        None => {
                            state.borrow_mut().pairing.cancel();
                            Err(ErrorCode::X1)
                        }
                    }
                }
                Err(error) => Err(error),
            };
            let _ = reply.send(result);
        }
        ServerCommand::Cancel(reply) => {
            state.borrow_mut().pairing.cancel();
            state.borrow().events.emit(ServerEvent::PairingClosed);
            let result = reconcile(state, listener, discovery)
                .await
                .map_err(|_| ErrorCode::X1);
            let _ = reply.send(result);
        }
        ServerCommand::Forget(reply) => {
            let result = state.borrow_mut().pairing.forget();
            if result.is_ok() {
                {
                    let mut state = state.borrow_mut();
                    state.generation += 1;
                    state.interrupted.notify_waiters();
                    state.events.emit(ServerEvent::DeviceForgotten);
                }
                close_write_sessions(state).await;
                let _ = reconcile(state, listener, discovery).await;
            }
            let _ = reply.send(result);
        }
        ServerCommand::Receiving(receiving, reply) => {
            {
                let mut state = state.borrow_mut();
                state.failure = None;
                if !receiving {
                    mark_receiving_stopped(&mut state);
                } else {
                    state.config.receiving = true;
                }
            }
            if !receiving {
                close_write_sessions(state).await;
            }
            let result = reconcile(state, listener, discovery)
                .await
                .map_err(|_| ErrorCode::X1);
            let _ = reply.send(result);
        }
        ServerCommand::Snapshot(reply) => {
            let _ = reconcile(state, listener, discovery).await;
            let state = state.borrow();
            let _ = reply.send(ServerSnapshot {
                address: listener
                    .as_ref()
                    .and_then(|socket| socket.local_addr().ok()),
                pairing_open: state.pairing.is_open(Instant::now()),
                device_name: state
                    .pairing
                    .device()
                    .map(|device| device.device_name.clone()),
                receiving: state.config.receiving,
                failure: state.failure.clone(),
            });
        }
        ServerCommand::PrepareUpdate(reply) => {
            let idle = state.borrow().uploads.is_empty();
            if idle {
                // Check and pause share the network thread, so a new upload cannot race them.
                state.borrow_mut().config.receiving = false;
                close_write_sessions(state).await;
                let _ = close_listener(state, listener, discovery).await;
            }
            let _ = reply.send(idle);
        }
        ServerCommand::Stop => return false,
    }
    true
}

async fn accept(listener: Option<&TcpListener>) -> io::Result<(TcpStream, SocketAddr)> {
    match listener {
        Some(listener) => listener.accept().await,
        None => std::future::pending().await,
    }
}

async fn wait_until(deadline: Option<Instant>) {
    match deadline {
        Some(deadline) => tokio::time::sleep_until(deadline.into()).await,
        None => std::future::pending().await,
    }
}

async fn run(
    state: Shared,
    mut commands: mpsc::Receiver<ServerCommand>,
    ready: std_mpsc::SyncSender<io::Result<()>>,
    mut discovery: Box<dyn Discovery>,
    refresh: NetworkRefresh,
) {
    let mut listener = None;
    let _ = reconcile(&state, &mut listener, discovery.as_mut()).await;
    let _ = ready.send(Ok(()));
    let changed = state.borrow().changed.clone();
    let batch_changed = state.borrow().batch_changed.clone();
    let mut connections = JoinSet::new();
    let mut connection_id = 0;
    let mut interface_deadline: Option<Instant> = None;
    loop {
        let deadline = state.borrow().pairing.deadline();
        let batch_deadline = state.borrow().storage.batch_expiry();
        tokio::select! {
            command = commands.recv() => {
                let Some(command) = command else { break };
                if !handle_command(&state, &mut listener, discovery.as_mut(), command).await {
                    break;
                }
                state.borrow().events.emit(ServerEvent::CommandCompleted);
            },
            accepted = accept(listener.as_ref()) => match accepted {
                Ok((stream, peer)) if allowed_peer(peer.ip()) => {
                    let spawned = {
                        let mut state = state.borrow_mut();
                        let active_auth = connections.len().saturating_sub(state.pre_auth.len());
                        if connections.len() >= MAX_CONNECTIONS + MAX_PRE_AUTH_CONNECTIONS
                            || active_auth >= MAX_CONNECTIONS
                        {
                            state.events.emit(ServerEvent::ListenerWarning {
                                reason: "connection-limit",
                                os: None,
                            });
                            None
                        } else {
                            // Evict the oldest unauthenticated socket so idle scans cannot block Klisza.
                            if state.pre_auth.len() >= MAX_PRE_AUTH_CONNECTIONS
                                && let Some((_, old)) = state.pre_auth.pop_front()
                            {
                                old.notify_one();
                                state.events.emit(ServerEvent::ListenerWarning {
                                    reason: "pre-auth-evicted",
                                    os: None,
                                });
                            }
                            connection_id += 1;
                            let evict = Arc::new(Notify::new());
                            state.pre_auth.push_back((connection_id, evict.clone()));
                            Some(((state.generation, state.receiving_generation), evict))
                        }
                    };
                    if let Some((generation, evict)) = spawned {
                        connections.spawn_local(serve_connection(
                            state.clone(),
                            stream,
                            generation,
                            connection_id,
                            evict,
                        ));
                    }
                }
                Ok(_) => {}
                Err(error) if is_transient_accept_error(&error) => {
                    state.borrow().events.emit(ServerEvent::ListenerWarning {
                        reason: "transient-accept",
                        os: error.raw_os_error(),
                    });
                }
                Err(error) if is_resource_accept_error(&error) => {
                    state.borrow().events.emit(ServerEvent::ListenerWarning {
                        reason: "resource-limit",
                        os: error.raw_os_error(),
                    });
                    tokio::time::sleep(Duration::from_millis(50)).await;
                }
                Err(error) => {
                    state.borrow().events.emit(ServerEvent::ListenerWarning {
                        reason: "fatal-accept",
                        os: error.raw_os_error(),
                    });
                    report_failure(&state, ListenerFailure::PortUnavailable);
                    let _ = close_listener(&state, &mut listener, discovery.as_mut()).await;
                }
            },
            _ = wait_until(deadline) => {
                state.borrow_mut().pairing.cancel();
                state.borrow().events.emit(ServerEvent::PairingClosed);
                let _ = reconcile(&state, &mut listener, discovery.as_mut()).await;
            },
            _ = wait_until(batch_deadline) => {
                if run_storage(&state, |storage| storage.expire_idle_batches()).await.is_err() {
                    // Back off after a disk error so an overdue deadline cannot spin the loop.
                    state
                        .borrow_mut()
                        .storage
                        .set_batch_expiry(Some(Instant::now() + Duration::from_secs(60)));
                }
            },
            _ = batch_changed.notified() => {},
            _ = changed.notified() => {
                let _ = reconcile(&state, &mut listener, discovery.as_mut()).await;
            },
            _ = refresh.forced.notified() => {
                interface_deadline = None;
                let _ = refresh_network(&state, &mut listener, discovery.as_mut(), true).await;
                state.borrow().events.emit(ServerEvent::NetworkRefreshed);
            },
            _ = refresh.interface.notified() => {
                // Coalesce bursty Windows adapter notifications without starving under rapid flaps.
                interface_deadline.get_or_insert_with(|| Instant::now() + Duration::from_millis(250));
            },
            _ = wait_until(interface_deadline) => {
                interface_deadline = None;
                if !matches!(
                    refresh_network(&state, &mut listener, discovery.as_mut(), false).await,
                    Ok(false)
                ) {
                    state.borrow().events.emit(ServerEvent::NetworkRefreshed);
                }
            },
            error = discovery.next_error() => {
                if error.is_err() {
                    let _ = close_listener(&state, &mut listener, discovery.as_mut()).await;
                    report_failure(&state, ListenerFailure::DiscoveryUnavailable);
                }
            },
            _ = connections.join_next(), if !connections.is_empty() => {},
        }
    }
    connections.abort_all();
    while connections.join_next().await.is_some() {}
    close_write_sessions(&state).await;
    if close_listener(&state, &mut listener, discovery.as_mut())
        .await
        .is_err()
    {
        report_failure(&state, ListenerFailure::DiscoveryUnavailable);
    }
    state.borrow_mut().storage.shutdown();
}

fn is_transient_accept_error(error: &io::Error) -> bool {
    matches!(
        error.kind(),
        io::ErrorKind::ConnectionReset
            | io::ErrorKind::ConnectionAborted
            | io::ErrorKind::ConnectionRefused
            | io::ErrorKind::Interrupted
            | io::ErrorKind::WouldBlock
            | io::ErrorKind::TimedOut
            | io::ErrorKind::BrokenPipe
    )
}

fn is_resource_accept_error(error: &io::Error) -> bool {
    #[cfg(windows)]
    {
        matches!(error.raw_os_error(), Some(10024 | 10055))
    }
    #[cfg(not(windows))]
    {
        matches!(error.raw_os_error(), Some(12 | 23 | 24 | 105))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn accept_error_classification_separates_transient_and_fatal_errors() {
        for kind in [
            io::ErrorKind::ConnectionReset,
            io::ErrorKind::ConnectionAborted,
            io::ErrorKind::ConnectionRefused,
            io::ErrorKind::Interrupted,
            io::ErrorKind::WouldBlock,
            io::ErrorKind::TimedOut,
            io::ErrorKind::BrokenPipe,
        ] {
            assert!(is_transient_accept_error(&io::Error::from(kind)));
        }
        assert!(!is_transient_accept_error(&io::Error::other("fatal")));
        #[cfg(windows)]
        assert!(is_resource_accept_error(&io::Error::from_raw_os_error(
            10054 - 30
        )));
    }
}
