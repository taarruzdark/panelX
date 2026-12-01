package tr.yerelpanel;

import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** A panel page: widgets placed on a 12 × 6 grid without overlap. */
final class Board {
    static final int COLUMNS = 12, ROWS = 6, MAX_PAGES = 12;
    static final String TIME = "Zaman", COMPUTER = "Bilgisayar", AI = "Yapay zekâ", PERSONAL = "Kişisel",
            DATA = "Veri ve ev";

    enum Kind {
        CLOCK("Saat", TIME, "Büyük saat, tarih ve bağlantı satırı", 4, 3, 2, 2),
        ANALOG("Analog saat", TIME, "Klasik kadran", 3, 3, 2, 2),
        PROGRESS("Zaman ilerlemesi", TIME, "Gün, hafta, ay ve yıl", 4, 2, 3, 2),
        POMODORO("Pomodoro", TIME, "Odak ve mola sayacı", 4, 3, 3, 2),
        STOPWATCH("Kronometre", TIME, "Başlat, duraklat, sıfırla", 3, 2, 2, 2),
        WORLD("Dünya saatleri", TIME, "Seçtiğin şehirlerde saat", 4, 3, 3, 2),
        COUNTDOWN("Geri sayım", TIME, "Bir tarihe kalan süre", 3, 2, 2, 2),
        TIMER("Hızlı zamanlayıcı", TIME, "Hazır sürelerle alarm", 3, 3, 3, 2),
        WORD_CLOCK("Kelime saati", TIME, "Saati Türkçe cümleyle söyler", 4, 3, 3, 2),
        CALENDAR("Takvim", TIME, "Bu ayın takvimi", 4, 4, 3, 3),
        SUNMOON("Güneş ve ay", TIME, "Gün doğumu, batımı, gün uzunluğu ve ay evresi", 4, 3, 3, 2),
        CPU("İşlemci", COMPUTER, "Halka gösterge", 2, 3, 2, 2),
        MEMORY("Bellek", COMPUTER, "Halka gösterge", 2, 3, 2, 2),
        DISK("Disk", COMPUTER, "Halka gösterge", 2, 3, 2, 2),
        GPU("GPU", COMPUTER, "Grafik işlemci yükü, halka gösterge", 2, 3, 2, 2),
        NETWORK("Ağ", COMPUTER, "İndirme ve yükleme grafiği", 4, 3, 2, 2),
        CPU_CHART("İşlemci grafiği", COMPUTER, "Son iki dakikanın yükü", 6, 3, 3, 2),
        SYSTEM("Bellek ve diskler", COMPUTER, "Kullanım çubukları", 4, 3, 3, 2),
        HARDWARE("Donanım", COMPUTER, "Kullanım çubukları, bellek baskısı, pil ve açık kalma süresi", 4, 4, 3, 3),
        PROCESSES("Süreçler", COMPUTER, "En çok işlemci kullanan uygulamalar", 4, 4, 3, 3),
        VOLUME("Ses düzeyi", COMPUTER, "Mac sesini kaydırarak ayarla", 4, 1, 3, 1),
        DISKS("Diskler", COMPUTER, "Bağlı disklerin doluluğu", 4, 2, 3, 2),
        DOCKER("Konteynerler", COMPUTER, "Docker konteynerlerinin durumu", 4, 3, 3, 2),
        DEVICES("Cihaz pilleri", COMPUTER, "Klavye, fare, kulaklık pilleri", 4, 2, 3, 2),
        COMPUTERS("Bilgisayarlar", COMPUTER, "Eşleşmiş bilgisayarlar arasında geçiş", 4, 2, 3, 1),
        TOGGLES("Hızlı anahtarlar", COMPUTER, "Karanlık mod, mikrofon, uyku engeli, ekranı uyut, kilitle", 6, 2, 3, 2),
        BATTERY("Mac pili", COMPUTER, "Şarj, kalan süre, güç, döngü ve sağlık", 4, 3, 3, 2),
        APPS("Açık uygulamalar", COMPUTER, "Mac’te açık uygulamalar; dokununca öne gelir", 6, 2, 3, 2),
        REPOS("Git depoları", COMPUTER, "Dal, değişiklikler, ileride/geride ve son commit", 6, 3, 4, 2),
        TOUCHBAR("Touch Bar", COMPUTER, "Öndeki Mac uygulamasına göre değişen tuşlar", 12, 1, 6, 1),
        SHORTCUTS("Kısayollar", COMPUTER, "Mac uygulamalarını aç", 6, 3, 2, 1),
        MEDIA("Şimdi çalıyor", COMPUTER, "Mac’te çalan parça, kapak ve kontroller", 6, 2, 4, 1),
        VIDEO("Video", COMPUTER, "Mac’teki videoları ve bağlantıları oynat", 6, 3, 4, 2),
        AI_SESSIONS("Yapay zekâ oturumları", AI, "Claude Code ve Codex: çalışıyor ya da cevap bekliyor", 4, 3, 3, 2),
        AI_USAGE("Yapay zekâ kullanımı", AI, "Bugün ve son 7 gün: Claude Code ve Codex token’ları", 6, 3, 4, 2),
        AI_QUOTA("Yapay zekâ kotaları", AI, "Codex 5 saatlik ve haftalık limit", 4, 2, 3, 2),
        NOTE("Not", PERSONAL, "Tabletten düzenlenen not", 4, 3, 2, 2),
        CHECKLIST("Kontrol listesi", PERSONAL, "Yapılacaklar", 4, 3, 3, 2),
        COUNTER("Sayaç", PERSONAL, "Dokun, artır", 2, 2, 2, 2),
        BREATHE("Nefes", PERSONAL, "Kutu nefesi: 4 al, 4 tut, 4 ver, 4 tut", 3, 3, 2, 2),
        TABLET_BATTERY("Tablet pili", PERSONAL, "Bu tabletin şarjı", 2, 3, 2, 2),
        TITLE("Başlık", PERSONAL, "Sayfanın adı", 4, 1, 2, 1),
        WEBHOOKS("Gelen değerler", DATA, "Webhook ile gönderilen değerler", 6, 2, 2, 1),
        HOME("Home Assistant", DATA, "Sensörler ve anahtarlar", 6, 2, 2, 1),
        WEATHER("Hava durumu", DATA, "Şimdi, saatlik ve 7 günlük tahmin", 4, 3, 2, 2),
        AIR("Hava kalitesi", DATA, "Avrupa hava kalitesi endeksi, partiküller, ozon ve UV", 4, 3, 3, 2);

        final String title, category, summary;
        final int width, height, minWidth, minHeight;

        Kind(String title, String category, String summary, int width, int height, int minWidth, int minHeight) {
            this.title = title;
            this.category = category;
            this.summary = summary;
            this.width = width;
            this.height = height;
            this.minWidth = minWidth;
            this.minHeight = minHeight;
        }
    }

    static final class Widget {
        final String id;
        final Kind kind;
        int column, row, width, height;
        /** Per-widget settings, such as the cities of a world clock. */
        JSONObject options = new JSONObject();

        Widget(String id, Kind kind, int column, int row, int width, int height) {
            this.id = id;
            this.kind = kind;
            this.column = column;
            this.row = row;
            this.width = width;
            this.height = height;
        }

        boolean overlaps(int c, int r, int w, int h) {
            return c < column + width && column < c + w && r < row + height && row < r + h;
        }
    }

    final String id;
    String name;
    final ArrayList<Widget> widgets = new ArrayList<>();

    Board(String id, String name) {
        this.id = id;
        this.name = name;
    }

    /** True when the rectangle is inside the grid and no other widget occupies it. */
    boolean fits(Widget moving, int column, int row, int width, int height) {
        if (column < 0 || row < 0 || width < 1 || height < 1 || column + width > COLUMNS || row + height > ROWS) {
            return false;
        }
        for (Widget other : widgets) {
            if (other != moving && other.overlaps(column, row, width, height)) return false;
        }
        return true;
    }

    /** Adds a widget at the first free place, shrinking towards its minimum size; null when the page is full. */
    Widget add(Kind kind) {
        for (int height = kind.height; height >= kind.minHeight; height--) {
            for (int width = kind.width; width >= kind.minWidth; width--) {
                for (int row = 0; row + height <= ROWS; row++) {
                    for (int column = 0; column + width <= COLUMNS; column++) {
                        if (fits(null, column, row, width, height)) {
                            Widget widget = new Widget(UUID.randomUUID().toString(), kind, column, row, width, height);
                            widgets.add(widget);
                            return widget;
                        }
                    }
                }
            }
        }
        return null;
    }

    private Board put(Kind kind, int column, int row, int width, int height) {
        widgets.add(new Widget(UUID.randomUUID().toString(), kind, column, row, width, height));
        return this;
    }

    /** Widgets in reading order, used for portrait reflow and accessibility order. */
    ArrayList<Widget> ordered() {
        ArrayList<Widget> sorted = new ArrayList<>(widgets);
        sorted.sort(Comparator.<Widget>comparingInt(w -> w.row).thenComparingInt(w -> w.column));
        return sorted;
    }

    static final String[] TEMPLATES = {"Ana ekran", "Sistem", "Masa", "Medya", "Ev", "Yapay zekâ", "Kontrol", "Zaman", "Mac",
            "Hava durumu", "Kontrol merkezi", "Geliştirici", "Boş sayfa"};
    static final int AI_TEMPLATE = 5, CONTROL_TEMPLATE = 6, TIME_TEMPLATE = 7, MAC_TEMPLATE = 8, WEATHER_TEMPLATE = 9,
            CENTER_TEMPLATE = 10, DEVELOPER_TEMPLATE = 11, EMPTY_TEMPLATE = 12;

    static Board template(int index, String name) {
        Board board = new Board(UUID.randomUUID().toString(), name);
        switch (index) {
            case 0:
                return board.put(Kind.CLOCK, 0, 0, 4, 3).put(Kind.CPU, 4, 0, 2, 3).put(Kind.MEMORY, 6, 0, 2, 3)
                        .put(Kind.DISK, 8, 0, 2, 3).put(Kind.NETWORK, 10, 0, 2, 3)
                        .put(Kind.VIDEO, 0, 3, 6, 3).put(Kind.SHORTCUTS, 6, 3, 6, 2).put(Kind.MEDIA, 6, 5, 6, 1);
            case 1:
                return board.put(Kind.CPU_CHART, 0, 0, 6, 3).put(Kind.NETWORK, 6, 0, 6, 3)
                        .put(Kind.SYSTEM, 0, 3, 4, 3).put(Kind.CPU, 4, 3, 2, 3).put(Kind.GPU, 6, 3, 2, 3)
                        .put(Kind.MEMORY, 8, 3, 2, 3).put(Kind.DISK, 10, 3, 2, 3);
            case 2:
                return board.put(Kind.CLOCK, 0, 0, 4, 2).put(Kind.PROGRESS, 0, 2, 4, 2)
                        .put(Kind.STOPWATCH, 0, 4, 2, 2).put(Kind.COUNTER, 2, 4, 2, 2)
                        .put(Kind.POMODORO, 4, 0, 4, 3).put(Kind.CHECKLIST, 4, 3, 4, 3).put(Kind.NOTE, 8, 0, 4, 6);
            case 3:
                return board.put(Kind.VIDEO, 0, 0, 8, 5).put(Kind.ANALOG, 8, 0, 4, 3)
                        .put(Kind.SHORTCUTS, 8, 3, 4, 2).put(Kind.MEDIA, 0, 5, 12, 1);
            case 4:
                return board.put(Kind.TITLE, 0, 0, 8, 1).put(Kind.CLOCK, 8, 0, 4, 2)
                        .put(Kind.HOME, 0, 1, 8, 3).put(Kind.WEATHER, 8, 2, 4, 2).put(Kind.WEBHOOKS, 0, 4, 12, 2);
            case 5:
                return board.put(Kind.CLOCK, 0, 0, 4, 3).put(Kind.AI_QUOTA, 0, 3, 4, 2)
                        .put(Kind.AI_SESSIONS, 4, 0, 8, 5).put(Kind.TOUCHBAR, 0, 5, 12, 1);
            case 6:
                return board.put(Kind.CLOCK, 0, 0, 4, 3).put(Kind.AI_SESSIONS, 4, 0, 8, 3)
                        .put(Kind.SHORTCUTS, 0, 3, 6, 2).put(Kind.MEDIA, 6, 3, 6, 2).put(Kind.TOUCHBAR, 0, 5, 12, 1);
            case 7:
                return board.put(Kind.WORD_CLOCK, 0, 0, 4, 3).put(Kind.WORLD, 4, 0, 4, 3).put(Kind.CALENDAR, 8, 0, 4, 4)
                        .put(Kind.COUNTDOWN, 0, 3, 4, 3).put(Kind.TIMER, 4, 3, 4, 3).put(Kind.BREATHE, 8, 4, 4, 2);
            case 8:
                return board.put(Kind.HARDWARE, 0, 0, 4, 4).put(Kind.PROCESSES, 4, 0, 4, 4).put(Kind.DOCKER, 8, 0, 4, 3)
                        .put(Kind.DEVICES, 8, 3, 4, 3).put(Kind.DISKS, 0, 4, 4, 2).put(Kind.VOLUME, 4, 4, 4, 1)
                        .put(Kind.MEDIA, 4, 5, 4, 1);
            case 9:
                return board.put(Kind.WEATHER, 0, 0, 8, 6).put(Kind.CLOCK, 8, 0, 4, 2).put(Kind.SUNMOON, 8, 2, 4, 2)
                        .put(Kind.AIR, 8, 4, 4, 2);
            case 10:
                return board.put(Kind.TOGGLES, 0, 0, 8, 2).put(Kind.BATTERY, 8, 0, 4, 3).put(Kind.MEDIA, 0, 2, 8, 2)
                        .put(Kind.SUNMOON, 8, 3, 4, 2).put(Kind.VOLUME, 0, 4, 8, 1).put(Kind.TOUCHBAR, 0, 5, 12, 1);
            case 11:
                return board.put(Kind.AI_USAGE, 0, 0, 6, 3).put(Kind.REPOS, 6, 0, 6, 3).put(Kind.APPS, 0, 3, 8, 2)
                        .put(Kind.AI_QUOTA, 8, 3, 4, 2).put(Kind.TOUCHBAR, 0, 5, 12, 1);
            default:
                return board;
        }
    }

    static ArrayList<Board> defaults() {
        ArrayList<Board> boards = new ArrayList<>();
        boards.add(template(0, "Ana ekran"));
        boards.add(template(1, "Sistem"));
        boards.add(template(2, "Masa"));
        boards.add(template(AI_TEMPLATE, "Yapay zekâ"));
        boards.add(template(TIME_TEMPLATE, "Zaman"));
        boards.add(template(MAC_TEMPLATE, "Mac"));
        return boards;
    }

    static ArrayList<Board> read(SharedPreferences preferences) {
        ArrayList<Board> boards = new ArrayList<>();
        try {
            JSONArray saved = new JSONArray(preferences.getString("boards", "[]"));
            for (int i = 0; i < Math.min(saved.length(), MAX_PAGES); i++) {
                JSONObject page = saved.optJSONObject(i);
                if (page == null) continue;
                Board board = new Board(page.getString("id"), page.optString("name", "Sayfa"));
                JSONArray items = page.optJSONArray("widgets");
                for (int j = 0; items != null && j < items.length(); j++) {
                    JSONObject item = items.optJSONObject(j);
                    if (item == null) continue;
                    try {
                        Kind kind = Kind.valueOf(item.getString("kind"));
                        int c = item.getInt("c"), r = item.getInt("r");
                        int w = Math.max(kind.minWidth, item.getInt("w")), h = Math.max(kind.minHeight, item.getInt("h"));
                        if (board.fits(null, c, r, w, h)) {
                            Widget widget = new Widget(item.optString("id", UUID.randomUUID().toString()), kind, c, r, w, h);
                            JSONObject options = item.optJSONObject("o");
                            if (options != null) widget.options = options;
                            board.widgets.add(widget);
                        }
                    } catch (IllegalArgumentException | JSONException unknown) {
                        // Widgets from a newer build are skipped instead of breaking the page.
                    }
                }
                boards.add(board);
            }
        } catch (JSONException ignored) {}
        if (boards.isEmpty()) return defaults();
        // Pages saved before the AI widgets existed get the new page once.
        if (!preferences.getBoolean("aiPageAdded", false)) {
            boolean present = false;
            for (Board board : boards) for (Widget w : board.widgets) {
                if (w.kind == Kind.AI_SESSIONS || w.kind == Kind.AI_QUOTA) present = true;
            }
            if (!present && boards.size() < MAX_PAGES) {
                boards.add(template(AI_TEMPLATE, "Yapay zekâ"));
                write(preferences, boards);
            }
            preferences.edit().putBoolean("aiPageAdded", true).apply();
        }
        // Likewise the Touch Bar: a "Kontrol" page right after the first one, once.
        if (!preferences.getBoolean("touchbarAdded", false)) {
            boolean present = false;
            for (Board board : boards) for (Widget w : board.widgets) if (w.kind == Kind.TOUCHBAR) present = true;
            if (!present && boards.size() < MAX_PAGES) {
                boards.add(Math.min(1, boards.size()), template(CONTROL_TEMPLATE, "Kontrol"));
                write(preferences, boards);
            }
            preferences.edit().putBoolean("touchbarAdded", true).apply();
        }
        // The local widget batch arrives as a "Zaman" and a "Mac" page, once.
        if (!preferences.getBoolean("localBatchAdded", false)) {
            if (boards.size() + 2 <= MAX_PAGES) {
                boards.add(template(TIME_TEMPLATE, "Zaman"));
                boards.add(template(MAC_TEMPLATE, "Mac"));
                write(preferences, boards);
            }
            preferences.edit().putBoolean("localBatchAdded", true).apply();
        }
        return boards;
    }

    static void write(SharedPreferences preferences, ArrayList<Board> boards) {
        JSONArray saved = new JSONArray();
        try {
            for (Board board : boards) {
                JSONArray items = new JSONArray();
                for (Widget w : board.widgets) {
                    JSONObject item = new JSONObject().put("id", w.id).put("kind", w.kind.name())
                            .put("c", w.column).put("r", w.row).put("w", w.width).put("h", w.height);
                    if (w.options.length() > 0) item.put("o", w.options);
                    items.put(item);
                }
                saved.put(new JSONObject().put("id", board.id).put("name", board.name).put("widgets", items));
            }
        } catch (JSONException impossible) {
            throw new IllegalStateException(impossible);
        }
        preferences.edit().putString("boards", saved.toString()).apply();
    }
}
