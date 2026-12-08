package com.atifdag.matrixcoderain.theme

import android.app.Activity
import android.os.Bundle

/**
 * Simge paketinin tanınması için gereken etkinlik. Başlatıcılar ve Theme Park
 * paketi bu etkinliğin eylem adlarından bulur; açılırsa hemen kapanır.
 */
class IconPackActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        finish()
    }
}
