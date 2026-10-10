use crate::strings;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum TaskbarTheme {
    Light,
    Dark,
}

impl TaskbarTheme {
    pub fn from_system_value(value: Option<u32>) -> Self {
        if value == Some(0) {
            Self::Dark
        } else {
            Self::Light
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum TrayError {
    SaveRootUnavailable,
    PortUnavailable,
    DiscoveryUnavailable,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct TransferProgress {
    pub received: u64,
    pub total: u64,
    pub megabytes_per_second: u64,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum TrayStatus {
    Idle { device_name: String },
    Receiving(TransferProgress),
    Paused,
    Unpaired,
    Error(TrayError),
}

impl TrayStatus {
    pub fn from_conditions(
        receiving: bool,
        device_name: Option<&str>,
        progress: Option<TransferProgress>,
        error: Option<TrayError>,
    ) -> Self {
        if !receiving {
            Self::Paused
        } else if let Some(error) = error {
            Self::Error(error)
        } else if let Some(device_name) = device_name {
            match progress {
                Some(progress) => Self::Receiving(progress),
                None => Self::Idle {
                    device_name: device_name.into(),
                },
            }
        } else {
            Self::Unpaired
        }
    }

    pub fn resource_id(&self, theme: TaskbarTheme) -> u16 {
        let state = match self {
            Self::Idle { .. } => 0,
            Self::Receiving(_) => 1,
            Self::Paused => 2,
            Self::Unpaired => 3,
            Self::Error(_) => 4,
        };
        101 + state * 2 + u16::from(theme == TaskbarTheme::Dark)
    }

    pub fn tooltip(&self) -> String {
        let text = match self {
            Self::Idle { device_name } => strings::TRAY_IDLE.replace("{device}", device_name),
            Self::Receiving(progress) => strings::TRAY_RECEIVING
                .replace(
                    "{received}",
                    &progress.received.min(progress.total).to_string(),
                )
                .replace("{total}", &progress.total.to_string())
                .replace("{speed}", &progress.megabytes_per_second.to_string()),
            Self::Paused => strings::TRAY_PAUSED.into(),
            Self::Unpaired => strings::TRAY_UNPAIRED.into(),
            Self::Error(TrayError::SaveRootUnavailable) => strings::TRAY_ERROR_FOLDER.into(),
            Self::Error(TrayError::PortUnavailable) => strings::TRAY_ERROR_PORT.into(),
            Self::Error(TrayError::DiscoveryUnavailable) => strings::TRAY_ERROR_DISCOVERY.into(),
        };
        truncate_tooltip(&text)
    }

    pub fn tooltip_utf16(&self) -> [u16; 128] {
        let mut result = [0; 128];
        for (target, value) in result.iter_mut().zip(self.tooltip().encode_utf16()) {
            *target = value;
        }
        result
    }
}

fn truncate_tooltip(text: &str) -> String {
    let sanitized: String = text.chars().filter(|value| !value.is_control()).collect();
    if sanitized.encode_utf16().count() <= 127 {
        return sanitized;
    }
    let mut units = 0;
    let mut result = String::new();
    for value in sanitized.chars() {
        if units + value.len_utf16() > 126 {
            break;
        }
        units += value.len_utf16();
        result.push(value);
    }
    result.push('…');
    result
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn conditions_prioritize_pause_then_error_then_paired_transfer() {
        let progress = Some(TransferProgress {
            received: 6,
            total: 14,
            megabytes_per_second: 46,
        });
        for name in [None, Some("Test phone")] {
            for error in [None, Some(TrayError::SaveRootUnavailable)] {
                assert_eq!(
                    TrayStatus::from_conditions(false, name, progress, error),
                    TrayStatus::Paused
                );
            }
        }
        assert_eq!(
            TrayStatus::from_conditions(true, None, progress, None),
            TrayStatus::Unpaired
        );
        assert!(matches!(
            TrayStatus::from_conditions(true, Some("Test phone"), progress, None),
            TrayStatus::Receiving(_)
        ));
        assert_eq!(
            TrayStatus::from_conditions(
                true,
                Some("Test phone"),
                progress,
                Some(TrayError::PortUnavailable)
            ),
            TrayStatus::Error(TrayError::PortUnavailable)
        );
        assert!(matches!(
            TrayStatus::from_conditions(true, Some("Test phone"), None, None),
            TrayStatus::Idle { .. }
        ));
    }

    #[test]
    fn tooltips_match_the_specification_and_error_codes() {
        assert_eq!(
            TrayStatus::Idle {
                device_name: "POCO X3 Pro".into()
            }
            .tooltip(),
            "Ciemnia · gotowa · POCO X3 Pro"
        );
        assert_eq!(
            TrayStatus::Receiving(TransferProgress {
                received: 6,
                total: 14,
                megabytes_per_second: 46
            })
            .tooltip(),
            "Ciemnia · odbieranie 6/14 · 46 MB/s"
        );
        assert_eq!(TrayStatus::Paused.tooltip(), "Ciemnia · wstrzymana");
        assert_eq!(TrayStatus::Unpaired.tooltip(), "Ciemnia · niesparowana");
        assert_eq!(
            TrayStatus::Error(TrayError::SaveRootUnavailable).tooltip(),
            "Ciemnia · błąd: folder zapisu niedostępny (C3)"
        );
        for error in [TrayError::PortUnavailable, TrayError::DiscoveryUnavailable] {
            assert!(TrayStatus::Error(error).tooltip().ends_with("(N4)"));
        }
    }

    #[test]
    fn tooltip_limits_utf16_without_splitting_surrogates_or_embedding_controls() {
        for name in [
            "a".repeat(127),
            "📷".repeat(127),
            "e\u{301}".repeat(127),
            "abc\0\n\rdef".into(),
        ] {
            let status = TrayStatus::Idle { device_name: name };
            let text = status.tooltip();
            assert!(text.encode_utf16().count() <= 127);
            assert!(!text.chars().any(char::is_control));
            let wide = status.tooltip_utf16();
            let end = wide.iter().position(|value| *value == 0).unwrap();
            assert!(end <= 127);
            assert_eq!(String::from_utf16(&wide[..end]).unwrap(), text);
        }
        assert_eq!(truncate_tooltip(&"a".repeat(127)), "a".repeat(127));
        assert_eq!(
            truncate_tooltip(&"a".repeat(128)),
            format!("{}…", "a".repeat(126))
        );
    }

    #[test]
    fn every_state_and_taskbar_theme_has_a_distinct_resource() {
        let states = [
            TrayStatus::Idle {
                device_name: String::new(),
            },
            TrayStatus::Receiving(TransferProgress {
                received: 0,
                total: u64::MAX,
                megabytes_per_second: u64::MAX,
            }),
            TrayStatus::Paused,
            TrayStatus::Unpaired,
            TrayStatus::Error(TrayError::PortUnavailable),
        ];
        let ids: Vec<_> = states
            .iter()
            .flat_map(|state| {
                [
                    state.resource_id(TaskbarTheme::Light),
                    state.resource_id(TaskbarTheme::Dark),
                ]
            })
            .collect();
        assert_eq!(ids, (101..=110).collect::<Vec<_>>());
        assert!(states[1].tooltip().encode_utf16().count() <= 127);
        assert_eq!(TaskbarTheme::from_system_value(Some(0)), TaskbarTheme::Dark);
        for value in [None, Some(1), Some(2)] {
            assert_eq!(TaskbarTheme::from_system_value(value), TaskbarTheme::Light);
        }
    }
}
