package com.atifdag.matrixcoderain.theme

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import com.atifdag.matrixcoderain.MatrixNative
import java.nio.ByteBuffer

/**
 * Durgun yağmur resimleri üretir: ana ekran ve klavye arka planı.
 *
 * Her çağrı kendi motorunu bu iş parçacığında oluşturur ve kapatır. Saat ve imza
 * çizilmez; resimlerde yalnız yağmur bulunur.
 */
internal object RainPainter {
    /** Matrix yeşili: yağmurun en parlak iz rengi (`config.rs` içindeki BRIGHT). */
    const val GREEN = 0xFF00FF46.toInt()

    /** Baş harf rengi (`config.rs` içindeki HEAD); basılı tuş gibi vurgular için. */
    const val HEAD = 0xFFD2FFD2.toInt()

    /** Motorun her yükseklikte çizdiği satır sayısı (`render.rs`, hücre yüksekliği). */
    const val FIELD_ROWS = 45

    /** Yağmurun ekranı doldurması için geçmiş sayılan süre. */
    private const val SETTLE_MS = 4_000L

    /** Motora tek çağrıda verilen süre; motor tek çağrıda en çok 250 ms işler. */
    private const val STEP_MS = 200L

    /**
     * Yağmuru [SETTLE_MS] kadar ilerletip bir kare çizer ve [brightness] oranında
     * kısar (1 tam parlak, 0 siyah). Motor oluşturulamazsa null.
     *
     * Resimde [rows] satır harf görünür. Motor her yükseklikte [FIELD_ROWS] satır
     * çizdiği için daha az satırda daha uzun bir alana çizilir ve ortası alınır;
     * böylece küçük resimde de harfler okunur büyüklükte kalır.
     */
    fun still(width: Int, height: Int, seed: Long, brightness: Float, rows: Int = FIELD_ROWS): Bitmap? {
        val fieldHeight = if (rows >= FIELD_ROWS) height else height * FIELD_ROWS / rows.coerceAtLeast(1)
        val engine = MatrixNative.create(width, fieldHeight, seed)
        if (engine <= 0) return null
        try {
            MatrixNative.setOverlays(engine, false, false)
            MatrixNative.setActive(engine, true)
            var left = SETTLE_MS
            while (left > 0) {
                val step = minOf(left, STEP_MS)
                MatrixNative.update(engine, step * 1_000, 0, 0, 0)
                left -= step
            }
            val pixels = ByteBuffer.allocateDirect(width * fieldHeight * 4)
            if (MatrixNative.render(engine, pixels, width * 4) != 0) return null
            val rain = Bitmap.createBitmap(width, fieldHeight, Bitmap.Config.ARGB_8888)
            rain.copyPixelsFromBuffer(pixels)
            if (brightness >= 1f && fieldHeight == height) return rain
            val top = (fieldHeight - height) / 2
            val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            Canvas(result).apply {
                drawColor(Color.BLACK)
                drawBitmap(
                    rain,
                    Rect(0, top, width, top + height),
                    Rect(0, 0, width, height),
                    Paint().apply { alpha = (brightness.coerceIn(0f, 1f) * 255).toInt() },
                )
            }
            rain.recycle()
            return result
        } finally {
            MatrixNative.destroy(engine)
        }
    }
}
