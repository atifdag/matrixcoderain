//! İşletim sistemine özel küçük yardımcılar ve sorun giderme kaydı.
//!
//! İki iş işletim sistemine özeldir: kullanıcıya kısa bir mesaj göstermek ve
//! başka bir programın verdiği pencereye (Windows önizlemesi, xscreensaver)
//! yerleşmek. Hata ayıklama derlemesinde Linux'ta ayrıca xscreensaver'ın
//! kapatma sinyali olay döngüsüne iletilir. Bu işlerin kodu platform
//! klasörlerindedir: `src/windows-screensaver/platform.rs` ve
//! `src/linux-screensaver/platform.rs`. Programın geri kalanı işletim
//! sisteminden bağımsızdır.

use std::fs::{File, OpenOptions};
use std::io::Write;
use std::path::PathBuf;
use std::sync::{Mutex, OnceLock};
use winit::raw_window_handle::RawWindowHandle;

/// Başka programın verdiği pencere: bağlanma bilgisi, genişlik ve yükseklik.
pub type EmbedTarget = (RawWindowHandle, u32, u32);

/// Sorun giderme kaydı. Yalnız `MATRIXCODERAIN_LOG` ortam değişkeni verilmişse
/// çalışır; normal kullanımda hiçbir dosya yazılmaz ve konsola bir şey basılmaz.
///
/// - `MATRIXCODERAIN_LOG=1` → geçici klasördeki `matrixcoderain.log` (Windows'ta `%TEMP%`)
/// - `MATRIXCODERAIN_LOG=/yol/kayit.log` → verilen dosya
///
/// Satırlar dosyanın sonuna eklenir. Böylece aynı anda ya da art arda çalışan
/// programlar (ör. xscreensaver'da her ekranın ayrı programı) birbirinin
/// satırlarını silmez. Dosya yazılamazsa sessizce atlanır.
pub fn log(message: &str) {
    static FILE: OnceLock<Option<Mutex<File>>> = OnceLock::new();
    let file = FILE.get_or_init(|| {
        let value = std::env::var_os("MATRIXCODERAIN_LOG")?;
        let path = if value.is_empty() || value == "1" {
            std::env::temp_dir().join("matrixcoderain.log")
        } else {
            PathBuf::from(value)
        };
        OpenOptions::new()
            .create(true)
            .append(true)
            .open(path)
            .ok()
            .map(Mutex::new)
    });
    if let Some(file) = file {
        if let Ok(mut f) = file.lock() {
            let now = chrono::Local::now().format("%Y-%m-%d %H:%M:%S%.3f");
            // Satır tek seferde yazılır; başka programın satırıyla karışmaz.
            let _ = f.write_all(format!("{now} {message}\n").as_bytes());
        }
    }
}

#[cfg(windows)]
#[path = "../windows-screensaver/platform.rs"]
mod imp;

#[cfg(target_os = "linux")]
#[path = "../linux-screensaver/platform.rs"]
mod imp;

#[cfg(not(any(windows, target_os = "linux")))]
mod imp {
    use super::EmbedTarget;
    use winit::event_loop::EventLoopProxy;

    /// Bu sistemde başka pencereye yerleşme yoktur; macOS kendi `.saver` paketini kullanır.
    pub fn embed_target(_id: u64) -> Option<EmbedTarget> {
        None
    }

    /// Bu sistemde kapatma sinyali beklenmez.
    pub fn forward_termination(_: EventLoopProxy<()>) {}
}

/// Mesajı konsola yazar. Windows dışındaki sistemlerde program konsoldan çalışır.
#[cfg(not(windows))]
pub fn show_message(title: &str, text: &str) {
    log(&format!("{title}: {text}"));
    println!("{title}\n\n{text}");
}

#[cfg(windows)]
pub use imp::show_message;
pub use imp::{embed_target, forward_termination};
