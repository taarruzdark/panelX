<p align="center">
  <img src="packaging/brand/panelx-1024.png" width="112" alt="PanelX simgesi">
</p>

<h1 align="center">PanelX</h1>

<p align="center"><b>Mac’in kumandası, masandaki tablette.</b></p>

<p align="center"><sub>PanelX’in 0.18.0 sürümüne kadarki adı Kumanda’ydı.</sub></p>

<p align="center">
  <a href="README.md">English</a> · <b>Türkçe</b> · <a href="README.de.md">Deutsch</a> · <a href="README.fr.md">Français</a> · <a href="README.es.md">Español</a>
</p>

<p align="center">
  <a href="https://github.com/taarruzdark/panelX/releases/latest"><img src="https://img.shields.io/github/v/release/taarruzdark/panelX?label=s%C3%BCr%C3%BCm" alt="Son sürüm"></a>
  <img src="https://img.shields.io/badge/macOS-11%2B-black" alt="macOS 11+">
  <img src="https://img.shields.io/badge/Android-7%2B-3ddc84" alt="Android 7+">
  <a href="LICENSE"><img src="https://img.shields.io/badge/lisans-MIT-blue" alt="MIT lisansı"></a>
</p>

PanelX eski bir Android tableti Mac’in için dokunmatik bir panele dönüştürür: canlı sistem göstergeleri, kullandığın
uygulamaya göre değişen bir Touch Bar, kalan kotalarıyla birlikte Claude Code ve Codex oturumların, medya tuşları,
kısayollar, saatler, zamanlayıcılar ve daha fazlası. Her şey kendi ağında kalır: tablet yalnızca eşleştiği Mac’le,
şifreli bir bağlantı üzerinden konuşur.

![Ana ekran: saat, göstergeler, yapay zekâ kotaları, kısayollar ve Touch Bar](docs/images/home.png)

## ✨ Touch Bar yeniden masanda

Eski MacBook Pro’lardaki Touch Bar’ı hatırlıyor musun? PanelX onu tablette geniş bir şerit olarak geri getirir ve
aynı mantıkla çalışır: **tuşlar Mac’te öndeki uygulamaya göre kendiliğinden değişir.** Safari’ye geçince Geri,
İleri, Yenile ve Yeni sekme; Terminal’e geçince Temizle, ^C ve önceki komut gelir; Müzik’i açınca şerit bir medya
kumandasına döner. Ses tuşları tıpkı orijinalindeki gibi sağda durur.

| Öndeki uygulama | Tablette görünen tuşlar |
| --- | --- |
| Safari, Chrome, Firefox, Edge, Brave, Arc, Opera | ![Tarayıcı tuşları](docs/images/touchbar-safari.png) |
| Finder | ![Finder tuşları](docs/images/touchbar-finder.png) |
| VS Code, Cursor, Zed, Windsurf | ![Kod düzenleyici tuşları](docs/images/touchbar-code.png) |
| Terminal, iTerm2, Ghostty, Warp | ![Terminal tuşları](docs/images/touchbar-terminal.png) |
| Claude, ChatGPT, Codex | ![Sohbet tuşları](docs/images/touchbar-claude.png) |
| Müzik, Spotify | ![Medya tuşları](docs/images/touchbar-music.png) |
| Keynote, PowerPoint | ![Sunum tuşları](docs/images/touchbar-keynote.png) |
| Diğer tüm uygulamalar | ![Sistem tuşları](docs/images/touchbar-system.png) |

- **Anında:** uygulama değiştirdiğin an şerit de değişir; uygulama başına ayar gerekmez.
- **Güvenli tasarım:** tablet hiçbir zaman ham tuş kodu ya da betik göndermez. Mac’in verdiği listeden bir tuş
  seçer ve tuş yalnızca aynı uygulama hâlâ öndeyse çalışır.
- **İstediğin sayfada:** Touch Bar bir widget’tır; herhangi bir sayfanın altına tam genişlikte yerleştirebilirsin.

## 🤖 Yapay zekâ oturumların göz önünde ve elinin altında

![Yapay zekâ sayfası: tabletten cevaplanan bir izin isteği](docs/images/ai.png)

- **Oturumlar:** açık her Claude Code ve Codex oturumu *çalışıyor* ya da *cevap bekliyor* olarak görünür. Biri
  cevap beklemeye geçtiğinde tablet ses çıkarır ve bir bildirim bandı gösterir.
- **Tabletten cevap:** Mac’in başından kalktığında Claude Code’un izin soruları tablette **İzin ver / Reddet**
  olarak, biten turlar ise hazır cevap seçebileceğin ya da kendi cevabını yazabileceğin bir kart olarak gelir.
  Klavyeye döndüğün anda terminal yeniden devralır.
- **Kalan kota:** Claude ve Codex için 5 saatlik ve haftalık pencerelerde kalan kullanım, dakikada bir yenilenir ve
  her birinin ne zaman sıfırlanacağını gösterir. Araçların kendi bildirdiği değerleri okur, token harcamaz.

## 🧩 Sayfalar ve widget’lar

Sayfalar arasında parmağınla kaydır. Her sayfa tabletin kendisinde düzenlediğin 12 × 6 bir ızgaradır: sürükleyerek
taşı, köşesinden çekerek boyutlandır, 46 widget’tan ya da hazır şablonlardan seç.

<table>
  <tr>
    <td><img src="docs/images/system.png" alt="Sistem sayfası"></td>
    <td><img src="docs/images/mac.png" alt="Mac sayfası"></td>
  </tr>
  <tr>
    <td align="center">Sistem: işlemci, ağ, bellek ve donanım</td>
    <td align="center">Mac: süreçler, Docker, diskler, ses ve medya</td>
  </tr>
  <tr>
    <td><img src="docs/images/time.png" alt="Zaman sayfası"></td>
    <td><img src="docs/images/editor.png" alt="Sayfa düzenleyici"></td>
  </tr>
  <tr>
    <td align="center">Zaman: kelime saati, dünya saatleri, takvim, geri sayım, zamanlayıcı</td>
    <td align="center">Sayfaları ve widget’ları doğrudan tablette düzenle</td>
  </tr>
  <tr>
    <td><img src="docs/images/weather.png" alt="Hava durumu sayfası"></td>
    <td><img src="docs/images/nowplaying.png" alt="Şimdi çalıyor kartı"></td>
  </tr>
  <tr>
    <td align="center">Hava durumu: şimdi, sonraki saatler ve hafta; gün doğumu ve batımıyla</td>
    <td align="center">Şimdi çalıyor: Mac’teki Müzik ve Spotify için kapak, ilerleme ve kontroller</td>
  </tr>
  <tr>
    <td colspan="2"><img src="docs/images/controls.png" alt="Kontrol merkezi sayfası"></td>
  </tr>
  <tr>
    <td colspan="2" align="center">Kontrol merkezi: hızlı anahtarlar, Mac pili, şimdi çalıyor, ses, güneş ve ay</td>
  </tr>
  <tr>
    <td colspan="2"><img src="docs/images/developer.png" alt="Geliştirici sayfası"></td>
  </tr>
  <tr>
    <td colspan="2" align="center">Geliştirici: haftalık yapay zekâ kullanımı, Git depoları, açık uygulamalar ve kalan kota</td>
  </tr>
</table>

| Grup | Widget’lar |
| --- | --- |
| Zaman | Saat, analog saat, kelime saati, dünya saatleri, takvim, güneş ve ay, zaman ilerlemesi, geri sayım, hızlı zamanlayıcı, Pomodoro, kronometre |
| Bilgisayar | Halka göstergeler (işlemci, GPU, bellek, disk), işlemci ve ağ grafikleri, bellek ve diskler, donanım, süreçler, ses düzeyi, Docker konteynerleri, cihaz pilleri, Mac pili, hızlı anahtarlar (karanlık mod, mikrofon, uyku engeli, ekranı uyut, kilitle), bilgisayarlar, kısayollar, açık uygulamalar (kendi simgeleriyle), Git depoları, şimdi çalıyor, video, Touch Bar |
| Yapay zekâ | Claude Code ve Codex oturumları, kalan kota, bugünkü ve haftalık kullanım |
| Kişisel | Not, kontrol listesi, sayaç, nefes egzersizi, tablet pili, başlık |
| Hava, veri ve ev | Hava durumu (şimdi, saatlik, 7 gün, gün doğumu ve batımı), hava kalitesi, webhook değerleri, Home Assistant |

Ayrıca: tabletteki, Mac’teki bir klasördeki (kopyalanmadan akış olarak) videolar, widget’ın içinde oynayan YouTube
videoları ve oynatma listeleri ya da herhangi bir video adresi. Mac yönetim ekranındaki **Tablete gönder** bir
bağlantıyı, oynatma listesini ya da orada seçtiğin dosyayı tablette hemen oynatır; arasında geçiş yapabileceğin birden fazla eşleşmiş bilgisayar; ve beş dil (English, Türkçe,
Deutsch, Français, Español).

## 🚀 Kurulum

📖 **Ayrıntılı kurulum ve kullanım kılavuzu:** [docs/guide/tr.md](docs/guide/tr.md) (eşleştirme, tüm widget’lar, Tablete gönder, sorun giderme, kaldırma).


1. [Son sürümden](https://github.com/taarruzdark/panelX/releases/latest) **PanelX-x.y.z.dmg** dosyasını indir,
   **PanelX**’i Uygulamalar klasörüne sürükle ve aç. Kendi Python’unu taşıdığı için başka bir şey gerekmez.
2. Kurulum sayfası macOS izinlerinde (Erişilebilirlik ve Otomasyon, **PanelX** adıyla) sana yol gösterir ve her
   izin verildiğinde kendiliğinden ilerler.
3. **PanelX-x.y.z.apk** dosyasını tablete kur (Android 7 veya üzeri), sonra kurulum sayfasındaki QR kodunu okutarak
   eşleştir.

PanelX arka planda çalışır ve oturum açtığında başlar. Yönetim ekranı için uygulamayı yeniden açman yeterli.

> PanelX henüz Apple tarafından onaylanmadı (notarization). macOS ilk açılışta izin vermezse uygulamaya sağ tıkla,
> **Aç**’ı seç ve onayla.

## 🔄 Otomatik güncelleme

PanelX bu deponun sürümlerini takip eder. Mac açılıştan bir dakika sonra ve altı saatte bir denetler, her sürümün
Ed25519 imzasını ve dosya özetlerini doğrular, kendini arka planda günceller. Tablet internete hiç çıkmaz: yeni
APK’yı Mac’ten alır ve sen onayladıktan sonra kurar. Denetleme ve kurma yönetim ekranındaki **Güncellemeler**
bölümünden kapatılabilir.

## 🔒 Gizlilik

- Hesap, bulut ya da analitik yok. Tablet ve Mac yerel ağ (sabitlenmiş sertifikalı TLS) ya da USB üzerinden doğrudan
  konuşur.
- Mac internete yalnızca GitHub’daki güncelleme denetimi için ve hava durumu widget’ı eklediysen seçtiğin şehrin
  tahmini için [Open-Meteo](https://open-meteo.com)’ya (hesap ya da anahtar yok) çıkar. Spotify kapakları Spotify’ın
  kendi görsel sunucusundan gelir. Bu isteklerin hiçbiri senin hakkında veri taşımaz.
- Eşleştirme iki dakikada geçerliliğini yitiren tek kullanımlık bir kod ya da QR ile yapılır; her tablet istendiği
  an kaldırılabilir.

## 🛠️ Kaynaktan derleme

Ajan, Gradle’sız Android derlemesi, paketleme ve sürüm iş akışı geliştirici rehberinde:
[docs/GELISTIRME.md](docs/GELISTIRME.md). Kısaca:

```bash
packaging/macos/build.sh   # dist/ içinde PanelX.app, DMG ve ZIP
android/build.sh           # tablet APK’sı (JDK, Android 35 SDK ve ZXing core gerekir)
```

Sürümler bir `v*` etiketi gönderildiğinde GitHub Actions ile derlenir.

## Lisans

[MIT](LICENSE). Mac uygulaması bir Python çalışma ortamı ve birkaç Python paketi, tablet uygulaması ZXing
taşır; her biri kendi lisansıyla gelir. Lisansları ve kaynaklarıyla tam liste
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) dosyasında.

Mac, Touch Bar ve diğer Apple ürün adları Apple Inc.’in, Claude Anthropic’in, Codex ve ChatGPT OpenAI’ın ticari
markalarıdır. PanelX bağımsız bir projedir ve bu şirketlerin hiçbiriyle bağlantılı değildir.
