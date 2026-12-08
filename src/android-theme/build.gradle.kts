// Matrix - Kod Yağmuru tema seti: kilit ekranı canlı duvar kâğıdı, ekran koruyucu,
// simge paketi ve kurulum ekranı. Ekran koruyucu uygulamasından (src/android-screensaver)
// ayrı bir APK'dır; Rust çizim motorunu ve ekran koruyucu kodunu
// (src/android-screensaver/src/dream) onunla paylaşır.
//
// Rust kitaplığını cargo-ndk ile derler, simge paketini icon-pack klasöründen
// üretir, ikisini APK'ya ekler, yayın anahtarıyla imzalar ve son APK'yı depo
// kökündeki build/android-theme klasörüne kopyalar. Kotlin desteği Android Gradle
// eklentisinin içindedir; ayrıca Kotlin eklentisi gerekmez.
import com.android.ide.common.vectordrawable.Svg2Vector
import com.android.ide.common.vectordrawable.VdPreview
import java.awt.AlphaComposite
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.Properties
import javax.imageio.ImageIO
import javax.inject.Inject

plugins {
    id("com.android.application") version "9.4.1"
}

// Depo kökü; ortak build klasörü buradadır.
val repoRoot: File = rootDir.resolve("../..").canonicalFile

// Rust paketi; Cargo.toml bu klasördedir.
val rustCrate: File = repoRoot.resolve("src")

// Uygulama sürümü Cargo.toml dosyasından okunur; sürüm tek yerde tutulur.
val appVersion: String =
    Regex("""(?m)^version\s*=\s*"([^"]+)"""")
        .find(rustCrate.resolve("Cargo.toml").readText())
        ?.groupValues
        ?.get(1)
        ?: error("Cargo.toml içinde sürüm bulunamadı.")

// Gradle ara dosyaları da depo kökündeki build klasöründe tutulur.
layout.buildDirectory.set(repoRoot.resolve("build/gradle-theme"))

// APK'ya girecek işlemci türleri: telefon için 64 bit ARM, bilgisayardaki
// Android öykünücüsü (emulator) için 64 bit x86. Rust kitaplığı ikisi için de derlenir.
val targetAbis = listOf("arm64-v8a", "x86_64")

// Yayın imzası bilgileri depo dışında, kullanıcı klasöründe tutulur:
// <kullanıcı>/.android/matrixcoderain-release.properties (storeFile, storePassword,
// keyAlias, keyPassword). Dosya yoksa APK hata ayıklama anahtarıyla imzalanır.
val releaseKeyFile = File(System.getProperty("user.home"), ".android/matrixcoderain-release.properties")
val releaseKey: Properties? =
    releaseKeyFile.takeIf { it.isFile }?.let { file ->
        Properties().apply { file.inputStream().use { load(it) } }
    }
if (releaseKey == null) {
    logger.warn("Yayın anahtarı bulunamadı ($releaseKeyFile); APK hata ayıklama anahtarıyla imzalanacak.")
}

// Rust kitaplığını derleyen NDK'nın en düşük sürümü. Bu sürüm veya daha yenisi
// kuruluysa kurulu olanların en yenisi kullanılır. Hiçbiri kurulu değilse
// Android Gradle eklentisi bu sürümü ister.
val minimumNdk = "29.0.14206865"

/** Android SDK klasörü: local.properties içindeki sdk.dir, yoksa ANDROID_HOME veya ANDROID_SDK_ROOT. */
val sdkDirectory: File? =
    (
        rootDir.resolve("local.properties").takeIf { it.isFile }?.let { file ->
            Properties().apply { file.inputStream().use { load(it) } }.getProperty("sdk.dir")
        } ?: System.getenv("ANDROID_HOME") ?: System.getenv("ANDROID_SDK_ROOT")
    )?.let(::File)

/** "29.0.14206865" gibi bir sürümü sayılara ayırır; sayı olmayan bir parça varsa null. */
fun versionParts(text: String): List<Int>? = text.split('.').map { it.toIntOrNull() ?: return null }

/** İki sürümü parça parça karşılaştırır; eksik parçalar sıfır sayılır. */
fun compareVersions(a: List<Int>, b: List<Int>): Int =
    (0 until maxOf(a.size, b.size))
        .map { a.getOrElse(it) { 0 } - b.getOrElse(it) { 0 } }
        .firstOrNull { it != 0 } ?: 0

/** Kurulu NDK'lardan en düşük sürümü karşılayan en yenisi; yoksa en düşük sürüm. */
val ndkToUse: String = run {
    val minimum = versionParts(minimumNdk) ?: error("NDK sürümü okunamadı: $minimumNdk")
    sdkDirectory?.resolve("ndk")?.listFiles()
        ?.filter { it.isDirectory }
        ?.mapNotNull { dir -> versionParts(dir.name)?.let { dir.name to it } }
        ?.filter { (_, parts) -> compareVersions(parts, minimum) >= 0 }
        ?.maxWithOrNull { a, b -> compareVersions(a.second, b.second) }
        ?.first
        ?: minimumNdk
}
logger.info("Android NDK: $ndkToUse (en az $minimumNdk)")

android {
    namespace = "com.atifdag.matrixcoderain.theme"
    compileSdk = 36
    // Rust kitaplığını derleyen NDK; bkz. minimumNdk.
    ndkVersion = ndkToUse

    defaultConfig {
        applicationId = "com.atifdag.matrixcoderain.theme"
        // Kilit ekranına ayrı canlı duvar kâğıdı ve Good Lock Theme Park en az
        // Android 14 (One UI 6) ister; tema seti bu sürümün altını hedeflemez.
        minSdk = 34
        targetSdk = 36
        // Theme Park simge paketini sürüm numarasına göre önbellekte tutar; aynı
        // numarayla kurulan yeni simgeleri görmez. Her derleme yeni bir numara alır:
        // 1 Ocak 2026'dan bu yana geçen dakika.
        versionCode = ((System.currentTimeMillis() - 1_767_225_600_000L) / 60_000L).toInt()
        versionName = appVersion
        ndk {
            abiFilters += targetAbis
        }
    }

    signingConfigs {
        if (releaseKey != null) {
            create("release") {
                storeFile = file(releaseKey.getProperty("storeFile"))
                storePassword = releaseKey.getProperty("storePassword")
                keyAlias = releaseKey.getProperty("keyAlias")
                keyPassword = releaseKey.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // Kullanılmayan kod ve kaynaklar atılır. Rust'a bağlanan işlevler ile
            // sistemin çağırdığı sınıflar varsayılan kurallarla korunur. Simge
            // resimlerine koddan değil appfilter içinden adla başvurulur; onları
            // simge paketi görevinin yazdığı koruma dosyası (raw/matrix_icon_pack_keep) tutar.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
}

/** Rust kitaplığını Android için derleyen görev. Çıktı: <klasör>/<işlemci türü>/libmatrix_core.so */
abstract class CargoNdkTask : DefaultTask() {
    /** Derlenen kitaplıkların yazılacağı klasör. */
    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    /** Derlenecek işlemci türleri (ör. arm64-v8a). */
    @get:Input
    abstract val abis: ListProperty<String>

    /** Android NDK klasörü; cargo-ndk derleyiciyi buradan bulur. */
    @get:Internal
    abstract val ndkDirectory: DirectoryProperty

    /** Cargo.toml dosyasının bulunduğu klasör; ara dosyalar burada target/ altına yazılır. */
    @get:Internal
    abstract val crateDirectory: DirectoryProperty

    @get:Inject
    abstract val execOperations: ExecOperations

    @TaskAction
    fun build() {
        execOperations.exec {
            workingDir = crateDirectory.get().asFile
            environment("ANDROID_NDK_HOME", ndkDirectory.get().asFile.absolutePath)
            val targets = abis.get().flatMap { listOf("-t", it) }
            commandLine(
                listOf("cargo", "ndk") + targets + listOf(
                    "-o", outputDirectory.get().asFile.absolutePath,
                    "build", "--release", "--locked",
                    "--lib", "--no-default-features", "--features", "ffi",
                ),
            )
        }
    }
}

val buildRustLibrary = tasks.register<CargoNdkTask>("buildRustLibrary") {
    outputDirectory.set(layout.buildDirectory.dir("rust"))
    abis.set(targetAbis)
    ndkDirectory.set(androidComponents.sdkComponents.ndkDirectory)
    crateDirectory.set(rustCrate)
    // Rust kaynakları Gradle'ın izlediği dosyalar değildir; değişiklik
    // denetimini cargo kendisi yapar. Bu yüzden görev her derlemede çalışır.
    outputs.upToDateWhen { false }
}

/**
 * Simge çizen görevlerin ortak stili; telefondaki simge üreticisiyle
 * (IconGenerator) aynı biçim ve aynı değerler: saydam zemin, koyu gölge, yeşil
 * parıltı ve yeşil şekil.
 */
abstract class MatrixIconTask : DefaultTask() {
    /**
     * Şekli boyar: koyu gölge, yeşil parıltı ve üstte yeşil şekil. Bulanıklık,
     * Android'in BlurMaskFilter yarıçapından aynı yoğunluk sapmasıyla hesaplanır.
     */
    protected fun style(shape: BufferedImage): BufferedImage {
        val alpha = FloatArray(SIZE * SIZE) { ((shape.getRGB(it % SIZE, it / SIZE) ushr 24) and 255) / 255f }
        val shadow = blur(alpha, sigma(SIZE * SHADOW_RADIUS))
        val glow = blur(alpha, sigma(SIZE * GLOW_RADIUS))
        val out = BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB)
        for (i in alpha.indices) {
            // Önceden çarpılmış renklerle sırayla üst üste koyma (src-over).
            var a = 0f; var r = 0f; var g = 0f; var b = 0f
            fun over(sa: Float, sr: Float, sg: Float, sb: Float) {
                r = sr * sa + r * (1 - sa); g = sg * sa + g * (1 - sa); b = sb * sa + b * (1 - sa)
                a = sa + a * (1 - sa)
            }
            over(shadow[i] * SHADOW_ALPHA, 0f, 0f, 0f)
            over(glow[i] * GLOW_ALPHA, GREEN_R, GREEN_G, GREEN_B)
            over(alpha[i], GREEN_R, GREEN_G, GREEN_B)
            out.setRGB(i % SIZE, i / SIZE, argb(a, r, g, b))
        }
        return out
    }

    /** Önceden çarpılmış rengi ARGB tamsayıya çevirir. */
    protected fun argb(a: Float, r: Float, g: Float, b: Float): Int {
        if (a <= 0f) return 0
        fun channel(v: Float) = (v / a * 255f + 0.5f).toInt().coerceIn(0, 255)
        return ((a * 255f + 0.5f).toInt().coerceIn(0, 255) shl 24) or (channel(r) shl 16) or (channel(g) shl 8) or channel(b)
    }

    /** Android'in bulanıklık yarıçapını Gauss sapmasına çevirir (Skia ile aynı). */
    protected fun sigma(radius: Float) = radius * 0.57735f + 0.5f

    /** Üç kutu bulanıklığıyla Gauss bulanıklığına yaklaşır; yatay ve dikey uygulanır. */
    protected fun blur(source: FloatArray, sigma: Float): FloatArray {
        val n = 3
        val ideal = Math.sqrt((12.0 * sigma * sigma / n) + 1)
        var low = Math.floor(ideal).toInt().let { if (it % 2 == 0) it - 1 else it }
        val m = Math.round((12.0 * sigma * sigma - n * low * low - 4 * n * low - 3 * n) / (-4 * low - 4)).toInt()
        val sizes = (0 until n).map { if (it < m) low else low + 2 }
        var data = source.copyOf()
        for (size in sizes) {
            val radius = (size - 1) / 2
            data = boxPass(data, radius, horizontal = true)
            data = boxPass(data, radius, horizontal = false)
        }
        return data
    }

    private fun boxPass(source: FloatArray, radius: Int, horizontal: Boolean): FloatArray {
        val out = FloatArray(source.size)
        val scale = 1f / (2 * radius + 1)
        for (line in 0 until SIZE) {
            fun at(k: Int): Float {
                if (k < 0 || k >= SIZE) return 0f
                return if (horizontal) source[line * SIZE + k] else source[k * SIZE + line]
            }
            var sum = 0f
            for (k in -radius..radius) sum += at(k)
            for (k in 0 until SIZE) {
                if (horizontal) out[line * SIZE + k] = sum * scale else out[k * SIZE + line] = sum * scale
                sum += at(k + radius + 1) - at(k - radius)
            }
        }
        return out
    }

    companion object {
        /** Simge resminin kenarı; telefondaki üreticiyle (IconGenerator) aynı. */
        const val SIZE = 256

        /** Gölge ve parıltı; telefondaki üreticiyle aynı değerler. */
        const val SHADOW_ALPHA = 230 / 255f
        const val SHADOW_RADIUS = 0.06f
        const val GLOW_ALPHA = 170 / 255f
        const val GLOW_RADIUS = 0.03f

        /** Matrix yeşili #00FF46. */
        const val GREEN_R = 0f
        const val GREEN_G = 1f
        const val GREEN_B = 70 / 255f

        /** Sekmeyle ayrılmış liste dosyasının satırları; boş ve # ile başlayan satırlar atlanır. */
        fun tableRows(file: File): List<List<String>> =
            file.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }

        /** Play Store simgesinin kaynak adı; paket adından türetilir. */
        fun storeDrawable(pkg: String) = "matrix_store_" + pkg.lowercase().replace(Regex("[^a-z0-9]"), "_")
    }
}

/**
 * Simge paketinin kaynaklarını üretir. Üç kaynaktan beslenir:
 *
 * - icon-pack/phone: tema uygulamasının bir telefonda ürettiği simgeler (PNG) ve
 *   bileşenleri resimlere eşleyen appfilter.xml. Bkz. pullIcons.
 * - icon-pack/store.tsv ve icon-pack/store: Simple Icons'ta olmayan yaygın
 *   uygulamaların Play Store simgelerinden aynı stille çizilmiş resimler. Bkz.
 *   pullStoreIcons.
 * - icon-pack/brands.tsv ve icon-pack/brands: Simple Icons marka simgeleri (CC0).
 *   Her marka burada telefon simgeleriyle aynı biçimde çizilir: saydam zemin,
 *   koyu gölge, yeşil parıltı ve yeşil şekil.
 *
 * Theme Park simgeyi bulamazsa paket adıyla eşler; telefonda olmayan uygulamalar
 * bu yüzden paket adıyla listelenir. Bir paketin telefonda üretilmiş simgesi
 * varsa o kullanılır, yoksa Play Store simgesi, o da yoksa marka simgesi. Ayrıca
 * bütün klasörlerin zemini olarak seçilebilen bir klasör resmi (matrix_folder)
 * çizilir.
 *
 * Çıktı: drawable-nodpi altında resimler, xml altında appfilter.xml ve
 * drawable.xml, assets altında appfilter.xml ve kaynak ayıklamanın resimleri
 * silmemesi için raw/matrix_icon_pack_keep.xml.
 */
abstract class IconPackTask : MatrixIconTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val phoneDirectory: DirectoryProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val storeDirectory: DirectoryProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val storeList: RegularFileProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val brandsDirectory: DirectoryProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val brandsList: RegularFileProperty

    @get:OutputDirectory
    abstract val resDirectory: DirectoryProperty

    @get:OutputDirectory
    abstract val assetsDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val res = resDirectory.get().asFile.apply { deleteRecursively() }
        val assets = assetsDirectory.get().asFile.apply { deleteRecursively() }
        val drawables = res.resolve("drawable-nodpi").apply { mkdirs() }
        val xml = res.resolve("xml").apply { mkdirs() }
        val raw = res.resolve("raw").apply { mkdirs() }
        assets.mkdirs()

        // Telefonda üretilen simgeler. Tarayıcı kısayolları (WebAPK) her kurulumda
        // başka adla gelir; başka telefonda işe yaramadığı için alınmaz.
        val phone = phoneDirectory.get().asFile
        val entries = mutableListOf<Pair<String, String>>()
        // Her paketin ilk simgesi. Başlatıcı etkinliği takma ad (activity-alias)
        // olan uygulamalarda Theme Park etkinlik adıyla eşleyemiyor (ör. Google
        // One); paket adıyla da yazılan satır bu uygulamaları yakalar.
        val packageIcons = linkedMapOf<String, String>()
        val phoneFilter = phone.resolve("appfilter.xml").takeIf { it.isFile }?.readText().orEmpty()
        Regex("""<item component="ComponentInfo\{([^/"]+)/([^}"]+)\}" drawable="(matrix_[a-z0-9_]+)" />""")
            .findAll(phoneFilter)
            .forEach { match ->
                val (pkg, cls, name) = match.destructured
                val picture = phone.resolve("$name.png")
                if (pkg.startsWith("org.chromium.webapk.") || !picture.isFile) return@forEach
                if (!drawables.resolve("$name.png").exists()) picture.copyTo(drawables.resolve("$name.png"))
                entries += "$pkg/$cls" to name
                packageIcons.putIfAbsent(pkg, name)
            }
        val phoneCount = entries.size
        val components = entries.map { it.first }.toSet()
        packageIcons.forEach { (pkg, name) -> if ("$pkg/$pkg" !in components) entries += "$pkg/$pkg" to name }
        val covered = packageIcons.keys.toMutableSet()

        // Play Store simgeleri: telefonda simgesi olmayan paketler için. Listenin
        // ilk paketi simgenin kaynağıdır; resmi henüz indirilmemiş satır atlanır.
        var storeCount = 0
        tableRows(storeList.get().asFile).forEach { columns ->
            val packages = columns[0].split(',').filter { it.isNotBlank() }
            val name = storeDrawable(packages.first())
            val picture = storeDirectory.get().asFile.resolve("$name.png")
            val missing = packages.filter { it !in covered }
            if (missing.isEmpty() || !picture.isFile) return@forEach
            picture.copyTo(drawables.resolve("$name.png"))
            missing.forEach { pkg -> entries += "$pkg/$pkg" to name; covered += pkg }
            storeCount++
        }

        // Marka simgeleri: telefonda ve Play Store listesinde simgesi olmayan paketler için.
        var brandCount = 0
        tableRows(brandsList.get().asFile).forEach { columns ->
            val slug = columns[0]
            val packages = columns[1].split(',').filter { it.isNotBlank() && it !in covered }
            if (packages.isEmpty()) return@forEach
            val name = "matrix_brand_" + slug.replace(Regex("[^a-z0-9]"), "_")
            val shape = brandShape(brandsDirectory.get().asFile.resolve("$slug.svg"))
            ImageIO.write(style(shape), "png", drawables.resolve("$name.png"))
            packages.forEach { pkg -> entries += "$pkg/$pkg" to name }
            brandCount++
        }

        ImageIO.write(folder(), "png", drawables.resolve("$FOLDER.png"))

        fun attr(text: String) = text.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;")
        val filter = buildString {
            append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n")
            entries.forEach { (component, name) ->
                append("    <item component=\"ComponentInfo{").append(attr(component))
                    .append("}\" drawable=\"").append(name).append("\" />\n")
            }
            append("</resources>\n")
        }
        xml.resolve("appfilter.xml").writeText(filter)
        assets.resolve("appfilter.xml").writeText(filter)

        // Simge seçicide listelenecek resimler; klasör resmi en başta.
        val names = listOf(FOLDER) + entries.map { it.second }.distinct().sorted()
        xml.resolve("drawable.xml").writeText(
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n    <version>1</version>\n" +
                names.joinToString("") { "    <item drawable=\"$it\" />\n" } + "</resources>\n",
        )
        raw.resolve("matrix_icon_pack_keep.xml").writeText(
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                "<resources xmlns:tools=\"http://schemas.android.com/tools\"\n" +
                "    tools:keep=\"@drawable/matrix_*,@xml/appfilter,@xml/drawable\" />\n",
        )
        logger.lifecycle(
            "Simge paketi: $phoneCount telefon simgesi, $storeCount Play Store simgesi, $brandCount marka, ${entries.size} eşleme.",
        )
    }

    /**
     * SVG'yi (Simple Icons biçimi, 24 birimlik alan) Android vektörüne çevirip
     * şekil olarak çizer; yalnız saydamlık kullanılır. Svg2Vector, SVG yolundaki
     * bitişik yazılmış yay bayraklarını da Android biçimine çevirir.
     */
    private fun brandShape(svg: File): BufferedImage {
        val converted = ByteArrayOutputStream()
        val problems = Svg2Vector.parseSvgToXml(svg.toPath(), converted)
        val vector = converted.toString(Charsets.UTF_8)
        if (vector.isBlank()) throw GradleException("SVG çevrilemedi: $svg $problems")
        val errors = StringBuilder()
        val glyph = (SIZE * BRAND_SCALE).toInt()
        val image = VdPreview.getPreviewFromVectorXml(VdPreview.TargetSize.createFromMaxDimension(glyph), vector, errors)
            ?: throw GradleException("Simge çizilemedi: $svg $errors")
        val canvas = BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB)
        canvas.createGraphics().apply {
            drawImage(image, (SIZE - image.width) / 2, (SIZE - image.height) / 2, null)
            dispose()
        }
        return canvas
    }

    /** Klasör zemini: koyu yeşil, yuvarlak köşeli kare; yeşil kenar ve hafif parıltı. */
    private fun folder(): BufferedImage {
        val inset = SIZE * FOLDER_INSET
        val shape = RoundRectangle2D.Float(inset, inset, SIZE - 2 * inset, SIZE - 2 * inset, SIZE * FOLDER_CORNER, SIZE * FOLDER_CORNER)
        fun mask(draw: Graphics2D.() -> Unit): FloatArray {
            val image = BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB)
            image.createGraphics().apply {
                setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
                setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
                color = Color.WHITE
                draw()
                dispose()
            }
            return FloatArray(SIZE * SIZE) { ((image.getRGB(it % SIZE, it / SIZE) ushr 24) and 255) / 255f }
        }
        val fill = mask { fill(shape) }
        val edge = mask { stroke = BasicStroke(SIZE * FOLDER_EDGE); draw(shape) }
        val glow = blur(edge, sigma(SIZE * GLOW_RADIUS))
        val out = BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB)
        for (i in fill.indices) {
            var a = 0f; var r = 0f; var g = 0f; var b = 0f
            fun over(sa: Float, sr: Float, sg: Float, sb: Float) {
                r = sr * sa + r * (1 - sa); g = sg * sa + g * (1 - sa); b = sb * sa + b * (1 - sa)
                a = sa + a * (1 - sa)
            }
            over(glow[i] * GLOW_ALPHA, GREEN_R, GREEN_G, GREEN_B)
            over(fill[i] * FOLDER_ALPHA, FOLDER_R, FOLDER_G, FOLDER_B)
            over(edge[i], GREEN_R, GREEN_G, GREEN_B)
            out.setRGB(i % SIZE, i / SIZE, argb(a, r, g, b))
        }
        return out
    }

    private companion object {
        /** Marka şeklinin uzun kenarı; telefon simgelerindeki ortanca logo boyutu. */
        const val BRAND_SCALE = 0.58f

        /** Klasör resmi: ad, kenar boşluğu, köşe, kenar kalınlığı ve koyu yeşil zemin. */
        const val FOLDER = "matrix_folder"
        const val FOLDER_INSET = 0.09f
        const val FOLDER_CORNER = 0.5f
        const val FOLDER_EDGE = 0.012f
        const val FOLDER_ALPHA = 0.9f
        const val FOLDER_R = 0f
        const val FOLDER_G = 40 / 255f
        const val FOLDER_B = 14 / 255f
    }
}

/**
 * Tema uygulamasının telefonda ürettiği simgeleri adb ile alır ve icon-pack/phone
 * klasörüne koyar; klasördeki eski simgeler silinir. Telefonda önce "Simgeleri
 * üret" düğmesine basılmış olmalıdır.
 */
abstract class PullIconsTask : DefaultTask() {
    @get:Internal
    abstract val adb: RegularFileProperty

    @get:Input
    abstract val remoteDirectory: Property<String>

    @get:Internal
    abstract val workDirectory: DirectoryProperty

    @get:Internal
    abstract val targetDirectory: DirectoryProperty

    @get:Inject
    abstract val execOperations: ExecOperations

    @TaskAction
    fun pull() {
        val work = workDirectory.get().asFile.apply { deleteRecursively(); mkdirs() }
        // adb, klasörü hedefin içine kendi adıyla (icons) koyar.
        execOperations.exec {
            commandLine(adb.get().asFile.absolutePath, "pull", remoteDirectory.get(), work.absolutePath)
        }
        val pulled = work.resolve("icons")
        if (!pulled.resolve("appfilter.xml").isFile) {
            throw GradleException("Telefonda simge bulunamadı; önce tema uygulamasında \"Simgeleri üret\" düğmesine basın.")
        }
        val target = targetDirectory.get().asFile.apply { mkdirs() }
        target.listFiles { file -> file.name.endsWith(".png") || file.name == "appfilter.xml" }?.forEach { it.delete() }
        val namePattern = Regex("""matrix_[a-z0-9_]+\.png|appfilter\.xml""")
        pulled.listFiles { file -> namePattern.matches(file.name) }?.forEach { it.copyTo(target.resolve(it.name)) }
        logger.lifecycle("Telefondan ${target.listFiles { file -> file.name.endsWith(".png") }?.size ?: 0} simge alındı: $target")
    }
}

/**
 * icon-pack/store.tsv listesindeki uygulamaların simgelerini Play Store'dan
 * indirir, telefondaki simgelerle aynı stile çevirir ve icon-pack/store
 * klasörüne koyar. Depoya yalnız stillenmiş resim girer; indirilen özgün simge
 * build klasöründe kalır. Listeden çıkan uygulamanın resmi silinir; indirilemeyen
 * uygulamanın eski resmi kalır ve adı uyarıda yazılır.
 *
 * Play Store'a yalnız paket adı gönderilir. Mağaza simgesi tek parça kare
 * resimdir, tek renk katmanı yoktur; şekil, telefondaki üreticinin böyle
 * simgelerde yaptığı gibi baskın renkten ayrışan piksellerden alınır
 * (IconGenerator.contrastShape ile aynı hesap).
 */
abstract class PullStoreIconsTask : MatrixIconTask() {
    @get:Internal
    abstract val storeList: RegularFileProperty

    @get:Internal
    abstract val workDirectory: DirectoryProperty

    @get:Internal
    abstract val targetDirectory: DirectoryProperty

    @TaskAction
    fun pull() {
        val target = targetDirectory.get().asFile.apply { mkdirs() }
        val work = workDirectory.get().asFile.apply { mkdirs() }
        val client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(20))
            .build()
        fun fetch(url: String): ByteArray? {
            val request = HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", USER_AGENT)
                .timeout(Duration.ofSeconds(30))
                .build()
            val response = client.send(request, HttpResponse.BodyHandlers.ofByteArray())
            return response.body().takeIf { response.statusCode() == 200 }
        }
        val iconAddress = Regex("""<meta property="og:image" content="(https://play-lh\.googleusercontent\.com/[^"=]+)""")

        val wanted = mutableSetOf<String>()
        val failed = mutableListOf<String>()
        tableRows(storeList.get().asFile).forEach { columns ->
            val pkg = columns[0].split(',').first().trim()
            val edge = columns.getOrNull(2)?.trim() == "kenar"
            val name = storeDrawable(pkg)
            wanted += "$name.png"
            // Türkiye mağazasında olmayan uygulama (ör. Truecaller) ABD mağazasında aranır.
            val page = STORES.firstNotNullOfOrNull { country ->
                fetch("https://play.google.com/store/apps/details?id=$pkg&hl=en&gl=$country")
            }?.toString(Charsets.UTF_8)
            val address = page?.let { iconAddress.find(it)?.groupValues?.get(1) }
            val bytes = address?.let { fetch("$it=s$SOURCE_SIZE") }
            val icon = bytes?.let { ImageIO.read(ByteArrayInputStream(it)) }
            if (bytes == null || icon == null) {
                failed += pkg
                return@forEach
            }
            work.resolve("$pkg.png").writeBytes(bytes)
            ImageIO.write(style(storeShape(icon, edge)), "png", target.resolve("$name.png"))
            // Mağazayı art arda isteklerle yormamak için kısa bekleme.
            Thread.sleep(PAUSE_MS)
        }
        target.listFiles { file -> file.name.endsWith(".png") && file.name !in wanted }?.forEach { it.delete() }
        logger.lifecycle("Play Store'dan ${wanted.size - failed.size} simge alındı: $target")
        if (failed.isNotEmpty()) logger.warn("Play Store'da bulunamadı veya indirilemedi: ${failed.joinToString()}")
    }

    /**
     * Simgeyi telefondaki simge boyutuna küçültür, başlatıcının yuvarlak köşeli
     * şekliyle keser ve zeminden ayrışan kısmını şekil olarak verir. Zemin,
     * telefondaki üretici gibi baskın renktir; [edge] ise kenara bağlı zemindir
     * (bkz. edgeBackground). Ayrışan kısım çok küçükse simgenin dış hattı kullanılır.
     */
    private fun storeShape(icon: BufferedImage, edge: Boolean): BufferedImage {
        val glyph = (SIZE * LOGO_SCALE).toInt()
        // Yarıya inerek küçültülür; tek adımda çift doğrusal küçültme kenarları tırtıklar.
        var source = icon
        while (source.width / 2 >= glyph) source = scaled(source, source.width / 2)
        source = scaled(source, glyph)
        val masked = BufferedImage(glyph, glyph, BufferedImage.TYPE_INT_ARGB)
        masked.createGraphics().apply {
            setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            color = Color.WHITE
            fill(RoundRectangle2D.Float(0f, 0f, glyph.toFloat(), glyph.toFloat(), glyph * ICON_CORNER, glyph * ICON_CORNER))
            composite = AlphaComposite.SrcIn
            drawImage(source, 0, 0, null)
            dispose()
        }
        val pixels = masked.getRGB(0, 0, glyph, glyph, null, 0, glyph)
        val background = if (edge) {
            edgeBackground(pixels, glyph)
        } else {
            IntArray(pixels.size).apply { fill(dominantColor(pixels)) }
        }
        val shape = FloatArray(pixels.size)
        var covered = 0f
        for (i in pixels.indices) {
            val alpha = ((pixels[i] ushr 24) and 255) / 255f
            shape[i] = smoothstep(CONTRAST_LOW, CONTRAST_HIGH, colorDistance(pixels[i], background[i])) * alpha
            covered += shape[i]
        }
        if (covered / pixels.size < MIN_COVERAGE) {
            for (i in pixels.indices) shape[i] = ((pixels[i] ushr 24) and 255) / 255f
        }
        val canvas = BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB)
        val offset = (SIZE - glyph) / 2
        for (i in shape.indices) {
            val a = (shape[i] * 255f + 0.5f).toInt().coerceIn(0, 255)
            canvas.setRGB(offset + i % glyph, offset + i / glyph, (a shl 24) or 0xFFFFFF)
        }
        return canvas
    }

    private fun scaled(source: BufferedImage, size: Int): BufferedImage {
        val out = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        out.createGraphics().apply {
            setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            drawImage(source, 0, 0, size, size, null)
            dispose()
        }
        return out
    }

    /**
     * Her piksel için yerel zemin rengi. Kenardaki opak piksellerden başlayıp
     * komşusuyla rengi yakın olan pikseller zemindir; böylece renk geçişli ve
     * çok renkli zeminler de zemin sayılır, logonun keskin kenarında durulur.
     * Zemine ulaşılmayan piksele en yakın zemin pikselinin rengi verilir.
     */
    private fun edgeBackground(pixels: IntArray, size: Int): IntArray {
        val background = IntArray(pixels.size)
        val known = BooleanArray(pixels.size)
        val queue = ArrayDeque<Int>()
        fun opaque(i: Int) = ((pixels[i] ushr 24) and 255) >= 128
        fun neighbors(i: Int, action: (Int) -> Unit) {
            val x = i % size
            val y = i / size
            if (x > 0) action(i - 1)
            if (x < size - 1) action(i + 1)
            if (y > 0) action(i - size)
            if (y < size - 1) action(i + size)
        }
        for (i in pixels.indices) {
            if (!opaque(i)) continue
            val x = i % size
            val y = i / size
            var border = x == 0 || y == 0 || x == size - 1 || y == size - 1
            if (!border) neighbors(i) { if (!opaque(it)) border = true }
            if (border) {
                known[i] = true
                background[i] = pixels[i]
                queue.addLast(i)
            }
        }
        while (queue.isNotEmpty()) {
            val i = queue.removeFirst()
            neighbors(i) { j ->
                if (!known[j] && opaque(j) && colorDistance(pixels[i], pixels[j]) < EDGE_STEP) {
                    known[j] = true
                    background[j] = pixels[j]
                    queue.addLast(j)
                }
            }
        }
        for (i in pixels.indices) if (known[i]) queue.addLast(i)
        while (queue.isNotEmpty()) {
            val i = queue.removeFirst()
            neighbors(i) { j ->
                if (!known[j]) {
                    known[j] = true
                    background[j] = background[i]
                    queue.addLast(j)
                }
            }
        }
        return background
    }

    /** İki rengin RGB uzaklığı (0-441); saydamlık katılmaz. */
    private fun colorDistance(p: Int, q: Int): Float {
        val dr = (((p shr 16) and 255) - ((q shr 16) and 255)).toFloat()
        val dg = (((p shr 8) and 255) - ((q shr 8) and 255)).toFloat()
        val db = ((p and 255) - (q and 255)).toFloat()
        return Math.sqrt((dr * dr + dg * dg + db * db).toDouble()).toFloat()
    }

    /** Opak piksellerde en sık görülen renk (kanal başına 16 düzeye indirgenmiş). */
    private fun dominantColor(pixels: IntArray): Int {
        val counts = HashMap<Int, Int>()
        for (p in pixels) {
            if (((p ushr 24) and 255) < 200) continue
            val key = (((p shr 16) and 255) shr 4 shl 8) or (((p shr 8) and 255) shr 4 shl 4) or ((p and 255) shr 4)
            counts[key] = (counts[key] ?: 0) + 1
        }
        val key = counts.maxByOrNull { it.value }?.key ?: return 0
        return (((key shr 8) and 15) * 17 shl 16) or (((key shr 4) and 15) * 17 shl 8) or ((key and 15) * 17)
    }

    private fun smoothstep(low: Float, high: Float, x: Float): Float {
        val t = ((x - low) / (high - low)).coerceIn(0f, 1f)
        return t * t * (3 - 2 * t)
    }

    private companion object {
        /** Kimlik taşımayan genel bir tarayıcı adı; mağaza bilinmeyen istemciye başka sayfa verebilir. */
        const val USER_AGENT = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Safari/537.36"

        /** İndirilen simgenin kenarı; Play Store'un yüksek çözünürlüklü simgesi. */
        const val SOURCE_SIZE = 512

        /** Simgenin arandığı mağaza ülkeleri, sırayla. */
        val STORES = listOf("TR", "US")

        /** İki istek arasındaki bekleme (ms). */
        const val PAUSE_MS = 300L

        /** Kenara bağlı zeminde komşu iki pikselin en çok renk farkı (0-441). */
        const val EDGE_STEP = 24f

        /** Telefondaki üreticiyle aynı değerler (IconGenerator). */
        const val LOGO_SCALE = 0.78f
        const val CONTRAST_LOW = 40f
        const val CONTRAST_HIGH = 110f
        const val MIN_COVERAGE = 0.02f

        /** Başlatıcı şeklinin köşe çapı, simge kenarına oranla (One UI'ın yuvarlak karesine yakın). */
        const val ICON_CORNER = 0.5f
    }
}

val iconPackDirectory = layout.projectDirectory.dir("icon-pack")

tasks.register<PullIconsTask>("pullIcons") {
    description = "Telefonda üretilen simgeleri icon-pack/phone klasörüne alır."
    adb.set(androidComponents.sdkComponents.adb)
    remoteDirectory.set("/sdcard/Android/data/com.atifdag.matrixcoderain.theme/files/icons")
    workDirectory.set(layout.buildDirectory.dir("phone-icons"))
    targetDirectory.set(iconPackDirectory.dir("phone"))
    outputs.upToDateWhen { false }
}

tasks.register<PullStoreIconsTask>("pullStoreIcons") {
    description = "icon-pack/store.tsv listesindeki uygulamaların Play Store simgelerini icon-pack/store klasörüne alır."
    storeList.set(iconPackDirectory.file("store.tsv"))
    workDirectory.set(layout.buildDirectory.dir("store-icons"))
    targetDirectory.set(iconPackDirectory.dir("store"))
    outputs.upToDateWhen { false }
}

val iconPack = tasks.register<IconPackTask>("generateIconPack") {
    phoneDirectory.set(iconPackDirectory.dir("phone"))
    storeDirectory.set(iconPackDirectory.dir("store"))
    storeList.set(iconPackDirectory.file("store.tsv"))
    brandsDirectory.set(iconPackDirectory.dir("brands"))
    brandsList.set(iconPackDirectory.file("brands.tsv"))
    resDirectory.set(layout.buildDirectory.dir("generated/iconpack/res"))
    assetsDirectory.set(layout.buildDirectory.dir("generated/iconpack/assets"))
}

// Rust kitaplığı, APK'ya eklenecek yerel kitaplıklar arasına katılır. Uygulama
// simgesi launcher-res klasöründedir. Simge paketi kaynakları generateIconPack
// görevinden gelir. Ekran koruyucu
// hizmeti ve motor köprüsü ekran koruyucu uygulamasının src/dream klasöründen
// derlenir; kod tek yerde kalır, ekran koruyucu ayrıca tek başına da kurulabilir.
androidComponents {
    onVariants { variant ->
        variant.sources.jniLibs?.addGeneratedSourceDirectory(
            buildRustLibrary,
            CargoNdkTask::outputDirectory,
        )
        variant.sources.res?.addStaticSourceDirectory("launcher-res")
        variant.sources.res?.addGeneratedSourceDirectory(iconPack, IconPackTask::resDirectory)
        variant.sources.assets?.addGeneratedSourceDirectory(iconPack, IconPackTask::assetsDirectory)
        variant.sources.kotlin?.addStaticSourceDirectory("../android-screensaver/src/dream/kotlin")
    }
}

// Son APK'yı depo kökündeki build/android-theme klasörüne kopyalar.
tasks.register<Copy>("deliverApk") {
    dependsOn("assembleRelease")
    from(layout.buildDirectory.dir("outputs/apk/release")) {
        include("*.apk")
        rename { "matrixcoderain-theme.apk" }
    }
    into(repoRoot.resolve("build/android-theme"))
}
