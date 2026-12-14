use qrcodegen::{QrCode, QrCodeEcc};
use std::{io, net::Ipv4Addr, time::Instant};

mod native;
pub use native::PairingWindow;

pub struct PairingQr {
    code: QrCode,
}
impl PairingQr {
    pub fn new(uri: &str) -> io::Result<Self> {
        let code = QrCode::encode_text(uri, QrCodeEcc::Medium)
            .map_err(|_| io::Error::other("Pairing URI exceeds QR capacity"))?;
        Ok(Self { code })
    }
    pub fn modules(&self) -> i32 {
        self.code.size() + 8
    }
    pub fn dark(&self, x: i32, y: i32) -> bool {
        self.code.get_module(x - 4, y - 4)
    }
    pub fn pixel_size(&self, dpi: u32) -> i32 {
        let minimum = scale(280, dpi);
        ((minimum + self.modules() - 1) / self.modules()) * self.modules()
    }
}

/// The window lists the same name, addresses and port as the QR code.
pub fn details(name: &str, addresses: &[Ipv4Addr], port: u16) -> String {
    let addresses: Vec<_> = addresses.iter().map(ToString::to_string).collect();
    crate::strings::PAIR_DETAILS
        .replace("{name}", name)
        .replace("{addresses}", &addresses.join(", "))
        .replace("{port}", &port.to_string())
        .replace("\\n", "\r\n")
}

pub fn scale(value: i32, dpi: u32) -> i32 {
    ((i64::from(value) * i64::from(dpi) + 48) / 96) as i32
}
pub fn seconds_left(deadline: Instant, now: Instant) -> u64 {
    let remaining = deadline.saturating_duration_since(now);
    remaining.as_secs() + u64::from(remaining.subsec_nanos() != 0)
}
pub fn countdown(seconds: u64) -> String {
    format!("{}:{:02}", seconds / 60, seconds % 60)
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::time::Duration;

    #[test]
    fn details_list_name_addresses_and_port_on_separate_lines() {
        let hosts = [Ipv4Addr::new(192, 168, 50, 20), Ipv4Addr::new(10, 5, 4, 3)];
        assert_eq!(
            details("Pracownia Łódź", &hosts, 47123),
            "Pracownia Łódź\r\nAdresy: 192.168.50.20, 10.5.4.3\r\nPort: 47123"
        );
    }

    #[test]
    fn qr_keeps_four_white_modules_and_integer_pixels_at_every_dpi() {
        let qr = PairingQr::new("ciemnia://pair?name=Demo&port=47123&token=synthetic").unwrap();
        let size = qr.modules();
        for y in 0..size {
            for x in 0..size {
                if x < 4 || y < 4 || x >= size - 4 || y >= size - 4 {
                    assert!(!qr.dark(x, y));
                }
            }
        }
        assert!(qr.dark(4, 4));
        assert!(!qr.dark(5, 5));
        assert!(qr.dark(7, 7));
        for dpi in [96, 120, 144, 168, 192, 240, 288, 384] {
            assert!(qr.pixel_size(dpi) >= scale(280, dpi));
            assert_eq!(qr.pixel_size(dpi) % size, 0);
        }
    }

    #[test]
    fn countdown_uses_deadline_including_delayed_messages_and_expiry() {
        let start = Instant::now();
        let end = start + Duration::from_secs(300);
        assert_eq!(countdown(seconds_left(end, start)), "5:00");
        assert_eq!(
            countdown(seconds_left(end, start + Duration::from_millis(1))),
            "5:00"
        );
        assert_eq!(
            countdown(seconds_left(end, start + Duration::from_millis(72345))),
            "3:48"
        );
        assert_eq!(
            countdown(seconds_left(end, end - Duration::from_millis(1))),
            "0:01"
        );
        assert_eq!(seconds_left(end, end), 0);
        assert_eq!(seconds_left(end, end + Duration::from_secs(10)), 0);
    }

    #[test]
    fn excessive_payload_fails_without_exposing_it() {
        let error = PairingQr::new(&"private".repeat(1000)).err().unwrap();
        assert!(!error.to_string().contains("private"));
    }
}
