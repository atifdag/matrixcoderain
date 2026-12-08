package com.atifdag.matrixcoderain.theme

import android.app.KeyguardManager
import android.app.WallpaperColors
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder

/**
 * Kilit ekranı canlı duvar kâğıdı.
 *
 * Yağmur yalnız duvar kâğıdı görünürken, ekran açıkken ve telefon kilitliyken
 * akar. Kilit açılınca son kare kısılmış olarak kalır; duvar kâğıdı yalnız kilit
 * ekranına kurulduysa ana ekranda zaten görünmez. Her zaman açık ekranda sistem
 * son kareyi donmuş gösterir; saat çizilmediği için orada yanlış saat kalmaz.
 *
 * Kilidin açıldığını sistemin USER_PRESENT yayını bildirir. Yayın gecikirse diye
 * akış sürerken kilit durumu saniyede bir ayrıca denetlenir.
 */
class MatrixWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = RainEngine()

    private inner class RainEngine : Engine() {
        private var renderer: WallpaperRenderer? = null
        private var visible = false
        private val main = Handler(Looper.getMainLooper())

        private val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = update()
        }

        /** Akış sürerken kilit durumunu denetler; kilit açılmışsa akışı durdurur. */
        private val keyguardCheck = object : Runnable {
            override fun run() {
                if (locked()) main.postDelayed(this, KEYGUARD_CHECK_MS) else update()
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            renderer = WallpaperRenderer(surfaceHolder)
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            // Samsung'da USER_PRESENT'ı sistem sunucusu değil SystemUI gönderir;
            // dışa kapalı alıcıya ulaşmaz. Üç yayın da korumalıdır, yalnız sistem
            // gönderebilir; başka uygulama bu alıcıyı tetikleyemez.
            registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            update()
        }

        /** Sistemin renk paletine yeşil vurgu ve koyu zemin bildirilir. */
        override fun onComputeColors(): WallpaperColors =
            WallpaperColors(Color.valueOf(RainPainter.GREEN), Color.valueOf(Color.BLACK), null)

        override fun onDestroy() {
            main.removeCallbacks(keyguardCheck)
            unregisterReceiver(receiver)
            renderer?.release()
            renderer = null
            super.onDestroy()
        }

        private fun locked() = getSystemService(KeyguardManager::class.java).isKeyguardLocked

        /** Yağmurun akıp akmayacağını yeniden hesaplar. */
        private fun update() {
            val interactive = getSystemService(PowerManager::class.java).isInteractive
            // Duvar kâğıdı seçicisindeki önizlemede kilit yoktur; orada da akar.
            val run = visible && interactive && (isPreview || locked())
            renderer?.setRunning(run)
            main.removeCallbacks(keyguardCheck)
            if (run && !isPreview) main.postDelayed(keyguardCheck, KEYGUARD_CHECK_MS)
        }
    }

    private companion object {
        const val KEYGUARD_CHECK_MS = 1_000L
    }
}
