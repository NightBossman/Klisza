mod events;
#[cfg(test)]
mod pairing_tests;
#[cfg(test)]
mod shutdown_tests;
use crate::{
    app_data::{AppData, AppPaths, StartupNotice},
    discovery::server_config,
    lifecycle::{self, Endpoint},
    managed_storage::ManagedStorage,
    network_events::NetworkEvents,
    notifications::{CriticalNotifications, Notification, NotificationAction},
    pairing::PairingWindow,
    platform::{self, Apartment, Autostart},
    strings,
    tray::{
        NotificationSenders, TransferProgress, TrayError, TrayIcon, TrayInteraction, TrayStatus,
        menu::{self, MenuAction},
    },
};
use ciemnia_core::{
    config::Config,
    discovery::{Discovery, MdnsDiscovery, local_addresses},
    event_log::EventLog,
    protocol::{ErrorCode, PROTOCOL_VERSION},
    server::*,
};
use events::{Events, listener_error};
use std::{fs, io, path::PathBuf, sync::Arc};
#[cfg(debug_assertions)]
use std::{fs::OpenOptions, io::Write};

pub struct Runtime {
    log: Arc<EventLog>,
    log_error_shown: bool,
    network_events: Option<NetworkEvents>,
    server: Option<ServerHandle>,
    events: Arc<Events>,
    tray: TrayIcon,
    rendered_status: TrayStatus,
    config: Config,
    paths: AppPaths,
    device: Option<String>,
    failure: Option<TrayError>,
    folder_available: bool,
    progress: Option<TransferProgress>,
    config_pending: Option<(Config, PendingResponse<Result<(), ErrorCode>>)>,
    snapshot_pending: Option<PendingResponse<ServerSnapshot>>,
    snapshot_dirty: bool,
    action_pending: Option<PendingResponse<Result<(), ErrorCode>>>,
    pairing_pending: Option<PendingResponse<Result<PairingSession, ErrorCode>>>,
    pairing_window: Option<PairingWindow>,
    debug_pairing_uri: bool,
    about_window: Option<platform::AboutWindow>,
    autostart: Autostart,
    executable: PathBuf,
    notices: Vec<StartupNotice>,
    notifications_enabled: bool,
    storage_error: Option<ErrorCode>,
    critical_notifications: CriticalNotifications,
    running: bool,
    lifecycle: Option<Endpoint>,
    update_pending: Option<(usize, PendingResponse<bool>)>,
    _apartment: Apartment,
}

impl Runtime {
    pub(crate) fn attach_lifecycle(&mut self, endpoint: Endpoint) {
        self.lifecycle = Some(endpoint);
    }
    pub fn attach_system_lifecycle(&mut self, name: &str) -> io::Result<()> {
        let shutdown = self.server().shutdown_handle();
        let log = self.log.clone();
        let tray_window = self.tray.window();
        let tray_guid = self.tray.notification_guid();
        self.attach_lifecycle(Endpoint::with_shutdown(
            name,
            Some(Box::new(move || {
                let _ = log.record("INFO", "shutdown reason=session");
                shutdown.stop();
                crate::tray::remove_for_shutdown(tray_window, tray_guid);
                let _ = log.sync();
            })),
        )?);
        Ok(())
    }
    pub fn new(paths: AppPaths) -> io::Result<Self> {
        Self::with_discovery(paths, Box::new(MdnsDiscovery::default()), None)
    }
    pub fn with_discovery(
        paths: AppPaths,
        discovery: Box<dyn Discovery>,
        port: Option<u16>,
    ) -> io::Result<Self> {
        let apartment = Apartment::new()?;
        let log = Arc::new(EventLog::open(&paths.data_root)?);
        log.record(
            "INFO",
            &format!(
                "startup application={} protocol={PROTOCOL_VERSION}",
                env!("CARGO_PKG_VERSION")
            ),
        )?;
        let mut data = AppData::open(paths).inspect_err(|error| {
            let _ = log.record(
                "ERROR",
                &format!(
                    "startup stage=data kind={:?} os={:?}",
                    error.kind(),
                    error.raw_os_error()
                ),
            );
        })?;
        let config = data.loaded_config.config;
        let device = data.secrets.load_device()?.map(|device| device.device_name);
        // Identity corruption must stop startup before storage recovery changes files.
        ServerIdentity::load_or_create(&mut data.secrets).inspect_err(|error| {
            let _ = log.record(
                "ERROR",
                &format!("startup stage=identity kind={:?}", error.kind()),
            );
        })?;
        let rendered_status =
            TrayStatus::from_conditions(config.receiving, device.as_deref(), None, None);
        let tray = TrayIcon::new(rendered_status.clone())?;
        if let Some(guid) = tray.notification_guid() {
            let icon = crate::tray::write_notification_icon(&data.paths.install_root).ok();
            let registered = std::env::current_exe().and_then(|executable| {
                NotificationSenders::default().register(guid, &executable, icon.as_deref())
            });
            if let Err(error) = registered {
                let _ = log.record(
                    "ERROR",
                    &format!("notification sender kind={:?}", error.kind()),
                );
            }
        }
        let events = Arc::new(Events::with_log(tray.window(), log.clone()));
        events.set_context(config.notifications, device.clone());
        let storage = ManagedStorage::new(
            data.paths.data_root.clone(),
            config.clone(),
            data.config_store,
            events.clone(),
        );
        let mut server_config = server_config()?;
        server_config.receiving = config.receiving;
        server_config.max_file_bytes = config.max_file_bytes;
        server_config.preferred_port = port.unwrap_or(config.preferred_port);
        let server = ServerHandle::spawn_with_discovery(
            server_config,
            Box::new(data.secrets),
            Box::new(storage),
            events.clone(),
            discovery,
        )?;
        let network_events = NetworkEvents::new(server.network_refresh())?;
        let executable = std::env::current_exe()?;
        let mut runtime = Self {
            log,
            log_error_shown: false,
            network_events: Some(network_events),
            server: Some(server),
            events,
            tray,
            rendered_status,
            config,
            paths: data.paths,
            device,
            failure: None,
            folder_available: true,
            progress: None,
            config_pending: None,
            snapshot_pending: None,
            snapshot_dirty: true,
            action_pending: None,
            pairing_pending: None,
            pairing_window: None,
            debug_pairing_uri: false,
            about_window: None,
            autostart: Autostart::default(),
            executable,
            notices: data.notices,
            notifications_enabled: false,
            storage_error: None,
            critical_notifications: CriticalNotifications::default(),
            running: true,
            lifecycle: None,
            update_pending: None,
            _apartment: apartment,
        };
        runtime.process()?;
        Ok(runtime)
    }
    fn server(&self) -> &ServerHandle {
        self.server.as_ref().expect("running server")
    }
    pub fn listening_address(&self) -> Result<Option<std::net::SocketAddr>, ErrorCode> {
        self.server().snapshot().map(|snapshot| snapshot.address)
    }
    pub fn status(&self) -> TrayStatus {
        let error = if self.folder_available {
            self.failure
        } else {
            Some(TrayError::SaveRootUnavailable)
        };
        TrayStatus::from_conditions(
            self.config.receiving,
            self.device.as_deref(),
            self.progress,
            error,
        )
    }
    pub fn config(&self) -> &Config {
        &self.config
    }
    pub fn busy(&self) -> bool {
        self.update_pending.is_some()
            || self.config_pending.is_some()
            || self.action_pending.is_some()
            || self.pairing_pending.is_some()
    }
    pub fn take_notices(&mut self) -> Vec<StartupNotice> {
        std::mem::take(&mut self.notices)
    }
    pub fn run(mut self) -> io::Result<()> {
        self.notifications_enabled = true;
        for notice in self.take_notices() {
            let text = match notice {
                StartupNotice::Welcome => strings::NOTIFY_WELCOME,
                StartupNotice::ConfigRecovered => strings::NOTIFY_CONFIG_RECOVERED,
                StartupNotice::OneDriveSaveRoot => strings::ONEDRIVE_WARNING,
            };
            if self.tray.notify(Notification::essential(text)).is_ok()
                && notice == StartupNotice::Welcome
            {
                let _ = crate::app_data::mark_welcome_sent(&self.paths.data_root);
            }
        }
        self.process()?;
        while self.running
            && platform::next_message_with(|message| {
                self.about_window
                    .as_ref()
                    .is_some_and(|window| window.handle_message(message))
                    || self
                        .pairing_window
                        .as_ref()
                        .is_some_and(|window| window.handle_message(message))
            })?
        {
            self.process()?;
        }
        Ok(())
    }
    pub fn process(&mut self) -> io::Result<()> {
        if self.lifecycle.as_ref().is_some_and(Endpoint::stopping) {
            let _ = self.log.record("INFO", "shutdown requested by lifecycle");
            self.running = false;
            return Ok(());
        }
        self.refresh()?;
        if let Some(endpoint) = &self.lifecycle {
            if endpoint.take_duplicate() {
                let _ = self
                    .tray
                    .notify(Notification::essential(strings::NOTIFY_ALREADY_RUNNING));
            }
            if let Some(updater) = endpoint.take_update() {
                if self.busy() {
                    lifecycle::signal_busy(updater);
                } else {
                    match self.server().request_prepare_update() {
                        Ok(pending) => self.update_pending = Some((updater, pending)),
                        Err(_) => lifecycle::signal_busy(updater),
                    }
                }
            }
        }
        if let Some((updater, pending)) = &mut self.update_pending {
            match pending.try_take() {
                Ok(Some(true)) => {
                    let _ = self.log.record("INFO", "shutdown reason=update");
                    self.update_pending.take();
                    self.running = false;
                    return Ok(());
                }
                Ok(Some(false)) | Err(_) => {
                    lifecycle::signal_busy(*updater);
                    self.update_pending.take();
                }
                Ok(None) => {}
            }
        }
        if let Some(interaction) = self.tray.take_interaction() {
            let action = match interaction {
                TrayInteraction::OpenFolder => Some(MenuAction::OpenFolder),
                TrayInteraction::Notification(NotificationAction::Folder(folder)) => {
                    if let Err(error) = platform::open_folder(self.tray.window(), &folder) {
                        platform::message(
                            self.tray.window(),
                            &strings::ACTION_FAILED.replace("{code}", &error.to_string()),
                            0x10,
                        );
                    }
                    None
                }
                TrayInteraction::Notification(NotificationAction::None) => None,
                TrayInteraction::Menu | TrayInteraction::Notification(NotificationAction::Menu) => {
                    let autostart = self.autostart.enabled(&self.executable).unwrap_or(false);
                    let chosen = TrayIcon::show_menu(
                        self.tray.window(),
                        &menu::menu(
                            &self.config,
                            &self.status(),
                            self.device.as_deref(),
                            autostart,
                            self.busy(),
                        ),
                    );
                    self.tray.discard_menu_requests();
                    chosen?
                }
            };
            self.refresh()?;
            if !self.running {
                return Ok(());
            }
            if let Some(action) = action
                && let Err(error) = self.action(action)
                && !self.lifecycle.as_ref().is_some_and(Endpoint::stopping)
            {
                platform::message(
                    self.tray.window(),
                    &strings::ACTION_FAILED.replace("{code}", &error.to_string()),
                    0x10,
                );
            }
        }
        Ok(())
    }
    fn refresh(&mut self) -> io::Result<()> {
        if self.lifecycle.as_ref().is_some_and(Endpoint::stopping) {
            self.running = false;
            return Ok(());
        }
        if self.log.failed() && !self.log_error_shown {
            self.log_error_shown = true;
            let _ = self
                .tray
                .notify(Notification::essential(strings::LOG_FAILED));
        } else if !self.log.failed() {
            self.log_error_shown = false;
        }
        let updates = self.events.take();
        self.snapshot_dirty |= updates.changed;
        if let Some(progress) = updates.progress {
            self.progress = progress;
        }
        if let Some(available) = updates.folder_available {
            self.folder_available = available;
            if available {
                self.storage_error = None;
            }
        }
        if let Some(code) = updates.storage_error
            && !self.folder_available
        {
            self.storage_error = Some(code);
        }
        if self.notifications_enabled {
            for notification in updates.notifications {
                let _ = self.tray.notify(notification);
            }
        }
        if updates.pairing_closed {
            self.pairing_window.take();
        }
        if self
            .pairing_window
            .as_ref()
            .is_some_and(PairingWindow::is_closed)
        {
            self.pairing_window.take();
            self.action_pending = Some(
                self.server()
                    .request_cancel_pairing()
                    .map_err(protocol_error)?,
            );
        }
        if self
            .about_window
            .as_ref()
            .is_some_and(platform::AboutWindow::is_closed)
        {
            self.about_window.take();
        }
        if let Some((_, pending)) = &mut self.config_pending {
            match pending.try_take() {
                Ok(Some(result)) => {
                    let (config, _) = self.config_pending.take().unwrap();
                    match result {
                        Ok(()) => {
                            self.config = config;
                            self.events.set_mode(self.config.notifications);
                            self.snapshot_dirty = true;
                        }
                        Err(code) => self.show_error(code),
                    }
                }
                Err(code) => {
                    self.config_pending.take();
                    self.show_error(code);
                }
                _ => {}
            }
        }
        if let Some(pending) = &mut self.action_pending {
            match pending.try_take() {
                Ok(Some(result)) => {
                    self.action_pending.take();
                    if let Err(code) = result {
                        self.show_error(code);
                    }
                    self.snapshot_dirty = true;
                }
                Err(code) => {
                    self.action_pending.take();
                    self.show_error(code);
                }
                _ => {}
            }
        }
        if let Some(pending) = &mut self.pairing_pending {
            match pending.try_take() {
                Ok(Some(result)) => {
                    self.pairing_pending.take();
                    match result {
                        Ok(session) => {
                            if updates.pairing_closed {
                                self.action_pending = Some(
                                    self.server()
                                        .request_cancel_pairing()
                                        .map_err(protocol_error)?,
                                );
                            } else if let Err(error) = self.open_pairing(session) {
                                self.action_pending = Some(
                                    self.server()
                                        .request_cancel_pairing()
                                        .map_err(protocol_error)?,
                                );
                                platform::message(
                                    self.tray.window(),
                                    &strings::ACTION_FAILED.replace("{code}", &error.to_string()),
                                    0x10,
                                );
                            }
                        }
                        Err(code) => self.show_error(code),
                    }
                }
                Err(code) => {
                    self.pairing_pending.take();
                    self.show_error(code);
                }
                _ => {}
            }
        }
        if let Some(pending) = &mut self.snapshot_pending {
            match pending.try_take() {
                Ok(Some(snapshot)) => {
                    self.snapshot_pending.take();
                    self.device = snapshot.device_name;
                    self.failure = listener_error(snapshot.failure.as_ref());
                }
                Err(code) => {
                    self.snapshot_pending.take();
                    self.show_error(code);
                }
                _ => {}
            }
        }
        if self.snapshot_dirty && self.snapshot_pending.is_none() {
            self.snapshot_pending = Some(self.server().request_snapshot().map_err(protocol_error)?);
            self.snapshot_dirty = false;
        }
        let status = self.status();
        if self.notifications_enabled {
            let critical = match status {
                TrayStatus::Error(error) => Some(error),
                _ => None,
            };
            if let Some(notice) = self
                .critical_notifications
                .update(critical, self.storage_error)
            {
                let _ = self.tray.notify(notice);
            }
        }
        if self.rendered_status != status {
            self.tray.sender().send(status.clone())?;
            self.rendered_status = status;
        }
        Ok(())
    }
    fn show_error(&self, code: ErrorCode) {
        if self.lifecycle.as_ref().is_some_and(Endpoint::stopping) {
            return;
        }
        let _ = self
            .log
            .record("ERROR", &format!("action failed code=E-{code:?}"));
        platform::message(
            self.tray.window(),
            &strings::ACTION_FAILED.replace("{code}", &format!("{code:?}")),
            0x10,
        );
    }
    fn open_pairing(&mut self, session: PairingSession) -> io::Result<()> {
        let addresses = local_addresses()?;
        let name = server_config()?.name;
        let uri = pairing_uri(
            &name,
            &addresses,
            session.address.port(),
            &session.code.token,
            &self.server().qr_fingerprint,
        );
        let details = strings::PAIR_DETAILS
            .replace("{name}", &name)
            .replace(
                "{addresses}",
                &addresses
                    .iter()
                    .map(ToString::to_string)
                    .collect::<Vec<_>>()
                    .join(", "),
            )
            .replace("{port}", &session.address.port().to_string())
            .replace("\\n", "\r\n");
        let window =
            PairingWindow::new(self.tray.window(), &uri, &details, session.code.expires_at)?;
        #[cfg(debug_assertions)]
        if self.debug_pairing_uri {
            let mut log = OpenOptions::new()
                .create(true)
                .append(true)
                .open(self.paths.data_root.join("pairing-debug.txt"))?;
            writeln!(log, "{uri}")?;
        }
        self.pairing_window = Some(window);
        Ok(())
    }
    pub fn pairing_open(&self) -> bool {
        self.pairing_window
            .as_ref()
            .is_some_and(|window| !window.is_closed())
    }
    pub fn cancel_pairing(&mut self) {
        if let Some(window) = &self.pairing_window {
            window.close();
        }
    }
    pub fn configure(&mut self, config: Config) -> Result<(), ErrorCode> {
        if self.lifecycle.as_ref().is_some_and(Endpoint::stopping) {
            return Ok(());
        }
        if self.busy() {
            return Err(ErrorCode::X1);
        }
        let pending = self.server().request_configure(config.clone())?;
        let _ = self.log.record(
            "INFO",
            &format!(
                "configuration requested receiving={} limit={} layout={:?}",
                config.receiving, config.max_file_bytes, config.subfolder_layout
            ),
        );
        self.config_pending = Some((config, pending));
        Ok(())
    }
    pub fn action(&mut self, action: MenuAction) -> io::Result<()> {
        if self.lifecycle.as_ref().is_some_and(Endpoint::stopping) {
            self.running = false;
            return Ok(());
        }
        let mut config = self.config.clone();
        match action {
            MenuAction::Receiving => config.receiving = !config.receiving,
            MenuAction::Layout(layout) => config.subfolder_layout = layout,
            MenuAction::Notifications(mode) => config.notifications = mode,
            MenuAction::FileLimit(limit) => config.max_file_bytes = limit,
            MenuAction::Duplicates(strategy) => config.duplicate_strategy = strategy,
            MenuAction::SaveRoot => {
                let Some(root) = platform::choose_folder(self.tray.window(), &config.save_root)?
                else {
                    return Ok(());
                };
                if self.lifecycle.as_ref().is_some_and(Endpoint::stopping) {
                    return Ok(());
                }
                if self.paths.is_onedrive(&root) {
                    platform::message(self.tray.window(), strings::ONEDRIVE_WARNING, 0x40);
                }
                config.save_root = root;
            }
            MenuAction::OpenFolder => {
                fs::create_dir_all(&config.save_root)?;
                return platform::open_path(self.tray.window(), &config.save_root);
            }
            MenuAction::OpenLog => {
                return platform::open_path(self.tray.window(), &self.paths.data_root.join("logs"));
            }
            MenuAction::About => {
                if let Some(window) = &self.about_window {
                    window.show();
                } else {
                    self.about_window = Some(platform::AboutWindow::new(self.tray.window())?);
                }
                return Ok(());
            }
            MenuAction::Autostart => {
                let enabled = self.autostart.enabled(&self.executable)?;
                return self.autostart.set(&self.executable, !enabled);
            }
            MenuAction::Pair => {
                if let Some(window) = &self.pairing_window {
                    window.activate();
                    return Ok(());
                }
                if self.busy() {
                    return Err(protocol_error(ErrorCode::X1));
                }
                let confirmed = if let Some(device) = &self.device {
                    platform::message(
                        self.tray.window(),
                        &strings::CONFIRM_REPLACE.replace("{device}", device),
                        4 | 0x20 | 0x100,
                    )
                } else {
                    true
                };
                if confirmed {
                    self.pairing_window.take();
                    // The previous cancel sends its close event before completing.
                    self.events.clear_pairing_closed();
                    self.pairing_pending = Some(
                        self.server()
                            .request_pairing(confirmed)
                            .map_err(protocol_error)?,
                    );
                }
                return Ok(());
            }
            MenuAction::Forget => {
                if self.busy() {
                    return Err(protocol_error(ErrorCode::X1));
                }
                if let Some(device) = &self.device
                    && platform::message(
                        self.tray.window(),
                        &strings::CONFIRM_FORGET.replace("{device}", device),
                        4 | 0x20 | 0x100,
                    )
                {
                    self.action_pending =
                        Some(self.server().request_forget().map_err(protocol_error)?);
                }
                return Ok(());
            }
            MenuAction::Exit => {
                let window = self.tray.window();
                self.exit_with(|text| platform::message(window, text, 4 | 0x20 | 0x100));
                return Ok(());
            }
        }
        self.configure(config).map_err(protocol_error)
    }
    fn exit_with(&mut self, confirm: impl FnOnce(&str) -> bool) {
        if self.lifecycle.as_ref().is_some_and(Endpoint::stopping) {
            self.running = false;
            return;
        }
        let confirmed = self.progress.is_none_or(|progress| {
            confirm(
                &strings::CONFIRM_EXIT
                    .replace("{received}", &progress.received.to_string())
                    .replace("{total}", &progress.total.to_string()),
            )
        });
        if confirmed {
            let _ = self.log.record("INFO", "shutdown reason=menu");
            self.running = false;
        }
    }
}
impl Drop for Runtime {
    fn drop(&mut self) {
        self.network_events.take();
        self.server.take();
        let _ = self.log.record("INFO", "shutdown completed");
        let _ = self.log.sync();
        self.events.close();
        self.pairing_window.take();
        self.about_window.take();
    }
}
fn protocol_error(code: ErrorCode) -> io::Error {
    io::Error::other(format!("{code:?}"))
}

pub fn run() -> io::Result<()> {
    let paths = AppPaths::resolve()?;
    let lifecycle::Bootstrap::Start {
        instance: _instance,
        startup,
    } = lifecycle::bootstrap(&paths)?
    else {
        return Ok(());
    };
    let mut runtime = Runtime::new(paths)?;
    runtime.attach_system_lifecycle(lifecycle::WINDOW_NAME)?;
    drop(startup);
    runtime.debug_pairing_uri = debug_pairing_requested(std::env::args().skip(1));
    runtime.run()
}
fn debug_pairing_requested(args: impl Iterator<Item = String>) -> bool {
    cfg!(debug_assertions) && args.into_iter().any(|arg| arg == "--debug-pairing-uri")
}
pub fn show_startup_error() {
    platform::message(0, strings::STARTUP_FAILED, 0x10);
}
