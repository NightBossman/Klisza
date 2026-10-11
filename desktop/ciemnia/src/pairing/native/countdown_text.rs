use super::win32::*;

pub(super) fn draw(
    dc: Handle,
    font: Handle,
    rect: [i32; 4],
    text: &str,
    colors: (u32, u32),
) -> bool {
    let saved = unsafe { SaveDC(dc) };
    if saved == 0 {
        return false;
    }
    unsafe {
        SelectObject(dc, font);
        SetTextColor(dc, colors.1);
        SetBkColor(dc, colors.0);
        SetTextAlign(dc, 0);
    }
    let result = draw_selected(dc, rect, text);
    unsafe { RestoreDC(dc, saved) };
    result
}

fn draw_selected(dc: Handle, rect: [i32; 4], text: &str) -> bool {
    let mut widths = [0; 10];
    for (index, width) in widths.iter_mut().enumerate() {
        let digit = u16::from(b'0') + index as u16;
        let mut size = [0; 2];
        if unsafe { GetTextExtentPoint32W(dc, &digit, 1, &mut size) } == 0 {
            return false;
        }
        *width = size[0];
    }
    let text: Vec<u16> = text.encode_utf16().collect();
    let advances = advances(&widths, text.len());
    // Font fallback and pixel hinting can give nominally tabular digits different advances.
    unsafe {
        ExtTextOutW(
            dc,
            rect[0],
            rect[1],
            6,
            &rect,
            text.as_ptr(),
            text.len() as u32,
            advances.as_ptr(),
        ) != 0
    }
}

fn advances(widths: &[i32; 10], length: usize) -> Vec<i32> {
    vec![widths.iter().copied().max().unwrap_or(1).max(1); length]
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn unequal_hinted_digits_use_the_widest_cell_without_clipping() {
        let widths = [13, 8, 12, 12, 14, 13, 13, 11, 13, 13];
        assert_eq!(advances(&widths, 4), [14; 4]);
        assert_eq!(advances(&widths, 5), [14; 5]);
    }
}
