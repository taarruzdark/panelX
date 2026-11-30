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

Depo kökünde Python 3.9 veya üzeri ile `python3 agent/server.py` komutunu çalıştır. Yönetim ekranı [127.0.0.1:8766](http://127.0.0.1:8766) adresinde açılır. Buradan iki dakika geçerli tek kullanımlık eşleşme kodu üretebilir ve cihazların erişimini kaldırabilirs. Yönetim ve istemci bağlantıları ayrı portlarda, bu sürümde ikisi de geri döngü adresinde çalışır. Fiziksel tablette geliştirme bağlantısı için `adb reverse tcp:8767 tcp:8767` kullan.

Ajan kimliği ve eşleşmeler kullanıcı dizinindeki `.yerel-panel/agent.json` dosyasında tutulur. Ayrı bir deneme profili için `--state` ile bir dosya yolu ver. Erişim belirteçlerinin sunucuda yalnızca özetleri saklanır.

## Android geliştirme APK’sı

`android/build.sh` için JDK, Android 35 platformu ve Build Tools 35 gerekir. JDK dizinini `JAVA_HOME`, platformun `android.jar` dosyasını `ANDROID_JAR` ve derleme araçları dizinini `ANDROID_BUILD_TOOLS` ile belirt. Komut debug imzalı `android/build/Yerel-Panel.apk` dosyasını üretir.

Tableti bağla, `adb reverse tcp:8767 tcp:8767` komutunu çalıştır ve yönetim ekranında bir kod üret. Android uygulamasında kodu girerek ajanı kaydet. **Tabletten video seç** düğmesi Android’in dosya seçicisinden video açar. Bu APK’nın bağlantı adresi geliştirme aşamasında USB tüneline sabittir. Wi-Fi keşfi ve yönlendirme henüz bu APK’ya eklenmedi.
