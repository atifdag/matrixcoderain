//! Çizim sıklığını yağmurun ilerleyişinden ayırır; duraklamada geçen süreyi biriktirmez.
use crate::{
    render::{Overlays, Scene},
    Error, Fonts, TimeOfDay,
};
use std::{
    fmt,
    sync::Arc,
    time::{Duration, Instant},
};

/// Yağmurun bir adımı. Eski 25 kare/saniye görünümünü korur; ekran saniyede
/// kaç kez çizilirse çizilsin yağmur aynı hızda akar.
const STEP: Duration = Duration::from_millis(40);
/// Tek çağrıda kabul edilen en uzun süre. Uzun bir bekleme, yüzlerce adımın
/// bir anda hesaplanmasına ve yağmurun ileri sıçramasına yol açmasın.
const MAX_ELAPSED: Duration = Duration::from_millis(250);
/// 7680×4320 ve 8192×4320 ekranlar kabul edilir. En büyük görüntünün
/// dört baytlık pikselleri 135 MiB bellek kullanır.
pub const MAX_PIXELS: usize = 8192 * 4320;
/// Bir kenar en çok bu kadar piksel olabilir.
const MAX_SIDE: u32 = 16_384;
/// Çizim süresi ve kare aralığı istatistikleri son bu kadar kareden hesaplanır.
const TIMING_SAMPLES: usize = 256;

/// Çizim ve yağmur adımı sayıları ile son karelerin süreleri.
/// Duraklamada iş yapılmadığını, çizimin ne kadar sürdüğünü ve karelerin ekrana
/// hangi sıklıkla geldiğini göstermek içindir.
#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub struct Stats {
    /// Bugüne kadar hesaplanan yağmur adımı sayısı.
    pub steps: u64,
    /// Bugüne kadar çizilen görüntü sayısı.
    pub frames: u64,
    /// Son karelerin ortanca çizim süresi, mikrosaniye. Yalnız sahnenin
    /// görüntü alanına çizilmesidir; renk dönüşümü ve ekrana koyma dahil değildir.
    pub render_p50_us: u32,
    /// Son karelerin yüzde 95'inin altında kaldığı çizim süresi, mikrosaniye.
    pub render_p95_us: u32,
    /// Art arda iki çizimin başlangıçları arasındaki ortanca süre, mikrosaniye.
    /// Programın bir kare için yaptığı bütün işi ve bekleyişi kapsar; ekranın
    /// saniyede kaç kare aldığını gösterir.
    pub frame_p50_us: u32,
    /// Kare aralıklarının yüzde 95'inin altında kaldığı süre, mikrosaniye.
    pub frame_p95_us: u32,
}

/// Kayıtlarda görünen tek satırlık özet.
impl fmt::Display for Stats {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        let ms = |micros: u32| f64::from(micros) / 1000.0;
        write!(
            f,
            "{} yağmur adımı, {} kare; çizim süresi ortanca {:.1} ms, yüzde 95 {:.1} ms; \
             kare aralığı ortanca {:.1} ms, yüzde 95 {:.1} ms",
            self.steps,
            self.frames,
            ms(self.render_p50_us),
            ms(self.render_p95_us),
            ms(self.frame_p50_us),
            ms(self.frame_p95_us),
        )
    }
}

/// Son ölçümleri mikrosaniye olarak tutar; dolunca en eskisinin üzerine yazar.
struct Samples {
    values: Vec<u32>,
    /// Bir sonraki ölçümün yazılacağı yer.
    next: usize,
}

impl Samples {
    fn new() -> Self {
        Self {
            values: Vec::with_capacity(TIMING_SAMPLES),
            next: 0,
        }
    }

    fn push(&mut self, duration: Duration) {
        let micros = u32::try_from(duration.as_micros()).unwrap_or(u32::MAX);
        if self.values.len() < TIMING_SAMPLES {
            self.values.push(micros);
        } else {
            self.values[self.next] = micros;
        }
        self.next = (self.next + 1) % TIMING_SAMPLES;
    }

    /// Ortanca ve yüzde 95 değeri; ölçüm yoksa ikisi de sıfır.
    fn percentiles(&self) -> (u32, u32) {
        let mut sorted = self.values.clone();
        sorted.sort_unstable();
        (percentile(&sorted, 50), percentile(&sorted, 95))
    }
}

/// Tek bir ekranın yağmur, saat ve imza çizimini yönetir; pencere açmaz.
/// Her motoru tek bir sahip kullanır; aynı anda birden çok yerden çağrılmaz.
pub struct Engine {
    scene: Scene,
    fonts: Arc<Fonts>,
    seed: u64,
    /// Henüz bir adıma dönüşmemiş geçen süre.
    pending: Duration,
    active: bool,
    steps: u64,
    frames: u64,
    /// Son karelerin çizim süreleri.
    render_times: Samples,
    /// Son karelerin art arda iki çizim başlangıcı arasındaki süreleri.
    frame_intervals: Samples,
    /// Son çizimin başladığı an. Durdurulup yeniden başlayınca silinir; aradaki
    /// süre kare aralığı sayılmaz.
    last_render: Option<Instant>,
    /// Saat ve imza seçimi; boyut değişince yeni sahneye de uygulanır.
    overlays: Overlays,
}

impl Engine {
    /// Boyutları doğrular ve motoru duraklatılmış olarak hazırlar.
    /// Aynı boyut, yazı tipi ve başlangıç sayısı her zaman aynı yağmuru üretir.
    pub fn new(width: u32, height: u32, fonts: Arc<Fonts>, seed: u64) -> Result<Self, Error> {
        validate_size(width, height)?;
        Ok(Self {
            scene: Scene::new(width, height, &fonts, seed),
            fonts,
            seed,
            pending: Duration::ZERO,
            active: false,
            steps: 0,
            frames: 0,
            render_times: Samples::new(),
            frame_intervals: Samples::new(),
            last_render: None,
            overlays: Overlays::default(),
        })
    }

    /// Geçerli görüntü boyutunu piksel cinsinden verir.
    pub fn size(&self) -> (u32, u32) {
        (self.scene.width(), self.scene.height())
    }

    /// Sayaçları ve son karelerin sürelerini iç durumu değiştirmeden okur.
    pub fn stats(&self) -> Stats {
        let (render_p50_us, render_p95_us) = self.render_times.percentiles();
        let (frame_p50_us, frame_p95_us) = self.frame_intervals.percentiles();
        Stats {
            steps: self.steps,
            frames: self.frames,
            render_p50_us,
            render_p95_us,
            frame_p50_us,
            frame_p95_us,
        }
    }

    /// Çizimi başlatır veya durdurur. Durum değişince birikmiş süre silinir;
    /// böylece yeniden başlarken duraklamada geçen süre ne yağmura ne de kare
    /// aralığına eklenir.
    pub fn set_active(&mut self, active: bool) {
        if self.active != active {
            self.pending = Duration::ZERO;
            self.last_render = None;
        }
        self.active = active;
    }

    /// Saatin ve imzanın çizilip çizilmeyeceğini belirler. Yağmuru etkilemez;
    /// motor dururken de çağrılabilir.
    pub fn set_overlays(&mut self, overlays: Overlays) {
        self.overlays = overlays;
        self.scene.set_overlays(overlays);
    }

    /// Yeni boyut için sahneyi baştan kurar. Boyut geçersizse mevcut sahne korunur.
    pub fn resize(&mut self, width: u32, height: u32) -> Result<(), Error> {
        validate_size(width, height)?;
        if self.size() != (width, height) {
            self.scene = Scene::new(width, height, &self.fonts, self.seed);
            self.scene.set_overlays(self.overlays);
            self.pending = Duration::ZERO;
        }
        Ok(())
    }

    /// Geçen süre kadar yağmuru ilerletir ve saati günceller. Motor durmuşsa
    /// hiçbir şey yapmaz. Tek çağrıda en çok 250 milisaniye hesaba katılır.
    pub fn update(&mut self, elapsed: Duration, time: TimeOfDay) {
        if !self.active {
            return;
        }
        self.scene.set_time(time);
        self.pending += elapsed.min(MAX_ELAPSED);
        while self.pending >= STEP {
            self.scene.step();
            self.pending -= STEP;
            self.steps += 1;
        }
    }

    /// Hazır durumu `0x00RRGGBB` biçimindeki görüntü alanına çizer.
    /// Yağmuru veya rastgele sayı sırasını ilerletmez; aynı durum tekrar
    /// çizildiğinde aynı görüntü çıkar.
    pub fn render(&mut self, target: &mut [u32]) -> Result<(), Error> {
        if !self.active {
            return Err(Error::Paused);
        }
        let (w, h) = self.size();
        if target.len() < w as usize * h as usize {
            return Err(Error::ShortBuffer);
        }
        let started = Instant::now();
        if let Some(previous) = self.last_render {
            self.frame_intervals.push(started.duration_since(previous));
        }
        self.last_render = Some(started);
        self.scene.render(target);
        self.render_times.push(started.elapsed());
        self.frames += 1;
        Ok(())
    }
}

/// Sıralı değerlerden yüzdelik değeri verir (en yakın sıra yöntemi): değerlerin
/// en az yüzde `percent` kadarının ona eşit veya ondan küçük olduğu en küçük
/// değer. Liste boşsa sıfır.
fn percentile(sorted: &[u32], percent: usize) -> u32 {
    match sorted.len() {
        0 => 0,
        n => sorted[(n * percent).div_ceil(100).clamp(1, n) - 1],
    }
}

/// Boyutu, bellek ayrılmadan önce denetler ve toplam piksel sayısını verir.
/// Çarpım taşarsa veya sınırı aşarsa hata döner.
pub fn validate_size(width: u32, height: u32) -> Result<usize, Error> {
    if width == 0 || height == 0 || width > MAX_SIDE || height > MAX_SIDE {
        return Err(Error::InvalidSize);
    }
    let pixels = (width as usize)
        .checked_mul(height as usize)
        .ok_or(Error::InvalidSize)?;
    if pixels > MAX_PIXELS {
        return Err(Error::InvalidSize);
    }
    Ok(pixels)
}

#[cfg(test)]
mod tests {
    use super::percentile;

    /// Yüzdelik değerler sıralı listeden en yakın sıra yöntemiyle seçilmeli.
    /// Kısa listede ve kayıttaki 256 örnekte yüzde 95 değeri aşağı yuvarlanmamalı.
    #[test]
    fn percentiles() {
        let values: Vec<u32> = (1..=100).collect();
        assert_eq!(percentile(&values, 50), 50);
        assert_eq!(percentile(&values, 95), 95);
        assert_eq!(percentile(&[1, 100], 95), 100);
        assert_eq!(percentile(&[1, 100], 50), 1);
        let samples: Vec<u32> = (1..=256).collect();
        assert_eq!(percentile(&samples, 95), 244);
        assert_eq!(percentile(&[], 95), 0);
        assert_eq!(percentile(&[7], 50), 7);
    }
}
