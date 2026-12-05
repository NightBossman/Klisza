use crate::{strings, tray::TrayStatus};
use ciemnia_core::{
    config::{Config, NotificationMode},
    protocol::SubfolderLayout,
    storage::DuplicateStrategy,
};

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum MenuAction {
    Receiving,
    OpenFolder,
    SaveRoot,
    Layout(SubfolderLayout),
    Notifications(NotificationMode),
    FileLimit(u64),
    Duplicates(DuplicateStrategy),
    OpenLog,
    About,
    Autostart,
    Pair,
    Forget,
    Exit,
}

impl MenuAction {
    pub fn from_id(id: u32) -> Option<Self> {
        Some(match id {
            1 => Self::Receiving,
            2 => Self::OpenFolder,
            3 => Self::SaveRoot,
            10 => Self::Layout(SubfolderLayout::None),
            11 => Self::Layout(SubfolderLayout::YearMonth),
            12 => Self::Layout(SubfolderLayout::YearMonthDay),
            13 => Self::Layout(SubfolderLayout::ByAlbum),
            20 => Self::Notifications(NotificationMode::All),
            21 => Self::Notifications(NotificationMode::CompletionOnly),
            22 => Self::Notifications(NotificationMode::Off),
            30..=34 => Self::FileLimit((1u64 << (id - 30)) << 30),
            40 => Self::Duplicates(DuplicateStrategy::Copy),
            41 => Self::Duplicates(DuplicateStrategy::HardLink),
            50 => Self::OpenLog,
            51 => Self::About,
            52 => Self::Autostart,
            53 => Self::Pair,
            54 => Self::Forget,
            55 => Self::Exit,
            _ => return None,
        })
    }
}

#[derive(Debug)]
pub struct MenuItem {
    pub label: String,
    pub id: u32,
    pub enabled: bool,
    pub checked: bool,
    pub radio: bool,
    pub children: Vec<MenuItem>,
}

impl MenuItem {
    fn action(id: u32, label: &str, checked: bool, radio: bool) -> Self {
        Self {
            label: label.into(),
            id,
            enabled: true,
            checked,
            radio,
            children: vec![],
        }
    }
    fn submenu(label: &str, children: Vec<Self>) -> Self {
        Self {
            children,
            ..Self::action(0, label, false, false)
        }
    }
    fn separator() -> Self {
        Self::action(0, "", false, false)
    }
}

pub fn shorten_path(path: &str) -> String {
    let chars: Vec<_> = path.chars().filter(|c| !c.is_control()).collect();
    if chars.len() <= 40 {
        return chars.into_iter().collect();
    }
    chars[..19]
        .iter()
        .chain(std::iter::once(&'…'))
        .chain(chars[chars.len() - 20..].iter())
        .collect()
}

pub fn menu(
    config: &Config,
    status: &TrayStatus,
    device: Option<&str>,
    autostart: bool,
    busy: bool,
) -> Vec<MenuItem> {
    let choices = |labels: &[&str], first: u32, selected: usize| {
        labels
            .iter()
            .enumerate()
            .map(|(i, label)| MenuItem::action(first + i as u32, label, i == selected, true))
            .collect()
    };
    let layouts = choices(
        &[
            strings::LAYOUT_NONE,
            strings::LAYOUT_MONTH,
            strings::LAYOUT_DAY,
            strings::LAYOUT_ALBUM,
        ],
        10,
        match config.subfolder_layout {
            SubfolderLayout::None => 0,
            SubfolderLayout::YearMonth => 1,
            SubfolderLayout::YearMonthDay => 2,
            SubfolderLayout::ByAlbum => 3,
        },
    );
    let notifications = choices(
        &[
            strings::NOTIFY_ALL,
            strings::NOTIFY_COMPLETION,
            strings::NOTIFY_OFF,
        ],
        20,
        match config.notifications {
            NotificationMode::All => 0,
            NotificationMode::CompletionOnly => 1,
            NotificationMode::Off => 2,
        },
    );
    let limits = [1u64, 2, 4, 8, 16]
        .into_iter()
        .enumerate()
        .map(|(i, gb)| {
            MenuItem::action(
                30 + i as u32,
                &strings::FILE_LIMIT_GB.replace("{size}", &gb.to_string()),
                config.max_file_bytes == gb << 30,
                true,
            )
        })
        .collect();
    let mut state = MenuItem::action(0, &status.tooltip(), false, false);
    state.enabled = false;
    let mut forget = MenuItem::action(
        54,
        &device.map_or_else(
            || strings::MENU_FORGET_EMPTY.into(),
            |name| strings::MENU_FORGET.replace("{device}", name),
        ),
        false,
        false,
    );
    forget.enabled = device.is_some() && !busy;
    let mut items = vec![
        state,
        MenuItem::separator(),
        MenuItem::action(1, strings::MENU_RECEIVING, config.receiving, false),
        MenuItem::action(2, strings::MENU_OPEN_FOLDER, false, false),
        MenuItem::action(
            3,
            &strings::MENU_SAVE_ROOT
                .replace("{path}", &shorten_path(&config.save_root.to_string_lossy())),
            false,
            false,
        ),
        MenuItem::submenu(strings::MENU_LAYOUT, layouts),
        MenuItem::submenu(strings::MENU_NOTIFICATIONS, notifications),
        MenuItem::submenu(
            strings::MENU_MORE,
            vec![
                MenuItem::submenu(strings::MENU_FILE_LIMIT, limits),
                MenuItem::submenu(
                    strings::MENU_DUPLICATES,
                    choices(
                        &[strings::DUPLICATES_COPY, strings::DUPLICATES_LINK],
                        40,
                        usize::from(config.duplicate_strategy == DuplicateStrategy::HardLink),
                    ),
                ),
                MenuItem::action(50, strings::MENU_OPEN_LOG, false, false),
                MenuItem::action(51, strings::MENU_ABOUT, false, false),
            ],
        ),
        MenuItem::action(52, strings::MENU_AUTOSTART, autostart, false),
        MenuItem::separator(),
        MenuItem::action(53, strings::MENU_PAIR, false, false),
        forget,
        MenuItem::action(55, strings::MENU_EXIT, false, false),
    ];
    for item in &mut items {
        if busy && matches!(item.id, 1 | 3 | 53) {
            item.enabled = false;
        }
    }
    items
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn defaults_and_all_commands_match_the_menu_contract() {
        let items = menu(
            &Config::default(),
            &TrayStatus::Unpaired,
            None,
            false,
            false,
        );
        assert!(!items[0].enabled);
        assert!(items[2].checked);
        assert!(items[5].children[3].checked);
        assert!(items[6].children[1].checked);
        assert!(items[7].children[0].children[2].checked);
        assert!(!items[11].enabled);
        fn check(items: &[MenuItem], ids: &mut Vec<u32>) {
            for item in items {
                if item.id != 0 {
                    assert!(MenuAction::from_id(item.id).is_some());
                    ids.push(item.id);
                }
                check(&item.children, ids);
            }
        }
        let mut ids = vec![];
        check(&items, &mut ids);
        ids.sort_unstable();
        ids.dedup();
        assert_eq!(ids.len(), 23);
        assert_eq!(MenuAction::from_id(0), None);
        assert_eq!(
            MenuAction::from_id(34),
            Some(MenuAction::FileLimit(16 << 30))
        );
    }
    #[test]
    fn paths_shorten_in_the_middle_without_losing_unicode() {
        for path in ["a".repeat(40), "📷".repeat(70), "a".repeat(100)] {
            let short = shorten_path(&path);
            assert!(short.chars().count() <= 40);
            assert!(path.starts_with(short.split('…').next().unwrap()));
            assert!(path.ends_with(short.split('…').next_back().unwrap()));
        }
    }
}
