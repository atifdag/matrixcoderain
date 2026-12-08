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
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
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
 * Simge paketinin kaynaklarını üretir. İki kaynaktan beslenir:
 *
 * - icon-pack/phone: tema uygulamasının bir telefonda ürettiği simgeler (PNG) ve
 *   bileşenleri resimlere eşleyen appfilter.xml. Bkz. pullIcons.
 * - icon-pack/brands.tsv ve icon-pack/brands: Simple Icons marka simgeleri (CC0).
 *   Her marka burada telefon simgeleriyle aynı biçimde çizilir: saydam zemin,
 *   koyu gölge, yeşil parıltı ve yeşil şekil. Theme Park simgeyi bulamazsa paket
 *   adıyla eşler; markalar bu yüzden paket adıyla listelenir.
 *
 * Bir paketin telefonda üretilmiş simgesi varsa marka simgesi o paket için
 * kullanılmaz. Ayrıca bütün klasörlerin zemini olarak seçilebilen bir klasör resmi
 * (matrix_folder) çizilir.
 *
 * Çıktı: drawable-nodpi altında resimler, xml altında appfilter.xml ve
 * drawable.xml, assets altında appfilter.xml ve kaynak ayıklamanın resimleri
 * silmemesi için raw/matrix_icon_pack_keep.xml.
 */
abstract class IconPackTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val phoneDirectory: DirectoryProperty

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
        val covered = mutableSetOf<String>()
        val phoneFilter = phone.resolve("appfilter.xml").takeIf { it.isFile }?.readText().orEmpty()
        Regex("""<item component="ComponentInfo\{([^/"]+)/([^}"]+)\}" drawable="(matrix_[a-z0-9_]+)" />""")
            .findAll(phoneFilter)
            .forEach { match ->
                val (pkg, cls, name) = match.destructured
                val picture = phone.resolve("$name.png")
                if (pkg.startsWith("org.chromium.webapk.") || !picture.isFile) return@forEach
                if (!drawables.resolve("$name.png").exists()) picture.copyTo(drawables.resolve("$name.png"))
                entries += "$pkg/$cls" to name
                covered += pkg
            }
        val phoneCount = entries.size

        // Marka simgeleri: telefonda simgesi olmayan paketler için.
        var brandCount = 0
        brandsList.get().asFile.readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .forEach { line ->
                val columns = line.split('\t')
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
        logger.lifecycle("Simge paketi: $phoneCount telefon simgesi, $brandCount marka, ${entries.size} eşleme.")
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

    /**
     * Şekli telefondaki simge üreticisiyle (IconGenerator) aynı biçimde boyar:
     * koyu gölge, yeşil parıltı ve üstte yeşil şekil. Bulanıklık, Android'in
     * BlurMaskFilter yarıçapından aynı yoğunluk sapmasıyla hesaplanır.
     */
    private fun style(shape: BufferedImage): BufferedImage {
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

    /** Önceden çarpılmış rengi ARGB tamsayıya çevirir. */
    private fun argb(a: Float, r: Float, g: Float, b: Float): Int {
        if (a <= 0f) return 0
        fun channel(v: Float) = (v / a * 255f + 0.5f).toInt().coerceIn(0, 255)
        return ((a * 255f + 0.5f).toInt().coerceIn(0, 255) shl 24) or (channel(r) shl 16) or (channel(g) shl 8) or channel(b)
    }

    /** Android'in bulanıklık yarıçapını Gauss sapmasına çevirir (Skia ile aynı). */
    private fun sigma(radius: Float) = radius * 0.57735f + 0.5f

    /** Üç kutu bulanıklığıyla Gauss bulanıklığına yaklaşır; yatay ve dikey uygulanır. */
    private fun blur(source: FloatArray, sigma: Float): FloatArray {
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

    private companion object {
        /** Simge resminin kenarı; telefondaki üreticiyle (IconGenerator) aynı. */
        const val SIZE = 256

        /** Marka şeklinin uzun kenarı; telefon simgelerindeki ortanca logo boyutu. */
        const val BRAND_SCALE = 0.58f

        /** Gölge ve parıltı; telefondaki üreticiyle aynı değerler. */
        const val SHADOW_ALPHA = 230 / 255f
        const val SHADOW_RADIUS = 0.06f
        const val GLOW_ALPHA = 170 / 255f
        const val GLOW_RADIUS = 0.03f

        /** Matrix yeşili #00FF46. */
        const val GREEN_R = 0f
        const val GREEN_G = 1f
        const val GREEN_B = 70 / 255f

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

val iconPackDirectory = layout.projectDirectory.dir("icon-pack")

tasks.register<PullIconsTask>("pullIcons") {
    description = "Telefonda üretilen simgeleri icon-pack/phone klasörüne alır."
    adb.set(androidComponents.sdkComponents.adb)
    remoteDirectory.set("/sdcard/Android/data/com.atifdag.matrixcoderain.theme/files/icons")
    workDirectory.set(layout.buildDirectory.dir("phone-icons"))
    targetDirectory.set(iconPackDirectory.dir("phone"))
    outputs.upToDateWhen { false }
}

val iconPack = tasks.register<IconPackTask>("generateIconPack") {
    phoneDirectory.set(iconPackDirectory.dir("phone"))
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
