use super::*;
use ciemnia_core::protocol::{FailedFile, FinishBatchResponse};

fn finish() -> ServerEvent {
    ServerEvent::BatchFinished {
        result: FinishBatchResponse {
            received: 14,
            deduplicated: 1,
            failed: vec![FailedFile {
                file_name: "demo.jpg".into(),
                code: ErrorCode::F3,
            }],
        },
        rejected: vec![],
        received_bytes: 312_000_000,
        folder: PathBuf::from("Demo"),
    }
}

#[test]
fn critical_errors_repeat_only_after_recovery_pause_or_change_of_cause() {
    let mut critical = CriticalNotifications::default();
    assert!(critical.update(None, None).is_none());
    assert!(
        critical
            .update(Some(TrayError::SaveRootUnavailable), None)
            .is_some()
    );
    for _ in 0..1000 {
        assert!(
            critical
                .update(Some(TrayError::SaveRootUnavailable), None)
                .is_none()
        );
    }
    assert!(
        critical
            .update(Some(TrayError::SaveRootUnavailable), Some(ErrorCode::C4))
            .unwrap()
            .text
            .contains("(C4)")
    );
    assert!(critical.update(None, None).is_none());
    assert!(
        critical
            .update(Some(TrayError::SaveRootUnavailable), None)
            .is_some()
    );
    assert!(
        critical
            .update(Some(TrayError::PortUnavailable), None)
            .unwrap()
            .text
            .contains("(N4)")
    );
}

#[test]
fn all_modes_gate_only_batch_notifications() {
    for (mode, start, end) in [
        (NotificationMode::All, true, true),
        (NotificationMode::CompletionOnly, false, true),
        (NotificationMode::Off, false, false),
    ] {
        assert_eq!(
            Notification::from_event(
                ServerEvent::BatchStarted { item_count: 14 },
                mode,
                Some("Demo phone")
            )
            .is_some(),
            start
        );
        assert_eq!(
            Notification::from_event(finish(), mode, None).is_some(),
            end
        );
        let paired = Notification::from_event(
            ServerEvent::Paired {
                device_name: "Demo phone".into(),
            },
            mode,
            None,
        )
        .unwrap();
        assert_eq!(paired.text, "Sparowano z Demo phone");
        assert_eq!(paired.action, NotificationAction::None);
    }
}

#[test]
fn summary_matches_specification_and_preserves_click_folder() {
    let notification = Notification::from_event(finish(), NotificationMode::All, None).unwrap();
    assert_eq!(
        notification.text,
        "Odebrano 14 plików (312 MB)\n1 duplikat pominięto · 1 plik odrzucono (F3)"
    );
    assert_eq!(
        notification.action,
        NotificationAction::Folder(PathBuf::from("Demo"))
    );
    let mut event = finish();
    if let ServerEvent::BatchFinished { rejected, .. } = &mut event {
        *rejected = vec![(ErrorCode::F4, 2), (ErrorCode::F3, 1)];
    }
    let notice = Notification::from_event(event, NotificationMode::All, None).unwrap();
    assert!(
        notice
            .text
            .ends_with("2 pliki odrzucono (F3) · 2 pliki odrzucono (F4)")
    );
}

#[test]
fn polish_counts_sizes_and_device_sanitization_cover_boundaries() {
    for (count, expected) in [
        (0, "0 plików"),
        (1, "1 plik"),
        (2, "2 pliki"),
        (4, "4 pliki"),
        (12, "12 plików"),
        (14, "14 plików"),
        (22, "22 pliki"),
        (101, "101 plików"),
        (112, "112 plików"),
    ] {
        assert_eq!(files(count), expected);
    }
    for (bytes, expected) in [
        (0, "0 B"),
        (128, "128 B"),
        (1000, "1 KB"),
        (1001, "2 KB"),
        (1_000_000, "1 MB"),
    ] {
        assert_eq!(size_text(bytes), expected);
    }
    let notification = Notification::from_event(
        ServerEvent::BatchStarted { item_count: 1 },
        NotificationMode::All,
        Some("Demo\nphone\0"),
    )
    .unwrap();
    assert_eq!(notification.text, "Odbieram 1 plik z Demophone…");
    assert_eq!(
        Notification::critical(TrayError::SaveRootUnavailable).action,
        NotificationAction::Menu
    );
    assert!(
        Notification::storage_error(ErrorCode::C4)
            .text
            .contains("(C4)")
    );
}

#[test]
fn native_strings_fit_utf16_and_keep_line_breaks_without_split_surrogates() {
    let text = format!("{}\n{}\0", "😀".repeat(140), "a".repeat(100));
    let units = text_utf16::<256>(&text);
    let end = units.iter().position(|unit| *unit == 0).unwrap();
    let decoded = String::from_utf16(&units[..end]).unwrap();
    assert!(decoded.ends_with('…'));
    assert!(end <= 255);
    let units = text_utf16::<256>("Pierwsza\r\nDruga\0\t");
    assert_eq!(String::from_utf16(&units[..14]).unwrap(), "Pierwsza\nDruga");
}

#[test]
fn queue_bounds_memory_and_prioritizes_completion_and_essential_messages() {
    let mut queue = VecDeque::new();
    for _ in 0..256 {
        push_bounded(
            &mut queue,
            Notification::from_event(
                ServerEvent::BatchStarted { item_count: 1 },
                NotificationMode::All,
                None,
            )
            .unwrap(),
        );
    }
    push_bounded(&mut queue, Notification::essential("test"));
    assert_eq!(queue.len(), 256);
    assert_eq!(queue.back().unwrap().kind, NotificationKind::Essential);
    for _ in 0..256 {
        push_bounded(&mut queue, Notification::essential("test"));
    }
    push_bounded(
        &mut queue,
        Notification::from_event(
            ServerEvent::BatchStarted { item_count: 1 },
            NotificationMode::All,
            None,
        )
        .unwrap(),
    );
    assert_eq!(queue.len(), 256);
    assert!(queue.iter().all(|n| n.kind == NotificationKind::Essential));
}
