# PanelX — kurulum ve kullanım kılavuzu

[English](en.md) · **Türkçe** · [Deutsch](de.md) · [Français](fr.md) · [Español](es.md)

PanelX bir Android tableti Mac’in için dokunmatik bir panele dönüştürür. İki parçadan oluşur: **Mac için PanelX**
(arka planda küçük bir servis çalıştıran uygulama) ve **Android için PanelX** (panelin kendisi). İkisi yerel ağ ya da
USB kablosu üzerinden doğrudan konuşur.

## İçindekiler

1. [Gerekenler](#1-gerekenler)
2. [PanelX’i Mac’e kur](#2-panelxi-mace-kur)
3. [macOS izinlerini ver](#3-macos-izinlerini-ver)
4. [Tablet uygulamasını kur](#4-tablet-uygulamasını-kur)
5. [Tableti eşleştir](#5-tableti-eşleştir)
6. [Sayfalar ve widget’lar](#6-sayfalar-ve-widgetlar)
7. [Widget’lar ayrıntılı](#7-widgetlar-ayrıntılı)
8. [Videolar ve Tablete gönder](#8-videolar-ve-tablete-gönder)
9. [Yapay zekâ oturumları, kotalar ve tabletten cevap](#9-yapay-zekâ-oturumları-kotalar-ve-tabletten-cevap)
10. [Yönetim ekranı](#10-yönetim-ekranı)
11. [Güncellemeler](#11-güncellemeler)
12. [Diller](#12-diller)
13. [Sorun giderme](#13-sorun-giderme)
14. [Kaldırma](#14-kaldırma)
15. [Gizlilik](#15-gizlilik)

## 1. Gerekenler

- macOS 11 Big Sur veya üzeri bir Mac (Apple Silicon ya da Intel). Başka bir şey gerekmez: PanelX kendi Python’unu
  taşır.
- Android 7 veya üzeri bir tablet. Büyük ekranlar (10" ve üzeri) en iyisidir; yatay da dikey de çalışır.
- İkisi aynı Wi-Fi ağında ya da kablolu bağlantı için bir USB kablosu.

Windows desteği planlandı; bugün desteklenen bilgisayar tarafı Mac uygulamasıdır.

## 2. PanelX’i Mac’e kur

1. [Son sürümü](https://github.com/taarruzdark/panelX/releases/latest) aç ve **PanelX-x.y.z.dmg** dosyasını indir.
2. Disk görüntüsünü aç, **PanelX**’i **Uygulamalar** klasörüne sürükle.
3. PanelX’i Uygulamalar’dan aç. PanelX henüz Apple tarafından onaylanmadığı (notarization) için macOS ilk açılışta
   izin vermeyebilir: uygulamaya sağ tıkla (ya da Control-tıkla), **Aç**’ı seç ve yeniden **Aç** de. Yeni macOS
   sürümlerinde bunun yerine **Sistem Ayarları › Gizlilik ve Güvenlik › Yine de Aç** gerekebilir.
4. İlk açılışta PanelX arka plan servisini kurar ve tarayıcıda **yönetim ekranını** açar (`http://127.0.0.1:8766`).
   Servis her oturum açtığında kendiliğinden başlar.

PanelX’in penceresi ya da Dock simgesi yoktur. Yönetim ekranına dönmek için uygulamayı yeniden aç.

## 3. macOS izinlerini ver

Yönetim ekranı kısa bir **Kurulum** ile başlar. Her adımın düğmesi macOS isteğini açar; izin verdiğinde ekran
kendiliğinden ilerler.

| İzin | Görünen ad | Ne için |
| --- | --- | --- |
| **Erişilebilirlik** | PanelX | Touch Bar tuşları ve **Kilitle**, öndeki uygulamaya klavye kısayolu gönderir. |
| **Otomasyon › System Events** | PanelX | Touch Bar tuşları ve **Karanlık mod**. |
| **Otomasyon › Müzik / Spotify** | PanelX | Bir şey ilk kez çaldığında sorulur: parçayı gösterir ve yönetir. |
| **Yerel Ağ** | PanelX | Tabletlerin Mac’i Wi-Fi üzerinden bulup bağlanması. |

Yanlışlıkla **İzin Verme** dediysen **Sistem Ayarları › Gizlilik ve Güvenlik**’te ilgili listeyi (Erişilebilirlik,
Otomasyon, Yerel Ağ) aç ve **PanelX**’i etkinleştir.

## 4. Tablet uygulamasını kur

1. Tablette sürüm sayfasını aç ve **PanelX-x.y.z.apk** dosyasını indir (ya da Mac’ten kopyala; DMG içinde
   `PanelX.apk` olarak da var).
2. Dosyayı aç. Android bu kaynaktan (tarayıcın ya da dosya yöneticin) kuruluma izin vermeni ister: bir kez izin ver,
   sonra **Yükle**’ye dokun.
3. **PanelX**’i aç. Tam ekran çalışır ve açıkken ekranı kapatmaz.

Daha önce başka bir anahtarla imzalanmış bir geliştirme sürümü kurduysan Android güncellemeyi reddeder; eski PanelX’i
bir kez kaldırıp sürüm APK’sını kur.

## 5. Tableti eşleştir

Eşleştirme, tablete bu Mac için kendi anahtarını verir. Kodlar iki dakika geçerlidir ve tek kullanımlıktır.

**Kamerayla (Wi-Fi):**
1. Mac’teki yönetim ekranında **Cihazlar** bölümünde **Kod oluştur**’a tıkla. Bir QR kodu çıkar.
2. Tablette sağ alttaki ayar düğmesine dokun (ya da saate uzun bas), **Bilgisayarlar**’ı aç ve **QR kodunu tara**’yı
   seç. Kamerayı Mac ekranına tut ve **Eşleştir**’e dokun.

**Kamerasız:** QR kodunun altındaki **Wi-Fi eşleştirme anahtarı**’nı kopyala ve tabletin **Bilgisayarlar**
ekranındaki alana yapıştır.

**USB ile:** tableti bağla, Mac’te `adb reverse tcp:8767 tcp:8767` çalıştır, sonra sekiz haneli kodu tablete yaz.

İstersen birden fazla bilgisayar eşleştir; aralarında **Bilgisayarlar** ekranından ya da **Bilgisayarlar** widget’ından
geçiş yap. Bir tableti kaldırmak için yönetim ekranında yanındaki **Kaldır**’ı kullan.

## 6. Sayfalar ve widget’lar

- Sayfalar arasında parmağınla **sağa sola kaydır**; alttaki noktalar nerede olduğunu gösterir.
- Düzenlemek için **Ayarlar › Sayfalar**’ı aç (sağ alttaki ayar düğmesi ya da saate uzun basma):
  - Bir widget’ı **sürükleyerek taşı**, **sağ alt köşesinden çekerek boyutlandır**. Her sayfa 12 × 6 bir ızgaradır,
    widget’lar üst üste binmez. Değişiklikler hemen kaydedilir.
  - **Widget ekle** kataloğu gösterir; birine dokunarak yerleştir.
  - Bir widget’a dokununca **Ayarlar** çıkar (dünya saatleri için şehirler, hava durumu ve hava kalitesi için konum,
    geri sayım için tarih).
  - **Yeni sayfa** boş ya da bir şablonla başlar: Ana ekran, Sistem, Masa, Medya, Ev, Yapay zekâ, Kontrol, Zaman, Mac,
    Hava durumu, Kontrol merkezi, Geliştirici. **Yeniden adlandır**, **Öne al / Sona al**, **Şablon uygula** ve
    **Sayfayı sil** sayfaları yönetir.
- Tablet dikey tutulduğunda widget’lar okuma sırasıyla alt alta dizilir.

## 7. Widget’lar ayrıntılı

**Zaman:** saat (altında bilgisayarın pili), analog saat, kelime saati, dünya saatleri, takvim, güneş ve ay (gün
yayı, gün doğumu/batımı, ay evresi; tablette hesaplanır), zaman ilerlemesi, geri sayım, hızlı zamanlayıcı, Pomodoro,
kronometre.

**Bilgisayar:**
- **İşlemci, GPU, Bellek, Disk** göstergeleri, işlemci ve ağ grafikleri, **Donanım** (geçmişli kullanım çubukları,
  bellek baskısı, pil, açık kalma süresi), süreçler, diskler, Docker konteynerleri, cihaz pilleri (Apple klavye, fare,
  AirPods).
- **Mac pili:** şarj, kalan ya da dolmaya kalan süre, güç, adaptör, döngü ve sağlık.
- **Touch Bar:** Mac’te öndeki uygulamaya göre değişen tuşlar (tarayıcılar, Finder, kod düzenleyiciler, terminaller,
  sohbet uygulamaları, Müzik, Spotify, Keynote; diğerleri için sistem tuşları), sağda ses tuşları.
- **Hızlı anahtarlar:** karanlık mod, mikrofonu aç/kapat, uyku engeli, ekranı uyut, kilitle.
- **Şimdi çalıyor:** Müzik ya da Spotify’daki parça; kapak, sürüklenebilir ilerleme, önceki/oynat/sonraki ve ses.
- **Açık uygulamalar:** Mac’teki açık uygulamalar kendi simgeleriyle; dokununca öne gelir.
- **Kısayollar:** yönetim ekranında açtığın uygulamalar. **Ses düzeyi:** Mac’in çıkış sesi için kaydırıcı.
- **Git depoları:** yönetim ekranında eklediğin klasörlerin dalı, değişiklikleri, çakışmaları, ileride/geride durumu
  ve son commit’i.

**Yapay zekâ:** oturumlar, kalan kota, bugünkü ve haftalık kullanım.

**Kişisel:** not, kontrol listesi, sayaç, nefes egzersizi, tablet pili, başlık.

**Hava, veri ve ev:** hava durumu (şimdi, saatlik, 7 gün), hava kalitesi, webhook değerleri, Home Assistant.

## 8. Videolar ve Tablete gönder

**Video** widget’ı şunları oynatır:
- tabletteki videolar (**Tabletten seç**),
- Mac’teki PanelX video klasöründeki (`~/Movies/PanelX`) videolar, kopyalanmadan akış olarak,
- YouTube videoları, oynatma listeleri, Shorts ve `youtu.be` bağlantıları, widget’ın içinde,
- doğrudan video adresleri (MP4, HLS…); diğer web sayfaları tarayıcıda açılır.

**Tablete gönder** (yönetim ekranı › Video kaynakları) tablette hemen bir şey oynatır:
- bir YouTube videosu, YouTube oynatma listesi ya da video adresi yapıştırıp **Tablette oynat**’a tıkla ya da
- Mac’ten bir video dosyası seçip **Yükle ve oynat**’a tıkla (dosya video klasörüne kopyalanır) ya da
- kayıtlı bir bağlantının ya da klasördeki bir videonun yanındaki **Tablette oynat**’a tıkla.

Tablet video widget’ı olan sayfaya geçer. Hiçbir sayfada yoksa tam ekran bir oynatıcı açılır; ✕ ile kapat.

## 9. Yapay zekâ oturumları, kotalar ve tabletten cevap

- **Yapay zekâ oturumları** açık Claude Code ve Codex oturumlarını listeler: **Çalışıyor**, **Cevap bekliyor** (seni
  bekliyor: bir izin ya da soru) veya **Bitti**. Biri cevap beklemeye geçince tablet ses çıkarır ve bir bant gösterir;
  saat satırı bekleyen sayısını yazar.
- **Kalan kota** Claude ve Codex için 5 saatlik ve haftalık pencerelerde kalan kullanımı ve sıfırlanma zamanını
  gösterir; dakikada bir yenilenir, token harcamaz.
- **Yapay zekâ kullanımı** araçların yerel günlüklerinden bugünkü ve son yedi günlük token’ları toplar.
- **Tabletten cevap** (Claude Code): yönetim ekranında **Claude Code’a tabletten cevap** bölümünde **Kur**’a tıkla.
  Mac bir dakikadır boştayken izin soruları tablette **İzin ver / Reddet** olarak, biten turlar cevap kartı olarak
  gelir. Mac’i yeniden kullandığın anda terminal devralır. Kurulumdan sonra açık Claude Code oturumlarını yeniden
  başlat. **Kaldır** hook’ları geri çıkarır.

## 10. Yönetim ekranı

PanelX’i aç (ya da `http://127.0.0.1:8766`). Bölümler: **Kurulum** (izinler), **Bilgisayar** ve **Cihazlar**
(eşleştirme, tablet kaldırma), **Kısayollar**, **Video kaynakları** (Tablete gönder, kayıtlı bağlantılar),
**Webhook kartları**, **Güncellemeler**, **Git depoları**, **Claude Code’a tabletten cevap**, **Home Assistant**.
Dil menüsü kenar çubuğundadır.

## 11. Güncellemeler

PanelX bu projenin sürümlerini açılıştan bir dakika sonra ve altı saatte bir denetler. Yalnızca imzasını
doğrulayabildiği sürümleri arka planda kurar. Tablet güncellemesini Mac’ten alır: tabletin ayar çubuğunda
**Tableti güncelle** düğmesi belirir ve Android onay ister. Yönetim ekranındaki **Güncellemeler**’den **Şimdi denetle**
diyebilir ya da otomatik denetleme ve kurmayı kapatabilirsin.

## 12. Diller

PanelX English, Türkçe, Deutsch, Français ve Español konuşur. Varsayılan olarak her taraf kendi cihazının dilini
kullanır. Tablette **Ayarlar › Dil**’den, Mac’te yönetim ekranının kenar çubuğundan değiştir.

## 13. Sorun giderme

| Sorun | Ne yapmalı |
| --- | --- |
| macOS PanelX’i açmıyor | Sağ tık › **Aç** ya da **Sistem Ayarları › Gizlilik ve Güvenlik › Yine de Aç**. |
| Tablet Mac’i bulamıyor | Aynı Wi-Fi’da mı? PanelX için **Yerel Ağ** iznini aç; misafir ağları ya da “istemci yalıtımı” cihazların birbirini görmesini engeller. USB’yi dene. |
| Eşleştirme kodu reddedildi | Kodlar iki dakika geçerli ve tek kullanımlık: yenisini oluştur. |
| Touch Bar tuşları ya da Kilitle çalışmıyor | PanelX için **Erişilebilirlik** ve **Otomasyon › System Events** izinlerini ver. |
| Şimdi çalıyor boş kalıyor | Yalnızca Müzik ve Spotify desteklenir; sorulduğunda **Otomasyon** iznini ver. |
| Kotada veri yok | Claude Code / Codex bu Mac’te kurulu ve oturum açık olmalı. |
| Tablet güncellemesi “başka bir anahtarla imzalanmış” diyor | Tabletteki PanelX’i bir kez kaldır, sürüm APK’sını kur, yeniden eşleştir. |
| Yönetim ekranı açılmıyor | PanelX’i yeniden aç. Günlükler: `~/Library/Logs/PanelX/`. |

## 14. Kaldırma

Disk görüntüsündeki **PanelX Kaldır.command**’ı çalıştır. Claude Code hook’larını, arka plan servisini, uygulama
dosyalarını ve günlükleri kaldırır, eşleşmelerin (`~/.yerel-panel`) kalıp kalmayacağını sorar. Sonra PanelX’i Çöp
Sepeti’ne taşı. Tablette uygulamayı her zamanki gibi kaldır.

## 15. Gizlilik

Hesap, bulut ya da analitik yok. Tablet yalnızca eşleştiği bilgisayarlarla, sabitlenmiş sertifikalı TLS ya da USB
üzerinden konuşur. Mac internete yalnızca GitHub’daki güncelleme denetimi için ve eklediysen hava durumu ile hava
kalitesi widget’ları (Open-Meteo) ve Spotify kapakları için çıkar. Üçüncü taraf bileşenler ve lisansları
[THIRD_PARTY_NOTICES.md](../../THIRD_PARTY_NOTICES.md) dosyasında.
