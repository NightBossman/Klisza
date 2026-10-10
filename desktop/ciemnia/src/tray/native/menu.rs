use super::{wide, win32::*};
use crate::tray::menu::{MenuAction, MenuItem};
use std::{io, ptr};

pub struct Popup(Handle);
impl Drop for Popup {
    fn drop(&mut self) {
        unsafe { DestroyMenu(self.0) };
    }
}

impl Popup {
    pub fn new(items: &[MenuItem]) -> io::Result<Self> {
        let handle = unsafe { CreatePopupMenu() };
        if handle.is_null() {
            return Err(io::Error::last_os_error());
        }
        let popup = Self(handle);
        for item in items {
            let child = if item.children.is_empty() {
                None
            } else {
                Some(Self::new(&item.children)?)
            };
            let label = wide(&item.label.replace('&', "&&"));
            let flags = if item.label.is_empty() {
                0x800
            } else {
                (u32::from(!item.enabled) * 3)
                    | (u32::from(item.checked) * 8)
                    | (u32::from(child.is_some()) * 0x10)
            };
            let id = child
                .as_ref()
                .map_or(item.id as usize, |child| child.0 as usize);
            if unsafe { AppendMenuW(handle, flags, id, label.as_ptr()) } == 0 {
                return Err(io::Error::last_os_error());
            }
            if let Some(child) = child {
                std::mem::forget(child);
            }
            if item.radio {
                let info = MenuItemInfo {
                    size: size_of::<MenuItemInfo>() as u32,
                    mask: 0x100,
                    kind: 0x200,
                    ..Default::default()
                };
                if unsafe { SetMenuItemInfoW(handle, item.id, 0, &info) } == 0 {
                    return Err(io::Error::last_os_error());
                }
            }
        }
        Ok(popup)
    }
    pub fn show(&self, window: Handle) -> Option<MenuAction> {
        let mut point = [0; 2];
        unsafe {
            GetCursorPos(&mut point);
            SetForegroundWindow(window);
            let id = TrackPopupMenu(
                self.0,
                0x100 | 2,
                point[0],
                point[1],
                0,
                window,
                ptr::null(),
            );
            PostMessageW(window, 0, 0, 0);
            MenuAction::from_id(id as u32)
        }
    }
}

#[repr(C)]
#[derive(Default)]
struct MenuItemInfo {
    size: u32,
    mask: u32,
    kind: u32,
    state: u32,
    id: u32,
    submenu: Handle,
    checked: Handle,
    unchecked: Handle,
    data: usize,
    text: *mut u16,
    length: u32,
    bitmap: Handle,
}

#[link(name = "user32")]
unsafe extern "system" {
    fn CreatePopupMenu() -> Handle;
    fn DestroyMenu(menu: Handle) -> i32;
    fn AppendMenuW(menu: Handle, flags: u32, id: usize, label: *const u16) -> i32;
    fn SetMenuItemInfoW(menu: Handle, item: u32, position: i32, info: *const MenuItemInfo) -> i32;
    fn SetForegroundWindow(window: Handle) -> i32;
    fn GetCursorPos(point: *mut [i32; 2]) -> i32;
    fn TrackPopupMenu(
        menu: Handle,
        flags: u32,
        x: i32,
        y: i32,
        reserved: i32,
        window: Handle,
        rect: *const [i32; 4],
    ) -> i32;
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::tray::{TrayStatus, menu::menu};
    use ciemnia_core::config::Config;
    #[link(name = "user32")]
    unsafe extern "system" {
        fn GetMenuItemCount(menu: Handle) -> i32;
        fn GetSubMenu(menu: Handle, position: i32) -> Handle;
        fn GetMenuState(menu: Handle, id: u32, flags: u32) -> u32;
    }
    #[test]
    fn native_menu_has_nested_choices_and_disabled_unpaired_action() {
        let popup = Popup::new(&menu(
            &Config::default(),
            &TrayStatus::Unpaired,
            None,
            false,
            false,
        ))
        .unwrap();
        unsafe {
            assert_eq!(GetMenuItemCount(popup.0), 13);
            assert_eq!(GetMenuState(popup.0, 54, 0) & 3, 3);
            let layout = GetSubMenu(popup.0, 5);
            assert_eq!(GetMenuItemCount(layout), 4);
            assert_eq!(GetMenuState(layout, 13, 0) & 8, 8);
            let more = GetSubMenu(popup.0, 7);
            let limits = GetSubMenu(more, 0);
            assert_eq!(GetMenuItemCount(limits), 5);
            assert_eq!(GetMenuState(limits, 32, 0) & 8, 8);
        }
    }
}
