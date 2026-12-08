package com.atifdag.matrixcoderain.theme

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.provider.MediaStore

/**
 * Resimleri galeride `Pictures/Matrix` klasörüne kaydeder; Theme Park resimleri
 * galeriden seçer. Aynı adla daha önce kaydedilmiş resim önce silinir, böylece
 * yeniden üretince kopyalar birikmez. Uygulama yalnız kendi kaydettiği resimleri
 * silebilir; izin gerekmez.
 */
internal object Gallery {
    private const val FOLDER = "Pictures/Matrix/"

    /** Resmi PNG olarak kaydeder. Başarılıysa true. */
    fun savePng(context: Context, bitmap: Bitmap, fileName: String): Boolean {
        val resolver = context.contentResolver
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        resolver.delete(
            collection,
            "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
            arrayOf(fileName, FOLDER),
        )
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
            put(MediaStore.MediaColumns.RELATIVE_PATH, FOLDER)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: return false
        val written = resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: false
        if (!written) {
            resolver.delete(uri, null, null)
            return false
        }
        values.clear()
        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        return true
    }
}
