use std::{
    cell::RefCell,
    collections::HashSet,
    io,
    net::{Ipv4Addr, SocketAddr},
    rc::Rc,
    sync::{Arc, mpsc as std_mpsc},
    thread,
    time::{Duration, Instant},
};

use hyper::{server::conn::http1, service::service_fn};
use hyper_util::rt::{TokioIo, TokioTimer};
use tokio::{
    net::TcpListener,
    sync::{Notify, mpsc, oneshot},
    task::{JoinSet, LocalSet},
};
use tokio_rustls::TlsAcceptor;

use super::{
    EventSink, Pairing, PairingCode, SecretStore, ServerEvent, ServerIdentity, Storage,
    allowed_peer,
};
use crate::protocol::ErrorCode;

pub const CHUNK_MAX_BYTES: u64 = 8 * 1024 * 1024;
pub const MAX_PARALLEL_UPLOADS: u32 = 2;
const MAX_CONNECTIONS: usize = 16;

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
    pub storage: Box<dyn Storage>,
    pub events: Arc<dyn EventSink>,
    pub changed: Arc<Notify>,
    pub interrupted: Arc<Notify>,
    pub uploads: HashSet<String>,
    pub generation: u64,
    pub receiving_generation: u64,
}

pub(crate) type Shared = Rc<RefCell<State>>;

#[derive(Debug, Clone)]
pub struct ServerSnapshot {
    pub address: Option<SocketAddr>,
    pub pairing_open: bool,
    pub device_name: Option<String>,
    pub receiving: bool,
}

pub struct PairingSession {
    pub code: PairingCode,
    pub address: SocketAddr,
}

pub enum ServerCommand {
    Pair(bool, oneshot::Sender<Result<PairingSession, ErrorCode>>),
    Cancel(oneshot::Sender<Result<(), ErrorCode>>),
    Forget(oneshot::Sender<Result<(), ErrorCode>>),
    Receiving(bool, oneshot::Sender<Result<(), ErrorCode>>),
    Snapshot(oneshot::Sender<ServerSnapshot>),
    Stop,
}

pub struct ServerHandle {
    sender: mpsc::Sender<ServerCommand>,
    worker: Option<thread::JoinHandle<()>>,
    pub certificate_der: Vec<u8>,
    pub fingerprint: [u8; 32],
    pub ciemnia_id: String,
}

impl ServerHandle {
    pub fn spawn(
        config: ServerConfig,
        mut secrets: Box<dyn SecretStore>,
        storage: Box<dyn Storage>,
        events: Arc<dyn EventSink>,
    ) -> io::Result<Self> {
        let identity = ServerIdentity::load_or_create(secrets.as_mut())?;
        let pairing = Pairing::load(secrets)?;
        let certificate_der = identity.certificate_der.clone();
        let fingerprint = identity.fingerprint;
        let ciemnia_id = identity.ciemnia_id.clone();
        let (sender, receiver) = mpsc::channel(16);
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
                    storage,
                    events,
                    changed: Arc::new(Notify::new()),
                    interrupted: Arc::new(Notify::new()),
                    uploads: HashSet::new(),
                    generation: 0,
                    receiving_generation: 0,
                }));
                LocalSet::new().block_on(&runtime, run(state, receiver, ready_tx));
            })?;
        ready_rx.recv().map_err(io::Error::other)??;
        Ok(Self {
            sender,
            worker: Some(worker),
            certificate_der,
            fingerprint,
            ciemnia_id,
        })
    }

    pub fn try_command(&self, command: ServerCommand) -> Result<(), ErrorCode> {
        self.sender.try_send(command).map_err(|_| ErrorCode::X1)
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
        let _ = self.sender.blocking_send(ServerCommand::Stop);
        if let Some(worker) = self.worker.take() {
            let _ = worker.join();
        }
    }
}

async fn reconcile(state: &Shared, listener: &mut Option<TcpListener>) -> io::Result<()> {
    let wanted = {
        let state = state.borrow();
        state.config.receiving
            && (state.pairing.device().is_some() || state.pairing.is_open(Instant::now()))
    };
    if wanted && listener.is_none() {
        let (address, port) = {
            let state = state.borrow();
            (state.config.bind_address, state.config.preferred_port)
        };
        let mut last_error = None;
        for port in port..=port.saturating_add(19) {
            match TcpListener::bind((address, port)).await {
                Ok(bound) => {
                    state
                        .borrow()
                        .events
                        .emit(ServerEvent::Listening(Some(bound.local_addr()?)));
                    *listener = Some(bound);
                    return Ok(());
                }
                Err(error) => last_error = Some(error),
            }
        }
        state.borrow().events.emit(ServerEvent::Failed);
        return Err(last_error.unwrap_or_else(|| io::Error::other("no listening port")));
    }
    if !wanted && listener.take_if(|_| true).is_some() {
        state.borrow().events.emit(ServerEvent::Listening(None));
    }
    Ok(())
}

async fn run(
    state: Shared,
    mut commands: mpsc::Receiver<ServerCommand>,
    ready: std_mpsc::SyncSender<io::Result<()>>,
) {
    let mut listener = None;
    if let Err(error) = reconcile(&state, &mut listener).await {
        let _ = ready.send(Err(error));
        return;
    }
    let _ = ready.send(Ok(()));
    let changed = state.borrow().changed.clone();
    let mut connections = JoinSet::new();
    loop {
        let deadline = state.borrow().pairing.deadline();
        tokio::select! {
            command = commands.recv() => { match command {
                Some(ServerCommand::Pair(confirmed, reply)) => {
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
                    } else { Err(ErrorCode::C1) };
                    let result = match result {
                        Ok(code) => match reconcile(&state, &mut listener).await {
                            Ok(()) => Ok(PairingSession { code, address: listener.as_ref().expect("pairing listener").local_addr().expect("bound address") }),
                            Err(_) => { state.borrow_mut().pairing.cancel(); Err(ErrorCode::X1) }
                        },
                        Err(error) => Err(error),
                    };
                    let _ = reply.send(result);
                }
                Some(ServerCommand::Cancel(reply)) => {
                    state.borrow_mut().pairing.cancel();
                    state.borrow().events.emit(ServerEvent::PairingClosed);
                    let result = reconcile(&state, &mut listener).await.map_err(|_| ErrorCode::X1);
                    let _ = reply.send(result);
                }
                Some(ServerCommand::Forget(reply)) => {
                    let result = state.borrow_mut().pairing.forget();
                    if result.is_ok() {
                        state.borrow_mut().generation += 1;
                        state.borrow().interrupted.notify_waiters();
                        state.borrow().events.emit(ServerEvent::DeviceForgotten);
                        let _ = reconcile(&state, &mut listener).await;
                    }
                    let _ = reply.send(result);
                }
                Some(ServerCommand::Receiving(receiving, reply)) => {
                    if !receiving {
                        let mut state = state.borrow_mut();
                        state.receiving_generation += 1;
                        state.interrupted.notify_waiters();
                    }
                    state.borrow_mut().config.receiving = receiving;
                    let result = reconcile(&state, &mut listener).await.map_err(|_| ErrorCode::X1);
                    let _ = reply.send(result);
                }
                Some(ServerCommand::Snapshot(reply)) => {
                    let _ = reconcile(&state, &mut listener).await;
                    let state = state.borrow();
                    let _ = reply.send(ServerSnapshot { address: listener.as_ref().and_then(|socket| socket.local_addr().ok()),
                        pairing_open: state.pairing.is_open(Instant::now()), device_name: state.pairing.device().map(|device| device.device_name.clone()), receiving: state.config.receiving });
                }
                Some(ServerCommand::Stop) | None => break,
            } state.borrow().events.emit(ServerEvent::CommandCompleted); },
            accepted = async { match &listener { Some(listener) => listener.accept().await, None => std::future::pending().await } } => {
                match accepted {
                    Ok((stream, peer)) if allowed_peer(peer.ip()) && connections.len() < MAX_CONNECTIONS => {
                        let state = state.clone();
                        connections.spawn_local(async move {
                            let tls = TlsAcceptor::from(state.borrow().identity.tls.clone());
                            if let Ok(Ok(stream)) = tokio::time::timeout(Duration::from_secs(10), tls.accept(stream)).await {
                                #[cfg(feature = "test-faults")]
                                let disconnect = Arc::new(Notify::new());
                                #[cfg(feature = "test-faults")]
                                let signal = disconnect.clone();
                                let service = service_fn(move |request| super::http::handle(state.clone(), request,
                                    #[cfg(feature = "test-faults")] signal.clone()));
                                let mut builder = http1::Builder::new();
                                builder.keep_alive(true).max_buf_size(32 * 1024)
                                    .timer(TokioTimer::new()).header_read_timeout(Duration::from_secs(30));
                                let connection = builder.serve_connection(TokioIo::new(stream), service);
                                #[cfg(feature = "test-faults")]
                                tokio::select! { _ = connection => {}, _ = disconnect.notified() => {} }
                                #[cfg(not(feature = "test-faults"))]
                                let _ = connection.await;
                            }
                        });
                    }
                    Ok(_) => {},
                    Err(_) => { state.borrow().events.emit(ServerEvent::Failed); break; }
                }
            },
            _ = async { match deadline {
                Some(deadline) => tokio::time::sleep_until(deadline.into()).await,
                None => std::future::pending().await,
            } } => {
                state.borrow_mut().pairing.cancel();
                state.borrow().events.emit(ServerEvent::PairingClosed);
                let _ = reconcile(&state, &mut listener).await;
            },
            _ = changed.notified() => { let _ = reconcile(&state, &mut listener).await; },
            _ = connections.join_next(), if !connections.is_empty() => {},
        }
    }
    connections.abort_all();
    while connections.join_next().await.is_some() {}
    drop(listener);
    state.borrow().events.emit(ServerEvent::Listening(None));
}
