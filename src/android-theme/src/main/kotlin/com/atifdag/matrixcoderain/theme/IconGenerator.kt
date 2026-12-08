package com.atifdag.matrixcoderain.theme

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.util.DisplayMetrics
import android.util.Log
import java.io.File
import java.security.MessageDigest
import kotlin.math.sqrt

/**
 * Telefondaki uygulamaların simgelerinden Matrix simgeleri üretir.
 *
 * Her simge saydam zeminde uygulamanın kendi şeklidir: Matrix yeşili, yeşil
 * parıltı ve şeklin hemen çevresinde okunurluk için hafif koyu bir gölge. Zemin
 * saydamdır; arkadaki yağmuru duvar kâğıdı verir ve simgeler yağmuru kesmez.
 * Şekil, uygulamanın tek renk katmanı varsa ondan (Android 13 ve sonrası
 * simgeler), yoksa simgenin baskın renginden ayrışan kısımlardan alınır.
 *
 * Simge, uygulamanın kendi paketinden okunur. Sistemin simge isteği telefonda
 * uygulanmış simge temasını (ör. önceki Matrix simgeleri) döndürür; ondan
 * üretilen simge eski simgenin zeminini de taşırdı.
 *
 * Sonuç, uygulamanın telefondaki kendi klasörüne yazılır
 * (`Android/data/<paket>/files/icons`): her simge bir PNG ve hangi uygulamanın
 * hangi resmi kullanacağını söyleyen `appfilter.xml`. Bilgisayarda `pullIcons`
 * görevi bu klasörü adb ile alıp simge paketine (icon-pack/phone) koyar. Klasör
 * yalnız bu uygulamaya aittir.
 */
internal class IconGenerator(private val context: Context) {

    /** Üretilen simge sayısı ve klasör. */
    data class Result(val count: Int, val directory: File)

    /** Bütün uygulamaların simgelerini üretir; ilerlemeyi (yapılan, toplam) bildirir. */
    fun generate(progress: (Int, Int) -> Unit): Result {
        val pm = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcher, PackageManager.ResolveInfoFlags.of(0))
            .map { it.activityInfo }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName to it.name }
            .sortedBy { it.packageName }

        // Dış depolama kullanılamıyorsa (ör. bağlı değilse) üretim yapılmaz.
        val root = context.getExternalFilesDir(null) ?: error("Uygulamanın dış dosya klasörü kullanılamıyor.")
        val directory = File(root, DIRECTORY)
        directory.deleteRecursively()
        directory.mkdirs()

        val filter = StringBuilder()
        apps.forEachIndexed { index, info ->
            val component = ComponentName(info.packageName, info.name)
            val name = drawableName(component)
            val picture = draw(originalIcon(pm, info))
            File(directory, "$name.png").outputStream().use {
                picture.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            picture.recycle()
            filter.append("    <item component=\"ComponentInfo{")
                .append(xml(component.packageName)).append('/').append(xml(component.className))
                .append("}\" drawable=\"").append(name).append("\" />\n")
            progress(index + 1, apps.size)
        }
        File(directory, "appfilter.xml").writeText(
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n$filter</resources>\n",
        )
        return Result(apps.size, directory)
    }

    /**
     * Etkinliğin simgesini uygulamanın paket dosyalarından, tema katmanları
     * olmadan okur. Paket dosyadan okunan uygulama bilgisinde tema katmanı yoktur;
     * kaynaklar bu bilgiyle açılınca uygulamanın kendi simgesi gelir. Okunamazsa
     * sistemin verdiği simge kullanılır.
     */
    private fun originalIcon(pm: PackageManager, info: ActivityInfo): Drawable {
        val app = info.applicationInfo
        val iconRes = info.iconResource
        if (iconRes != 0) {
            try {
                val archive = pm.getPackageArchiveInfo(app.sourceDir, PackageManager.PackageInfoFlags.of(0))
                    ?.applicationInfo
                if (archive != null) {
                    archive.sourceDir = app.sourceDir
                    archive.publicSourceDir = app.publicSourceDir
                    archive.splitSourceDirs = app.splitSourceDirs
                    archive.splitPublicSourceDirs = app.splitPublicSourceDirs
                    val resources = pm.getResourcesForApplication(archive)
                    resources.getDrawableForDensity(iconRes, DisplayMetrics.DENSITY_XXXHIGH, null)?.let { return it }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Simge paketten okunamadı: ${info.packageName}", e)
            }
        }
        return info.loadUnbadgedIcon(pm)
    }

    /** Bir simgeyi saydam zemine çizer: koyu gölge, yeşil parıltı ve yeşil şekil. */
    private fun draw(icon: Drawable): Bitmap {
        val picture = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val shape = shapeOf(icon, (SIZE * LOGO_SCALE).toInt())
        val offset = (SIZE - shape.width) / 2f
        Canvas(picture).apply {
            // Gölge, arkadaki parlak yağmur harfleri şeklin üstüne binmesin diye.
            drawBitmap(shape, offset, offset, Paint().apply {
                color = Color.BLACK
                alpha = SHADOW_ALPHA
                maskFilter = BlurMaskFilter(SIZE * SHADOW_RADIUS, BlurMaskFilter.Blur.NORMAL)
            })
            drawBitmap(shape, offset, offset, Paint().apply {
                color = RainPainter.GREEN
                alpha = GLOW_ALPHA
                maskFilter = BlurMaskFilter(SIZE * GLOW_RADIUS, BlurMaskFilter.Blur.NORMAL)
            })
            drawBitmap(shape, offset, offset, Paint().apply { color = RainPainter.GREEN })
        }
        shape.recycle()
        return picture
    }

    /**
     * Simgenin şeklini yalnız saydamlık taşıyan bir resim olarak verir; görünen
     * alanı [size] kenarlıdır.
     */
    private fun shapeOf(icon: Drawable, size: Int): Bitmap {
        val monochrome = (icon as? AdaptiveIconDrawable)?.monochrome
        if (monochrome != null) {
            // Katmanlar 108 birimliktir, görünen alan ortadaki 72 birimdir: katman
            // bir buçuk kat büyük çizilir ki görünen alan [size] olsun. Resim
            // katmanın tamamını taşır; güvenli alanın dışına taşan yazı kesilmez.
            val layer = size * 3 / 2
            val source = Bitmap.createBitmap(layer, layer, Bitmap.Config.ARGB_8888)
            monochrome.setBounds(0, 0, layer, layer)
            monochrome.draw(Canvas(source))
            return source.extractAlpha().also { source.recycle() }
        }
        val source = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        icon.setBounds(0, 0, size, size)
        icon.draw(Canvas(source))
        return contrastShape(source).also { source.recycle() }
    }

    /**
     * Tek renk katmanı olmayan simgede şekil, simgenin baskın renginden ayrışan
     * piksellerdir: kırmızı zemin üstündeki beyaz yazı veya beyaz zemin üstündeki
     * renkli logo. Ayrışan kısım çok küçükse simgenin dış hattı kullanılır.
     */
    private fun contrastShape(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val background = dominantColor(pixels)
        val shape = IntArray(w * h)
        var covered = 0f
        for (i in pixels.indices) {
            val p = pixels[i]
            val alpha = Color.alpha(p) / 255f
            val dr = (Color.red(p) - Color.red(background)).toFloat()
            val dg = (Color.green(p) - Color.green(background)).toFloat()
            val db = (Color.blue(p) - Color.blue(background)).toFloat()
            val distance = sqrt(dr * dr + dg * dg + db * db)
            val strength = smoothstep(CONTRAST_LOW, CONTRAST_HIGH, distance) * alpha
            covered += strength
            shape[i] = Color.argb((strength * 255).toInt(), 255, 255, 255)
        }
        val coverage = covered / pixels.size
        if (coverage < MIN_COVERAGE) {
            // Tek renkli simge: dış hat şekil olur.
            for (i in pixels.indices) shape[i] = Color.argb(Color.alpha(pixels[i]), 255, 255, 255)
        }
        return Bitmap.createBitmap(shape, w, h, Bitmap.Config.ARGB_8888).let {
            it.extractAlpha().also { _ -> it.recycle() }
        }
    }

    /** Opak piksellerde en sık görülen renk (kanal başına 16 düzeye indirgenmiş). */
    private fun dominantColor(pixels: IntArray): Int {
        val counts = HashMap<Int, Int>()
        for (p in pixels) {
            if (Color.alpha(p) < 200) continue
            val key = (Color.red(p) shr 4 shl 8) or (Color.green(p) shr 4 shl 4) or (Color.blue(p) shr 4)
            counts[key] = (counts[key] ?: 0) + 1
        }
        val key = counts.maxByOrNull { it.value }?.key ?: return Color.TRANSPARENT
        return Color.rgb(((key shr 8) and 15) * 17, ((key shr 4) and 15) * 17, (key and 15) * 17)
    }

    private fun smoothstep(low: Float, high: Float, x: Float): Float {
        val t = ((x - low) / (high - low)).coerceIn(0f, 1f)
        return t * t * (3 - 2 * t)
    }

    /** Kaynak adı: küçük harf, rakam ve alt çizgi; bileşenden türetilir ve tekildir. */
    private fun drawableName(component: ComponentName): String {
        val pkg = component.packageName.lowercase().replace(Regex("[^a-z0-9]"), "_")
        val digest = MessageDigest.getInstance("SHA-256").digest(component.flattenToString().toByteArray())
        val hash = digest.take(4).joinToString("") { "%02x".format(it) }
        return "matrix_${pkg}_$hash"
    }

    private fun xml(text: String) = text
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private companion object {
        const val TAG = "MatrixSimge"
        const val DIRECTORY = "icons"

        /**
         * Simge resminin kenarı. Ana ekranda simge en çok yaklaşık 240 piksel
         * çizilir; simgeler tema uygulamasına gömüldüğü için daha büyüğü APK'yı
         * gereksiz büyütür. Bilgisayardaki marka simgeleri de bu boyuttadır.
         */
        const val SIZE = 256

        /**
         * Şeklin simge içindeki boyutu. Simgenin karosu olmadığı için logo,
         * Samsung simgelerindeki karonun içindeki logodan biraz büyük tutulur.
         * Tek renk katmanında güvenli alanın dışına taşan kısım simge kenarında kesilir.
         */
        const val LOGO_SCALE = 0.78f

        /** Koyu gölgenin saydamlığı (0-255) ve yarıçapı (simge kenarına oranla). */
        const val SHADOW_ALPHA = 230
        const val SHADOW_RADIUS = 0.06f

        /** Parıltının saydamlığı (0-255) ve yarıçapı (simge kenarına oranla). */
        const val GLOW_ALPHA = 170
        const val GLOW_RADIUS = 0.03f

        /** Baskın renkten uzaklık eşikleri (0-441); arası yumuşak geçer. */
        const val CONTRAST_LOW = 40f
        const val CONTRAST_HIGH = 110f

        /** Ayrışan kısmın bundan küçük olduğu simgede dış hat kullanılır. */
        const val MIN_COVERAGE = 0.02f
    }
}
