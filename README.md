# Yerel Panel

Eski bir Android tableti, aynı ağdaki bilgisayarlar için dokunmatik kontrol ve video paneline dönüştüren proje. İlk test cihazı Android 13 / LineageOS çalıştıran Samsung Galaxy Tab S 10.5 LTE (SM‑T805).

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

[PhoneBox](https://github.com/ersinkoc/phonebox) özellik kapsamı için referans. Modül adlarının ve yeteneklerinin eşleştirilmesi geliştirme sırasında yapılacak.

## Başlangıç sırası

1. Ajan kimliği, yerel keşif ve eşleşme.
2. Android APK ve birden fazla ajan arasında geçiş.
3. Yönetim arayüzü, sistem kartları, ses kontrolleri ve video.
4. İlk modüllerin üç masaüstü platformunda doğrulanması, ardından kalan modüllerin eklenmesi.

Bu depo ilk aşamada proje klasörlerini ve geliştirme hedeflerini içerir.

## Yönetim prototipini çalıştır

Depo kökünde Python 3.9 veya üzeri ile `python3 agent/server.py` komutunu çalıştır. Yönetim ekranı [127.0.0.1:8766](http://127.0.0.1:8766) adresinde açılır. Buradan iki dakika geçerli tek kullanımlık eşleşme kodu üretebilir ve cihazların erişimini kaldırabilirs. Yönetim ve USB bağlantıları ayrı portlarda geri döngü adresinde çalışır. Fiziksel tablette geliştirme bağlantısı için `adb reverse tcp:8767 tcp:8767` kullan.

Ajan kimliği ve eşleşmeler kullanıcı dizinindeki `.yerel-panel/agent.json` dosyasında tutulur. Ayrı bir deneme profili için `--state` ile bir dosya yolu ver. Erişim belirteçlerinin sunucuda yalnızca özetleri saklanır.

## Android geliştirme APK’sı

`android/build.sh` için JDK, Android 35 platformu, Build Tools 35 ve [ZXing Core 3.5.3](https://repo.maven.apache.org/maven2/com/google/zxing/core/3.5.3/core-3.5.3.jar) gerekir. JDK dizinini `JAVA_HOME`, platformun `android.jar` dosyasını `ANDROID_JAR` ve derleme araçları dizinini `ANDROID_BUILD_TOOLS`, ZXing dosyasını `ZXING_JAR` ile belirt. Komut debug imzalı `android/build/Yerel-Panel.apk` dosyasını üretir.

Tableti bağla, `adb reverse tcp:8767 tcp:8767` komutunu çalıştır ve yönetim ekranında bir kod üret. Android uygulamasında kodu girerek ajanı kaydet. **Tabletten video seç** düğmesi Android’in dosya seçicisinden video açar. İlk eşleştirme USB koduyla veya Wi-Fi anahtarıyla yapılabilir.

### macOS, Windows ve Linux kurulumu

Python 3.9 veya üzeriyle proje kökünde bir kez `python agent/setup.py` çalıştır. macOS ve Linux’ta komut adın `python3` olabilir. Kurulum yalıtılmış `.venv` dizinini hazırlar ve işletim sistemine uygun başlatma komutunu yazdırır.

| Sistem | Wi-Fi ajanını başlat |
| --- | --- |
| macOS ve Linux | `.venv/bin/python agent/server.py --wifi` |
| Windows PowerShell | `.\.venv\Scripts\python.exe agent/server.py --wifi` |

`--wifi` ilk açılışta ajan verisinin yanına bir TLS kimliği oluşturur ve sonraki açılışlarda aynı sertifikayı kullanır. Hazır sertifikan varsa `--cert` ve `--key` kullanabilirsin. Mevcut eşleşmeleri korumak için kullandıkları sertifikayı ve ajan veri dosyasını aynı tut. TLS dosyası özel anahtar içerir.

Kurulum paketleri bir kez edinir. Hazır wheel diziniyle çevrimdışı kurulum için `python agent/setup.py --wheels /paket/dizini` kullan. Yalnızca USB kullanacaksan `--usb-only` ile kur ve ajanı `--wifi` olmadan başlat.

Yönetim ekranından **Kod oluştur** seç. USB üzerinden sekiz haneli kodu yazabilirsin. Kablo kullanmadan eşleştirmek için tablette **Eşleştirme QR kodunu tara** seçeneğini aç, yönetimdeki QR kodunu okut ve **Bilgisayarı eşleştir** düğmesine dokun. Kamerayı kullanamıyorsan aynı ekrandaki **Wi-Fi eşleştirme anahtarını** tablet uygulamasındaki alana yapıştır. QR kodu ajan üzerinde üretilir ve kamera görüntüsü tablette işlenir. Anahtar iki dakika geçerlidir ve tek kullanımlıktır. Tablet ajanın kimliğini ve sertifika parmak izini kaydeder. Android’de bilgisayar adına dokunduğunda uygulama güncel ağ adresini DNS-SD üzerinden bulur ve HTTPS bağlantısını kayıtlı sertifikayla doğrular. Wi-Fi erişilemezse aynı bilgisayara takılı USB bağlantısını dener. Wi-Fi etkinleştirmeden önce eşleşen tabletler veya sertifika değişen bilgisayarlar için yeni bir eşleşme oluştur. Önceki eşleşmeyi yönetim arayüzünden kaldırabilirsin.

## Video ve Hızlı Kontroller

- **Tablet dosyası:** Android’de **Tabletten video seç** ile cihazdaki dosyayı aç.
- **Bilgisayar dosyası:** Ajanı `--videos /video/klasoru` ile başlat. Bir bilgisayarı seçtiğinde Android video listesini gösterir ve seçtiğin dosyayı yetkilendirilmiş, kısmi isteklerle oynatır. Oynatıcı dosyanın tamamını tablete kaydetmez. Klasörün doğrudan içindeki desteklenen video dosyaları erişilebilir. Oynatma için Android’in ilgili biçimi desteklemesi gerekir.
- **YouTube veya web sayfası:** Yönetimde **Video kaynakları → YouTube veya web sayfası** ile HTTPS adresini ekle. Android bağlantıyı uygun uygulamaya veya tarayıcıya açar. Oynatma ve oturum koşullarını ilgili site belirler.
- **Doğrudan video:** Kaynak türü olarak **Doğrudan video** seç. MP4 gibi bir medya dosyasına giden HTTPS adresi veya yerel ağdaki özel IPv4 / `.local` HTTP adresi, tablette gömülü oynatıcıda açılır. Panel, bağlantının seçilmesini bekler.
- **Hızlı Kontroller:** Yerel oynatıcı için oynat/duraklat. macOS’ta ve `wpctl` veya `pactl` bulunan Linux oturumlarında bilgisayarın ses kontrolleri de görünür.

İlk Android sürümünün alt sınırı Android 7 (API 24). İlk eşleşme ve sonraki bağlantılar Wi-Fi üzerinden kurulabilir.

Yönetim ekranındaki `yp-<ajan-kimliği>.local` adı ve DNS-SD hizmet kimliği sabittir. Tablet profili IP adresi saklamaz. Bir bilgisayarı seçtiğinde uygulama yeniden keşif yapar; ajan da ağ arayüzünün adresi değiştiğinde duyurusunu günceller. DHCP değişikliği yeni bağlantıda yeniden eşleştirme gerektirmez.

Yönetim ve Android bilgisayar adını gösterir. Farklı bir görünen ad için ajanı `--name` ile başlat; eşleştirme kimliği aynı kalır.

## Canlı bilgisayar kartları

Tam ölçüm desteği için ajan ortamına `python3 -m pip install -r agent/requirements.txt` ile psutil kur. macOS, Windows ve Linux’ta işlemci, kullanılabilir bellek, ajan verisinin tutulduğu disk ve tüm ağ arayüzlerinin toplu aktarım hızı saniyede bir örneklenir. Yerel yönetim ekranı ve eşleştirilmiş tablet aynı örneği okur. psutil bulunamazsa disk ölçümü gösterilir.

Android, uygulama öndeyken kayıtlı bilgisayarların kartlarını yeniler. Bir kartı seçtiğinde video kaynakları ve hızlı kontroller o bilgisayara geçer. DNS-SD hizmet keşfi sonuç vermezse uygulama eşleşmedeki portu kalıcı `.local` adıyla dener. Her iki ağ yolu da aynı kayıtlı sertifikayı doğrular.

## Çevrimdışı masa araçları

Android’de **Masa araçlarına git** ile Pomodoro, kontrol listesi ve not defterine ulaş. Notlar ve liste tabletin uygulama alanına kaydedilir. Odak süresi 25 dakika, mola 5 dakikadır. Sayaç duraklatılabilir ve uygulama yeniden açıldığında kayıtlı süreye döner. Süre dolduğunda görünen düğmeyle sonraki aşamayı başlatabilirsin. Geniş ekranda araçlar iki sütuna yerleşir.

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
