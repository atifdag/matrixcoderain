package com.atifdag.matrixcoderain.theme

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.view.SurfaceHolder
import com.atifdag.matrixcoderain.MatrixNative
import java.nio.ByteBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.max

/**
 * Duvar kâğıdı yüzeyine yağmuru ayrı bir iş parçacığında çizer.
 *
 * [setRunning] açıkken yağmur saniyede yaklaşık 15 kare akar. Kapalıyken son kare
 * kısılmış olarak bir kez konur ve çizim durur; işlemci kullanılmaz. Saat ve imza
 * çizilmez: kilit ekranında ve her zaman açık ekranda saati sistem gösterir.
 *
 * Motor ve görüntü alanı yüzeyin yarı boyutundadır; kare yüzeye büyütülerek konur.
 * Duvar kâğıdı yüzeyi sabit boyut isteğini kabul etmediği için büyütmeyi tuval yapar.
 *
 * Yüzeye erişim [surfaceLock] altında yapılır; [surfaceDestroyed] döndükten sonra
 * yüzeye dokunulmaz. Motor ve görüntü alanı yalnız çizim iş parçacığında kullanılır.
 */
internal class WallpaperRenderer(private val holder: SurfaceHolder) : SurfaceHolder.Callback {
    private val thread = HandlerThread(TAG).apply { start() }
    private val handler = Handler(thread.looper)
    private val drawTask = Runnable { drawFrame() }

    /** Yüzeye kare koyma ile yüzeyin kapanmasını birbirinden ayırır. */
    private val surfaceLock = Any()

    /** Sistem yüzeyi verdi ve henüz geri almadı. Yalnız [surfaceLock] altında okunur ve yazılır. */
    private var surfaceAlive = false

    // Aşağıdaki alanlara yalnız çizim iş parçacığından erişilir.
    private val brightPaint = Paint().apply { isFilterBitmap = false }
    private val dimPaint = Paint().apply {
        isFilterBitmap = false
        alpha = DIM_ALPHA
    }
    private val target = Rect()
    private var engine = 0L
    private var bitmap: Bitmap? = null
    private var pixels: ByteBuffer? = null
    private var hasFrame = false
    private var surfaceReady = false
    private var running = false
    private var drawing = false
    private var lastTick = 0L

    init {
        holder.addCallback(this)
    }

    /** Yağmurun akıp akmayacağı. */
    fun setRunning(value: Boolean) = onRenderThread {
        running = value
        refresh()
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        synchronized(surfaceLock) { surfaceAlive = true }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) =
        onRenderThread {
            surfaceReady = true
            target.set(0, 0, width, height)
            prepare(max(1, (width * RENDER_SCALE).toInt()), max(1, (height * RENDER_SCALE).toInt()))
            refresh()
        }

    /**
     * Sistem, bu çağrı döndükten sonra yüzeyi geri alır. Kilit, süren bir kare
     * konuyorsa onun bitmesini bekletir; sonraki kareler yüzeye konmaz.
     */
    override fun surfaceDestroyed(holder: SurfaceHolder) {
        synchronized(surfaceLock) { surfaceAlive = false }
        onRenderThread {
            surfaceReady = false
            refresh()
        }
    }

    /** Motoru ve iş parçacığını kapatır. Tekrar çağrılması güvenlidir. */
    fun release() {
        holder.removeCallback(this)
        synchronized(surfaceLock) { surfaceAlive = false }
        if (!thread.isAlive) return
        val done = CountDownLatch(1)
        handler.post {
            try {
                surfaceReady = false
                refresh()
                destroyEngine()
            } finally {
                done.countDown()
            }
        }
        // Süre dolsa da iş sırada kalır ve yapılır; yüzey güvenliği kilide dayanır.
        done.await(WAIT_MS, TimeUnit.MILLISECONDS)
        thread.quitSafely()
    }

    /** Koşullara göre akışı başlatır ya da bekleyen çizimi kaldırıp kısık kareyi koyar. */
    private fun refresh() {
        handler.removeCallbacks(drawTask)
        val active = running && surfaceReady && engine > 0
        if (engine > 0) MatrixNative.setActive(engine, active)
        if (active != drawing) {
            drawing = active
            Log.i(TAG, if (active) "Akış başladı" else "Akış durdu")
        }
        if (active) {
            // Duraklamada geçen süre yağmura eklenmez.
            lastTick = SystemClock.elapsedRealtimeNanos()
            handler.post(drawTask)
        } else if (surfaceReady && engine > 0) {
            if (!hasFrame) renderSettled()
            bitmap?.let { present(it, dimPaint) }
        }
    }

    /** Yüzey boyutunda motor ve görüntü alanı hazırlar; boyut aynıysa dokunmaz. */
    private fun prepare(w: Int, h: Int) {
        if (engine > 0 && bitmap?.width == w && bitmap?.height == h) return
        destroyEngine()
        val created = MatrixNative.create(w, h, System.nanoTime())
        if (created <= 0) {
            Log.w(TAG, "Çizim motoru oluşturulamadı, sonuç kodu: ${-created}")
            return
        }
        engine = created
        MatrixNative.setOverlays(engine, false, false)
        bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        pixels = ByteBuffer.allocateDirect(w * h * 4)
        hasFrame = false
    }

    private fun destroyEngine() {
        if (engine > 0) MatrixNative.destroy(engine)
        engine = 0
        bitmap?.recycle()
        bitmap = null
        pixels = null
        hasFrame = false
    }

    /** Hiç kare çizilmemişken kısık kare için yağmuru ekranı dolduracak kadar ilerletir. */
    private fun renderSettled() {
        MatrixNative.setActive(engine, true)
        var left = SETTLE_MS
        while (left > 0) {
            val step = minOf(left, STEP_MS)
            MatrixNative.update(engine, step * 1_000, 0, 0, 0)
            left -= step
        }
        capture()
        MatrixNative.setActive(engine, false)
    }

    /** Motorun güncel görüntüsünü görüntü alanına alır. */
    private fun capture(): Boolean {
        val bitmap = bitmap ?: return false
        val pixels = pixels ?: return false
        // ARGB_8888 resim bellekte kırmızı, yeşil, mavi, saydamlık sırasıyla durur;
        // Rust'ın yazdığı sırayla aynıdır, dönüştürme gerekmez.
        if (MatrixNative.render(engine, pixels, bitmap.width * 4) != 0) return false
        bitmap.copyPixelsFromBuffer(pixels)
        pixels.rewind()
        hasFrame = true
        return true
    }

    /** Bir kare çizer ve akış sürüyorsa bir sonrakini zamanlar. */
    private fun drawFrame() {
        if (!(running && surfaceReady && engine > 0)) return
        // Sonraki kare bu karenin başlangıcına göre zamanlanır.
        val nextFrame = SystemClock.uptimeMillis() + FRAME_MS
        val now = SystemClock.elapsedRealtimeNanos()
        MatrixNative.update(engine, (now - lastTick) / 1_000, 0, 0, 0)
        lastTick = now
        if (capture()) bitmap?.let { present(it, brightPaint) }
        handler.postAtTime(drawTask, nextFrame)
    }

    /** Kareyi yüzeyin tamamına büyüterek koyar. Yüzey kullanılamıyorsa kareyi atlar. */
    private fun present(bitmap: Bitmap, paint: Paint) {
        synchronized(surfaceLock) {
            if (!surfaceAlive) return
            val canvas = try {
                holder.lockHardwareCanvas()
            } catch (e: IllegalStateException) {
                Log.w(TAG, "Çizim yüzeyi kullanılamıyor.", e)
                null
            } ?: return
            try {
                canvas.drawColor(Color.BLACK)
                canvas.drawBitmap(bitmap, null, target, paint)
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }
    }

    private fun onRenderThread(work: () -> Unit) {
        handler.post { work() }
    }

    private companion object {
        const val TAG = "MatrixKilitEkrani"

        /** İki kare arasındaki süre: saniyede yaklaşık 15 kare. */
        const val FRAME_MS = 66L

        /** Motor ve görüntü her iki eksende yüzeyin yarı boyutundadır. */
        const val RENDER_SCALE = 0.5f

        /** Kapanırken motorun bırakılmasını bekleme sınırı. */
        const val WAIT_MS = 1_000L

        /** Durgun karenin parlaklığı (0-255); ana ekranda simgeler okunur kalsın diye. */
        const val DIM_ALPHA = 90

        /** İlk durgun karede yağmurun ekranı doldurması için geçmiş sayılan süre. */
        const val SETTLE_MS = 4_000L

        /** Motora tek çağrıda verilen süre; motor tek çağrıda en çok 250 ms işler. */
        const val STEP_MS = 200L
    }
}
