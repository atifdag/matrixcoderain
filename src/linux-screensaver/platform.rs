//! Linux'a özel yardımcılar: xscreensaver'ın verdiği X11 penceresine yerleşme
//! ve hata ayıklama derlemesinde kapatma sinyalinin olay döngüsüne iletilmesi.
//! `src/desktop/platform.rs` bu dosyayı Linux'ta `imp` modülü olarak yükler.

use super::EmbedTarget;
use std::os::raw::{c_int, c_ulong};
use winit::event_loop::EventLoopProxy;
use winit::raw_window_handle::{RawWindowHandle, XlibWindowHandle};
use x11_dl::xlib::{Display, XErrorEvent, XWindowAttributes, Xlib};

/// X11 hatalarını yok sayar. Varsayılan davranış, geçersiz pencere
/// kimliğinde bütün programı kapatmaktır; burada yalnız `None` dönmeliyiz.
unsafe extern "C" fn ignore_error(_: *mut Display, _: *mut XErrorEvent) -> c_int {
    0
}

/// xscreensaver'ın verdiği X11 penceresini doğrular ve boyutunu okur.
pub fn embed_target(id: u64) -> Option<EmbedTarget> {
    let window = c_ulong::try_from(id).ok()?;
    let xlib = Xlib::open().ok()?;
    unsafe {
        let display = (xlib.XOpenDisplay)(std::ptr::null());
        if display.is_null() {
            return None;
        }
        let previous = (xlib.XSetErrorHandler)(Some(ignore_error));
        let mut attributes: XWindowAttributes = std::mem::zeroed();
        let found = (xlib.XGetWindowAttributes)(display, window, &mut attributes) != 0;
        (xlib.XSetErrorHandler)(previous);
        (xlib.XCloseDisplay)(display);
        if !found || attributes.width <= 0 || attributes.height <= 0 {
            return None;
        }
        Some((
            RawWindowHandle::Xlib(XlibWindowHandle::new(window)),
            attributes.width as u32,
            attributes.height as u32,
        ))
    }
}

/// Yalnız hata ayıklama derlemesinde: xscreensaver programı SIGTERM sinyaliyle
/// kapatır. Sinyalin olağan davranışı programı hemen bitirmektir; o zaman son
/// sayaçlar kayda yazılamaz. Bu yüzden sinyal ayrı bir iş parçacığında
/// beklenir ve olay döngüsüne iletilir.
#[cfg(debug_assertions)]
pub fn forward_termination(proxy: EventLoopProxy<()>) {
    // Sinyal bu iş parçacığında ve ondan sonra açılanlarda bekletilir;
    // yalnız aşağıdaki bekleyen iş parçacığı onu alır.
    let mut signals: libc::sigset_t = unsafe { std::mem::zeroed() };
    let blocked = unsafe {
        libc::sigemptyset(&mut signals);
        libc::sigaddset(&mut signals, libc::SIGTERM);
        libc::pthread_sigmask(libc::SIG_BLOCK, &signals, std::ptr::null_mut()) == 0
    };
    if !blocked {
        return;
    }
    std::thread::spawn(move || {
        let mut signal = 0;
        if unsafe { libc::sigwait(&signals, &mut signal) } == 0 {
            let _ = proxy.send_event(());
        }
    });
}

/// Sürüm derlemesinde sinyal beklenmez; program sinyal gelince işletim
/// sistemince hemen kapatılır.
#[cfg(not(debug_assertions))]
pub fn forward_termination(_: EventLoopProxy<()>) {}
