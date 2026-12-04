use super::*;

#[test]
fn icon_guid_is_stable_per_executable_path_and_slot() {
    let path = Path::new("C:\\Users\\Łucja\\AppData\\Local\\Ciemnia\\ciemnia.exe");
    let guid = icon_guid(path, 0);
    assert_eq!(guid, icon_guid(path, 0));
    assert_ne!(guid, icon_guid(path, 1));
    assert_ne!(
        guid,
        icon_guid(Path::new("C:\\Users\\Łucja\\Downloads\\ciemnia.exe"), 0)
    );
    assert_eq!(guid[7] >> 4, 8);
    assert_eq!(guid[8] >> 6, 2);
}

#[test]
fn application_id_uses_the_windows_guid_text_form() {
    let guid = [
        0x11, 0x22, 0x33, 0x44, 0x55, 0x66, 0x77, 0x88, 0x99, 0x00, 0xaa, 0xbb, 0xcc, 0xdd, 0xee,
        0xff,
    ];
    assert_eq!(
        app_id(&guid),
        "Microsoft.Explorer.Notification.{44332211-6655-8877-9900-AABBCCDDEEFF}"
    );
}

#[test]
fn concurrent_tray_icons_take_separate_slots() {
    let first = Slot::acquire().unwrap();
    let second = Slot::acquire().unwrap();
    assert_ne!(first.0, second.0);
    drop(first);
    let third = Slot::acquire().unwrap();
    assert_ne!(third.0, second.0);
}

#[test]
fn senders_name_toasts_and_forget_only_their_own_stale_entries() {
    let root = format!("Software\\CiemniaSendersTest\\{}", std::process::id());
    let senders = NotificationSenders::testing(root.clone());
    let value = |guid: &[u8; 16], name: &str| {
        Key::open(&root)
            .unwrap()
            .unwrap()
            .value(OsStr::new(&app_id(guid)), name)
            .unwrap()
            .map(|value| value.into_string().unwrap())
    };
    let executable = std::env::current_exe().unwrap();
    let missing = std::env::temp_dir().join(format!("ciemnia-gone-{}.exe", std::process::id()));
    senders.register([1; 16], &missing, None).unwrap();
    let foreign = Key::create(&format!("{root}\\{}", app_id(&[3; 16]))).unwrap();
    foreign.set("DisplayName", OsStr::new("Inna")).unwrap();
    drop(foreign);
    let icon = Path::new("C:\\synthetic space\\📷\\ciemnia.png");
    senders.register([2; 16], &executable, Some(icon)).unwrap();
    assert_eq!(value(&[1; 16], "DisplayName"), None);
    assert_eq!(
        value(&[2; 16], "DisplayName").as_deref(),
        Some(strings::APP_TITLE)
    );
    assert_eq!(value(&[2; 16], "IconUri").as_deref(), icon.to_str());
    assert_eq!(value(&[2; 16], EXECUTABLE).as_deref(), executable.to_str());
    senders.register([2; 16], &executable, None).unwrap();
    assert_eq!(value(&[2; 16], "IconUri"), None);
    let uppercase = PathBuf::from(executable.to_string_lossy().to_uppercase());
    senders.unregister(&uppercase).unwrap();
    assert_eq!(value(&[2; 16], "DisplayName"), None);
    assert_eq!(value(&[3; 16], "DisplayName").as_deref(), Some("Inna"));
    unsafe {
        RegDeleteTreeW(HKCU, terminated(OsStr::new(&root)).as_ptr());
        RegDeleteKeyW(
            HKCU,
            terminated(OsStr::new("Software\\CiemniaSendersTest")).as_ptr(),
        );
    }
    NotificationSenders::testing(root)
        .unregister(&executable)
        .unwrap();
}

#[test]
fn notification_icon_is_the_64_pixel_png_frame_of_the_application_icon() {
    let directory = std::env::temp_dir().join(format!("ciemnia-icon-{}", std::process::id()));
    fs::create_dir_all(&directory).unwrap();
    let path = write_notification_icon(&directory).unwrap();
    let png = fs::read(&path).unwrap();
    assert!(png.starts_with(PNG));
    assert_eq!(&png[12..16], b"IHDR");
    assert_eq!(u32::from_be_bytes(png[16..20].try_into().unwrap()), 64);
    assert_eq!(u32::from_be_bytes(png[20..24].try_into().unwrap()), 64);
    assert_eq!(write_notification_icon(&directory).unwrap(), path);
    fs::remove_dir_all(&directory).unwrap();
    assert!(write_notification_icon(&directory).is_err());
}

#[link(name = "advapi32")]
unsafe extern "system" {
    fn RegDeleteTreeW(key: Handle, subkey: *const u16) -> i32;
}
