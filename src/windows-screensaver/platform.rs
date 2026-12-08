//! Windows'a özel yardımcılar: mesaj kutusu ve ekran koruyucu ayarlarındaki
//! önizleme penceresine yerleşme. `src/desktop/platform.rs` bu dosyayı
//! Windows'ta `imp` modülü olarak yükler.

use super::EmbedTarget;
use std::ffi::c_void;
use std::num::NonZeroIsize;

use windows_sys::Win32::Foundation::RECT;
use windows_sys::Win32::UI::WindowsAndMessaging::{
    GetClientRect, IsWindow, MessageBoxW, MB_ICONINFORMATION, MB_OK,
};
use winit::event_loop::EventLoopProxy;
use winit::raw_window_handle::{RawWindowHandle, Win32WindowHandle};

/// Rust metnini Windows'un beklediği, sonu sıfırla biten UTF-16 diziye çevirir.
fn wide(s: &str) -> Vec<u16> {
    s.encode_utf16().chain(std::iter::once(0)).collect()
}

/// Basit bir mesaj kutusu gösterir. Program konsolsuz derlendiği için
/// Windows'ta metin göstermenin tek yolu budur.
pub fn show_message(title: &str, text: &str) {
    super::log(&format!("{title}: {text}"));
    let title = wide(title);
    let text = wide(text);
    unsafe {
        MessageBoxW(
            std::ptr::null_mut(),
            text.as_ptr(),
            title.as_ptr(),
            MB_OK | MB_ICONINFORMATION,
        );
    }
}

/// Windows ekran koruyucu ayarlarındaki önizleme penceresini doğrular ve
/// iç alanının boyutunu okur.
pub fn embed_target(id: u64) -> Option<EmbedTarget> {
    let hwnd = NonZeroIsize::new(isize::try_from(id).ok()?)?;
    let handle = hwnd.get() as *mut c_void;
    let mut rc = RECT {
        left: 0,
        top: 0,
        right: 0,
        bottom: 0,
    };
    // Pencere kimliği dışarıdan geldiği için önce sistemden doğrulanır.
    let valid = unsafe { IsWindow(handle) != 0 && GetClientRect(handle, &mut rc) != 0 };
    if !valid {
        return None;
    }
    Some((
        RawWindowHandle::Win32(Win32WindowHandle::new(hwnd)),
        (rc.right - rc.left).max(1) as u32,
        (rc.bottom - rc.top).max(1) as u32,
    ))
}

/// Windows ekran koruyucuyu pencere iletisiyle kapatır; beklenecek sinyal yoktur.
pub fn forward_termination(_: EventLoopProxy<()>) {}
