# Kumanda

*Mac’in kumandası, masandaki tablette.*

## Kurulum

1. ZIP’i aç ve **Kumanda.app**’i Uygulamalar klasörüne taşı.
2. Uygulamaya sağ tıkla, **Aç**’ı seç ve gelen uyarıda yeniden **Aç**’a bas. Uygulama imzalı bir geliştirici sürümü olmadığı için macOS ilk açılışta bunu sorar.
3. İlk açılışta uygulama ajanı kurar. Bu işlem bir dakika kadar sürer ve Python paketlerini bir kez indirir. Ardından yönetim ekranı tarayıcıda açılır.
4. **Kumanda.apk**’yı tablete kur ve yönetim ekranında **Kod oluştur** ile eşleştir.

Ajan arka planda çalışır ve Mac her açıldığında kendiliğinden başlar. Terminal penceresi açık tutman gerekmez. Yönetim ekranına dönmek için uygulamayı yeniden aç.

Python 3.9 veya üzeri gerekir. Yoksa uygulama bunu söyler. python.org’dan Python’u kur ya da Terminal’de `xcode-select --install` komutuyla Apple geliştirici araçlarını kur.

## Güncelleme

Yeni sürümün **Kumanda.app**’ini eskisinin yerine koy ve aç. Uygulama yalnızca kendi dosyalarını yeniler, ajanı yeniden başlatır ve yönetim ekranını açar. Ajan kimliği, TLS sertifikası ve eşleşmeler `~/.yerel-panel` içinde durur. Bu yüzden tabletleri yeniden eşleştirmen gerekmez.

## Nerede ne var

| Konum | İçerik |
| --- | --- |
| `~/.yerel-panel` | Ajan kimliği, TLS sertifikası, eşleşmeler, webhook kartları, Claude hook sırrı |
| `~/Library/Application Support/Kumanda` | Uygulama kodu ve Python ortamı |
| `~/Library/LaunchAgents/tr.yerelpanel.agent.plist` | Girişte başlatma |
| `~/Library/Logs/Kumanda` | Kayıtlar |
| `~/Movies/Kumanda` | Tabletlere açılan videolar |

## İzinler

- **Touch Bar** widget’ının klavye kısayolları için Mac’te **Sistem Ayarları › Gizlilik ve Güvenlik › Erişilebilirlik** listesine ajanın Python’unu ekle. İlk tuşta macOS sorabilir. **Claude Code’a tabletten cevap** ek izin istemez.
- Claude Code hook’larını yönetim ekranından kurduysan ve uygulamayı başka bir konumdan çalıştırmaya başladıysan, yönetim ekranı bunu söyler. **Kaldır** ve yeniden **Kur** yeterli.

## Kaldırma

**Kumanda Kaldır.command** dosyasını çift tıkla. Önce Claude Code hook’larını kaldırır, sonra arka plan servisini, uygulama dosyalarını ve kayıtları siler. Eşleşmeleri silmek isteyip istemediğini ayrıca sorar.
