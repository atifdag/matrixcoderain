package com.atifdag.matrixcoderain.theme

import android.app.Activity
import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Button
import android.widget.TextView
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Tema setinin kurulum ekranı: ana ekran resmi, kilit ekranı yağmuru, ekran
 * koruyucu, simgeler ve klavye resmi. Uzun işler tek bir arka plan iş parçacığında sırayla yapılır;
 * iş sürerken düğmeler kapalıdır.
 */
class MainActivity : Activity() {
    private lateinit var worker: ExecutorService
    private lateinit var status: TextView
    private lateinit var buttons: List<Button>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        worker = Executors.newSingleThreadExecutor()
        status = findViewById(R.id.status)
        val home = findViewById<Button>(R.id.apply_home)
        val lock = findViewById<Button>(R.id.apply_lock)
        val dream = findViewById<Button>(R.id.open_dream)
        val icons = findViewById<Button>(R.id.generate_icons)
        val keyboard = findViewById<Button>(R.id.save_keyboard)
        buttons = listOf(home, lock, dream, icons, keyboard)

        home.setOnClickListener { runWork(getString(R.string.home_working)) { applyHome() } }
        lock.setOnClickListener { openLockPicker() }
        dream.setOnClickListener { openDreamSettings() }
        icons.setOnClickListener { runWork(getString(R.string.icons_working, 0, 0)) { generateIcons() } }
        keyboard.setOnClickListener { runWork(getString(R.string.keyboard_working)) { saveKeyboard() } }
    }

    override fun onDestroy() {
        // Süren iş biter, yenisi başlamaz; sonuç artık gösterilmez.
        worker.shutdown()
        super.onDestroy()
    }

    /** Ana ekran resmini çizer, ana ekrana kurar ve galeriye kaydeder. Sonuç metnini döndürür. */
    private fun applyHome(): String {
        val (width, height) = screenSize()
        val picture = RainPainter.still(width, height, System.nanoTime(), HOME_BRIGHTNESS)
            ?: return getString(R.string.engine_failed)
        try {
            val saved = Gallery.savePng(this, picture, HOME_FILE)
            WallpaperManager.getInstance(this).setBitmap(picture, null, true, WallpaperManager.FLAG_SYSTEM)
            return getString(if (saved) R.string.home_done else R.string.home_done_not_saved)
        } finally {
            picture.recycle()
        }
    }

    /** Klavye arka plan resmini çizer ve galeriye kaydeder. */
    private fun saveKeyboard(): String {
        val (width, height) = screenSize()
        val keyboardHeight = (height * KEYBOARD_SHARE).roundToInt()
        // Harfler ana ekrandakiyle aynı büyüklükte olsun diye satır sayısı orantılanır.
        val rows = max(1, (RainPainter.FIELD_ROWS * KEYBOARD_SHARE).roundToInt())
        val picture = RainPainter.still(width, keyboardHeight, System.nanoTime(), KEYBOARD_BRIGHTNESS, rows)
            ?: return getString(R.string.engine_failed)
        try {
            return getString(if (Gallery.savePng(this, picture, KEYBOARD_FILE)) R.string.keyboard_done else R.string.save_failed)
        } finally {
            picture.recycle()
        }
    }

    /** Uygulamaların Matrix simgelerini üretir. */
    private fun generateIcons(): String {
        val result = IconGenerator(this).generate { done, total ->
            if (done % PROGRESS_EVERY == 0 || done == total) {
                runOnUiThread { showStatus(getString(R.string.icons_working, done, total)) }
            }
        }
        return getString(R.string.icons_done, result.count)
    }

    /** Sistemin canlı duvar kâğıdı ekranını bu duvar kâğıdıyla açar; kilit ekranını kullanıcı seçer. */
    private fun openLockPicker() {
        val component = ComponentName(this, MatrixWallpaperService::class.java)
        val direct = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
            .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)
        try {
            startActivity(direct)
            showStatus(getString(R.string.lock_hint))
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
                showStatus(getString(R.string.lock_hint_list))
            } catch (_: ActivityNotFoundException) {
                showStatus(getString(R.string.lock_unavailable))
            }
        }
    }

    /**
     * Sistemin ekran koruyucu ayarlarını açar; ekran koruyucuyu kullanıcı seçer.
     * Ekran koruyucuyu yalnız sistem başlatır (şarjda ve boşta).
     */
    private fun openDreamSettings() {
        try {
            startActivity(Intent(Settings.ACTION_DREAM_SETTINGS))
            showStatus(getString(R.string.dream_hint))
        } catch (_: ActivityNotFoundException) {
            showStatus(getString(R.string.dream_unavailable))
        }
    }

    /**
     * Ekranın dikey tutuluştaki tam boyutu. Samsung duvar kâğıdı için en uzun
     * kenarda kare bir resim ister (döndürmeye hazırlık); ana ekran dönmediği
     * için resim ekran boyutunda çizilir, galeride de böyle kalır.
     */
    private fun screenSize(): Pair<Int, Int> {
        val bounds = windowManager.maximumWindowMetrics.bounds
        val short = min(bounds.width(), bounds.height())
        val long = max(bounds.width(), bounds.height())
        return short to long
    }

    /** İşi arka planda yapar; bitince sonucunu gösterir. Hata olursa kısa bir metin gösterilir. */
    private fun runWork(working: String, work: () -> String) {
        setBusy(true)
        showStatus(working)
        worker.execute {
            val message = try {
                work()
            } catch (e: Exception) {
                Log.e(TAG, "İş tamamlanamadı.", e)
                getString(R.string.work_failed, e.javaClass.simpleName)
            }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                showStatus(message)
                setBusy(false)
            }
        }
    }

    private fun setBusy(busy: Boolean) = buttons.forEach { it.isEnabled = !busy }

    private fun showStatus(text: String) {
        status.text = text
    }

    private companion object {
        const val TAG = "MatrixTema"
        const val HOME_FILE = "matrix-ana-ekran.png"
        const val KEYBOARD_FILE = "matrix-klavye.png"

        /** Ana ekran resminin parlaklığı; simgeler ve yazılar okunur kalsın diye kısıktır. */
        const val HOME_BRIGHTNESS = 0.45f

        /** Klavye resminin parlaklığı; tuş yazıları okunur kalsın diye daha kısıktır. */
        const val KEYBOARD_BRIGHTNESS = 0.35f

        /** Klavyenin ekran yüksekliğine oranı (yaklaşık). */
        const val KEYBOARD_SHARE = 0.36f

        /** Simge üretiminde ilerleme bu kadar simgede bir gösterilir. */
        const val PROGRESS_EVERY = 5
    }
}
