# PanelX — geliştirici rehberi

*Mac’in kumandası, masandaki tablette.* Tanıtım ve kurulum için [README](../README.tr.md), kullanım için [kılavuz](guide/tr.md).

PanelX (0.18.0’a kadar Kumanda, geliştirme adıyla Yerel Panel), eski bir Android tableti aynı ağdaki bilgisayarlar için dokunmatik kontrol ve video paneline dönüştüren proje. İlk test cihazı Android 13 / LineageOS çalıştıran Samsung Galaxy Tab S 10.5 LTE (SM‑T805).

## Proje yapısı

| Klasör | Planlanan bileşen |
| --- | --- |
| `agent/` | macOS, Windows ve Linux ajanı. Cihaz keşfi, eşleştirme ve platforma göre modül desteği. |
| `android/` | Android APK. Eşleştirilmiş bilgisayarlar arasında geçiş, tam ekran panel ve video oynatma. |
| `gui/` | Yerel yönetim arayüzü. Bilgisayarlar, eşleşmeler, modüller ve panel düzeni. |

## Yerel bağlantı

- Wi-Fi bağlantısında bilgisayarları mDNS/DNS-SD ile bulma. Eşleşmeyi IP adresi yerine kalıcı ajan kimliğiyle saklama.
- USB üzerinden isteğe bağlı bağlantı. Yerel ağda keşif çalışmıyorsa elle adres girme.
- Her bilgisayar için ayrı, iptal edilebilir eşleşme. Yönetim arayüzünü varsayılan olarak ilgili bilgisayarın yerel erişimine açma.
- Çalışma sırasında internet bağlantısı gerektirmeme. Arayüz dosyalarını, yazı tiplerini ve simgeleri yerel paketleme. Harici entegrasyon ve güncelleme kontrolü ancak kullanıcı etkinleştirirse ağ isteği yapabilir.

## Modül hedefleri

| Alan | Hedef |
| --- | --- |
| Sistem | İşlemci, bellek, depolama, GPU ve ağ ölçümleri. Kartlar yalnızca ajanın desteklediği işlevleri sunar. |
| Masaüstü ve medya | Ses, oynat/duraklat, uygulama kısayolları ve izin verilen yerel otomasyonlar. |
| Masa paneli | Saat, notlar, kontrol listesi, sayaç ve Pomodoro. |
| Geliştirici ve otomasyon | Yerel kodlama oturumu durumu, yerel webhook verileri ve isteğe bağlı yerel Home Assistant bağlantısı. |
| Video | Tabletteki dosyaları ve eşleşmiş bilgisayarın seçili klasöründeki videoları oynatma. |

## Kaynaklar ve lisanslar

Proje MIT lisanslıdır ([LICENSE](../LICENSE)). Uygulamalarla birlikte dağıtılan üçüncü taraf bileşenler ve lisansları:

| Bileşen | Nerede | Lisans |
| --- | --- | --- |
| CPython 3.12 ([python-build-standalone](https://github.com/astral-sh/python-build-standalone) derlemesi) | PanelX.app | PSF-2.0 (derleme: MPL-2.0) |
| cryptography, cffi, pycparser | PanelX.app | Apache-2.0 veya BSD-3-Clause, MIT-0, BSD-3-Clause |
| ifaddr, psutil, qrcode, zeroconf, pip | PanelX.app | MIT, BSD-3-Clause, BSD-3-Clause, LGPL-2.1-or-later, MIT |
| [ZXing core](https://github.com/zxing/zxing) 3.5.3 | PanelX.apk | Apache-2.0 |

Sürümler ve kaynak adresleriyle tam liste [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md) dosyasında. Yeni bir bağımlılık eklendiğinde bu tabloyu ve o dosyayı güncelle.

## Yönetim prototipini çalıştır

Depo kökünde Python 3.9 veya üzeri ile `python3 agent/server.py` komutunu çalıştır. Yönetim ekranı [127.0.0.1:8766](http://127.0.0.1:8766) adresinde açılır. Buradan iki dakika geçerli tek kullanımlık eşleşme kodu üretebilir ve cihazların erişimini kaldırabilirsin. Yönetim ve USB bağlantıları ayrı portlarda geri döngü adresinde çalışır. Fiziksel tablette geliştirme bağlantısı için `adb reverse tcp:8767 tcp:8767` kullan.

Ajan kimliği ve eşleşmeler kullanıcı dizinindeki `.yerel-panel/agent.json` dosyasında tutulur. Ayrı bir deneme profili için `--state` ile bir dosya yolu ver. Erişim belirteçlerinin sunucuda yalnızca özetleri saklanır.

## Android geliştirme APK’sı

`android/build.sh` için JDK, Android 35 platformu, Build Tools 35 ve [ZXing Core 3.5.3](https://repo.maven.apache.org/maven2/com/google/zxing/core/3.5.3/core-3.5.3.jar) gerekir. JDK dizinini `JAVA_HOME`, platformun `android.jar` dosyasını `ANDROID_JAR` ve derleme araçları dizinini `ANDROID_BUILD_TOOLS`, ZXing dosyasını `ZXING_JAR` ile belirt. Komut debug imzalı `android/build/Yerel-Panel.apk` dosyasını üretir.

Tableti bağla, `adb reverse tcp:8767 tcp:8767` komutunu çalıştır ve yönetim ekranında bir kod üret. Android uygulamasında sağ alttaki ayar düğmesiyle **Ayarlar › Bilgisayarlar** bölümünü aç ve kodu girerek ajanı kaydet. Video widget’ındaki **Tabletten seç** düğmesi Android’in dosya seçicisinden video açar. İlk eşleştirme USB koduyla veya Wi-Fi anahtarıyla yapılabilir.

### Diller

Tablet, yönetim ekranı ve Mac uygulaması Türkçe, İngilizce, Almanca, Fransızca ve İspanyolca çalışır. Tablette **Ayarlar › Dil**, yönetim ekranında kenar çubuğundaki seçici dili değiştirir; varsayılan cihazın dilidir, desteklenmeyen dillerde İngilizce kullanılır. Çeviriler `packaging/i18n/*.tsv` dosyalarında satır başına Türkçe kaynak ve dört karşılık olarak durur. `python3 packaging/i18n/build.py` bunları `gui/i18n/*.json` dosyalarına yazar, `python3 packaging/i18n/extract.py` çevrilmemiş metinleri sayar. Yeni bir dil için TSV’lere bir sütun ve `build.py`, `L.java` ile `app.js` içindeki dil listelerine kodu ekle.

### Mac uygulaması

`packaging/macos/build.sh` komutu `dist/PanelX-<sürüm>.dmg` (ve aynı içerikte bir `.zip`) üretir: **PanelX.app**, tablet APK’sı (`PanelX.apk`), `KURULUM.md` ve **PanelX Kaldır.command**. Uygulama kendi Python’unu taşır (python-build-standalone CPython 3.12, Apple Silicon ve Intel, ajanın paketleriyle birlikte); Mac’te Python, Xcode veya internet gerekmez. `packaging/macos/prepare_runtime.sh` bu çalışma ortamlarını indirir, SHA256 ile doğrular ve paketleri kurar; derleme bunu kendisi çağırır, önbellek `build/python-runtime` (ya da `KUMANDA_RUNTIME_CACHE`). Arka plan servisi Python’u uygulamanın içindeki **PanelX Agent** yardımcısı üzerinden başlatır; macOS izinleri ve Giriş Öğeleri bu yüzden **PanelX** adıyla görünür, yardımcının imzası sürümden sürüme değişmediği için verilen izinler güncellemelerde korunur. Uygulama ilk açılışta ajanı ve Python’u `~/Library/Application Support/PanelX` altına kurar, ajanı bir LaunchAgent olarak arka planda ve her girişte çalıştırır, yönetim ekranını izin sihirbazıyla açar. Sonraki açılışlarda yalnızca yönetim ekranını açar; paket daha yeni bir sürüm taşıyorsa önce kodu yeniler. Kimlik, TLS sertifikası ve eşleşmeler `~/.yerel-panel` içinde kaldığı için güncellemede tabletler yeniden eşleştirilmez. Elle çalıştırılmış bir ajanın kimliğini bu konuma taşımak için `python agent/migrate.py --state ESKİ.json --cert cert.pem --key key.pem` kullan; hedefte kimlik varsa hiçbir şeyin üzerine yazmaz.

Yönetim ekranındaki **Kurulum** bölümü Erişilebilirlik ve Otomasyon (System Events) izinlerini sırayla ister, izin verildiğini algılayınca kendiliğinden eşleştirme adımına geçer. Yerel Ağ izni tablet Wi-Fi ile ilk bağlandığında doğrulanır. Bölüm `#kurulum` adresiyle yeniden açılır.

### Sürümler ve otomatik güncelleme

Tek sürüm numarası kökteki `VERSION` dosyasıdır (`major.minor.patch`); APK’nın `versionCode` değeri ondan türetilir. `VERSION` yükseltilip `v<sürüm>` etiketi gönderildiğinde `.github/workflows/release.yml` APK’yı sürüm anahtarıyla imzalar, DMG’yi derler, `packaging/release/make_manifest.py` ile `kumanda-update.json` dosyasını ve Ed25519 imzasını (`.sig`) üretir, hepsini GitHub Release olarak yayımlar.

Kurulu Mac uygulaması (`agent/updater.py`) en son sürümü GitHub API’sinden okur, bildirimi `PUBLIC_KEY` ile doğrular, adı geçen DMG ve APK’yı SHA256 ile denetleyerek indirir; Mac güncellemesini kendisi kurar (`.app` yerinde değiştirilir, servis yeni sürümle yeniden başlar). Tablet internete çıkmaz: APK’yı eşleştiği Mac’ten (`/v1/update/apk`) alır, özeti yeniden denetler ve Android’in kurulum onayına verir. Yalnızca GitHub’a, genel bir kullanıcı ajanıyla ve bu bilgisayarla ilgili veri göndermeden bağlanılır. Denetleme ve kurma yönetim ekranındaki **Güncellemeler** bölümünden kapatılabilir; başka bir depoyu izlemek için `KUMANDA_UPDATE_REPOSITORY=sahip/depo`.

Depo ayarlarında **Secrets and variables › Actions** altında şu sırlar gerekir:

| Sır | Değer |
| --- | --- |
| `KUMANDA_KEYSTORE_BASE64` | Android sürüm anahtar deposu (PKCS12, takma ad `kumanda`): `base64 -i kumanda-release.jks` |
| `KUMANDA_KEYSTORE_PASSWORD` | Anahtar deposunun parolası |
| `KUMANDA_UPDATE_KEY` | Güncelleme bildirimini imzalayan Ed25519 özel anahtarı (PEM dosyasının tamamı) |

Anahtarlar depoya girmez. Güncelleme anahtarı değişirse `agent/updater.py` içindeki `PUBLIC_KEY` da değişmeli; eski sürümler yeni anahtarla imzalanmış bildirimleri kabul etmez. APK sürüm anahtarı değişirse tabletler uygulamayı bir kez kaldırıp yeniden kurmalıdır. Mac yardımcısının (`packaging/macos/helper/`) derlenmiş hâli depoda durur, böylece imza özeti ve verilmiş macOS izinleri sürümler arasında korunur; `KUMANDA_REBUILD_HELPER=1` onu yeniden derler.

### macOS, Windows ve Linux kurulumu

Python 3.9 veya üzeriyle proje kökünde bir kez `python agent/setup.py` çalıştır. macOS ve Linux’ta komut adın `python3` olabilir. Kurulum yalıtılmış `.venv` dizinini hazırlar ve işletim sistemine uygun başlatma komutunu yazdırır.

| Sistem | Wi-Fi ajanını başlat |
| --- | --- |
| macOS ve Linux | `.venv/bin/python agent/server.py --wifi` |
| Windows PowerShell | `.\.venv\Scripts\python.exe agent/server.py --wifi` |

`--wifi` ilk açılışta ajan verisinin yanına bir TLS kimliği oluşturur ve sonraki açılışlarda aynı sertifikayı kullanır. Hazır sertifikan varsa `--cert` ve `--key` kullanabilirsin. Mevcut eşleşmeleri korumak için kullandıkları sertifikayı ve ajan veri dosyasını aynı tut. TLS dosyası özel anahtar içerir.

Kurulum paketleri bir kez edinir. Hazır wheel diziniyle çevrimdışı kurulum için `python agent/setup.py --wheels /paket/dizini` kullan. Yalnızca USB kullanacaksan `--usb-only` ile kur ve ajanı `--wifi` olmadan başlat.

Yönetim ekranından **Kod oluştur** seç. USB üzerinden sekiz haneli kodu yazabilirsin. Kablo kullanmadan eşleştirmek için tablette **Ayarlar › Bilgisayarlar › QR kodunu tara** seçeneğini aç, yönetimdeki QR kodunu okut ve **Eşleştir** düğmesine dokun. Kamerayı kullanamıyorsan aynı ekrandaki **Wi-Fi eşleştirme anahtarını** tablet uygulamasındaki alana yapıştır. QR kodu ajan üzerinde üretilir ve kamera görüntüsü tablette işlenir. Anahtar iki dakika geçerlidir ve tek kullanımlıktır. Tablet ajanın kimliğini ve sertifika parmak izini kaydeder. Android’de bilgisayar adına dokunduğunda uygulama güncel ağ adresini DNS-SD üzerinden bulur ve HTTPS bağlantısını kayıtlı sertifikayla doğrular. Wi-Fi erişilemezse aynı bilgisayara takılı USB bağlantısını dener. Wi-Fi etkinleştirmeden önce eşleşen tabletler veya sertifika değişen bilgisayarlar için yeni bir eşleşme oluştur. Önceki eşleşmeyi yönetim arayüzünden kaldırabilirsin.

## Video ve Hızlı Kontroller

- **Tablet dosyası:** Video widget’ında **Tabletten seç** ile cihazdaki dosyayı aç.
- **Bilgisayar dosyası:** Ajanı `--videos /video/klasoru` ile başlat. Bir bilgisayarı seçtiğinde Android video listesini gösterir ve seçtiğin dosyayı yetkilendirilmiş, kısmi isteklerle oynatır. Oynatıcı dosyanın tamamını tablete kaydetmez. Klasörün doğrudan içindeki desteklenen video dosyaları erişilebilir. Oynatma için Android’in ilgili biçimi desteklemesi gerekir.
- **Tablete gönder:** Yönetim ekranının **Video kaynakları** bölümünde bir adres yapıştır (YouTube videosu, YouTube oynatma listesi, doğrudan video) ya da bu Mac’ten bir dosya seç; ajan isteği iki dakika boyunca tabletlerin durumunda tutar (`/api/cast`, `/api/video-upload`), tablet bir kez oynatır ve video widget’ı olan sayfaya geçer. Hiçbir sayfada video widget’ı yoksa tam ekran bir oynatıcı açılır. Yüklenen dosya video klasörüne kaydedilir. Kayıtlı bağlantılarda ve klasördeki videolarda da **Tablette oynat** düğmesi vardır.
- **YouTube:** YouTube video, oynatma listesi, Shorts ve `youtu.be` adresleri widget’ın içinde YouTube’un gömülü oynatıcısıyla (youtube-nocookie.com) oynar; oynatma listesi sırayla devam eder.
- **YouTube veya web sayfası:** Yönetimde **Video kaynakları → YouTube veya web sayfası** ile HTTPS adresini ekle. Android bağlantıyı uygun uygulamaya veya tarayıcıya açar. Oynatma ve oturum koşullarını ilgili site belirler.
- **Doğrudan video:** Kaynak türü olarak **Doğrudan video** seç. MP4 gibi bir medya dosyasına giden HTTPS adresi veya yerel ağdaki özel IPv4 / `.local` HTTP adresi, tablette gömülü oynatıcıda açılır. Panel, bağlantının seçilmesini bekler.
- **Hızlı Kontroller:** Yerel oynatıcı için oynat/duraklat. macOS’ta ve `wpctl` veya `pactl` bulunan Linux oturumlarında bilgisayarın ses kontrolleri de görünür.

İlk Android sürümünün alt sınırı Android 7 (API 24). İlk eşleşme ve sonraki bağlantılar Wi-Fi üzerinden kurulabilir.

Yönetim ekranındaki `yp-<ajan-kimliği>.local` adı ve DNS-SD hizmet kimliği sabittir. Tablet profili IP adresi saklamaz. Bir bilgisayarı seçtiğinde uygulama yeniden keşif yapar; ajan da ağ arayüzünün adresi değiştiğinde duyurusunu günceller. DHCP değişikliği yeni bağlantıda yeniden eşleştirme gerektirmez.

Yönetim ve Android bilgisayar adını gösterir. Farklı bir görünen ad için ajanı `--name` ile başlat; eşleştirme kimliği aynı kalır.

## Canlı bilgisayar kartları

GPU yükü macOS’ta grafik sürücüsünün kendi istatistiklerinden (`ioreg` IOAccelerator: cihaz, render ve tiler kullanımı, kullanılan GPU belleği, model ve çekirdek sayısı) iki saniyede bir, izin gerekmeden okunur; Windows ve Linux’ta NVIDIA kartlarda `nvidia-smi` kullanılır. Tam ölçüm desteği için ajan ortamına `python3 -m pip install -r agent/requirements.txt` ile psutil kur. macOS, Windows ve Linux’ta işlemci, kullanılabilir bellek, ajan verisinin tutulduğu disk ve tüm ağ arayüzlerinin toplu aktarım hızı saniyede bir örneklenir. Yerel yönetim ekranı ve eşleştirilmiş tablet aynı örneği okur. psutil bulunamazsa disk ölçümü gösterilir.

Android, uygulama öndeyken kayıtlı bilgisayarların kartlarını yeniler. Bir kartı seçtiğinde video kaynakları ve hızlı kontroller o bilgisayara geçer. DNS-SD hizmet keşfi sonuç vermezse uygulama eşleşmedeki portu kalıcı `.local` adıyla dener. Her iki ağ yolu da aynı kayıtlı sertifikayı doğrular.

## Tablet sayfaları ve widget’lar

Tablet uygulaması tam ekran çalışır. Sayfalar arasında parmağınla yana kaydır; alttaki noktalar sayfayı gösterir. Sağ alttaki ayar düğmesi veya saate uzun basmak **Ayarlar**’ı açar.

**Ayarlar › Sayfalar** her sayfayı 12 × 6 bir ızgara olarak gösterir. Bir widget’ı sürükleyerek taşı, sağ alt köşesinden çekerek boyutlandır, aşağıdaki katalogdan yenisini ekle. Widget’lar üst üste binemez ve değişiklikler hemen kaydedilir. Yeni sayfa bir şablonla (Ana ekran, Sistem, Masa, Medya, Ev, Yapay zekâ, Kontrol, Zaman, Mac) veya boş başlar. Dünya saatleri ve geri sayım gibi ayarı olan bir widget’ı seçince **Ayarlar** düğmesi şehirleri veya hedef tarihi değiştirir. Tablet dikey tutulduğunda widget’lar okuma sırasıyla altı sütuna dizilir.

| Grup | Widget’lar |
| --- | --- |
| Zaman | Saat, analog saat, Türkçe kelime saati, dünya saatleri, takvim, zaman ilerlemesi, geri sayım, hızlı zamanlayıcı, Pomodoro, kronometre |
| Bilgisayar | Halka göstergeler, işlemci ve ağ grafikleri, bellek ve diskler, donanım listesi, süreçler, diskler, ses düzeyi, Docker konteynerleri, cihaz pilleri, bilgisayarlar, kısayollar, medya tuşları, video, Touch Bar |
| Yapay zekâ | Claude Code ve Codex oturumları, kotalar |
| Kişisel | Not, kontrol listesi, sayaç, nefes egzersizi, tablet pili, başlık |
| Veri ve ev | Gelen webhook değerleri, Home Assistant |

Zaman ve kişisel widget’lar tabletin uygulama alanına kaydedilir ve bilgisayar olmadan çalışır. Süreçler, diskler, Docker ve cihaz pilleri yalnızca bu bilgisayarda okunur ve salt okunurdur; ajan bunları yalnızca son bir dakikada bir tablet sorduysa ölçer. Ses düzeyi kaydırıcısı Mac’in çıkış sesini 0–100 arasında ayarlar. Cihaz pilleri macOS’ta `ioreg` ve `system_profiler` ile Apple klavye, fare, trackpad ve AirPods türü kulaklıklardan okunur. Odak süresi 25, mola 5 dakikadır. Panel açıkken ekran kapanmaz.

## Yapay zekâ oturumları ve kotaları

Ajan bu Mac’teki açık Claude Code oturumlarını `~/.claude/sessions` altından, Codex oturumlarını `~/.codex/sessions` günlüklerinden okur ve her birini **çalışıyor** veya **cevap bekliyor** olarak gösterir. Bir oturum cevap beklemeye geçtiğinde tablette sesli bir bildirim bandı açılır ve saat satırında bekleyen oturum sayısı görünür. Uygulama açıldığında zaten bekleyen oturumlar için ses çalmaz.

Kotalar, tablet sorduğu sürece dakikada bir canlı okunur. Claude için ajan Claude Code’a `get_usage` kontrol isteği, Codex için `codex app-server`’a `account/rateLimits/read` isteği gönderir. İkisi de mesaj içermez ve token harcamaz; araçlar kendi oturumlarıyla sorar, ajan bu oturum bilgisini okumaz. Codex’i çalıştırmak kendi oturum dosyasını (`~/.codex/auth.json`) yenileyebilir. Araçlar bulunamazsa Claude masaüstü uygulamasının kaydettiği yüzdeler ve Codex oturum günlükleri kullanılır. Kart kullanılanı değil kalanı gösterir (“%29 kaldı”), çubuğun altında yenilenmeye kalan süre “↻ 2 sa 13 dk” olarak yazar. Sıfırlanma zamanı geçen pencere dolu görünür, biten limit kırmızı yazılır, birkaç dakikadan eski değerin yanında ne zaman okunduğu yazar.

### Claude Code’a tabletten cevap

Yönetim ekranındaki **Claude Code’a tabletten cevap › Kur** düğmesi `~/.claude/settings.json` dosyasına dört hook ekler (`PermissionRequest`, `Stop`, `UserPromptSubmit`, `PostToolUse`). Diğer ayarlara dokunmaz ve önce dosyanın yedeğini `settings.json.yerel-panel-yedek` adıyla alır. **Kaldır** yalnızca bu hook’ları çıkarır.

Hook yalnızca Mac’in klavye ve faresi bir dakikadır kullanılmıyorsa devreye girer. O zaman izin soruları tablette **İzin ver / Reddet** kartı olarak, bitmiş turlar Claude’un son mesajıyla bir cevap kartı olarak görünür. Hazır cevaplardan birini seçebilir, kendi cevabını yazabilir veya **Bitir** diyebilirsin. Yazdığın cevap Claude’a sonraki talimat olarak verilir ve terminalde yazılmış gibi oturumun kendi izin moduyla uygulanır. Mac’e döndüğün anda bekleme bırakılır ve terminal devralır; izin kartı en fazla 5, cevap kartı en fazla 10 dakika açık kalır. Hook ajana yalnızca loopback üzerinden, ajan veri klasöründeki `claude-hook.json` dosyasında saklanan bir sırla bağlanır. Etkileşimsiz `claude -p` koşuları izin sormadığı için izin kartı oluşmaz; tur sonu kartı onlarda da çalışır. Claude Code hook’ları oturum başında okur: kurulumdan önce açılmış oturumlar yeniden başlatılana kadar tablete soru göndermez. Her hook çağrısı ajan veri klasöründeki `claude-hook.log` dosyasına saat, olay, boşta süre ve sonuç olarak yazılır; mesaj içeriği yazılmaz. Codex için tabletten cevap henüz yok.

## Şimdi çalıyor

**Şimdi çalıyor** widget’ı Mac’te Müzik ya da Spotify’da çalan parçayı kapağı, sanatçı ve albümüyle gösterir; önceki, oynat/duraklat, sonraki düğmeleri ve sürüklenebilir ilerleme çubuğu oynatıcıyı doğrudan yönetir (`agent/nowplaying.py`, `/v1/media`, `/v1/media/art/<id>`). macOS sistem genelindeki “şimdi çalıyor” bilgisini yalnızca Apple imzalı uygulamalara açtığı için ajan iki oynatıcının kendi AppleScript sözlüğünü kullanır; bir uygulamaya yalnızca zaten çalışıyorsa (`lsappinfo`) sorulur, yani hiçbir şey açılmaz. İlk istekte macOS **PanelX**’in Müzik’i ya da Spotify’ı denetlemesi için bir kez izin ister. Kapaklar parçaya göre önbelleğe alınır; Spotify kapağı Spotify’ın görsel sunucusundan (`i.scdn.co`) indirilir. Tarayıcıda çalan içerik bu yolla okunamaz; onun için Touch Bar şeridi ve ses tuşları kalır.

## Hava durumu

**Hava durumu** widget’ı tahmini Mac üzerinden [Open-Meteo](https://open-meteo.com)’dan alır (`agent/weather.py`, `/v1/weather`, `/v1/weather/search`); tablet internete çıkmaz. Hesap ya da anahtar gerekmez, yanıt 15 dakika önbellekte kalır ve istek yalnızca sayfada bir hava durumu widget’ı varken yapılır. Konum düzenleyicide widget’a dokunup **Ayarlar** ile aranır; seçilmemişse tabletin saat dilimindeki şehir kullanılır. °C/°F aynı pencereden seçilir. Küçük boyutta sıcaklık ve gökyüzü, genişte saatlik tahmin, uzunda 7 günlük tahmin görünür. Open-Meteo verisi CC BY 4.0 lisanslıdır; kart kaynağı “Open-Meteo” olarak yazar.

## Güneş ve ay, hızlı anahtarlar, Mac pili

**Güneş ve ay** tamamen tablette hesaplanır (gün doğumu denklemi ve ay yaşı; ağ isteği yok): gün yayında güneşin şimdiki yeri, doğuş ve batış saati, gün uzunluğu, ay evresi, aydınlanma yüzdesi ve sıradaki dolunay. Konum hava durumu widget’ıyla aynı pencereden seçilir.

**Hızlı anahtarlar** (`agent/toggles.py`, `/v1/toggle`) sabit bir listedir: karanlık mod (System Events, Otomasyon izni), mikrofonu kapat/aç (giriş sesi 0’a iner, eski düzeye döner), uyku engeli (ajana bağlı bir `caffeinate -di`; ajan durursa kalkar), ekranı uyut (`pmset displaysleepnow`) ve kilitle (Ctrl-Cmd-Q, Erişilebilirlik izni). Tablet yalnızca bu listeden bir kimlik gönderir.

**Mac pili** (`agent/power.py`) şarjı, şarj durumunu, kalan ya da dolmaya kalan süreyi, çekilen gücü, adaptör gücünü, döngü sayısını ve sağlığı gösterir; değerler `ioreg` ve saatte bir `system_profiler SPPowerDataType` ile yerelde okunur. Masaüstü Mac’lerde “pil yok” yazar.

## Hava kalitesi, yapay zekâ kullanımı, Git depoları, açık uygulamalar

**Hava kalitesi** Avrupa hava kalitesi endeksini (bant rengiyle), PM2,5, PM10, ozon, NO₂, ABD AQI, UV ve sonraki saatleri gösterir; veri Open-Meteo’dan Mac üzerinden gelir (`/v1/weather/air`), konum hava durumu widget’ıyla aynı pencereden seçilir.

**Yapay zekâ kullanımı** (`agent/usage.py`) Claude Code’un `~/.claude/projects` ve Codex’in `~/.codex/sessions` günlüklerinden yalnızca token sayılarını ve zamanları okur; Claude yanıtları mesaj kimliğiyle bir kez sayılır, dosyalar kaldığı yerden okunur. Bugünün toplamı ve son 7 günün yığılmış çubuk grafiği görünür.

**Git depoları** (`agent/repos.py`) yönetim ekranındaki **Git depoları** bölümünden eklenen (ev klasöründeki) depoların dalını, değişikliklerini, çakışmalarını, ileride/geride durumunu ve son commit’ini `git status` ve `git log -1` ile okur; uzak sunucuya bağlanmaz. Git yalnızca gerçekten kuruluysa çalıştırılır.

**Açık uygulamalar** (`agent/apps.py`, `/v1/apps`, `/v1/apps/icon/<id>`) Dock’taki uygulamaları `lsappinfo` ile listeler, her birinin kendi simgesini `.icns` dosyasından PNG’ye çevirip önbelleğe alır; dokununca uygulama `open -b` ile öne gelir.

## Touch Bar

Touch Bar widget’ı Mac’te öndeki uygulamaya göre değişen tuşlar gösterir: tarayıcı, Finder, kod düzenleyici, terminal, yapay zekâ sohbeti, Müzik, Spotify, sunum ve diğer uygulamalar için genel sistem tuşları. Sağ uçta ses kontrolleri durur. Tuşlar ajanın sabit listesinden gelir ve yalnızca aynı uygulama hâlâ öndeyken çalışır. Klavye kısayolu gönderen tuşlar için Mac’te ajanı çalıştıran uygulamaya **Sistem Ayarları › Gizlilik ve Güvenlik › Erişilebilirlik** izni ver. Müzik ve Spotify tuşları uygulamanın kendi AppleScript komutlarını kullanır.

## Uygulama kısayolları

Yönetimde **Hızlı Kontroller** bölümünden Dosyalar, Hesap makinesi ve Metin düzenleyici kısayollarını ayrı ayrı etkinleştir. Önizleme tabletteki şeridi gösterir. Android’de ilgili bilgisayarı seçince açık olan kısayollar ses ve video düğmelerinin yanında görünür. Seçim bilgisayar başına saklanır. Linux’ta gösterilen seçenekler kurulu masaüstü uygulamalarına göre değişir.

## Yerel webhook kartları

Yönetimde **Webhook kartları → Kaynak ekle** ile kart başlığını ve isteğe bağlı birimi belirle. Form, gönderim adresini ve yalnızca oluşturulduğunda görünen kaynak anahtarını verir. Aynı bilgisayardaki bir betik yerel adrese şu şekilde değer gönderebilir:

```sh
curl -fsS "$YEREL_PANEL_WEBHOOK_URL" \
  -H "Authorization: Bearer $YEREL_PANEL_WEBHOOK_KEY" \
  -H "Content-Type: application/json" \
  --data '{"value":28.5}'
```

Değer sayı, doğru/yanlış veya en fazla 160 karakterlik metin olabilir. Tablet seçili bilgisayarın kartlarını son değer ve zamanıyla gösterir. Yönetimden kaynağı kaldırmak yayımlama anahtarını iptal eder. Kaynak başına saniyede bir değer kabul edilir. Başka bir bilgisayardan gönderim için yönetimdeki HTTPS adresini ve istemcinin güvendiği, o ada uygun TLS sertifikasını kullan.

## Home Assistant

Yerel entegrasyonu açmak için özel bir `home-assistant.json` dosyası oluştur. Dosyada [Home Assistant REST API](https://developers.home-assistant.io/docs/api/rest/) erişim anahtarını ve tablette göstermek istediğin varlıkları belirt:

```json
{
  "url": "http://homeassistant.local:8123",
  "token": "BURAYA_HOME_ASSISTANT_ERISIM_ANAHTARI",
  "entities": {
    "light.desk": {"title": "Masa lambası", "control": true},
    "sensor.room_temperature": {"title": "Oda sıcaklığı"}
  }
}
```

Ajanı `--home-assistant /ayarlar/home-assistant.json` ile başlat. Yönetim ekranı erişilebilir varlıkları gösterir. Tablette ilgili bilgisayarı seçince kontrol izni verilen ışık ve anahtarlar için **Aç** veya **Kapat** görünür. Sensörler salt okunurdur. Ev otomasyonu anahtarı ajan bilgisayarındaki dosyada kalır.

Ajan yalnızca yerel adreslere bağlanır. HTTPS kullanıldığında işletim sisteminin güvendiği, adla eşleşen bir sertifika gerekir. Yerel HTTP kullanımı şifresizdir. Yapılandırma dosyasını yalnızca ajan hesabının okuyabildiği bir yerde sakla.
