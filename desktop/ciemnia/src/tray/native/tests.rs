use super::*;
use crate::tray::{TransferProgress, TrayError};
use std::{cell::RefCell, mem::offset_of};

#[test]
fn version_four_clicks_distinguish_mouse_keyboard_and_double_click() {
    let mut tray = TrayIcon::new(TrayStatus::Unpaired).unwrap();
    let window = tray.context.window;
    let click = |message| unsafe {
        SendMessageW(
            window,
            WM_TRAY_CALLBACK,
            0,
            ((TRAY_ID << 16) | message) as isize,
        )
    };
    click(0x0204);
    assert_eq!(tray.take_interaction(), None);
    click(0x0205);
    assert_eq!(tray.take_interaction(), Some(TrayInteraction::Menu));
    unsafe { SendMessageW(window, 0x0113, 1, 0) };
    assert_eq!(tray.take_interaction(), None);
    click(0x007b);
    assert_eq!(tray.take_interaction(), Some(TrayInteraction::Menu));
    click(0x0401);
    assert_eq!(tray.take_interaction(), Some(TrayInteraction::Menu));
    click(0x0202);
    assert_eq!(tray.take_interaction(), None);
    click(0x0203);
    click(0x0202);
    click(0x0400);
    assert_eq!(tray.take_interaction(), Some(TrayInteraction::OpenFolder));
    assert_eq!(tray.take_interaction(), None);
    unsafe { SendMessageW(window, 0x0113, 1, 0) };
    assert_eq!(tray.take_interaction(), None);
    tray.context.suppress_select = None;
    click(0x0202);
    unsafe { SendMessageW(window, 0x0113, 1, 0) };
    assert_eq!(tray.take_interaction(), Some(TrayInteraction::Menu));
    click(0x0400);
    unsafe { SendMessageW(window, 0x0113, 1, 0) };
    assert_eq!(tray.take_interaction(), Some(TrayInteraction::Menu));
    click(0x0202);
    click(0x0205);
    assert_eq!(tray.take_interaction(), Some(TrayInteraction::Menu));
    unsafe { SendMessageW(window, 0x0113, 1, 0) };
    assert_eq!(tray.take_interaction(), None);
    click(0x0203);
    tray.take_interaction();
    click(0x0205);
    assert_eq!(tray.take_interaction(), Some(TrayInteraction::Menu));
    tray.context.suppress_select = Some(Instant::now() - Duration::from_secs(1));
    click(0x0400);
    unsafe { SendMessageW(window, 0x0113, 1, 0) };
    assert_eq!(tray.take_interaction(), Some(TrayInteraction::Menu));
    unsafe { SendMessageW(window, WM_TRAY_CALLBACK, 0, (2 << 16) | 0x0401) };
    assert_eq!(tray.take_interaction(), None);
}

#[test]
fn explorer_notifications_return_from_the_message_loop() {
    let mut tray = TrayIcon::new(TrayStatus::Unpaired).unwrap();
    let window = tray.context.window as usize;
    let limit = Duration::from_millis(u64::from(unsafe { GetDoubleClickTime() }) + 2000);
    let cases: [(&[u32], u32, TrayInteraction); 5] = [
        (&[0x0204, 0x0205, 0x007b], 0x8003, TrayInteraction::Menu),
        (&[0x0204, 0x007b], 0x8003, TrayInteraction::Menu),
        (&[0x0401], 0x8003, TrayInteraction::Menu),
        (&[0x0201, 0x0202, 0x0400], 0x0113, TrayInteraction::Menu),
        (
            &[0x0201, 0x0202, 0x0400, 0x0203, 0x0202, 0x0400],
            0x8003,
            TrayInteraction::OpenFolder,
        ),
    ];
    for (events, returned, expected) in cases {
        let mut message = Message::default();
        while unsafe { PeekMessageW(&mut message, ptr::null_mut(), 0, 0, 1) } != 0 {}
        // Explorer calls SendNotifyMessageW from its own thread for every icon event.
        std::thread::spawn(move || {
            for event in events {
                let lparam = ((TRAY_ID << 16) | event) as isize;
                unsafe { SendNotifyMessageW(window as Handle, WM_TRAY_CALLBACK, 0, lparam) };
            }
        })
        .join()
        .unwrap();
        let (finished, wait) = std::sync::mpsc::channel::<()>();
        let watchdog = std::thread::spawn(move || {
            if wait.recv_timeout(limit).is_err() {
                unsafe { PostMessageW(window as Handle, 0x80ff, 0, 0) };
            }
        });
        let mut first = None;
        crate::platform::next_message_with(|message| {
            first = Some(message.message);
            false
        })
        .unwrap();
        let _ = finished.send(());
        watchdog.join().unwrap();
        assert_eq!(first, Some(returned), "events {events:04x?}");
        assert_eq!(tray.take_interaction(), Some(expected));
    }
}

#[test]
fn closing_the_menu_discards_requests_made_while_it_was_open() {
    let mut tray = TrayIcon::new(TrayStatus::Unpaired).unwrap();
    let window = tray.context.window;
    let event = |message: u32| unsafe {
        SendMessageW(
            window,
            WM_TRAY_CALLBACK,
            0,
            ((TRAY_ID << 16) | message) as isize,
        )
    };
    event(0x007b);
    event(0x0202);
    tray.discard_menu_requests();
    assert_eq!(tray.take_interaction(), None);
    unsafe { SendMessageW(window, 0x0113, 1, 0) };
    assert_eq!(tray.take_interaction(), None);
    event(0x0203);
    tray.discard_menu_requests();
    assert_eq!(tray.take_interaction(), Some(TrayInteraction::OpenFolder));
}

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

#[repr(C)]
#[derive(Default)]
struct IconInfo {
    icon: i32,
    hotspot_x: u32,
    hotspot_y: u32,
    mask: Handle,
    color: Handle,
}

#[repr(C)]
#[derive(Default)]
struct Bitmap {
    kind: i32,
    width: i32,
    height: i32,
    row_bytes: i32,
    planes: u16,
    bits_per_pixel: u16,
    bits: Handle,
}

#[repr(C)]
struct IconIdentifier {
    size: u32,
    window: Handle,
    id: u32,
    guid: [u8; 16],
}

#[link(name = "user32")]
unsafe extern "system" {
    fn SendMessageW(window: Handle, message: u32, wparam: usize, lparam: isize) -> isize;
    fn SendNotifyMessageW(window: Handle, message: u32, wparam: usize, lparam: isize) -> i32;
    fn PeekMessageW(
        message: *mut Message,
        window: Handle,
        minimum: u32,
        maximum: u32,
        remove: u32,
    ) -> i32;
    fn DispatchMessageW(message: *const Message) -> isize;
    fn IsWindow(window: Handle) -> i32;
    fn IsWindowVisible(window: Handle) -> i32;
    fn GetParent(window: Handle) -> Handle;
    fn GetIconInfo(icon: Handle, info: *mut IconInfo) -> i32;
}

#[link(name = "gdi32")]
unsafe extern "system" {
    fn GetObjectW(object: Handle, size: i32, data: *mut c_void) -> i32;
    fn DeleteObject(object: Handle) -> i32;
}

#[link(name = "shell32")]
unsafe extern "system" {
    fn Shell_NotifyIconGetRect(identifier: *const IconIdentifier, rect: *mut [i32; 4]) -> i32;
}

#[link(name = "advapi32")]
unsafe extern "system" {
    fn RegCreateKeyExW(
        key: Handle,
        subkey: *const u16,
        reserved: u32,
        class: *mut u16,
        options: u32,
        access: u32,
        security: *const c_void,
        result: *mut Handle,
        disposition: *mut u32,
    ) -> i32;
    fn RegSetValueExW(
        key: Handle,
        name: *const u16,
        reserved: u32,
        kind: u32,
        data: *const u8,
        size: u32,
    ) -> i32;
    fn RegCloseKey(key: Handle) -> i32;
    fn RegDeleteKeyW(key: Handle, subkey: *const u16) -> i32;
}

#[derive(Debug)]
struct Call {
    operation: u32,
    tooltip: String,
    flags: u32,
    version: u32,
    info: String,
    title: String,
    info_flags: u32,
    balloon_icon: usize,
    guid: [u8; 16],
}

struct Observations {
    theme: TaskbarTheme,
    size: (i32, i32),
    resources: Vec<(u16, (i32, i32))>,
    calls: Vec<Call>,
    fail_once: Option<u32>,
    refused_adds: usize,
}

struct TestShell(Rc<RefCell<Observations>>);

impl Shell for TestShell {
    fn theme(&self) -> TaskbarTheme {
        self.0.borrow().theme
    }
    fn icon_size(&self) -> (i32, i32) {
        self.0.borrow().size
    }
    fn load_icon(&self, id: u16, size: (i32, i32)) -> io::Result<Icon> {
        self.0.borrow_mut().resources.push((id, size));
        WindowsShell.load_icon(id, size)
    }
    fn notify(&mut self, operation: u32, data: &NotifyIconData) -> io::Result<()> {
        let mut observations = self.0.borrow_mut();
        let end = data.tip.iter().position(|unit| *unit == 0).unwrap();
        observations.calls.push(Call {
            operation,
            tooltip: String::from_utf16(&data.tip[..end]).unwrap(),
            flags: data.flags,
            version: data.version,
            info: String::from_utf16(&data.info[..data.info.iter().position(|u| *u == 0).unwrap()])
                .unwrap(),
            title: String::from_utf16(
                &data.info_title[..data.info_title.iter().position(|u| *u == 0).unwrap()],
            )
            .unwrap(),
            info_flags: data.info_flags,
            balloon_icon: data.balloon_icon as usize,
            guid: data.guid,
        });
        if operation == NIM_ADD && observations.refused_adds > 0 {
            observations.refused_adds -= 1;
            return Err(io::Error::other("Injected refusal"));
        }
        if observations.fail_once == Some(operation) {
            observations.fail_once = None;
            Err(io::Error::other("Injected shell failure"))
        } else {
            Ok(())
        }
    }
}

fn test_tray(fail_once: Option<u32>) -> (TrayIcon, Rc<RefCell<Observations>>) {
    guid_tray(None, 0, fail_once)
}

fn guid_tray(
    guid: Option<[u8; 16]>,
    refused_adds: usize,
    fail_once: Option<u32>,
) -> (TrayIcon, Rc<RefCell<Observations>>) {
    let observations = Rc::new(RefCell::new(Observations {
        theme: TaskbarTheme::Light,
        size: (16, 16),
        resources: vec![],
        calls: vec![],
        fail_once,
        refused_adds,
    }));
    let tray = TrayIcon::with_shell(
        TrayStatus::Unpaired,
        Box::new(TestShell(observations.clone())),
        guid,
    )
    .unwrap();
    (tray, observations)
}

fn balloon_callback(tray: &TrayIcon, event: u32) {
    unsafe {
        SendMessageW(
            tray.context.window,
            WM_TRAY_CALLBACK,
            0,
            ((TRAY_ID << 16) | event) as isize,
        )
    };
}
fn next_notification(tray: &TrayIcon) {
    let mut message = Message::default();
    assert_ne!(
        unsafe {
            PeekMessageW(
                &mut message,
                tray.context.window,
                WM_NOTIFICATION_NEXT,
                WM_NOTIFICATION_NEXT,
                1,
            )
        },
        0
    );
    unsafe { DispatchMessageW(&message) };
}

#[test]
fn notifications_use_application_icon_and_keep_active_click_target_until_shell_finishes() {
    let (mut tray, observations) = test_tray(None);
    let first = Notification {
        text: "Odebrano 1 plik (128 B)\n1 duplikat pominięto".into(),
        action: NotificationAction::Folder("Demo".into()),
        kind: crate::notifications::NotificationKind::Completion,
    };
    tray.notify(first.clone()).unwrap();
    tray.notify(Notification::essential("test")).unwrap();
    {
        let observations = observations.borrow();
        let call = observations.calls.last().unwrap();
        assert_eq!(call.operation, NIM_MODIFY);
        assert_eq!(call.flags, 0x10);
        assert_eq!(call.info, first.text);
        assert_eq!(call.title, strings::APP_TITLE);
        assert_eq!(call.info_flags, 4 | 0x20 | 0x80);
        assert_ne!(call.balloon_icon, 0);
        assert!(observations.resources.contains(&(1, (32, 32))));
    }
    balloon_callback(&tray, NIN_BALLOONUSERCLICK);
    assert_eq!(
        tray.take_interaction(),
        Some(TrayInteraction::Notification(first.action))
    );
    assert!(tray.context.active_notification.is_none());
    next_notification(&tray);
    balloon_callback(&tray, NIN_BALLOONUSERCLICK);
    assert_eq!(
        tray.take_interaction(),
        Some(TrayInteraction::Notification(NotificationAction::Menu))
    );
    next_notification(&tray);
    assert!(tray.context.active_notification.is_none());
}

#[test]
fn timeout_quiet_hide_and_no_action_click_advance_without_creating_an_action() {
    let (mut tray, observations) = test_tray(None);
    let notice = Notification::from_event(
        ciemnia_core::server::ServerEvent::Paired {
            device_name: "Demo".into(),
        },
        ciemnia_core::config::NotificationMode::Off,
        None,
    )
    .unwrap();
    for event in [NIN_BALLOONHIDE, NIN_BALLOONTIMEOUT, NIN_BALLOONUSERCLICK] {
        tray.notify(notice.clone()).unwrap();
        unsafe {
            SendMessageW(
                tray.context.window,
                WM_TRAY_CALLBACK,
                0,
                ((2 << 16) | event) as isize,
            )
        };
        assert!(tray.context.active_notification.is_some());
        balloon_callback(&tray, event);
        assert_eq!(tray.take_interaction(), None);
        next_notification(&tray);
        balloon_callback(&tray, event);
        assert_eq!(tray.take_interaction(), None);
    }
    assert_eq!(
        observations
            .borrow()
            .calls
            .iter()
            .filter(|call| call.flags == 0x10)
            .count(),
        3
    );
}

#[test]
fn shell_failure_retains_pending_notice_and_explorer_restart_discards_stale_action() {
    let (mut tray, observations) = test_tray(None);
    observations.borrow_mut().fail_once = Some(NIM_MODIFY);
    let notice = Notification::essential("first");
    assert!(tray.notify(notice.clone()).is_err());
    assert!(tray.context.active_notification.is_none());
    assert_eq!(tray.context.notifications.front(), Some(&notice));
    unsafe { SendMessageW(tray.context.window, WM_SETTINGCHANGE, 0, 0) };
    assert_eq!(tray.context.active_notification, Some(notice));
    tray.notify(Notification::essential("second")).unwrap();
    unsafe { SendMessageW(tray.context.window, tray.context.taskbar_created, 0, 0) };
    assert_eq!(
        tray.context.active_notification.as_ref().unwrap().text,
        "second"
    );
    balloon_callback(&tray, NIN_BALLOONUSERCLICK);
    assert_eq!(
        tray.take_interaction(),
        Some(TrayInteraction::Notification(NotificationAction::Menu))
    );
}

fn pump_update(tray: &TrayIcon) -> bool {
    let mut message = Message::default();
    if unsafe {
        PeekMessageW(
            &mut message,
            tray.context.window,
            WM_TRAY_UPDATE,
            WM_TRAY_UPDATE,
            1,
        )
    } == 0
    {
        return false;
    }
    unsafe { DispatchMessageW(&message) };
    true
}

#[test]
fn native_layout_matches_windows_x64_sdk() {
    assert_eq!(size_of::<NotifyIconData>(), 976);
    assert_eq!(offset_of!(NotifyIconData, tip), 40);
    assert_eq!(offset_of!(NotifyIconData, guid), 952);
    assert_eq!(offset_of!(NotifyIconData, balloon_icon), 968);
    assert_eq!(size_of::<WindowClass>(), 80);
}

#[test]
fn native_theme_reader_uses_system_theme_even_when_apps_theme_disagrees() {
    struct TestKey {
        handle: Handle,
        path: String,
    }
    impl Drop for TestKey {
        fn drop(&mut self) {
            unsafe {
                RegCloseKey(self.handle);
                RegDeleteKeyW(
                    0x80000001u32 as i32 as isize as Handle,
                    wide(&self.path).as_ptr(),
                );
            }
        }
    }
    let path = format!(
        "Software\\CiemniaTrayTest-{}-{}",
        std::process::id(),
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    );
    let mut handle = ptr::null_mut();
    assert_eq!(
        unsafe {
            RegCreateKeyExW(
                0x80000001u32 as i32 as isize as Handle,
                wide(&path).as_ptr(),
                0,
                ptr::null_mut(),
                0,
                0x2001f,
                ptr::null(),
                &mut handle,
                ptr::null_mut(),
            )
        },
        0
    );
    let key = TestKey { handle, path };
    for (system, apps, expected) in [
        (0u32, 1u32, TaskbarTheme::Dark),
        (1, 0, TaskbarTheme::Light),
    ] {
        for (name, value) in [
            ("SystemUsesLightTheme", system),
            ("AppsUseLightTheme", apps),
        ] {
            assert_eq!(
                unsafe {
                    RegSetValueExW(
                        key.handle,
                        wide(name).as_ptr(),
                        0,
                        4,
                        value.to_le_bytes().as_ptr(),
                        4,
                    )
                },
                0
            );
        }
        assert_eq!(theme_from_subkey(&key.path), expected);
    }
    let missing = format!("{}\\Missing", key.path);
    assert_eq!(theme_from_subkey(&missing), TaskbarTheme::Light);
}

#[test]
fn all_embedded_variants_load_at_every_generated_dpi_size() {
    for resource in 101..=110 {
        for size in [16, 20, 24, 32, 40, 48] {
            let icon = WindowsShell.load_icon(resource, (size, size)).unwrap();
            let mut info = IconInfo::default();
            assert_ne!(unsafe { GetIconInfo(icon.0, &mut info) }, 0);
            let mut bitmap = Bitmap::default();
            assert_ne!(
                unsafe {
                    GetObjectW(
                        info.color,
                        size_of::<Bitmap>() as i32,
                        (&mut bitmap as *mut Bitmap).cast(),
                    )
                },
                0
            );
            assert_eq!((bitmap.width, bitmap.height), (size, size));
            unsafe {
                assert_ne!(DeleteObject(info.mask), 0);
                assert_ne!(DeleteObject(info.color), 0);
            }
        }
    }
}

#[test]
fn setting_and_display_messages_reload_theme_and_dpi_without_a_timer() {
    let (tray, observations) = test_tray(None);
    unsafe {
        assert_eq!(IsWindowVisible(tray.context.window), 0);
        assert!(GetParent(tray.context.window).is_null());
    }
    assert_eq!(observations.borrow().resources, [(107, (16, 16))]);
    observations.borrow_mut().theme = TaskbarTheme::Dark;
    unsafe { SendMessageW(tray.context.window, WM_SETTINGCHANGE, 0, 0) };
    assert_eq!(tray.context.resource, Some((108, (16, 16))));
    observations.borrow_mut().size = (24, 24);
    unsafe { SendMessageW(tray.context.window, WM_DISPLAYCHANGE, 0, 0) };
    assert_eq!(tray.context.resource, Some((108, (24, 24))));
    observations.borrow_mut().theme = TaskbarTheme::Light;
    observations.borrow_mut().size = (32, 32);
    unsafe { SendMessageW(tray.context.window, WM_DPICHANGED, 0, 0) };
    assert_eq!(tray.context.resource, Some((107, (32, 32))));
    let calls = &observations.borrow().calls;
    assert_eq!(
        calls.iter().map(|call| call.operation).collect::<Vec<_>>(),
        [NIM_ADD, NIM_SETVERSION, NIM_MODIFY, NIM_MODIFY, NIM_MODIFY]
    );
    assert!(
        calls
            .iter()
            .all(|call| call.flags & 0x80 != 0 && call.version == 4)
    );
}

#[test]
fn thousand_worker_updates_share_one_posted_message_and_use_the_latest_status() {
    let (tray, observations) = test_tray(None);
    let sender = tray.sender();
    std::thread::spawn(move || {
        for received in 0..1000 {
            sender
                .send(TrayStatus::Receiving(TransferProgress {
                    received,
                    total: 1000,
                    megabytes_per_second: 46,
                }))
                .unwrap();
        }
    })
    .join()
    .unwrap();
    assert_eq!(observations.borrow().calls.len(), 2);
    assert!(pump_update(&tray));
    assert!(!pump_update(&tray));
    assert_eq!(observations.borrow().calls.len(), 3);
    assert_eq!(
        observations.borrow().calls.last().unwrap().tooltip,
        "Ciemnia · odbieranie 999/1000 · 46 MB/s"
    );
    assert_eq!(tray.context.resource, Some((103, (16, 16))));
}

#[test]
fn explorer_restart_readds_latest_icon_and_sets_version_each_time() {
    let (tray, observations) = test_tray(None);
    tray.sender()
        .send(TrayStatus::Error(TrayError::SaveRootUnavailable))
        .unwrap();
    assert!(pump_update(&tray));
    for _ in 0..3 {
        observations.borrow_mut().theme = TaskbarTheme::Dark;
        unsafe { SendMessageW(tray.context.window, tray.context.taskbar_created, 0, 0) };
        assert!(tray.is_present());
        assert_eq!(tray.context.resource, Some((110, (16, 16))));
    }
    let observations = observations.borrow();
    assert_eq!(
        observations
            .calls
            .iter()
            .filter(|call| call.operation == NIM_ADD)
            .count(),
        4
    );
    assert_eq!(
        observations
            .calls
            .iter()
            .filter(|call| call.operation == NIM_SETVERSION)
            .count(),
        4
    );
    assert_eq!(
        observations.calls.last().unwrap().tooltip,
        TrayStatus::Error(TrayError::SaveRootUnavailable).tooltip()
    );
}

#[test]
fn absent_explorer_preserves_status_and_recovers_on_taskbar_created() {
    let (mut tray, observations) = test_tray(Some(NIM_ADD));
    assert!(!tray.is_present());
    assert!(tray.take_error().is_some());
    assert!(tray.take_error().is_none());
    tray.sender().send(TrayStatus::Paused).unwrap();
    assert!(pump_update(&tray));
    assert!(tray.is_present());
    observations.borrow_mut().fail_once = Some(NIM_MODIFY);
    tray.sender()
        .send(TrayStatus::Idle {
            device_name: "Test phone".into(),
        })
        .unwrap();
    assert!(pump_update(&tray));
    assert!(!tray.is_present());
    assert!(tray.take_error().is_some());
    unsafe { SendMessageW(tray.context.window, tray.context.taskbar_created, 0, 0) };
    assert!(tray.is_present());
    assert!(tray.take_error().is_none());
    assert_eq!(
        observations.borrow().calls.last().unwrap().tooltip,
        "Ciemnia · Online · Test phone"
    );
}

#[test]
fn failed_version_negotiation_deletes_partial_registration_then_recovers() {
    let (mut tray, observations) = test_tray(Some(NIM_SETVERSION));
    assert!(!tray.is_present());
    assert!(tray.take_error().is_some());
    assert_eq!(
        observations
            .borrow()
            .calls
            .iter()
            .map(|call| call.operation)
            .collect::<Vec<_>>(),
        [NIM_ADD, NIM_SETVERSION, NIM_DELETE]
    );
    unsafe { SendMessageW(tray.context.window, tray.context.taskbar_created, 0, 0) };
    assert!(tray.is_present());
}

#[test]
fn drop_deletes_the_icon_window_and_invalidates_pending_senders() {
    let (tray, observations) = test_tray(None);
    let sender = tray.sender();
    let window = tray.context.window;
    sender.send(TrayStatus::Paused).unwrap();
    drop(tray);
    assert_eq!(unsafe { IsWindow(window) }, 0);
    assert_eq!(
        observations.borrow().calls.last().unwrap().operation,
        NIM_DELETE
    );
    assert_eq!(
        sender.send(TrayStatus::Unpaired).unwrap_err().kind(),
        io::ErrorKind::BrokenPipe
    );
    assert!(sender.0.lock().unwrap().pending.is_none());
}

#[test]
fn native_shell_accepts_icon_updates_and_deletion_or_reports_missing_desktop() {
    let mut tray = TrayIcon::new(TrayStatus::Unpaired).unwrap();
    let window = tray.context.window;
    if unsafe { FindWindowW(wide("Shell_TrayWnd").as_ptr(), ptr::null()) }.is_null() {
        assert!(!tray.is_present());
        assert!(tray.take_error().is_some());
        return;
    }
    assert!(tray.is_present());
    assert!(tray.take_error().is_none());
    let identifier = IconIdentifier {
        size: size_of::<IconIdentifier>() as u32,
        window,
        id: TRAY_ID,
        guid: tray.notification_guid().unwrap_or_default(),
    };
    let mut rect = [0; 4];
    assert!(unsafe { Shell_NotifyIconGetRect(&identifier, &mut rect) } >= 0);
    assert!(rect[2] > rect[0] && rect[3] > rect[1]);
    for status in [
        TrayStatus::Paused,
        TrayStatus::Receiving(TransferProgress {
            received: 6,
            total: 14,
            megabytes_per_second: 46,
        }),
        TrayStatus::Error(TrayError::PortUnavailable),
    ] {
        tray.sender().send(status.clone()).unwrap();
        assert!(pump_update(&tray));
        assert!(tray.is_present());
        assert!(tray.take_error().is_none());
        assert_eq!(tray.context.status, status);
    }
    tray.context.remove();
    unsafe { SendMessageW(window, tray.context.taskbar_created, 0, 0) };
    assert!(tray.is_present());
    assert!(unsafe { Shell_NotifyIconGetRect(&identifier, &mut rect) } >= 0);
    drop(tray);
    assert!(unsafe { Shell_NotifyIconGetRect(&identifier, &mut rect) } < 0);
}

#[test]
fn icon_guid_identifies_every_call_including_notifications() {
    let guid = [7; 16];
    let (mut tray, observations) = guid_tray(Some(guid), 0, None);
    tray.notify(Notification::essential("test")).unwrap();
    let calls = &observations.borrow().calls;
    assert_eq!(
        calls.iter().map(|call| call.operation).collect::<Vec<_>>(),
        [NIM_ADD, NIM_SETVERSION, NIM_MODIFY]
    );
    assert!(
        calls
            .iter()
            .all(|call| call.flags & NIF_GUID != 0 && call.guid == guid)
    );
    assert_eq!(calls[2].flags, NIF_INFO | NIF_GUID);
    assert_eq!(tray.notification_guid(), Some(guid));
}

#[test]
fn refused_icon_guid_falls_back_to_window_identity() {
    let (tray, observations) = guid_tray(Some([7; 16]), 1, None);
    assert!(tray.is_present());
    assert_eq!(tray.notification_guid(), None);
    let calls = &observations.borrow().calls;
    assert_eq!(
        calls.iter().map(|call| call.operation).collect::<Vec<_>>(),
        [NIM_ADD, NIM_ADD, NIM_SETVERSION]
    );
    assert_ne!(calls[0].flags & NIF_GUID, 0);
    assert!(
        calls[1..]
            .iter()
            .all(|call| call.flags & NIF_GUID == 0 && call.guid == [0; 16])
    );
}

#[test]
fn absent_explorer_keeps_icon_guid_for_the_next_taskbar() {
    let (mut tray, observations) = guid_tray(Some([7; 16]), 2, None);
    assert!(!tray.is_present());
    assert!(tray.take_error().is_some());
    assert_eq!(tray.notification_guid(), Some([7; 16]));
    unsafe { SendMessageW(tray.context.window, tray.context.taskbar_created, 0, 0) };
    assert!(tray.is_present());
    let calls = &observations.borrow().calls;
    assert_eq!(
        calls.iter().map(|call| call.operation).collect::<Vec<_>>(),
        [NIM_ADD, NIM_ADD, NIM_ADD, NIM_SETVERSION]
    );
    assert!(calls[2..].iter().all(|call| call.guid == [7; 16]));
}

#[link(name = "user32")]
unsafe extern "system" {
    fn FindWindowExW(parent: Handle, after: Handle, class: *const u16, title: *const u16)
    -> Handle;
    fn GetWindowThreadProcessId(window: Handle, process: *mut u32) -> u32;
}

fn own_visible_menu() -> Option<usize> {
    let class = wide("#32768");
    let mut menu = ptr::null_mut();
    loop {
        menu = unsafe { FindWindowExW(ptr::null_mut(), menu, class.as_ptr(), ptr::null()) };
        if menu.is_null() {
            return None;
        }
        let mut process = 0;
        unsafe { GetWindowThreadProcessId(menu, &mut process) };
        if process == std::process::id() && unsafe { IsWindowVisible(menu) } != 0 {
            return Some(menu as usize);
        }
    }
}

#[test]
#[ignore = "opens a real popup menu on the desktop; renders the README image"]
fn native_menu_with_demo_data_renders_every_top_level_item() {
    let device = "Pixel 7";
    let status = TrayStatus::Idle {
        device_name: device.into(),
    };
    let config = ciemnia_core::config::Config {
        save_root: r"D:\Zdjęcia\Ciemnia".into(),
        ..Default::default()
    };
    let items = crate::tray::menu::menu(&config, &status, Some(device), true, false);
    let tray = TrayIcon::new(status).unwrap();
    let window = tray.window();
    let capture = std::thread::spawn(move || {
        let menu = (0..50).find_map(|_| {
            std::thread::sleep(Duration::from_millis(100));
            own_visible_menu()
        });
        // The menu fades in, so the capture waits for the animation to end.
        std::thread::sleep(Duration::from_millis(600));
        let image = menu.map(|menu| {
            let surface = crate::render_capture::Surface::print(menu as Handle, false);
            surface.save("CIEMNIA_MENU_RENDER_DIR", "tray-menu");
            let dark = surface.pixels().iter().filter(|p| *p & 0xff < 0x60).count();
            (surface.width, surface.height, dark)
        });
        unsafe { SendMessageW(window as Handle, 0x001f, 0, 0) };
        image
    });
    assert_eq!(TrayIcon::show_menu(window, &items).unwrap(), None);
    let (width, height, dark) = capture.join().unwrap().expect("menu window");
    assert!(
        width > 200 && height > 24 * items.len() as i32 / 2,
        "{width}x{height}"
    );
    assert!(dark > 500);
}
