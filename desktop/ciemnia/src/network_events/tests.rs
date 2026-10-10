use super::*;
use ciemnia_core::{
    discovery::{Advertisement, Discovery, DiscoveryFuture},
    server::*,
};
use std::{
    sync::{
        Arc,
        atomic::{AtomicUsize, Ordering},
        mpsc,
    },
    time::Duration,
};

#[path = "../../../ciemnia-core/tests/support/mod.rs"]
mod support;

#[repr(C)]
#[derive(Default)]
struct Message {
    window: Handle,
    message: u32,
    wparam: usize,
    lparam: isize,
    time: u32,
    point: [i32; 2],
    private: u32,
}

#[link(name = "user32")]
unsafe extern "system" {
    fn PostMessageW(window: Handle, message: u32, wparam: usize, lparam: isize) -> i32;
    fn GetMessageW(message: *mut Message, window: Handle, minimum: u32, maximum: u32) -> i32;
    fn DispatchMessageW(message: *const Message) -> isize;
    fn SendMessageW(window: Handle, message: u32, wparam: usize, lparam: isize) -> isize;
    fn IsWindow(window: Handle) -> i32;
    fn IsWindowVisible(window: Handle) -> i32;
    fn GetParent(window: Handle) -> Handle;
}

struct Publications(Arc<AtomicUsize>);

impl Discovery for Publications {
    fn publish(&mut self, _: &Advertisement) -> io::Result<()> {
        self.0.fetch_add(1, Ordering::SeqCst);
        Ok(())
    }
    fn withdraw(&mut self) -> DiscoveryFuture<'_> {
        Box::pin(async { Ok(()) })
    }
    fn next_error(&self) -> DiscoveryFuture<'_> {
        Box::pin(std::future::pending())
    }
}

fn server() -> (ServerHandle, mpsc::Receiver<ServerEvent>, Arc<AtomicUsize>) {
    let (sender, events) = mpsc::channel();
    let publications = Arc::new(AtomicUsize::new(0));
    let server = ServerHandle::spawn_with_discovery(
        ServerConfig {
            bind_address: std::net::Ipv4Addr::LOCALHOST,
            preferred_port: 0,
            ..Default::default()
        },
        Box::new(support::MemorySecrets::default()),
        Box::new(UnavailableStorage),
        Arc::new(ChannelEvents::new(sender, || {})),
        Box::new(Publications(publications.clone())),
    )
    .unwrap();
    server.begin_pairing(false).unwrap();
    events.try_iter().for_each(drop);
    (server, events, publications)
}

fn wait_refresh(events: &mpsc::Receiver<ServerEvent>) {
    let deadline = std::time::Instant::now() + Duration::from_secs(4);
    while events
        .recv_timeout(deadline.saturating_duration_since(std::time::Instant::now()))
        .unwrap()
        != ServerEvent::NetworkRefreshed
    {}
}

#[test]
fn native_power_message_republishes_from_hidden_top_level_window() {
    let (server, events, publications) = server();
    let adapter = NetworkEvents::create_window(server.network_refresh()).unwrap();
    let window = adapter.window;
    unsafe {
        assert_eq!(IsWindowVisible(window), 0);
        assert!(GetParent(window).is_null());
        assert_ne!(
            PostMessageW(window, WM_POWERBROADCAST, PBT_APMRESUMEAUTOMATIC, 0),
            0
        );
        let mut message = Message::default();
        assert!(GetMessageW(&mut message, window, WM_POWERBROADCAST, WM_POWERBROADCAST) > 0);
        assert_eq!(DispatchMessageW(&message), 1);
    }
    wait_refresh(&events);
    assert_eq!(publications.load(Ordering::SeqCst), 2);
    assert!(server.snapshot().unwrap().pairing_open);
    drop(adapter);
    assert_eq!(unsafe { IsWindow(window) }, 0);
}

#[test]
fn native_power_status_suspend_and_interactive_resume_do_not_repeat_refresh() {
    let (server, events, publications) = server();
    let adapter = NetworkEvents::create_window(server.network_refresh()).unwrap();
    for event in [4, 7, 10, 0x8013] {
        unsafe { SendMessageW(adapter.window, WM_POWERBROADCAST, event, 0) };
    }
    server.snapshot().unwrap();
    assert_eq!(publications.load(Ordering::SeqCst), 1);
    assert!(
        events
            .try_iter()
            .all(|event| event != ServerEvent::NetworkRefreshed)
    );
}

#[test]
fn native_interface_and_unicast_callbacks_refresh_and_cancel_safely() {
    for register in [
        NotifyIpInterfaceChange as Register,
        NotifyUnicastIpAddressChange as Register,
    ] {
        let (server, events, publications) = server();
        let subscription = Registration::new(server.network_refresh(), register, true).unwrap();
        wait_refresh(&events);
        assert!(publications.load(Ordering::SeqCst) >= 2);
        assert!(!subscription.handle.is_null());
        drop(subscription);
        assert!(server.snapshot().unwrap().address.is_some());
    }
}

#[test]
fn native_adapter_registers_both_ipv4_sources_and_releases_windows_repeatedly() {
    let (server, _, _) = server();
    for _ in 0..16 {
        let adapter = NetworkEvents::new(server.network_refresh()).unwrap();
        assert_eq!(adapter.registrations.len(), 2);
        assert!(
            adapter
                .registrations
                .iter()
                .all(|registration| !registration.handle.is_null())
        );
        let window = adapter.window;
        assert_ne!(unsafe { IsWindow(window) }, 0);
        drop(adapter);
        assert_eq!(unsafe { IsWindow(window) }, 0);
    }
}
