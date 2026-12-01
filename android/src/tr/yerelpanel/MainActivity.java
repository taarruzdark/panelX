package tr.yerelpanel;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Full-screen panel: swipeable pages of grid widgets, page dots and no app chrome.
 * Settings open as a layer above the pages and hold pairing and the visual layout editor.
 */
public final class MainActivity extends Activity implements Widgets.Host {
    private static final int PICK_VIDEO = 2;
    private static final int SCAN_PAIRING = 3;
    private static final int HISTORY = 60;
    private static final long FAST = 2000;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ExecutorService monitor = Executors.newSingleThreadExecutor();
    private final Handler timer = new Handler(Looper.getMainLooper());
    private final Map<String, InetSocketAddress> endpoints = new ConcurrentHashMap<>();
    private final ArrayList<ComputerRow> rows = new ArrayList<>();
    private final ArrayList<Widgets.Live> live = new ArrayList<>();
    private final ArrayList<FrameLayout> stages = new ArrayList<>();
    private final Widgets.Snapshot snapshot = new Widgets.Snapshot();
    private SharedPreferences preferences;
    private WorkspaceStyle style;
    private JSONObject profiles;
    private ArrayList<Board> boards;
    private FrameLayout root;
    private Pager pager;
    private Pager.Dots dots;
    private FrameLayout settings;
    private BoardEditor editor;
    private LinearLayout computersSection, pagesSection, savedComputers;
    private TextView pairingStatus;
    private EditText pairingInput;
    private PanelPlayer player;
    private boolean monitoring, polling, layoutChanged;
    private int cycle, selection;
    private String selectedId = "";
    private TextView banner;
    private Runnable bannerAction = () -> {};
    private Button updateButton;
    private JSONObject tabletUpdate;
    private int announcedUpdate;
    private java.util.Set<String> waitingSessions;
    private final java.util.Set<String> knownQuestions = new java.util.HashSet<>();

    private static final class ComputerRow {
        final String id, pin, token;
        final int wifiPort;
        String name, line = "";

        ComputerRow(String id, JSONObject profile) {
            this.id = id;
            pin = profile.optString("wifiPin");
            token = profile.optString("token");
            wifiPort = profile.optInt("wifiPort", 8768);
            JSONObject agent = profile.optJSONObject("agent");
            name = agent == null ? "Bilgisayar" : agent.optString("name", "Bilgisayar");
        }
    }

    /** A refusal from the agent; the message, when present, is written for the user. */
    private static final class AgentRefusal extends IOException {
        final String reason;
        AgentRefusal(String reason) {
            super("Ajan isteği reddetti");
            this.reason = reason;
        }
    }

    private static final class ConnectionStatus {
        final InetSocketAddress endpoint;
        final JSONObject data;

        ConnectionStatus(InetSocketAddress endpoint, JSONObject data) {
            this.endpoint = endpoint;
            this.data = data;
        }

        String transport() { return endpoint == null ? "USB" : "Wi‑Fi"; }
    }

    /**
     * A page scrolls vertically when portrait reflow makes it taller than the screen, or while the keyboard
     * is open: the grid keeps the tallest height it was given instead of squeezing above the keyboard.
     */
    private static final class PageScroll extends ScrollView {
        final BoardView board;
        private int tallest;

        PageScroll(android.content.Context context, BoardView board) {
            super(context);
            this.board = board;
            setVerticalScrollBarEnabled(false);
            setOverScrollMode(OVER_SCROLL_NEVER);
            setFillViewport(true);
            addView(board);
        }

        @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            super.onSizeChanged(w, h, oldW, oldH);
            tallest = Math.max(tallest, h);
            board.setViewportHeight(tallest);
        }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        L.init(this);
        style = new WorkspaceStyle(this);
        preferences = getPreferences(MODE_PRIVATE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(WorkspaceStyle.CANVAS);
        getWindow().setNavigationBarColor(WorkspaceStyle.CANVAS);
        try {
            profiles = new JSONObject(preferences.getString("profiles", "{}"));
        } catch (JSONException corrupt) {
            profiles = new JSONObject();
        }
        boards = Board.read(preferences);

        root = new FrameLayout(this);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff141621, 0xff0b0c11, 0xff08090c}));
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                android.graphics.Insets cutout = insets.getInsets(android.view.WindowInsets.Type.displayCutout());
                android.graphics.Insets keyboard = insets.getInsets(android.view.WindowInsets.Type.ime());
                view.setPadding(cutout.left, cutout.top, cutout.right, Math.max(cutout.bottom, keyboard.bottom));
                return insets;
            });
        }
        setContentView(root);

        player = new PanelPlayer(this, () -> say(L.t("Video açılamadı. Bağlantıyı veya dosya biçimini kontrol et.")));
        pager = new Pager(this);
        root.addView(pager, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        dots = new Pager.Dots(this);
        root.addView(dots, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, style.dp(36),
                Gravity.BOTTOM));
        Button gear = Widgets.roundKey(style, R.drawable.ic_settings, "Ayarlar", false);
        gear.setAlpha(0.5f);
        gear.setOnClickListener(view -> openSettings());
        FrameLayout.LayoutParams corner = new FrameLayout.LayoutParams(style.dp(34), style.dp(34), Gravity.BOTTOM | Gravity.END);
        corner.setMargins(0, 0, style.dp(16), style.dp(2));
        root.addView(gear, corner);
        pager.setOnPageChanged(this::pageShown);
        dots.setOnLongClickListener(view -> {
            openSettings();
            return true;
        });

        banner = style.text("", 17, WorkspaceStyle.CANVAS, true);
        banner.setBackground(style.shape(WorkspaceStyle.ACCENT, android.graphics.Color.TRANSPARENT, 999));
        banner.setPadding(style.dp(22), style.dp(12), style.dp(22), style.dp(12));
        banner.setElevation(style.dp(8));
        banner.setVisibility(View.GONE);
        banner.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_ASSERTIVE);
        banner.setOnClickListener(view -> {
            banner.setVisibility(View.GONE);
            bannerAction.run();
        });
        FrameLayout.LayoutParams top = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        top.topMargin = style.dp(14);
        root.addView(banner, top);

        buildSettings();
        loadComputers();
        buildPages(Math.min(boards.size() - 1, Math.max(0, preferences.getInt("page", 0))));
        if (state != null && state.getBoolean("settings")) openSettings();
        String last = preferences.getString("selectedComputer", "");
        for (ComputerRow row : rows) if (row.id.equals(last) || rows.size() == 1) {
            selectComputer(row.id);
            break;
        }
        if (rows.isEmpty()) snapshot.state = L.t("Bilgisayar eşleştirilmedi");
        dispatch();
    }

    // ---- pages -------------------------------------------------------------------------------

    private void buildPages(int page) {
        boolean portrait = getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT;
        live.clear();
        stages.clear();
        if (player.getParent() instanceof ViewGroup) ((ViewGroup) player.getParent()).removeView(player);
        pager.removeAllViews();
        for (Board board : boards) {
            BoardView grid = new BoardView(this, style.dp(portrait ? 12 : 14));
            grid.setTag(board);
            int edge = style.dp(portrait ? 14 : 18);
            grid.setPadding(edge, edge, edge, style.dp(38));
            ArrayList<View> views = new ArrayList<>();
            FrameLayout stage = null;
            for (Board.Widget widget : board.ordered()) {
                View view = Widgets.create(this, style, this, widget);
                if (view instanceof Widgets.Live) live.add((Widgets.Live) view);
                if (stage == null) {
                    View found = view.findViewWithTag("video-stage");
                    if (found instanceof FrameLayout) stage = (FrameLayout) found;
                }
                views.add(view);
            }
            stages.add(stage);
            grid.place(board, portrait, views);
            pager.addView(new PageScroll(this, grid));
        }
        pager.show(page, false);
        pageShown(pager.current());
        dispatch();
    }

    private void pageShown(int page) {
        dots.set(boards.size(), page);
        preferences.edit().putInt("page", page).apply();
        if (theater != null) return;  // the full-screen player keeps the video
        FrameLayout stage = page < stages.size() ? stages.get(page) : null;
        if (stage != null) claimPlayer(stage);
        else {
            if (web != null) web.onPause();
            player.pause();
            if (player.getParent() instanceof ViewGroup) ((ViewGroup) player.getParent()).removeView(player);
        }
        View focused = getCurrentFocus();
        if (focused instanceof EditText) {
            android.view.inputmethod.InputMethodManager keyboard =
                    (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (keyboard != null) keyboard.hideSoftInputFromWindow(focused.getWindowToken(), 0);
            focused.clearFocus();
        }
    }

    private void dispatch() {
        snapshot.computers.clear();
        for (ComputerRow row : rows) snapshot.computers.add(new String[]{row.id, row.name, row.line});
        for (Widgets.Live widget : live) widget.update(snapshot);
    }

    @Override public void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        buildPages(pager.current());
    }

    // ---- settings layer ----------------------------------------------------------------------

    private void buildSettings() {
        settings = new FrameLayout(this);
        settings.setBackgroundColor(WorkspaceStyle.CANVAS);
        settings.setClickable(true);
        settings.setVisibility(View.GONE);
        LinearLayout frame = style.column();
        settings.addView(frame, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(style.dp(20), style.dp(14), style.dp(20), style.dp(10));
        android.widget.ImageView mark = new android.widget.ImageView(this);
        mark.setImageResource(R.drawable.ic_mark);
        bar.addView(mark, new LinearLayout.LayoutParams(style.dp(34), style.dp(34)));
        LinearLayout brand = style.column();
        brand.setPadding(style.dp(12), 0, 0, 0);
        brand.addView(style.text("PanelX", 20, WorkspaceStyle.INK, true));
        brand.addView(style.text("Mac’in kumandası, masandaki tablette.", 13, WorkspaceStyle.MUTED, false));
        bar.addView(brand, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        updateButton = style.pill("Tableti güncelle", false);
        updateButton.setTextColor(WorkspaceStyle.ACCENT);
        updateButton.setVisibility(View.GONE);
        updateButton.setOnClickListener(view -> updateTablet());
        LinearLayout.LayoutParams beside = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(44));
        beside.setMarginEnd(style.dp(8));
        bar.addView(updateButton, beside);
        Button done = style.pill("Panele dön", true);
        done.setOnClickListener(view -> closeSettings());
        bar.addView(done, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(44)));
        frame.addView(bar);

        LinearLayout split = new LinearLayout(this);
        frame.addView(split, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout menu = style.column();
        menu.setPadding(style.dp(14), style.dp(8), style.dp(8), style.dp(8));
        split.addView(menu, new LinearLayout.LayoutParams(style.dp(220), ViewGroup.LayoutParams.MATCH_PARENT));
        ScrollView content = new ScrollView(this);
        content.setClipToPadding(false);
        LinearLayout sections = style.column();
        sections.setPadding(style.dp(14), style.dp(8), style.dp(24), style.dp(40));
        content.addView(sections);
        split.addView(content, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));

        pagesSection = style.column();
        pagesSection.addView(style.text("Sayfalar", 30, WorkspaceStyle.INK, false));
        pagesSection.addView(style.text("Her sayfa 12 × 6 bir ızgaradır. Panelde sayfalar arasında parmağınla kaydır; "
                + "dikey tutuşta widget’lar alt alta dizilir.", 15, WorkspaceStyle.MUTED, false));
        editor = new BoardEditor(this, style, boards, () -> {
            layoutChanged = true;
            Board.write(preferences, boards);
        });
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        gap.topMargin = style.dp(16);
        pagesSection.addView(editor, gap);
        sections.addView(pagesSection);

        computersSection = style.column();
        buildComputers(computersSection);
        computersSection.setVisibility(View.GONE);
        sections.addView(computersSection);

        LinearLayout languageSection = style.column();
        buildLanguages(languageSection);
        languageSection.setVisibility(View.GONE);
        sections.addView(languageSection);

        String[] names = {"Sayfalar", "Bilgisayarlar", "Dil"};
        int[] icons = {R.drawable.ic_panel, R.drawable.ic_link, R.drawable.ic_settings};
        View[] targets = {pagesSection, computersSection, languageSection};
        Button[] entries = new Button[names.length];
        for (int i = 0; i < names.length; i++) {
            int index = i;
            entries[i] = style.button(names[i], false);
            entries[i].setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            entries[i].setSingleLine(true);
            entries[i].setEllipsize(android.text.TextUtils.TruncateAt.END);
            entries[i].setOnClickListener(view -> {
                for (int k = 0; k < targets.length; k++) {
                    targets[k].setVisibility(k == index ? View.VISIBLE : View.GONE);
                    menuState(entries[k], icons[k], k == index);
                }
                content.scrollTo(0, 0);
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            p.bottomMargin = style.dp(6);
            menu.addView(entries[i], p);
            menuState(entries[i], icons[i], i == 0);
        }
        root.addView(settings, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /** Language choice; the activity is rebuilt so every text is drawn again in the new language. */
    private void buildLanguages(LinearLayout section) {
        section.addView(style.text("Dil", 30, WorkspaceStyle.INK, false));
        section.addView(style.text("Panel, ayarlar ve bildirimler bu dilde gösterilir. Sistem dili seçiliyse tabletin dili kullanılır.",
                15, WorkspaceStyle.MUTED, false));
        FlowRow choices = new FlowRow(this, style.dp(8));
        String current = L.settings(this).getString("code", "");
        for (int i = 0; i < L.CODES.length; i++) {
            String code = L.CODES[i];
            Button choice = style.pill(L.NAMES[i], code.equals(current));
            choice.setOnClickListener(view -> {
                L.settings(this).edit().putString("code", code).apply();
                recreate();
            });
            choices.addView(choice, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(48)));
        }
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        gap.topMargin = style.dp(20);
        section.addView(choices, gap);
    }

    private void menuState(Button entry, int icon, boolean active) {
        entry.setTextColor(active ? WorkspaceStyle.INK : WorkspaceStyle.MUTED);
        style.setButtonBackground(entry, active ? 0x14ffffff : 0x00000000, 0x00000000);
        style.setIcon(entry, icon, 20, active ? WorkspaceStyle.ACCENT : WorkspaceStyle.MUTED);
    }

    private void buildComputers(LinearLayout section) {
        section.addView(style.text("Bilgisayarlar", 30, WorkspaceStyle.INK, false));
        section.addView(style.text("Mac’teki yönetim ekranında bir QR kodu veya eşleştirme anahtarı oluştur. "
                + "Bağlantı yalnızca yerel ağda ya da USB üzerinden kurulur.", 15, WorkspaceStyle.MUTED, false));
        TextView pairTitle = style.caption("Yeni bilgisayar", WorkspaceStyle.ACCENT);
        pairTitle.setPadding(0, style.dp(24), 0, style.dp(8));
        section.addView(pairTitle);
        EditText name = style.input("Tablet adı");
        name.setText(android.os.Build.MODEL);
        section.addView(name);
        EditText code = style.input("USB kodu veya Wi‑Fi anahtarı");
        pairingInput = code;
        code.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        code.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(150)});
        LinearLayout.LayoutParams spaced = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        spaced.topMargin = style.dp(8);
        section.addView(code, spaced);
        LinearLayout actions = new LinearLayout(this);
        LinearLayout.LayoutParams actionGap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        actionGap.topMargin = style.dp(12);
        section.addView(actions, actionGap);
        Button pair = style.pill("Eşleştir", true);
        actions.addView(pair, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(48)));
        if (getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_ANY)) {
            Button scan = style.pill("QR kodunu tara", false);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(48));
            p.setMarginStart(style.dp(8));
            actions.addView(scan, p);
            scan.setOnClickListener(view -> startActivityForResult(new Intent(this, QrActivity.class), SCAN_PAIRING));
        }
        pairingStatus = style.text("", 14, WorkspaceStyle.MUTED, false);
        pairingStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        pairingStatus.setPadding(0, style.dp(8), 0, 0);
        section.addView(pairingStatus);
        pair.setOnClickListener(view -> pair(name, code, pair));

        TextView savedTitle = style.caption("Kayıtlı", WorkspaceStyle.ACCENT);
        savedTitle.setPadding(0, style.dp(28), 0, style.dp(4));
        section.addView(savedTitle);
        savedComputers = style.column();
        section.addView(savedComputers);
    }

    private void pair(EditText name, EditText code, Button pair) {
        PairingKey key = PairingKey.parse(code.getText().toString().trim());
        String label = name.getText().toString().trim();
        if (key == null || label.isEmpty() || label.length() > 64) {
            pairingStatus.setText(L.t("Tablet adını ve geçerli USB kodunu veya Wi‑Fi anahtarını gir."));
            return;
        }
        pair.setEnabled(false);
        worker.execute(() -> {
            try {
                JSONObject body = new JSONObject().put("name", label).put("code", key.code);
                InetSocketAddress endpoint = null;
                if (key.isWireless()) {
                    endpoint = new WifiAgent(this).locate(key.agentId, key.port);
                    JSONObject peer = request(open(endpoint, "/v1/identify", key.pin), null, null);
                    if (!key.agentId.equals(peer.getString("id"))) throw new IOException("Wrong agent");
                }
                JSONObject result = request(open(endpoint, "/v1/pair", key.pin), null, body);
                String id = result.getJSONObject("agent").getString("id");
                if (key.isWireless() && (!key.agentId.equals(id) ||
                        !key.pin.equals(result.optString("wifiPin")))) throw new IOException("Wrong agent");
                runOnUiThread(() -> {
                    try {
                        profiles.put(id, result);
                        preferences.edit().putString("profiles", profiles.toString()).apply();
                        code.setText("");
                        loadComputers();
                        pairingStatus.setText(L.t("Bilgisayar eşleşti."));
                        selectComputer(id);
                    } catch (JSONException invalid) {
                        pairingStatus.setText(L.t("Bilgisayar profili kaydedilemedi."));
                    } finally {
                        pair.setEnabled(true);
                    }
                });
            } catch (Exception failed) {
                runOnUiThread(() -> {
                    pairingStatus.setText(L.t(key.isWireless()
                            ? "Wi‑Fi eşleşmesi başarısız. Aynı ağda olduğunu ve anahtarın süresini kontrol et."
                            : "Eşleşme başarısız. USB bağlantısını ve kodu kontrol et."));
                    pair.setEnabled(true);
                });
            }
        });
    }

    private void renderSavedComputers() {
        savedComputers.removeAllViews();
        if (rows.isEmpty()) {
            savedComputers.addView(style.text("Henüz kayıtlı bilgisayar yok.", 15, WorkspaceStyle.MUTED, false));
            return;
        }
        for (ComputerRow row : rows) {
            LinearLayout line = new LinearLayout(this);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setPadding(0, style.dp(10), 0, style.dp(10));
            LinearLayout text = style.column();
            boolean active = row.id.equals(selectedId);
            text.addView(style.text(row.name, 18, active ? WorkspaceStyle.ACCENT : WorkspaceStyle.INK, true));
            text.addView(style.text(row.line.isEmpty() ? "Bağlantı bekleniyor" : row.line, 14, WorkspaceStyle.MUTED, false));
            line.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            if (!active) {
                Button use = style.pill("Seç", false);
                use.setOnClickListener(view -> selectComputer(row.id));
                line.addView(use, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(44)));
            }
            Button forget = style.pill("Unut", false);
            forget.setTextColor(WorkspaceStyle.RED);
            forget.setContentDescription(L.f("{0} kaydını bu tabletten sil", row.name));
            forget.setOnClickListener(view -> new AlertDialog.Builder(this).setTitle(L.f("{0} unutulsun mu?", row.name))
                    .setMessage(L.t("Kayıt yalnızca bu tabletten silinir. Mac’teki eşleşmeyi kaldırmak için yönetim ekranını kullan."))
                    .setNegativeButton(L.t("Vazgeç"), null)
                    .setPositiveButton(L.t("Unut"), (d, w) -> {
                        profiles.remove(row.id);
                        preferences.edit().putString("profiles", profiles.toString()).apply();
                        if (row.id.equals(selectedId)) {
                            selectedId = "";
                            resetSnapshot(L.t("Bilgisayar seçilmedi"));
                        }
                        loadComputers();
                        dispatch();
                    }).show());
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(44));
            p.setMarginStart(style.dp(8));
            line.addView(forget, p);
            savedComputers.addView(line);
            View rule = new View(this);
            rule.setBackgroundColor(0x14ffffff);
            savedComputers.addView(rule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
        }
    }

    @Override public void openSettings() {
        editor.render();
        renderSavedComputers();
        settings.setVisibility(View.VISIBLE);
        settings.bringToFront();
        player.pause();
    }

    private void closeSettings() {
        settings.setVisibility(View.GONE);
        if (layoutChanged) {
            layoutChanged = false;
            buildPages(pager.current());
        }
    }

    @Override public void onBackPressed() {
        if (settings.getVisibility() == View.VISIBLE) closeSettings();
        else super.onBackPressed();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("settings", settings.getVisibility() == View.VISIBLE);
    }

    // ---- computers and live data -------------------------------------------------------------

    private void loadComputers() {
        rows.clear();
        Iterator<String> ids = profiles.keys();
        while (ids.hasNext()) {
            String id = ids.next();
            JSONObject profile = profiles.optJSONObject(id);
            if (profile != null && profile.optJSONObject("agent") != null) rows.add(new ComputerRow(id, profile));
        }
        if (savedComputers != null) renderSavedComputers();
    }

    private ComputerRow selectedRow() {
        for (ComputerRow row : rows) if (row.id.equals(selectedId)) return row;
        return null;
    }

    private void resetSnapshot(String state) {
        snapshot.computerId = selectedId;
        ComputerRow row = selectedRow();
        snapshot.computerName = row == null ? "" : row.name;
        snapshot.transport = "";
        snapshot.state = state;
        snapshot.data = null;
        snapshot.videos = null;
        snapshot.cpu = new float[0];
        snapshot.gpu = new float[0];
        snapshot.received = new float[0];
        snapshot.sent = new float[0];
        snapshot.memory = new float[0];
        waitingSessions = null;
    }

    /** Announces sessions that newly started waiting for an answer; ones already waiting on connect stay quiet. */
    private void announceWaiting(JSONObject data) {
        JSONObject ai = data.optJSONObject("ai");
        JSONArray sessions = ai == null ? null : ai.optJSONArray("sessions");
        java.util.Set<String> now = new java.util.HashSet<>();
        ArrayList<String> fresh = new ArrayList<>();
        for (int i = 0; sessions != null && i < sessions.length(); i++) {
            JSONObject session = sessions.optJSONObject(i);
            if (session == null || !"waiting".equals(session.optString("state"))) continue;
            String key = session.optString("tool") + "|" + session.optString("title") + "|" + session.optString("project");
            now.add(key);
            if (waitingSessions != null && !waitingSessions.contains(key)) {
                fresh.add(session.optString("tool") + " · " + session.optString("title"));
            }
        }
        waitingSessions = now;
        // Open questions from the Claude Code hook are actionable, so each new one is announced.
        JSONArray requests = ai == null ? null : ai.optJSONArray("requests");
        java.util.Set<String> open = new java.util.HashSet<>();
        int questions = 0;
        for (int i = 0; requests != null && i < requests.length(); i++) {
            JSONObject request = requests.optJSONObject(i);
            if (request == null) continue;
            open.add(request.optString("id"));
            if (knownQuestions.add(request.optString("id"))) {
                fresh.add(0, ("permission".equals(request.optString("kind"))
                        ? L.f("İzin istiyor: {0}", L.t(request.optString("tool"))) : L.t("Cevabını bekliyor"))
                        + " · " + request.optString("project"));
                questions++;
            }
        }
        knownQuestions.retainAll(open);
        if (fresh.isEmpty()) return;
        String first = fresh.get(0);
        boolean question = questions > 0;
        banner.setText("●  " + (fresh.size() == 1 ? (question ? first : L.f("{0} cevap bekliyor", first))
                : L.f("{0} yapay zekâ bildirimi", fresh.size())) + "  ›");
        bannerAction = this::showAiPage;
        banner.setVisibility(View.VISIBLE);
        banner.bringToFront();
        banner.removeCallbacks(hideBanner);
        banner.postDelayed(hideBanner, 12000);
        try {
            android.media.Ringtone tone = android.media.RingtoneManager.getRingtone(this,
                    android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION));
            if (tone != null) tone.play();
        } catch (RuntimeException silent) {
            // A tablet without a notification sound still shows the banner.
        }
    }

    private final Runnable hideBanner = () -> banner.setVisibility(View.GONE);

    /** A newer tablet app on the Mac shows once as a banner and stays as a button in Settings. */
    private void offerTabletUpdate(JSONObject status) {
        tabletUpdate = TabletUpdate.offered(this, status);
        updateButton.setVisibility(tabletUpdate == null ? View.GONE : View.VISIBLE);
        if (tabletUpdate == null) return;
        updateButton.setText(L.f("Tableti güncelle ({0})", tabletUpdate.optString("version")));
        int code = tabletUpdate.optInt("versionCode");
        if (code == announcedUpdate) return;
        announcedUpdate = code;
        banner.setText("●  " + L.f("Tablet uygulamasının {0} sürümü hazır. Kurmak için dokun.", tabletUpdate.optString("version")) + "  ›");
        bannerAction = this::updateTablet;
        banner.setVisibility(View.VISIBLE);
        banner.bringToFront();
        banner.removeCallbacks(hideBanner);
        banner.postDelayed(hideBanner, 15000);
    }

    /** Fetches the APK from the paired Mac, checks its digest and hands it to Android's installer. */
    private void updateTablet() {
        JSONObject offer = tabletUpdate;
        ComputerRow row = selectedRow();
        if (offer == null || row == null || !snapshot.online()) {
            say("Bilgisayar bağlı değil.");
            return;
        }
        say("Güncelleme indiriliyor…");
        InetSocketAddress address = "USB".equals(snapshot.transport) ? null : selectedEndpoint();
        worker.execute(() -> {
            try {
                HttpURLConnection http = open(address, "/v1/update/apk", row.pin);
                http.setRequestProperty("Authorization", "Bearer " + row.token);
                http.setConnectTimeout(5000);
                http.setReadTimeout(30000);
                byte[] apk;
                try (InputStream stream = http.getInputStream()) {
                    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                    byte[] buffer = new byte[65536];
                    int count;
                    while ((count = stream.read(buffer)) != -1) {
                        bytes.write(buffer, 0, count);
                        if (bytes.size() > 100_000_000) throw new IOException("too large");
                    }
                    apk = bytes.toByteArray();
                } finally {
                    http.disconnect();
                }
                if (!TabletUpdate.sha256(apk).equals(offer.optString("sha256"))) throw new IOException("digest mismatch");
                runOnUiThread(() -> {
                    try {
                        TabletUpdate.install(this, apk);
                    } catch (IOException | RuntimeException failed) {
                        say("Güncelleme kurulamadı.");
                    }
                });
            } catch (Exception failed) {
                runOnUiThread(() -> say("Güncelleme indirilemedi."));
            }
        });
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        String message = TabletUpdate.handle(this, intent);
        if (message != null) say(message);
    }

    /** Jumps to the first page that holds the AI sessions widget, where questions can be answered. */
    private void showAiPage() {
        if (settings.getVisibility() == View.VISIBLE) closeSettings();
        for (int i = 0; i < boards.size(); i++) {
            for (Board.Widget widget : boards.get(i).widgets) {
                if (widget.kind == Board.Kind.AI_SESSIONS) {
                    pager.show(i, true);
                    return;
                }
            }
        }
    }

    @Override public void selectComputer(String id) {
        selectedId = id;
        preferences.edit().putString("selectedComputer", id).apply();
        resetSnapshot(L.t("Bağlanıyor…"));
        int current = ++selection;
        castSeen = null;
        if (savedComputers != null) renderSavedComputers();
        dispatch();
        ComputerRow row = selectedRow();
        if (row == null) return;
        worker.execute(() -> {
            try {
                ConnectionStatus connected = connect(row);
                JSONObject videos = request(open(connected.endpoint, "/v1/videos", row.pin), row.token, null);
                runOnUiThread(() -> {
                    if (current != selection || isDestroyed()) return;
                    snapshot.videos = videos;
                    apply(row, connected);
                });
            } catch (Exception failed) {
                runOnUiThread(() -> {
                    if (current != selection || isDestroyed()) return;
                    snapshot.state = L.t("Bilgisayara erişilemedi");
                    dispatch();
                });
            }
        });
        pollComputers();
    }

    private static float[] push(float[] values, float value) {
        int size = Math.min(HISTORY, values.length + 1);
        float[] next = new float[size];
        System.arraycopy(values, values.length - (size - 1), next, 0, size - 1);
        next[size - 1] = value;
        return next;
    }

    /** Stores a fresh status and redraws widgets when it belongs to the selected computer. */
    private void apply(ComputerRow row, ConnectionStatus connected) {
        if (!rows.contains(row)) return;
        JSONObject agent = connected.data.optJSONObject("agent");
        if (agent != null && !agent.optString("name", row.name).equals(row.name)) {
            row.name = agent.optString("name", row.name);
            try {
                JSONObject profile = profiles.optJSONObject(row.id);
                if (profile != null) {
                    profile.put("agent", agent);
                    preferences.edit().putString("profiles", profiles.toString()).apply();
                }
            } catch (JSONException ignored) {}
        }
        JSONObject metrics = connected.data.optJSONObject("metrics");
        StringBuilder line = new StringBuilder(connected.transport());
        if (metrics != null && metrics.has("cpuPercent")) {
            line.append(" · ").append(L.f("İşlemci %{0}", Math.round(metrics.optDouble("cpuPercent"))));
        }
        row.line = line.toString();
        if (!row.id.equals(selectedId)) {
            dispatch();
            return;
        }
        // The Mac's current name; the one saved at pairing may be out of date.
        JSONObject agentInfo = connected.data == null ? null : connected.data.optJSONObject("agent");
        String liveName = agentInfo == null ? "" : agentInfo.optString("name", "").trim();
        snapshot.computerName = liveName.isEmpty() ? row.name : liveName;
        snapshot.transport = connected.transport();
        snapshot.state = L.t("Bağlı");
        snapshot.data = connected.data;
        announceWaiting(connected.data);
        offerTabletUpdate(connected.data);
        playCast(connected.data);
        if (metrics != null) {
            snapshot.cpu = push(snapshot.cpu, (float) metrics.optDouble("cpuPercent", 0));
            JSONObject gpu = metrics.optJSONObject("gpu");
            if (gpu != null) snapshot.gpu = push(snapshot.gpu, gpu.optInt("percent"));
            JSONObject memory = metrics.optJSONObject("memory");
            if (memory != null && memory.optLong("total") > 0) {
                snapshot.memory = push(snapshot.memory, 100f * memory.optLong("used") / memory.optLong("total"));
            }
            JSONObject network = metrics.optJSONObject("network");
            if (network != null) {
                snapshot.received = push(snapshot.received, (float) network.optDouble("receivedPerSecond", 0));
                snapshot.sent = push(snapshot.sent, (float) network.optDouble("sentPerSecond", 0));
            }
        }
        dispatch();
    }

    private ConnectionStatus connect(ComputerRow row) throws Exception {
        if (row.pin.matches("[a-f0-9]{64}")) {
            InetSocketAddress endpoint = endpoints.get(row.id);
            if (endpoint != null) {
                try {
                    return probe(row, endpoint);
                } catch (Exception stale) {
                    endpoints.remove(row.id, endpoint);
                }
            }
            try {
                WifiAgent wifi = new WifiAgent(this);
                endpoint = wifi.locate(row.id, row.wifiPort);
                ConnectionStatus result = probe(row, endpoint);
                endpoints.put(row.id, endpoint);
                return result;
            } catch (InterruptedException interrupted) {
                throw interrupted;
            } catch (Exception unavailable) {
                // A docked tablet can use the same paired agent through USB.
            }
        }
        JSONObject identity = request(usb("/v1/identify"), null, null);
        if (!row.id.equals(identity.getString("id"))) throw new IOException("Wrong USB agent");
        return probe(row, null);
    }

    private ConnectionStatus probe(ComputerRow row, InetSocketAddress endpoint) throws Exception {
        JSONObject data = request(open(endpoint, "/v1/status", row.pin), row.token, null);
        if (!row.id.equals(data.getJSONObject("agent").getString("id"))) throw new IOException("Wrong agent");
        return new ConnectionStatus(endpoint, data);
    }

    private final Runnable refresh = this::pollComputers;

    /** The selected computer refreshes every two seconds for live charts; the others every twenty. */
    private void pollComputers() {
        if (!monitoring || polling || rows.isEmpty()) return;
        timer.removeCallbacks(refresh);
        polling = true;
        boolean everyone = cycle++ % 10 == 0;
        ArrayList<ComputerRow> batch = new ArrayList<>();
        for (ComputerRow row : rows) if (everyone || row.id.equals(selectedId)) batch.add(row);
        monitor.execute(() -> {
            try {
                for (ComputerRow row : batch) {
                    if (Thread.currentThread().isInterrupted()) return;
                    try {
                        ConnectionStatus connected = connect(row);
                        runOnUiThread(() -> { if (monitoring) apply(row, connected); });
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        return;
                    } catch (Exception offline) {
                        runOnUiThread(() -> {
                            if (!monitoring || !rows.contains(row)) return;
                            row.line = L.t("Çevrimdışı");
                            if (row.id.equals(selectedId)) {
                                snapshot.transport = "";
                                snapshot.state = L.t("Çevrimdışı");
                            }
                            dispatch();
                        });
                    }
                }
            } finally {
                runOnUiThread(() -> {
                    polling = false;
                    if (monitoring) timer.postDelayed(refresh, FAST);
                });
            }
        });
    }

    private InetSocketAddress selectedEndpoint() { return endpoints.get(selectedId); }

    /** Sends a command to the selected computer over the transport the last status used. */
    private void command(String path, JSONObject body, String failure, Consumer<String> done, String success) {
        ComputerRow row = selectedRow();
        if (row == null || !snapshot.online()) {
            say(L.t("Bilgisayar bağlı değil."));
            return;
        }
        InetSocketAddress address = "USB".equals(snapshot.transport) ? null : selectedEndpoint();
        worker.execute(() -> {
            String message;
            try {
                request(open(address, path, row.pin), row.token, body);
                message = L.t(success);
            } catch (AgentRefusal refusal) {
                message = L.t(refusal.reason != null && !refusal.reason.isEmpty() ? refusal.reason : failure);
            } catch (Exception error) {
                message = L.t(failure);
            }
            String result = message;
            runOnUiThread(() -> {
                if (done != null) done.accept(result);
                else if (result != null) say(result);
            });
        });
    }

    @Override public Widgets.Snapshot snapshot() { return snapshot; }

    @Override public void audio(String action) {
        try {
            command("/v1/audio", new JSONObject().put("action", action), "Bilgisayarın sesi değiştirilemedi.", null, null);
        } catch (JSONException ignored) {}
    }

    @Override public void aiAnswer(JSONObject answer, Consumer<String> done) {
        command("/v1/ai/answer", answer, "Cevap gönderilemedi.", message -> {
            done.accept(message);
            timer.postDelayed(this::refreshSelected, 400);
        }, null);
    }

    @Override public void volume(int level) {
        try {
            command("/v1/audio", new JSONObject().put("action", "set").put("level", Math.max(0, Math.min(100, level))),
                    "Bilgisayarın sesi değiştirilemedi.", null, null);
        } catch (JSONException ignored) {}
    }

    @Override public void activateApp(String bundle) {
        try {
            command("/v1/apps", new JSONObject().put("bundle", bundle), "Uygulama öne getirilemedi.", message -> {
                if (message != null) say(message);
                timer.postDelayed(this::refreshSelected, 400);
            }, null);
        } catch (JSONException ignored) {}
    }

    @Override public void toggle(String id) {
        try {
            command("/v1/toggle", new JSONObject().put("id", id), "Değiştirilemedi.", message -> {
                if (message != null) say(message);
                timer.postDelayed(this::refreshSelected, 400);
            }, null);
        } catch (JSONException ignored) {}
    }

    @Override public void fetch(String path, Consumer<JSONObject> done) {
        ComputerRow row = selectedRow();
        if (row == null || !snapshot.online()) {
            done.accept(null);
            return;
        }
        InetSocketAddress address = "USB".equals(snapshot.transport) ? null : selectedEndpoint();
        worker.execute(() -> {
            JSONObject reply;
            try {
                HttpURLConnection http = open(address, path, row.pin);
                http.setConnectTimeout(4000);
                http.setReadTimeout(12000);
                reply = request(http, row.token, null);
            } catch (Exception failed) {
                reply = null;
            }
            JSONObject result = reply;
            runOnUiThread(() -> done.accept(result));
        });
    }

    @Override public void media(String action, double position) {
        try {
            JSONObject body = new JSONObject().put("action", action);
            if (position >= 0) body.put("position", position);
            command("/v1/media", body, "Çalan parça kontrol edilemedi.", message -> {
                if (message != null) say(message);
                timer.postDelayed(this::refreshSelected, 350);
            }, null);
        } catch (JSONException ignored) {}
    }

    private final android.util.LruCache<String, android.graphics.Bitmap> covers = new android.util.LruCache<>(48);

    @Override public void artwork(String id, Consumer<android.graphics.Bitmap> done) {
        if (!id.matches("[A-Za-z0-9]{1,40}")) {
            done.accept(null);
            return;
        }
        image("/v1/media/art/" + id, done);
    }

    @Override public void image(String path, Consumer<android.graphics.Bitmap> done) {
        ComputerRow row = selectedRow();
        if (row == null || !snapshot.online() || !path.matches("/v1/[a-z]+/[a-z]+/[A-Za-z0-9-]{1,40}")) {
            done.accept(null);
            return;
        }
        String key = row.id + path;
        android.graphics.Bitmap cached = covers.get(key);
        if (cached != null) {
            done.accept(cached);
            return;
        }
        InetSocketAddress address = "USB".equals(snapshot.transport) ? null : selectedEndpoint();
        worker.execute(() -> {
            android.graphics.Bitmap image = null;
            try {
                HttpURLConnection http = open(address, path, row.pin);
                http.setRequestProperty("Authorization", "Bearer " + row.token);
                http.setConnectTimeout(4000);
                http.setReadTimeout(8000);
                try (InputStream stream = http.getInputStream()) {
                    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                    byte[] buffer = new byte[32768];
                    int count;
                    while ((count = stream.read(buffer)) != -1) {
                        bytes.write(buffer, 0, count);
                        if (bytes.size() > 3_000_000) throw new IOException("too large");
                    }
                    byte[] data = bytes.toByteArray();
                    android.graphics.BitmapFactory.Options bounds = new android.graphics.BitmapFactory.Options();
                    bounds.inJustDecodeBounds = true;
                    android.graphics.BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
                    android.graphics.BitmapFactory.Options options = new android.graphics.BitmapFactory.Options();
                    options.inSampleSize = Math.max(1, Math.max(bounds.outWidth, bounds.outHeight) / 600);
                    image = android.graphics.BitmapFactory.decodeByteArray(data, 0, data.length, options);
                } finally {
                    http.disconnect();
                }
            } catch (Exception ignored) {
                // The placeholder stays; the next track change tries again.
            }
            android.graphics.Bitmap result = image;
            runOnUiThread(() -> {
                if (result != null) covers.put(key, result);
                done.accept(result);
            });
        });
    }

    @Override public void launch(String id, String title) {
        try {
            command("/v1/shortcut", new JSONObject().put("id", id), "Kısayol çalıştırılamadı.", null, L.f("{0} açılıyor.", title));
        } catch (JSONException ignored) {}
    }

    @Override public void home(String id, boolean on, Consumer<String> result) {
        try {
            command("/v1/home", new JSONObject().put("id", id).put("enabled", on), "Cihaz değiştirilemedi.",
                    result, "İstek gönderildi.");
        } catch (JSONException ignored) {}
    }

    @Override public void touchbar(String bundle, String key, Runnable done) {
        try {
            command("/v1/touchbar", new JSONObject().put("bundle", bundle).put("key", key), "Tuş gönderilemedi.",
                    message -> {
                        done.run();
                        if (message != null) say(message);
                        // The key may have brought another app to the front; refresh the strip right away.
                        timer.postDelayed(this::refreshSelected, 350);
                    }, null);
        } catch (JSONException ignored) {
            done.run();
        }
    }

    private void refreshSelected() {
        ComputerRow row = selectedRow();
        if (row == null || !monitoring) return;
        monitor.execute(() -> {
            try {
                ConnectionStatus connected = connect(row);
                runOnUiThread(() -> { if (monitoring) apply(row, connected); });
            } catch (Exception ignored) {
                // The regular poll reports the outage.
            }
        });
    }

    @Override public void pickTabletVideo() {
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("video/*"), PICK_VIDEO);
    }

    @Override public void play(JSONObject source, boolean file) {
        ComputerRow row = selectedRow();
        if (file) {
            String path = source.optString("path");
            if (row == null || !path.matches("/v1/video/[A-Za-z0-9._~%+-]+")) return;
            closeWeb();
            InetSocketAddress address = "USB".equals(snapshot.transport) ? null : selectedEndpoint();
            player.play(new RangeVideo(() -> open(address, path, row.pin), row.token));
            return;
        }
        String raw = source.optString("url");
        boolean direct = "stream".equals(source.optString("kind"));
        if (!VideoLink.accepts(raw, direct)) return;
        Uri uri = Uri.parse(raw).normalizeScheme();
        String youtube = direct ? null : VideoLink.youtubeEmbed(raw);
        if (youtube != null && showWeb(youtube)) return;
        closeWeb();
        if (direct) {
            player.play(uri);
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (android.content.ActivityNotFoundException missing) {
            say(L.t("Bu bağlantıyı açacak tarayıcı bulunamadı."));
        }
    }

    // ---- YouTube in the video widget ---------------------------------------------------------

    private android.webkit.WebView web;

    /** Plays a YouTube embed in the page's video widget; false when no page has one. */
    private boolean showWeb(String embed) {
        FrameLayout stage = videoStage();
        if (stage == null) return false;
        player.clear();
        if (web == null) {
            web = new android.webkit.WebView(this);
            android.webkit.WebSettings settings = web.getSettings();
            settings.setJavaScriptEnabled(true);
            settings.setDomStorageEnabled(true);
            settings.setMediaPlaybackRequiresUserGesture(false);
            web.setBackgroundColor(0xff05060a);
            web.setWebChromeClient(new android.webkit.WebChromeClient());
            web.setWebViewClient(new android.webkit.WebViewClient() {
                // Stay inside the player: links out of it (YouTube logo, "Watch on YouTube") open the YouTube app.
                @Override public boolean shouldOverrideUrlLoading(android.webkit.WebView view,
                                                                  android.webkit.WebResourceRequest request) {
                    String host = request.getUrl().getHost();
                    if (host != null && host.endsWith("youtube-nocookie.com")) return false;
                    try { startActivity(new Intent(Intent.ACTION_VIEW, request.getUrl())); }
                    catch (android.content.ActivityNotFoundException ignored) {}
                    return true;
                }
            });
        }
        attachWeb(stage);
        // YouTube asks embedders to identify themselves; an app does it with its package name as the referrer.
        java.util.Map<String, String> headers = new java.util.HashMap<>();
        headers.put("Referer", "https://" + getPackageName());
        web.loadUrl(embed, headers);
        return true;
    }

    private void attachWeb(FrameLayout stage) {
        if (web == null || web.getParent() == stage) return;
        if (web.getParent() instanceof ViewGroup) ((ViewGroup) web.getParent()).removeView(web);
        stage.addView(web, stage == theater ? 0 : stage.getChildCount(), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        web.onResume();
    }

    private void closeWeb() {
        if (web == null) return;
        if (web.getParent() instanceof ViewGroup) ((ViewGroup) web.getParent()).removeView(web);
        web.loadUrl("about:blank");
        web.destroy();
        web = null;
    }

    /**
     * The current page's video stage, or the first page that has one (the panel moves there). Without any video
     * widget, a full-screen stage opens over the panel with a close button.
     */
    private FrameLayout videoStage() {
        if (theater != null) return theater;
        int page = pager.current();
        if (page < stages.size() && stages.get(page) != null) return stages.get(page);
        for (int i = 0; i < stages.size(); i++) {
            if (stages.get(i) != null) {
                if (settings.getVisibility() == View.VISIBLE) closeSettings();
                pager.show(i, true);
                return stages.get(i);
            }
        }
        return openTheater();
    }

    private FrameLayout theater;

    private FrameLayout openTheater() {
        if (settings.getVisibility() == View.VISIBLE) closeSettings();
        FrameLayout root = findViewById(android.R.id.content);
        theater = new FrameLayout(this);
        theater.setBackgroundColor(0xff000000);
        theater.setClickable(true);
        root.addView(theater, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        TextView close = style.text("✕", 22, WorkspaceStyle.INK, true);
        close.setGravity(Gravity.CENTER);
        close.setBackground(style.shape(0x99000000, 0x33ffffff, 26));
        close.setContentDescription(L.t("Videoyu kapat"));
        close.setOnClickListener(v -> closeTheater());
        FrameLayout.LayoutParams corner = new FrameLayout.LayoutParams(style.dp(52), style.dp(52), Gravity.TOP | Gravity.END);
        corner.setMargins(0, style.dp(18), style.dp(18), 0);
        theater.addView(close, corner);
        return theater;
    }

    private void closeTheater() {
        if (theater == null) return;
        player.clear();
        closeWeb();
        if (player.getParent() == theater) theater.removeView(player);
        ((ViewGroup) theater.getParent()).removeView(theater);
        theater = null;
        pageShown(pager.current());
    }

    // ---- videos sent from the Mac --------------------------------------------------------------

    private String castSeen;

    /** Plays a video the Mac's management page sent, once; on first contact, only a request from the last half minute. */
    private void playCast(JSONObject data) {
        JSONObject cast = data == null ? null : data.optJSONObject("cast");
        if (cast == null) return;
        String id = cast.optString("id");
        boolean first = castSeen == null;
        if (id.equals(castSeen)) return;
        castSeen = id;
        if (first && cast.optInt("age") > 30) return;
        JSONObject source = cast.optJSONObject("source");
        if (source == null) return;
        boolean file = source.has("path");
        if (file || VideoLink.youtubeEmbed(source.optString("url")) == null) {
            FrameLayout stage = videoStage();
            if (stage != null) claimPlayer(stage);
        }
        play(source, file);
        say(L.f("Oynatılıyor: {0}", source.optString("title")));
    }

    @Override public void claimPlayer(FrameLayout stage) {
        if (web != null) {
            attachWeb(stage);
            web.onResume();
        }
        if (player.getParent() == stage) return;
        if (player.getParent() instanceof ViewGroup) ((ViewGroup) player.getParent()).removeView(player);
        stage.addView(player, stage == theater ? 0 : stage.getChildCount(), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    @Override public PanelPlayer player() { return player; }

    @Override public void say(String message) {
        if (message != null && !isDestroyed()) Toast.makeText(this, L.t(message), Toast.LENGTH_SHORT).show();
    }

    @Override public String pageName(View widget) {
        for (View view = widget; view != null; view = view.getParent() instanceof View ? (View) view.getParent() : null) {
            if (view.getTag() instanceof Board) return ((Board) view.getTag()).name;
        }
        return "";
    }

    // ---- transport ---------------------------------------------------------------------------

    private HttpURLConnection open(InetSocketAddress address, String path, String pin) throws Exception {
        return address == null ? usb(path) : WifiAgent.connect(address, path, pin);
    }

    private HttpURLConnection usb(String path) throws IOException {
        return (HttpURLConnection) new URL("http://127.0.0.1:8767" + path).openConnection(Proxy.NO_PROXY);
    }

    private JSONObject request(HttpURLConnection http, String token, JSONObject body) throws Exception {
        http.setInstanceFollowRedirects(false);
        if (http.getConnectTimeout() == 0) http.setConnectTimeout(3000);
        if (http.getReadTimeout() == 0) http.setReadTimeout(3000);
        try {
            if (token != null) http.setRequestProperty("Authorization", "Bearer " + token);
            if (body != null) {
                http.setRequestMethod("POST");
                http.setDoOutput(true);
                http.setRequestProperty("Content-Type", "application/json");
                try (java.io.OutputStream stream = http.getOutputStream()) {
                    stream.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
            }
            if (http.getResponseCode() / 100 != 2) {
                String reason = null;
                try (InputStream error = http.getErrorStream()) {
                    if (error != null) {
                        byte[] buffer = new byte[4096];
                        int count = error.read(buffer);
                        if (count > 0) {
                            JSONObject reply = new JSONObject(new String(buffer, 0, count, StandardCharsets.UTF_8));
                            reason = reply.optString("message", reply.optString("error", null));
                        }
                    }
                } catch (IOException | JSONException unreadable) {
                    reason = null;
                }
                throw new AgentRefusal(reason);
            }
            try (InputStream stream = http.getInputStream()) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buffer = new byte[1024];
                int count;
                while ((count = stream.read(buffer)) != -1) {
                    bytes.write(buffer, 0, count);
                    if (bytes.size() > 262144) throw new IOException("Yanıt çok büyük");
                }
                return new JSONObject(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
            }
        } finally {
            http.disconnect();
        }
    }

    // ---- lifecycle ---------------------------------------------------------------------------

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == SCAN_PAIRING && result == RESULT_OK && data != null) {
            String key = data.getStringExtra(QrActivity.RESULT_KEY);
            if (key != null) {
                pairingInput.setText(key);
                openSettings();
                pairingStatus.setText(L.t("Anahtar okundu. Eşleştir düğmesine dokun."));
            }
        } else if (request == PICK_VIDEO && result == RESULT_OK && data != null && data.getData() != null) {
            player.play(data.getData());
        }
    }

    private void immersive() {
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            android.view.WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                controller.hide(android.view.WindowInsets.Type.systemBars());
                controller.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) immersive();
    }

    @Override protected void onStart() {
        super.onStart();
        monitoring = true;
        immersive();
        pollComputers();
    }

    @Override protected void onStop() {
        monitoring = false;
        timer.removeCallbacks(refresh);
        super.onStop();
        if (player != null) player.pause();
    }

    @Override protected void onDestroy() {
        worker.shutdownNow();
        monitor.shutdownNow();
        if (player != null) player.clear();
        super.onDestroy();
    }
}
