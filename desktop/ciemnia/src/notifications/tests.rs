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
        received_videos: 0,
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
                ServerEvent::BatchStarted {
                    item_count: 14,
                    video_count: None,
                },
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
        "Odebrano 14 obrazów (312,00 MB)\n1 duplikat pominięto · 1 plik odrzucono (F3)"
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
        (999, "999 B"),
        (1000, "1,00 KB"),
        (1005, "1,01 KB"),
        (999_994, "999,99 KB"),
        (999_995, "1,00 MB"),
        (1_000_000, "1,00 MB"),
        (4_000_000, "4,00 MB"),
        (11_534_000, "11,53 MB"),
        (2_345_678_901, "2,35 GB"),
        (u64::MAX, "18446744073,71 GB"),
    ] {
        assert_eq!(size_text(bytes), expected);
    }
    for (count, videos, expected) in [
        (7, Some(0), "7 obrazów"),
        (1, Some(0), "1 obraz"),
        (3, Some(0), "3 obrazy"),
        (2, Some(2), "2 filmy"),
        (1, Some(1), "1 film"),
        (5, Some(5), "5 filmów"),
        (2, Some(1), "2 multimedia"),
        (5, Some(2), "5 multimediów"),
        (22, Some(3), "22 multimedia"),
        (0, Some(0), "0 plików"),
        (4, None, "4 pliki"),
    ] {
        assert_eq!(media(count, videos), expected);
    }
    let notification = Notification::from_event(
        ServerEvent::BatchStarted {
            item_count: 1,
            video_count: None,
        },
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
                ServerEvent::BatchStarted {
                    item_count: 1,
                    video_count: None,
                },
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
            ServerEvent::BatchStarted {
                item_count: 1,
                video_count: None,
            },
            NotificationMode::All,
            None,
        )
        .unwrap(),
    );
    assert_eq!(queue.len(), 256);
    assert!(queue.iter().all(|n| n.kind == NotificationKind::Essential));
}

#[test]
fn received_kind_and_size_name_the_batch() {
    let mut event = finish();
    if let ServerEvent::BatchFinished {
        result,
        received_bytes,
        ..
    } = &mut event
    {
        result.received = 7;
        result.deduplicated = 0;
        result.failed.clear();
        *received_bytes = 11_534_000;
    }
    let notice =
        Notification::from_event(event.clone(), NotificationMode::CompletionOnly, None).unwrap();
    assert_eq!(notice.text, "Odebrano 7 obrazów (11,53 MB)");
    if let ServerEvent::BatchFinished {
        received_videos, ..
    } = &mut event
    {
        *received_videos = 3;
    }
    let notice = Notification::from_event(event, NotificationMode::CompletionOnly, None).unwrap();
    assert_eq!(notice.text, "Odebrano 7 multimediów (11,53 MB)");
    let start = Notification::from_event(
        ServerEvent::BatchStarted {
            item_count: 2,
            video_count: Some(2),
        },
        NotificationMode::All,
        Some("POCO X3 Pro"),
    )
    .unwrap();
    assert_eq!(start.text, "Odbieram 2 filmy z POCO X3 Pro…");
}
