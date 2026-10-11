use super::*;
use std::time::Duration;

fn window() -> PairingWindow {
    PairingWindow::new(
        0,
        "ciemnia://pair?synthetic",
        "Demo\r\nPort: 47123",
        Instant::now() + Duration::from_secs(300),
    )
    .unwrap()
}
#[test]
fn native_window_is_fixed_topmost_and_cancels_without_a_remaining_timer() {
    let window = window();
    assert_eq!(
        unsafe { GetWindowLongPtrW(window.window, -16) } & 0x40000,
        0
    );
    assert_ne!(unsafe { GetWindowLongPtrW(window.window, -20) } & 8, 0);
    assert!(!window.context.cancel.get().is_null());
    assert!(window.handle_message(&Message {
        window: window.context.cancel.get(),
        message: 0x100,
        wparam: 0x1b,
        ..Default::default()
    }));
    assert!(window.is_closed());
    assert_eq!(unsafe { KillTimer(window.window, TIMER) }, 0);
}
#[test]
fn dpi_change_resizes_client_controls_and_qr_together() {
    let window = window();
    for dpi in [96, 120, 144, 192] {
        let rect = [0, 0, 2000, 2000];
        unsafe { SendMessageW(window.window, 0x2e0, dpi, &rect as *const [i32; 4] as isize) };
        let mut outer = [0; 4];
        unsafe { GetWindowRect(window.window, &mut outer) };
        let (w, h, _) = window.context.dimensions();
        let mut expected = [0, 0, w, h];
        unsafe { AdjustWindowRectExForDpi(&mut expected, STYLE, 0, 8, dpi as u32) };
        assert_eq!(outer[2] - outer[0], expected[2] - expected[0]);
        assert!(outer[3] - outer[1] <= expected[3] - expected[1]);
        window
            .context
            .reveal(window.window, window.context.cancel.get());
        let bottom = scale(72 + 160 + 48, dpi as u32) + window.context.dimensions().2;
        assert!(bottom - window.context.scroll.get() <= window.context.viewport.get());
        unsafe { SendMessageW(window.window, 0x115, 6, 0) };
        assert_eq!(window.context.scroll.get(), 0);
        assert!(window.context.qr.pixel_size(dpi as u32) >= scale(280, dpi as u32));
    }
}
#[test]
fn expiry_closes_window_and_native_cancel_button_closes_it() {
    let window = window();
    window.context.tick(window.window, window.context.deadline);
    assert!(window.is_closed());
    let second = super::tests::window();
    unsafe {
        SendMessageW(
            second.window,
            0x111,
            CANCEL,
            second.context.cancel.get() as isize,
        )
    };
    assert!(second.is_closed());
}
#[test]
fn tab_keeps_keyboard_access_to_addresses_and_cancel() {
    let window = window();
    let message = Message {
        window: window.context.cancel.get(),
        message: 0x100,
        wparam: 9,
        ..Default::default()
    };
    assert!(window.handle_message(&message));
    assert!(!window.handle_message(&Message {
        window: ptr::null_mut(),
        ..message
    }));
}
