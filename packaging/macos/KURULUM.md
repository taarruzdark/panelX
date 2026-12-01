# PanelX

Ayrıntılı kılavuz / full guide (TR, EN, DE, FR, ES): https://github.com/taarruzdark/panelX/tree/main/docs/guide

*Mac’in kumandası, masandaki tablette.*

## Kurulum

1. **PanelX-<sürüm>.dmg**’yi aç ve **PanelX**’i yanındaki **Applications** (Uygulamalar) klasörüne sürükle.
2. Uygulamaya sağ tıkla, **Aç**’ı seç ve gelen uyarıda yeniden **Aç**’a bas. Uygulama imzalı bir geliştirici sürümü olmadığı için macOS ilk açılışta bunu sorar.
3. İlk açılışta uygulama ajanı kurar. Bu birkaç saniye sürer; internet ya da Mac’te kurulu bir Python gerekmez. Ardından yönetim ekranı tarayıcıda açılır.
4. **PanelX.apk**’yı tablete kur ve yönetim ekranında **Kod oluştur** ile eşleştir.

Ajan arka planda çalışır ve Mac her açıldığında kendiliğinden başlar. Terminal penceresi açık tutman gerekmez. Yönetim ekranına dönmek için uygulamayı yeniden aç.

## Güncelleme

PanelX yeni sürümleri GitHub’daki sürüm sayfasından kendisi takip eder: açıldıktan bir dakika sonra, sonra altı saatte bir bakar. Yeni sürümü indirir, imzasını ve dosya özetlerini doğrular, uygulamayı arka planda yeniler. Tablete yeni APK’yı bu Mac iletir; tablette **Ayarlar** çubuğunda **Tableti güncelle** belirir ve Android kurulumu onaylamanı ister. Yönetim ekranındaki **Güncellemeler** bölümünden elle denetleyebilir, otomatik denetlemeyi ya da kurmayı kapatabilirsin.

Elle güncellemek için yeni sürümün **PanelX.app**’ini eskisinin yerine koy ve aç. Uygulama yalnızca kendi dosyalarını yeniler, ajanı yeniden başlatır ve yönetim ekranını açar. Ajan kimliği, TLS sertifikası ve eşleşmeler `~/.yerel-panel` içinde durur. Bu yüzden tabletleri yeniden eşleştirmen gerekmez.

## Nerede ne var

| Konum | İçerik |
| --- | --- |
| `~/.yerel-panel` | Ajan kimliği, TLS sertifikası, eşleşmeler, webhook kartları, Claude hook sırrı |
| `~/Library/Application Support/PanelX` | Uygulama kodu ve Python ortamı |
| `~/Library/LaunchAgents/tr.yerelpanel.agent.plist` | Girişte başlatma |
| `~/Library/Application Support/PanelX/PanelX Agent.app` | Arka plan servisinin çalıştırdığı yardımcı; izin pencerelerinde ve Giriş Öğeleri’nde “PanelX” adıyla görünür |
| `~/Library/Logs/PanelX` | Kayıtlar |
| `~/Movies/PanelX` | Tabletlere açılan videolar |

## İzinler

- İzinleri **PanelX** adıyla ister. Yönetim ekranındaki kurulum adımı Erişilebilirlik ve Otomasyon izinlerini sırayla ister; Sistem Ayarları’nda listede **PanelX**’i aç. Bu izinler güncellemelerde korunur. **Claude Code’a tabletten cevap** ek izin istemez.
- Claude Code hook’larını yönetim ekranından kurduysan ve uygulamayı başka bir konumdan çalıştırmaya başladıysan, yönetim ekranı bunu söyler. **Kaldır** ve yeniden **Kur** yeterli.

## Kaldırma

**PanelX Kaldır.command** dosyasını çift tıkla. Önce Claude Code hook’larını kaldırır, sonra arka plan servisini, uygulama dosyalarını ve kayıtları siler. Eşleşmeleri silmek isteyip istemediğini ayrıca sorar.
