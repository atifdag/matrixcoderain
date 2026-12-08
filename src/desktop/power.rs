//! Ekran gücü bildirimleri çizim zamanlayıcısını uyandırır veya durdurur.
//! Windows'un bildirimleri `src/windows-screensaver/power.rs` içindedir.
use winit::{event_loop::EventLoopBuilder, window::Window};
#[cfg(windows)]
#[path = "../windows-screensaver/power.rs"]
mod imp;
/// Windows dışındaki masaüstü sistemleri. Linux'ta ekran kapanınca programı
/// xscreensaver durdurur; macOS'ta ekran koruyucu `.saver` paketiyle çalışır.
/// Bu nedenle burada yalnız deneme penceresi için ekran açık kabul edilir.
#[cfg(not(windows))]
mod imp {
    use super::*;
    /// Bildirim kaydı tutulmadığından boş bir işarettir.
    pub struct Subscription;
    /// Uyumluluk için vardır; kayıt yapmaz.
    pub fn subscribe(_: &Window) -> Result<Subscription, String> {
        Ok(Subscription)
    }
    /// Uyumluluk için vardır; olay döngüsüne ek yapmaz.
    pub fn configure(_: &mut EventLoopBuilder<()>) {}
    /// Ekranı her zaman açık kabul eder.
    pub fn display_awake() -> bool {
        true
    }
    /// Ekran yerleşimi değişikliğini bir kez tüketir.
    pub fn take_display_change() -> bool {
        false
    }
}
pub use imp::*;
