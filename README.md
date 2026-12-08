# Matrix - Kod Yağmuru

Matrix tarzı akan karakterleri, ortada yedi parçalı bir dijital saati ve alt ortada küçük bir imzayı gösteren ekran koruyucu ve tema setleri. Ekran koruyucu Windows, macOS, Linux ve Android'de aynı görüntüyü kendi ekran koruyucu altyapısı üzerinden çizer; iPhone'da açıkken bu görüntüyü gösteren bir uygulamadır. Samsung Galaxy telefonlar için ayrıca kilit ekranında akan yağmuru, ana ekran resmini, ekran koruyucuyu ve uygulamaya özel simgeleri içeren bir tema seti vardır.

## Ne yapar, ne yapmaz

- Bilgisayar veya telefon normal kullanılırken animasyon görünmez. Yalnız işletim sistemi ekran koruyucuyu başlattığında çalışır. iPhone'da ekran koruyucu olmadığı için uygulama açıldığında çalışır. Samsung tema setinde yağmur yalnız kilit ekranında, telefon kilitliyken ve ekran açıkken akar.
- Ekran kapandığında, cihaz uyuduğunda veya ekran koruyucu durdurulduğunda çizim de durur. Uygulama ekranı uyanık tutmaz ve güç ayarlarına dokunmaz. iPhone uygulaması yalnız açıkken ekranın kararmasını engeller.
- Parola, PIN, parmak izi ve yüz tanıma işletim sisteminin işidir. Uygulama kendi kilit ekranını yapmaz, sistemin kilit ekranını değiştirmez.
- OLED ekranlarda iz bırakmaması için saat her dakika küçük bir çember üzerinde kayar; imza da yanlara ve yukarı kayar, ekranın altından taşmaz. Kayma ekran yüksekliğinin yaklaşık yüzde biridir; 1080p'de en çok 10 piksel.
- Ana ekranda sürekli akan canlı duvar kâğıdı ve iPhone kilit ekranı kapsam dışıdır.

## İndirme

Kuruluma hazır paketler depodaki `build/` klasöründedir. Depoyu GitHub'da **Code › Download ZIP** ile indirip açın ve platformunuzun klasörünü kullanın.

| Platform | Nasıl çalışır | Hazır paket |
|---|---|---|
| Windows 10/11 | Sistem ayarlarından seçilen ekran koruyucu; çoklu ekran ve küçük önizleme | [build/windows-screensaver](build/windows-screensaver): `Matrix - Kod Yağmuru.scr` |
| macOS 11 ve sonrası | Sistem Ayarları'ndan seçilen ekran koruyucu; Apple ve Intel işlemciler | [build/macos-screensaver](build/macos-screensaver): `Matrix - Kod Yağmuru.saver` |
| Ubuntu 24.04 ve 26.04 (GNOME 46–50) | GNOME eklentisi; boşta kalınca tam ekran açılır, karartma ve kilit GNOME'da kalır | [build/linux-screensaver](build/linux-screensaver): `matrixcoderain@atifdag.github.io.shell-extension.zip` |
| Ubuntu 22.04 ve Debian 12 (GNOME 42–44) | Aynı GNOME eklentisi, bu sürümler için ayrı paket | [build/linux-screensaver](build/linux-screensaver): `matrixcoderain@atifdag.github.io.gnome-42-44.shell-extension.zip` |
| Xfce gibi diğer Linux masaüstleri (Xorg) | xscreensaver'ın ekran koruyucusu; kilidi xscreensaver yönetir. Ubuntu 22.04, Debian 12 ve sonrası | [build/linux-screensaver](build/linux-screensaver): `matrixcoderain` |
| Diğer Wayland masaüstleri (ör. KDE) | Desteklenmiyor. Bu masaüstleri ekran koruyucuyu kendileri çizer. | — |
| Android 8 ve sonrası | Sistemin ekran koruyucu listesinde görünür; şarjda ve boştayken çalışır | [build/android-screensaver](build/android-screensaver): `matrixcoderain.apk` |
| Samsung Galaxy, One UI 6 (Android 14) ve sonrası | Tema seti: kilit ekranında akan yağmur, ekran koruyucu, ana ekran ve klavye resmi, uygulamaya özel simgeler ve klasör zemini; renkler ve simgeler Good Lock ile uygulanır | [build/android-theme](build/android-theme): `matrixcoderain-theme.apk` |
| iPhone (iOS 15 ve sonrası) | Ekran koruyucu değil; açıkken yağmuru ve saati gösteren uygulama. Kendi Apple hesabınızla imzalanarak kurulur. | [build/ios-screensaver](build/ios-screensaver): `matrixcoderain.ipa` |

## Windows

1. `build/windows-screensaver/Matrix - Kod Yağmuru.scr` dosyasını kalıcı bir klasöre koyun. Dosya sonradan taşınırsa Windows onu bulamaz.
2. Dosyaya sağ tıklayıp **Yükle**'yi seçin. Ekran koruyucu ayarları bu seçimle açılır.
3. Dönüşte parola istenmesi için aynı pencerede **Devam edildiğinde oturum açma ekranını göster** seçeneğini işaretleyin.

Ayarlara daha sonra **Ayarlar › Kişiselleştirme › Kilit ekranı › Ekran koruyucu** yolundan ulaşılır. Win+L ile açılan kilit ekranı Windows'a aittir ve değişmez.

Birden çok ekranda yalnız biri kapatılırsa o ekranda da çizim sürer; bütün ekranlar kapanınca çizim durur.

Kaldırmak için ekran koruyucu ayarlarında **(Yok)** ya da başka bir ekran koruyucu seçilir, ardından `.scr` dosyası silinir.

## macOS

`build/macos-screensaver/Matrix - Kod Yağmuru.saver` paketine çift tıklayın; macOS kurmayı önerir. Ardından **Sistem Ayarları › Ekran Koruyucu** bölümünden seçin. Yeni macOS sürümlerinde bu bölüm **Sistem Ayarları › Duvar Kâğıdı › Ekran Koruyucu…** altındadır; orada **Özel** işaretlenip **Matrix - Kod Yağmuru** seçilir.

Ekran koruyucunun başlama süresi, **Sistem Ayarları › Kilitli Ekran** bölümündeki ekranı kapatma süresinden kısa olmalıdır; aksi halde ekran, ekran koruyucu başlamadan kararır. Dönüşte parola istenmesi de aynı bölümden ayarlanır.

Paketi güncellemeden önce Sistem Ayarları'nı kapatın. Açıkken güncellenirse önizleme, Sistem Ayarları yeniden açılana kadar görünmez.

Hazır paket Apple geliştirici imzası taşımaz. Başka bir Mac'te macOS paketi açarken uyarı verebilir veya açmayı reddedebilir.

Kaldırmak için Sistem Ayarları kapatılır ve `Matrix - Kod Yağmuru.saver` paketi silinir. Paket yalnız sizin için kurulduysa `~/Library/Screen Savers/`, bütün kullanıcılar için kurulduysa `/Library/Screen Savers/` klasöründedir.

## Ubuntu ve GNOME

GNOME masaüstünde ekran koruyucu bir GNOME eklentisidir. Bilgisayar ayarlanan süre kadar boşta kalınca Matrix her ekranda tam ekran açılır; bir tuş, tıklama veya fare hareketiyle kapanır. Ekranı karartma, kilit ve parola GNOME'da kalır: GNOME ekranı karartmaya veya kilitlemeye başlayınca Matrix kapanır. Video izlerken olduğu gibi bir uygulama boşta kalmayı engelliyorsa Matrix açılmaz.

Eklenti, giriş ekranında seçilen oturum ne olursa olsun çalışır (ör. **Ubuntu** veya **Ubuntu on Xorg**). Xorg oturumunda Matrix açıkken Alt+Tab listesinde görünür.

GNOME sürümüne göre iki paket vardır. GNOME sürümü **Ayarlar** uygulamasının **Hakkında** bölümünde ya da `gnome-shell --version` komutuyla görülür:

| GNOME | Örnek sistem | Paket |
|---|---|---|
| 46–50 | Ubuntu 24.04, Ubuntu 26.04, Debian 13 | `matrixcoderain@atifdag.github.io.shell-extension.zip` |
| 42–44 | Ubuntu 22.04, Debian 12 | `matrixcoderain@atifdag.github.io.gnome-42-44.shell-extension.zip` |

GNOME 45 ve GNOME 41 ile öncesi desteklenmez.

1. Sisteminize uyan paketi kurun (örnekte Ubuntu 24.04 ve 26.04 paketi):

   ```bash
   gnome-extensions install --force build/linux-screensaver/matrixcoderain@atifdag.github.io.shell-extension.zip
   ```

2. Oturumu kapatıp yeniden açın. GNOME yeni eklentileri ancak oturum açılırken yükler.
3. **Eklentiler** uygulamasında **Matrix - Kod Yağmuru**'nu açın ya da şu komutu çalıştırın:

   ```bash
   gnome-extensions enable matrixcoderain@atifdag.github.io
   ```

4. Eklentinin ayarlarından **Başlama süresi**ni seçin (varsayılan 2 dakika). Bu süre **Ayarlar › Güç** bölümündeki ekranı karartma süresinden kısa olmalıdır; aksi halde GNOME ekranı Matrix başlamadan karartır.

Kaldırmak için **Eklentiler** uygulamasından kaldırılır ya da `gnome-extensions uninstall matrixcoderain@atifdag.github.io` çalıştırılır.

## Diğer Linux masaüstleri (xscreensaver)

Matrix, xscreensaver'ın ekran koruyucularından biri olarak çalışır. Kilit ekranı ve parola xscreensaver'dadır; Matrix kapanırsa veya hata verirse kilit açılmaz.

Bu yol Xfce gibi masaüstleri içindir; GNOME'da yukarıdaki eklenti kullanılır. Ubuntu 22.04, Debian 12 veya daha yeni bir sistem, Xorg oturumu ve xscreensaver 6 gerekir; Wayland oturumlarında xscreensaver ekranı kilitleyemez. Masaüstünün kendi ekran koruyucusu (ör. xfce4-screensaver, light-locker) kapatılmalıdır. Debian ve Ubuntu'da xscreensaver şöyle kurulur:

```bash
sudo apt-get install xscreensaver
```

1. Programı komut yolundaki bir klasöre kopyalayın. `~/.local/bin` klasörü yeni oluşturulduysa komut yoluna girmesi için oturumu kapatıp açın.

   ```bash
   install -D -m 755 build/linux-screensaver/matrixcoderain ~/.local/bin/matrixcoderain
   ```

2. `xscreensaver-settings`'i açın, herhangi bir ayarı (ör. **Blank After**) değiştirip pencereyi kapatın. Ayar dosyası `~/.xscreensaver` ancak bu ilk değişiklikte oluşur.
3. `~/.xscreensaver` dosyasında `programs:` satırının hemen altına şu satırı ekleyin:

   ```text
   "Matrix - Kod Yağmuru"  matrixcoderain -root  \n\
   ```

4. `xscreensaver-settings`'i yeniden açın. **Mode** listesinden **Only One Screen Saver**'ı, altındaki listeden **Matrix - Kod Yağmuru**'nu seçin; sağdaki önizlemede yağmur görünür. Dönüşte parola istenmesi için **Lock Screen After** işaretlenir.

`xscreensaver-command -activate` ekran koruyucuyu hemen başlatır, `xscreensaver-command -lock` ekranı kilitler. Birden çok ekranda her ekranda ayrı yağmur çizilir.

Matrix yalnız xscreensaver içinden çalışır; masaüstü arka planı olarak kullanılamaz.

Kaldırmak için `~/.xscreensaver` dosyasına eklenen satır silinir ve program kaldırılır:

```bash
rm ~/.local/bin/matrixcoderain
```

## Android

`build/android-screensaver/matrixcoderain.apk` dosyasını telefona aktarıp açın; Android, bilinmeyen kaynaktan kurulum için bir kez izin ister. Bilgisayardan kurmak için:

```bash
adb install -r build/android-screensaver/matrixcoderain.apk
```

Samsung Galaxy cihazlarda **Ayarlar › Ekran › Ekran koruyucu** bölümünden **Matrix - Kod Yağmuru** seçilir. Aynı sayfadaki önizleme ile hemen denenebilir. Uygulama simgesi bu ayar sayfasını açan küçük bir bilgi ekranı gösterir.

Android ekran koruyucuyu yalnız telefon şarj olurken başlatır; ekran zaman aşımı dolunca açılır. Pildeyken ekran koruyucu açılmaz; ekran kapanır ya da her zaman açık ekran görünür.

Pili ve ısınmayı azaltmak için Android'de görüntü biraz daha düşük çözünürlükte ve daha az akıcı çizilir.

Kaldırmak için **Ayarlar › Uygulamalar** bölümünden **Matrix - Kod Yağmuru** kaldırılır ya da bilgisayardan şu komut çalıştırılır:

```bash
adb uninstall com.atifdag.matrixcoderain
```

## Samsung tema seti

Galaxy telefonlar için ayrı bir uygulamadır. Android ekran koruyucusu bu uygulamanın içinde de vardır; tema kuruluysa ayrı ekran koruyucu uygulaması gerekmez. İkisi birlikte kurulursa ekran koruyucu listesinde iki ad görünür: **Matrix - Ekran Koruyucu** (tema) ve **Matrix - Kod Yağmuru** (ayrı uygulama). Set şunlardan oluşur:

- **Kilit ekranı:** Kod yağmuru telefon kilitliyken ve ekran açıkken akar. Saati sistem gösterir; yağmurun üstüne ikinci bir saat çizilmez. Kilit açılınca yağmur durur. Her zaman açık ekranda (AOD) sistem, kilit ekranının son karesini durgun gösterir.
- **Ana ekran:** Kısık, durgun bir yağmur resmi; simgeler ve yazılar okunur kalır.
- **Ekran koruyucu:** Android ekran koruyucusunun aynısı; telefon şarjdayken ve boşta kaldığında saat ve imzayla tam ekran yağmur akar.
- **Simgeler ve klasörler:** Yaygın uygulamaların simgeleri kendi şekliyle, saydam zeminde Matrix yeşili olarak çizilmiştir; arkadaki yağmuru duvar kâğıdı verir. Pakette klasörler için koyu yeşil bir zemin resmi de vardır.
- **Renkler, klavye, hızlı panel ve ses paneli:** Good Lock'un Theme Park modülüyle ana ekran resminden ve Matrix yeşilinden ayarlanır. Samsung bu parçaları yalnız kendi araçlarıyla kurar; tema uygulaması bunları kendisi uygulayamaz. Bu yüzden ayarlar aşağıda renk kodlarıyla adım adım yazılıdır.

**Gerekenler:** One UI 6 (Android 14) veya sonrası. Simgeler, renkler, klavye ve paneller için Galaxy Store'dan **Good Lock** ve içinden **Theme Park** modülü.

### 1. Uygulamayı kurun

`build/android-theme/matrixcoderain-theme.apk` dosyasını telefona aktarıp açın ya da bilgisayardan kurun:

```bash
adb install -r build/android-theme/matrixcoderain-theme.apk
```

Uygulama listesinde **Matrix Tema** görünür. Adımlar bu uygulamanın ekranındadır; sırayla uygulanır.

### 2. Ana ekran, kilit ekranı ve ekran koruyucu

1. **Ana ekrana kur:** Kısık yağmur resmi ana ekrana kurulur ve galeride **Matrix** albümüne (`Pictures/Matrix` klasörü) `matrix-ana-ekran.png` olarak kaydedilir.
2. **Kilit ekranına kur:** Açılan duvar kâğıdı ekranında **Kilit ekranı** seçilir. Ana ekran da seçilirse yağmur ana ekranda akmaz; kilit açılınca son kare kısılmış olarak kalır.
3. **Ekran koruyucu ayarlarını aç:** Listeden **Matrix - Ekran Koruyucu** seçilir. Aynı sayfadaki önizleme ile hemen denenebilir.

Tema uygulaması güncellenince sistem kilit ekranındaki canlı duvar kâğıdını kaldırır; güncellemeden sonra **Kilit ekranına kur** yinelenir.

### 3. Simgeler

Simgeler tema uygulamasının içindedir; ayrı paket veya bilgisayar gerekmez.

1. **Good Lock › Theme Park › Icon** bölümünde yeni bir simge seti oluşturulur; **Iconpack** listesinin üçüncü taraf paketlerinden **Matrix Tema** seçilir.
2. Set kaydedilip uygulanır.

Setin uygulama listesinde (düzenleme ekranındaki uygulama düğmesi) **Folder** ögesi de vardır; ona paketteki yeşil klasör resmi (`matrix_folder`) seçilebilir.

Pakette üç tür simge vardır:

- geliştiricinin telefonunda üretilmiş simgeler,
- Simple Icons'ta logosu olmayan yaygın uygulamaların (Türk bankaları, ödeme, alışveriş ve yayın uygulamaları; Microsoft, Amazon, Adobe gibi markalar) Play Store simgelerinden çizilmiş simgeler,
- yaklaşık 350 yaygın uygulama için [Simple Icons](https://simpleicons.org) marka logoları.

Hepsi aynı biçimde çizilir. Theme Park simgeyi önce etkinlik adıyla, bulamazsa paket adıyla eşler; telefonda olmayan uygulamalar paket adıyla gelir. Markalar sahiplerinindir; logolar yalnız uygulamayı tanıtmak için kullanılır. Pakette olmayan bir uygulama kendi simgesiyle kalır.

Uygulama kendi başlatıcı girişini kapatmışsa (ör. Microsoft SwiftKey) Theme Park onu listelemez; çekmecede kendi simgesiyle kalır.

Theme Park simgeleri setin kaydedildiği anda kopyalar ve uygulanmış seti üzerine kaydetmez. Yeni bir uygulama kurulunca veya tema uygulaması güncellenince yeni adla yeni bir set oluşturulup uygulanır.

### 4. Renkler, klavye ve paneller

Theme Park her parçanın açık ve koyu mod için ayrı sürümünü tutar. Aşağıdaki adımlar koyu mod sürümünü ayarlar; bu yüzden telefonda koyu mod açık olmalıdır (**Ayarlar › Ekran › Koyu**). Açık modda renkler, klavye ve paneller Theme Park'ın varsayılanlarıyla görünür.

1. **Theme Park › Theme** bölümünde yeni tema oluşturulur. Resim olarak **Gallery › Albümler › Matrix** içinden `matrix-ana-ekran.png` seçilir ve **Next**'e basılır. Ana renk olarak yeşil seçilir, üstteki güneş düğmesiyle koyu moda geçilir. Kalem düğmesinde **On background** Matrix yeşili `#00FF46`, **On surface** açık yeşil `#D2FFD2` yapılır. Tema kaydedilip uygulanır.
2. Uygulamadaki **Klavye resmini kaydet** düğmesi `matrix-klavye.png` dosyasını galeriye kaydeder. **Theme Park › Keyboard** bölümünde yeni klavye oluşturulur, güneş düğmesiyle koyu moda geçilir. Klavyenin sağındaki resim düğmesiyle **Galeri › Albümler › Matrix** içinden `matrix-klavye.png` arka plan yapılır. Soldaki büyük renk dairesiyle ana renk Matrix yeşili `#00FF46` yapılır. Klavyenin üstündeki kesikli daireler parça parça renk verir: tuş yazıları ve araç çubuğu simgeleri `#00FF46`, tuşlar yarı saydam siyah `CC000000` (yağmur tuşların arkasından görünür). Klavye kaydedilip uygulanır.
3. **Theme Park › Quick panel** bölümünde yeni panel oluşturulur, güneş düğmesiyle koyu moda geçilir. Alttaki büyük renk dairesi siyah `000000` yapılır ve yanındaki önerilerden ikincisi (siyah) seçilir. Panelin üstündeki kesikli daireler: açık düğmenin simgesi `#00FF46`, kapalı düğmelerin simgeleri koyu yeşil `#00B034`, düğme kutuları koyu yeşil `#00331A`, panelin zemini yarı saydam koyu yeşil `CC0A1A0D`. Üstteki sayfa düğmesiyle ikinci sayfaya (bildirimler) geçilir: bildirim yazıları `#00FF46`, uygulama simgesinin zemini açık yeşil `#D2FFD2`. Panel kaydedilip uygulanır.
4. **Theme Park › Volume panel** bölümünde yeni panel oluşturulur, koyu moda geçilir ve büyük renk dairesi `000000` yapılır. Kesikli daireler: başlık ve etkin ses çıkışının simgesi `#00FF46`, çubukların dolgusu koyu yeşil `#006622`, çubukların zemini yarı saydam koyu yeşil `80002A0E`, çubuklardaki simgeler açık yeşil `#D2FFD2`. Panel kaydedilip uygulanır.

Hızlı panel ve ses paneli duvar kâğıtlarına ve simgelere dokunmaz. Theme Park teması uygulanınca ana ekran ve kilit ekranı duvar kâğıtları temanın resmiyle değişir, kilit ekranındaki yağmur durur ve simgeler Samsung'un simgelerine döner. Bu yüzden tema uygulandıktan sonra:

1. **Theme Park › Icon** bölümünde Matrix simge seti açılıp yeniden uygulanır.
2. 2. bölümdeki **Ana ekrana kur** ve **Kilit ekranına kur** yinelenir.

### Kaldırma

Önce Theme Park'ta Samsung'un varsayılan teması, simgeleri, klavyesi ve panelleri seçilir, duvar kâğıdı değiştirilir. Sonra **Ayarlar › Uygulamalar** bölümünden **Matrix Tema** kaldırılır ya da bilgisayardan:

```bash
adb uninstall com.atifdag.matrixcoderain.theme
```

## iPhone

iOS, uygulamaların ekran koruyucu olmasına ve kilit ekranında çizim yapmasına izin vermez. Bu yüzden iPhone'da Matrix - Kod Yağmuru, açıkken yağmuru ve saati tam ekran gösteren bir uygulamadır; açık kaldığı sürece ekran kararmaz. Ana ekrana dönünce veya telefon kilitlenince çizim durur. Şarjdayken masada saat olarak kullanılabilir.

iPhone, Android'deki gibi dosyayı açarak kurmaya izin vermez; her uygulama bir Apple hesabıyla imzalanmalıdır. `build/ios-screensaver/matrixcoderain.ipa` imzasızdır ve sizin Apple hesabınızla imzalayan bir araçla kurulur. Ücretsiz bir Apple hesabı yeter; Mac gerekmez.

1. Bilgisayara [Sideloadly](https://sideloadly.io) veya [AltStore](https://altstore.io) kurun. İkisi de Windows'ta ve macOS'ta çalışır.
2. iPhone'u kabloyla bilgisayara bağlayın. `matrixcoderain.ipa` dosyasını araca verin ve Apple hesabınızla giriş yapın; araç uygulamayı imzalayıp telefona kurar.
3. iPhone'da **Ayarlar › Gizlilik ve Güvenlik › Geliştirici Modu**'nu açın; telefon yeniden başlar.
4. **Ayarlar › Genel › VPN ve Aygıt Yönetimi** bölümünde kendi Apple hesabınızı seçip **Güven**'e dokunun.
5. Ana ekrandaki **Kod Yağmuru** uygulamasını açın.

Ücretsiz Apple hesabıyla yapılan kurulum 7 gün geçerlidir; süre dolunca aynı yolla yeniden kurulur. AltStore bu yenilemeyi bilgisayar aynı ağdayken kendisi yapabilir. Ücretli Apple geliştirici hesabıyla süre bir yıldır. Uygulamanın simgesi yoktur; ana ekranda boş bir simgeyle görünür.

Kaldırmak için ana ekranda simgeye basılı tutup **Uygulamayı Sil**'e dokunulur.

## Lisans

Projenin lisansı GPL-3.0 veya sonrasıdır; metin [LICENSE](LICENSE) dosyasındadır. Programın içindeki üçüncü taraf parçaların lisansları [licenses](licenses) klasöründedir:

| Dosya | Parça |
|---|---|
| `NotoSansJP-LICENSE.txt` | Yağmur yazı tipi; Noto Sans JP'den türetilmiştir (SIL Open Font License 1.1) |
| `SourceSans3-LICENSE.txt` | İmza yazı tipi; Source Sans 3'ten türetilmiştir (SIL Open Font License 1.1) |
| `RustCrates-LICENSE.txt` | Programın içindeki açık kaynak kitaplıklar |
| `Kotlin-LICENSE.txt` | Android uygulamasının içindeki açık kaynak kitaplık (Apache 2.0) |
