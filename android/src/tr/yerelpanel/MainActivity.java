package tr.yerelpanel;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.widget.GridLayout;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.net.Uri;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.HorizontalScrollView;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.URL;
import java.net.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.EnumMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int PICK_VIDEO = 2;
    private static final int SCAN_PAIRING = 3;
    private static final int INK = WorkspaceStyle.INK;
    private static final int ACCENT = WorkspaceStyle.ACCENT;
    private static final int PANEL = 0, DESK = 1, SETTINGS = 2;
    private static final String[] PAGE_NAMES = {"Panel", "Masa", "Ayarlar"};
    private static final int[] PAGE_ICONS = {R.drawable.ic_mark, R.drawable.ic_video, R.drawable.ic_link};
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ExecutorService monitor = Executors.newSingleThreadExecutor();
    private final Handler timer = new Handler(Looper.getMainLooper());
    private final Map<String, InetSocketAddress> endpoints = new ConcurrentHashMap<>();
    private final ArrayList<ComputerRow> rows = new ArrayList<>();
    private boolean monitoring;
    private boolean polling;
    private String selectedId;
    private String visibleControls = "";
    private String visibleWebhooks = "";
    private String visibleHome = "";

    private static final class ComputerRow {
        final String id, pin, token;
        final int wifiPort;
        final Button button;
        final LinearLayout card;
        final TextView details;

        ComputerRow(String id, JSONObject profile, LinearLayout card, Button button, TextView details) {
            this.id = id;
            this.pin = profile.optString("wifiPin");
            this.token = profile.optString("token");
            this.wifiPort = profile.optInt("wifiPort", 8768);
            this.card = card;
            this.button = button;
            this.details = details;
        }
    }

    private static final class ConnectionStatus {
        final InetSocketAddress endpoint;
        final JSONObject data;

        ConnectionStatus(InetSocketAddress endpoint, JSONObject data) {
            this.endpoint = endpoint;
            this.data = data;
        }

        String transport() { return endpoint == null ? "USB" : "Wi-Fi"; }
    }
    private final Map<DashboardLayout.Module, View> modules = new EnumMap<>(DashboardLayout.Module.class);
    private final ScrollView[] pages = new ScrollView[3];
    private final Button[] navigation = new Button[3];
    private SharedPreferences preferences;
    private WorkspaceStyle style;
    private FrameLayout viewport;
    private LinearLayout dashboardBody;
    private LinearLayout savedComputers;
    private Button layoutPicker;
    private Button pairFromPanel;
    private LayoutEditor layoutEditor;
    private ArrayList<DashboardLayout> screens;
    private DashboardLayout activeScreen;
    private TextView pairingStatus;
    private boolean wideWorkspace;
    private int currentPage = PANEL;
    private JSONObject profiles;
    private GridLayout profileList;
    private TextView status;
    private PanelPlayer player;
    private DeskTools deskTools;
    private EditText pairingInput;
    private LinearLayout videoSources;
    private LinearLayout webhookSection;
    private GridLayout webhookList;
    private LinearLayout homeSection;
    private GridLayout homeDevices;
    private int selection;
    private LinearLayout quickControls;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        style = new WorkspaceStyle(this);
        wideWorkspace = getResources().getConfiguration().screenWidthDp >= 720;
        preferences = getPreferences(MODE_PRIVATE);
        getWindow().setStatusBarColor(WorkspaceStyle.CANVAS);
        getWindow().setNavigationBarColor(WorkspaceStyle.CANVAS);
        try {
            profiles = new JSONObject(preferences.getString("profiles", "{}"));
        } catch (JSONException corrupt) {
            profiles = new JSONObject();
        }
        screens = DashboardLayout.read(preferences);
        activeScreen = screens.get(0);
        String savedScreen = preferences.getString("activeDashboard", "");
        for (DashboardLayout layout : screens) if (layout.id.equals(savedScreen)) activeScreen = layout;

        LinearLayout shell = style.column();
        shell.setBackgroundColor(WorkspaceStyle.CANVAS);
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            shell.setOnApplyWindowInsetsListener((view, insets) -> {
                android.graphics.Insets safe = insets.getInsets(android.view.WindowInsets.Type.systemBars()
                        | android.view.WindowInsets.Type.displayCutout());
                android.graphics.Insets keyboard = insets.getInsets(android.view.WindowInsets.Type.ime());
                view.setPadding(safe.left, safe.top, safe.right, Math.max(safe.bottom, keyboard.bottom));
                return insets;
            });
        }
        setContentView(shell);
        shell.addView(brandBar());

        LinearLayout middle = new LinearLayout(this);
        viewport = new FrameLayout(this);
        LinearLayout nav = navigationBar();
        if (wideWorkspace) {
            middle.addView(nav, new LinearLayout.LayoutParams(dp(142), ViewGroup.LayoutParams.MATCH_PARENT));
        }
        middle.addView(viewport, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        shell.addView(middle, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        if (!wideWorkspace) shell.addView(nav);

        buildPanel(newPage(PANEL));
        LinearLayout desk = newPage(DESK);
        desk.addView(style.text("Masa", 34, INK, true));
        deskTools = new DeskTools(this);
        addGap(desk, deskTools);
        buildSettings(newPage(SETTINGS));
        showProfiles();
        showPage(state == null ? PANEL : state.getInt("selectedPage", PANEL));
        String lastComputer = preferences.getString("selectedComputer", "");
        for (ComputerRow row : rows) if (row.id.equals(lastComputer) || rows.size() == 1) {
            select(row);
            break;
        }
    }

    private LinearLayout brandBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(android.view.Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(16), dp(8), dp(16), dp(8));
        android.widget.ImageView mark = new android.widget.ImageView(this);
        mark.setImageResource(R.drawable.ic_mark);
        bar.addView(mark, new LinearLayout.LayoutParams(dp(36), dp(36)));
        TextView name = style.text("Yerel Panel", 20, INK, true);
        name.setPadding(dp(10), 0, 0, 0);
        bar.addView(name);
        return bar;
    }

    private LinearLayout navigationBar() {
        LinearLayout rail = new LinearLayout(this);
        rail.setOrientation(wideWorkspace ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        rail.setPadding(dp(8), dp(8), dp(8), dp(8));
        rail.setBackgroundColor(WorkspaceStyle.SURFACE);
        for (int i = 0; i < navigation.length; i++) {
            int page = i;
            Button tab = style.button(PAGE_NAMES[i], false);
            tab.setCompoundDrawablesRelativeWithIntrinsicBounds(PAGE_ICONS[i], 0, 0, 0);
            tab.setCompoundDrawablePadding(dp(4));
            navigation[i] = tab;
            LinearLayout.LayoutParams params = wideWorkspace
                    ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48))
                    : new LinearLayout.LayoutParams(0, dp(48), 1);
            if (wideWorkspace) params.bottomMargin = dp(6);
            else if (i > 0) params.setMarginStart(dp(5));
            rail.addView(tab, params);
            tab.setOnClickListener(view -> showPage(page));
        }
        return rail;
    }

    private LinearLayout newPage(int index) {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVisibility(View.GONE);
        LinearLayout content = style.column();
        content.setPadding(dp(wideWorkspace ? 26 : 16), dp(15), dp(wideWorkspace ? 26 : 16), dp(24));
        scroll.addView(content);
        viewport.addView(scroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        pages[index] = scroll;
        return content;
    }

    private void showPage(int index) {
        currentPage = index >= PANEL && index <= SETTINGS ? index : PANEL;
        for (int i = 0; i < pages.length; i++) {
            boolean selected = i == currentPage;
            pages[i].setVisibility(selected ? View.VISIBLE : View.GONE);
            navigation[i].setSelected(selected);
            navigation[i].setTextColor(selected ? WorkspaceStyle.ACCENT : WorkspaceStyle.MUTED);
            style.setButtonBackground(navigation[i], selected ? WorkspaceStyle.SELECTED : WorkspaceStyle.SURFACE,
                    selected ? WorkspaceStyle.ACCENT : Color.TRANSPARENT);
        }
        if (currentPage != PANEL && player != null) player.pause();
        View focused = getCurrentFocus();
        if (focused instanceof EditText) {
            android.view.inputmethod.InputMethodManager keyboard =
                    (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (keyboard != null) keyboard.hideSoftInputFromWindow(focused.getWindowToken(), 0);
            focused.clearFocus();
        }
    }

    private void buildPanel(LinearLayout page) {
        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView title = style.text("Panel", 34, INK, true);
        heading.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        layoutPicker = style.button(activeScreen.name + "  ▾", false);
        layoutPicker.setMaxWidth(dp(210));
        layoutPicker.setSingleLine(true);
        layoutPicker.setEllipsize(android.text.TextUtils.TruncateAt.END);
        layoutPicker.setOnClickListener(view -> layoutEditor.showPicker());
        heading.addView(layoutPicker);
        page.addView(heading);
        status = style.text("Bir bilgisayar seç.", 15, WorkspaceStyle.MUTED, false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        addGap(page, status);
        Button configure = style.button("Düzeni düzenle", false);
        configure.setOnClickListener(view -> {
            showPage(SETTINGS);
            pages[SETTINGS].post(() -> pages[SETTINGS].smoothScrollTo(0, layoutEditor.getTop()));
        });
        configure.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(configure);
        dashboardBody = style.column();
        addGap(page, dashboardBody);

        LinearLayout computers = style.card("Bilgisayarlar");
        profileList = newGrid();
        computers.addView(profileList);
        pairFromPanel = style.button("Bilgisayar ekle", true);
        pairFromPanel.setOnClickListener(view -> {
            showPage(SETTINGS);
            pages[SETTINGS].smoothScrollTo(0, 0);
        });
        computers.addView(pairFromPanel);
        modules.put(DashboardLayout.Module.COMPUTERS, computers);

        LinearLayout controlCard = style.card("Hızlı kontroller");
        HorizontalScrollView strip = new HorizontalScrollView(this);
        strip.setFillViewport(true);
        strip.setHorizontalScrollBarEnabled(false);
        quickControls = new LinearLayout(this);
        quickControls.setPadding(dp(3), dp(4), dp(3), dp(4));
        strip.addView(quickControls);
        controlCard.addView(strip);
        updateQuickControls(null, "", "", false, null);
        modules.put(DashboardLayout.Module.CONTROLS, controlCard);

        LinearLayout media = style.card("Video");
        Button choose = style.button("Tabletten video seç", false);
        media.addView(choose);
        choose.setOnClickListener(view -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("video/*"), PICK_VIDEO));
        player = new PanelPlayer(this, () ->
                status.setText("Video açılamadı. Bağlantıyı veya dosya biçimini kontrol et."));
        addGap(media, player);
        videoSources = column();
        addGap(media, videoSources);
        modules.put(DashboardLayout.Module.VIDEO, media);

        webhookSection = style.card("Webhook kartları");
        webhookList = newGrid();
        webhookSection.addView(webhookList);
        webhookSection.setVisibility(View.GONE);
        modules.put(DashboardLayout.Module.WEBHOOKS, webhookSection);

        homeSection = style.card("Home Assistant");
        homeDevices = newGrid();
        homeSection.addView(homeDevices);
        homeSection.setVisibility(View.GONE);
        modules.put(DashboardLayout.Module.HOME, homeSection);
        arrangeDashboard();
    }

    private GridLayout newGrid() {
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(wideWorkspace ? 2 : 1);
        return grid;
    }

    private void buildSettings(LinearLayout page) {
        page.addView(style.text("Ayarlar", 34, INK, true));
        LinearLayout pairing = style.card("Bilgisayar eşleştir");
        addGap(page, pairing);
        pairing.addView(style.text("Mac’teki yönetim ekranından QR kodu veya eşleştirme anahtarı al.",
                14, WorkspaceStyle.MUTED, false));
        EditText name = style.input("Tablet adı");
        name.setSingleLine(true);
        name.setText(android.os.Build.MODEL);
        addGap(pairing, name);
        EditText code = style.input("USB kodu veya Wi-Fi anahtarı");
        pairingInput = code;
        code.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        code.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(150)});
        code.setSingleLine(true);
        addGap(pairing, code);
        Button pair = style.button("Bilgisayarı eşleştir", true);
        addGap(pairing, pair);
        if (getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_ANY)) {
            Button scan = button("Eşleştirme QR kodunu tara");
            addGap(pairing, scan);
            scan.setOnClickListener(view -> startActivityForResult(new Intent(this, QrActivity.class), SCAN_PAIRING));
        }
        pairingStatus = style.text("", 14, WorkspaceStyle.MUTED, false);
        pairingStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        addGap(pairing, pairingStatus);
        pair.setOnClickListener(view -> {
            PairingKey key = PairingKey.parse(code.getText().toString().trim());
            String label = name.getText().toString().trim();
            if (key == null || label.isEmpty() || label.length() > 64) {
                pairingStatus.setText("Tablet adını ve geçerli USB kodunu veya Wi-Fi anahtarını gir.");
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
                            showProfiles();
                            pairingStatus.setText("Bilgisayar eşleşti.");
                            showPage(PANEL);
                            for (ComputerRow row : rows) if (row.id.equals(id)) {
                                select(row);
                                break;
                            }
                        } catch (JSONException invalid) {
                            pairingStatus.setText("Bilgisayar profili kaydedilemedi.");
                        } finally {
                            pair.setEnabled(true);
                        }
                    });
                } catch (Exception failed) {
                    runOnUiThread(() -> {
                        pairingStatus.setText(key.isWireless()
                                ? "Wi-Fi eşleşmesi başarısız. Aynı ağda olduğunu ve anahtarın süresini kontrol et."
                                : "Eşleşme başarısız. USB bağlantısını ve kodu kontrol et.");
                        pair.setEnabled(true);
                    });
                }
            });
        });

        savedComputers = style.card("Kayıtlı bilgisayarlar");
        addGap(page, savedComputers);
        layoutEditor = new LayoutEditor(this, style, screens, () -> activeScreen, layout -> {
            activeScreen = layout;
            saveLayout();
        }, this::saveLayout);
        addGap(page, layoutEditor);
        layoutEditor.render();
    }

    private void addGap(LinearLayout parent, View child) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(10);
        parent.addView(child, params);
    }

    private void saveLayout() {
        DashboardLayout.write(preferences, screens, activeScreen.id);
        layoutPicker.setText(activeScreen.name + "  ▾");
        layoutEditor.render();
        arrangeDashboard();
    }

    private void arrangeDashboard() {
        for (View module : modules.values()) {
            if (module.getParent() instanceof ViewGroup) ((ViewGroup) module.getParent()).removeView(module);
        }
        dashboardBody.removeAllViews();
        LinearLayout row = null;
        for (DashboardLayout.Tile tile : activeScreen.tiles) {
            View module = modules.get(tile.module);
            if (module == null || !tile.shown || module.getVisibility() != View.VISIBLE) continue;
            module.setMinimumHeight(dp(tile.height == 0 ? 0 : tile.height == 1 ? 86 : 152));
            if (tile.module == DashboardLayout.Module.VIDEO) {
                ViewGroup.LayoutParams playerSize = player.getLayoutParams();
                playerSize.height = dp(tile.height == 0 ? 180 : tile.height == 1 ? 280 : 400);
                player.setLayoutParams(playerSize);
            }
            if (!wideWorkspace || tile.wide) {
                if (row != null) {
                    row.addView(new View(this), new LinearLayout.LayoutParams(0, 0, 1));
                    row = null;
                }
                addGap(dashboardBody, module);
                continue;
            }
            LinearLayout.LayoutParams portion = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (row == null) {
                row = new LinearLayout(this);
                addGap(dashboardBody, row);
                portion.setMarginEnd(dp(6));
                row.addView(module, portion);
            } else {
                portion.setMarginStart(dp(6));
                row.addView(module, portion);
                row = null;
            }
        }
        if (row != null) row.addView(new View(this), new LinearLayout.LayoutParams(0, 0, 1));
        if (dashboardBody.getChildCount() == 0) {
            LinearLayout empty = style.card("Ekran boş");
            empty.addView(style.text("Ayarlar’dan bu ekrana kart ekle.", 14, WorkspaceStyle.MUTED, false));
            addGap(dashboardBody, empty);
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("selectedPage", currentPage);
    }

    private void showProfiles() {
        profileList.removeAllViews();
        rows.clear();
        pairFromPanel.setVisibility(profiles.length() == 0 ? View.VISIBLE : View.GONE);
        while (savedComputers.getChildCount() > 1) savedComputers.removeViewAt(1);
        if (profiles.length() == 0) savedComputers.addView(style.text("Henüz kayıtlı bilgisayar yok.",
                14, WorkspaceStyle.MUTED, false));
        Iterator<String> ids = profiles.keys();
        while (ids.hasNext()) {
            String id = ids.next();
            JSONObject profile = profiles.optJSONObject(id);
            if (profile == null || profile.optJSONObject("agent") == null) continue;
            LinearLayout card = column();
            card.setPadding(dp(14), dp(8), dp(14), dp(8));
            Button host = button(profile.optJSONObject("agent").optString("name", "Bilgisayar"));
            host.setGravity(android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.START);
            host.setSingleLine(true);
            host.setEllipsize(android.text.TextUtils.TruncateAt.END);
            host.setTextSize(18);
            host.setTextColor(INK);
            host.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.TRANSPARENT));
            host.setCompoundDrawablePadding(dp(8));
            host.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_wifi, 0, 0, 0);
            TextView detail = text("Bağlantı bekleniyor…", 14);
            detail.setTextColor(Color.rgb(174, 186, 205));
            card.addView(host);
            card.addView(detail);
            int columns = profileList.getColumnCount();
            GridLayout.LayoutParams placement = new GridLayout.LayoutParams(
                    GridLayout.spec(rows.size() / columns, GridLayout.TOP),
                    GridLayout.spec(rows.size() % columns, GridLayout.FILL, 1f));
            placement.width = 0;
            placement.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            placement.setMargins(dp(4), dp(4), dp(4), dp(4));
            profileList.addView(card, placement);
            ComputerRow row = new ComputerRow(id, profile, card, host, detail);
            rows.add(row);
            styleRow(row);
            host.setOnClickListener(view -> select(row));
            addGap(savedComputers, style.text(host.getText().toString(), 16, INK, true));
        }
        pollComputers();
    }

    private void styleRow(ComputerRow row) {
        boolean selected = row.id.equals(selectedId);
        row.button.setSelected(selected);
        GradientDrawable background = new GradientDrawable();
        background.setColor(selected ? Color.rgb(33, 39, 49) : Color.rgb(25, 31, 41));
        background.setCornerRadius(dp(14));
        background.setStroke(dp(selected ? 2 : 1), selected ? ACCENT : Color.rgb(48, 59, 74));
        row.card.setBackground(background);
    }

    private void select(ComputerRow row) {
        selectedId = row.id;
        preferences.edit().putString("selectedComputer", selectedId).apply();
        visibleControls = "";
        visibleWebhooks = "";
        showWebhooks(null);
        showHome(null, null, null);
        for (ComputerRow candidate : rows) styleRow(candidate);
        status.setText("Bilgisayara bağlanıyor…");
        int current = ++selection;
        videoSources.removeAllViews();
        updateQuickControls(null, "", "", false, null);
        worker.execute(() -> {
            try {
                ConnectionStatus connected = connect(row);
                JSONObject videos = request(open(connected.endpoint, "/v1/videos", row.pin), row.token, null);
                runOnUiThread(() -> {
                    if (current != selection || isDestroyed()) return;
                    updateRow(row, connected);
                    status.setText(row.button.getText() + " · " + connected.transport());
                    showVideos(videos, connected.endpoint, row.pin, row.token);
                });
            } catch (Exception failed) {
                runOnUiThread(() -> {
                    if (current == selection && !isDestroyed()) status.setText("Bilgisayara erişilemedi.");
                });
            }
        });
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

    private void updateRow(ComputerRow row, ConnectionStatus connected) {
        JSONObject agent = connected.data.optJSONObject("agent");
        JSONObject profile = profiles.optJSONObject(row.id);
        if (agent == null || profile == null || !rows.contains(row)) return;
        String name = agent.optString("name", row.button.getText().toString());
        if (!name.contentEquals(row.button.getText())) {
            row.button.setText(name);
            try {
                profile.put("agent", agent);
                getPreferences(MODE_PRIVATE).edit().putString("profiles", profiles.toString()).apply();
            } catch (JSONException ignored) {}
        }
        row.button.setCompoundDrawablesRelativeWithIntrinsicBounds(
                connected.endpoint == null ? R.drawable.ic_usb : R.drawable.ic_wifi, 0, 0, 0);
        JSONObject metrics = connected.data.optJSONObject("metrics");
        StringBuilder line = new StringBuilder(connected.transport());
        if (metrics != null) {
            if (metrics.has("cpuPercent")) line.append("  ·  CPU ").append(Math.round(metrics.optDouble("cpuPercent"))).append('%');
            appendUsage(line, "Bellek", metrics.optJSONObject("memory"));
            appendUsage(line, "Disk", metrics.optJSONObject("disk"));
            JSONObject network = metrics.optJSONObject("network");
            if (network != null) line.append(String.format(Locale.getDefault(), "\n↓ %.1f KB/sn  ·  ↑ %.1f KB/sn",
                    network.optDouble("receivedPerSecond") / 1024, network.optDouble("sentPerSecond") / 1024));
        }
        row.details.setText(line.toString());
        if (row.id.equals(selectedId)) {
            showWebhooks(connected.data.optJSONArray("webhooks"));
            showHome(connected.data.optJSONArray("home"), row, connected.endpoint);
            boolean desktopAudio = connected.data.optBoolean("desktopAudio");
            JSONArray shortcuts = connected.data.optJSONArray("shortcuts");
            String version = connected.endpoint + "|" + desktopAudio + "|" + shortcuts;
            if (!visibleControls.equals(version)) {
                visibleControls = version;
                updateQuickControls(connected.endpoint, row.pin, row.token, desktopAudio, shortcuts);
            }
        }
    }

    private void showWebhooks(JSONArray cards) {
        String signature = cards == null ? "[]" : cards.toString();
        if (visibleWebhooks.equals(signature)) return;
        visibleWebhooks = signature;
        webhookList.removeAllViews();
        boolean wasVisible = webhookSection.getVisibility() == View.VISIBLE;
        boolean available = cards != null && cards.length() > 0;
        webhookSection.setVisibility(available ? View.VISIBLE : View.GONE);
        for (int i = 0; cards != null && i < cards.length(); i++) {
            JSONObject source = cards.optJSONObject(i);
            if (source == null) continue;
            LinearLayout panel = dataTile(source.optString("title"));
            Object data = source.opt("value");
            String value = data == null || data == JSONObject.NULL ? "Veri bekleniyor"
                    : data instanceof Boolean ? ((Boolean) data ? "Evet" : "Hayır") : data.toString();
            String unit = source.optString("unit");
            if (data != null && data != JSONObject.NULL && !unit.isEmpty()) value += " " + unit;
            TextView reading = text(value, 24);
            reading.setTextColor(ACCENT);
            panel.addView(reading);
            long updated = source.optLong("updatedAt");
            if (updated > 0) {
                String at = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,
                        java.text.DateFormat.SHORT).format(new java.util.Date(updated));
                TextView timestamp = text(at, 13);
                timestamp.setTextColor(Color.rgb(174, 186, 205));
                panel.addView(timestamp);
            }
            addTile(webhookList, panel, i);
        }
        if (wasVisible != available) arrangeDashboard();
    }

    private void showHome(JSONArray devices, ComputerRow row, InetSocketAddress endpoint) {
        String signature = (devices == null ? "[]" : devices.toString()) + "|" + endpoint;
        if (visibleHome.equals(signature)) return;
        visibleHome = signature;
        homeDevices.removeAllViews();
        boolean wasVisible = homeSection.getVisibility() == View.VISIBLE;
        boolean available = devices != null && devices.length() > 0;
        homeSection.setVisibility(available ? View.VISIBLE : View.GONE);
        for (int i = 0; devices != null && i < devices.length(); i++) {
            JSONObject device = devices.optJSONObject(i);
            if (device == null) continue;
            String title = device.optString("title");
            String state = device.isNull("state") ? null : device.optString("state");
            String unit = device.optString("unit");
            String label = "on".equals(state) ? "Açık" : "off".equals(state) ? "Kapalı" : state;
            LinearLayout panel = dataTile(title);
            TextView reading = text(label == null ? "Kullanılamıyor" :
                    label + (unit.isEmpty() ? "" : " " + unit), 22);
            reading.setTextColor(label == null ? Color.rgb(174, 186, 205) : ACCENT);
            panel.addView(reading);
            if (device.optBoolean("control")) {
                boolean canChange = "on".equals(state) || "off".equals(state);
                boolean turnOn = !"on".equals(state);
                Button power = button(turnOn ? "Aç" : "Kapat");
                power.setEnabled(canChange && row != null);
                power.setContentDescription(title + (turnOn ? " aç" : " kapat"));
                panel.addView(power);
                TextView feedback = text("", 14);
                feedback.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);
                panel.addView(feedback);
                if (row != null) power.setOnClickListener(view -> {
                    power.setEnabled(false);
                    worker.execute(() -> {
                        String message;
                        try {
                            JSONObject body = new JSONObject().put("id", device.optString("id")).put("enabled", turnOn);
                            request(open(endpoint, "/v1/home", row.pin), row.token, body);
                            message = "İstek gönderildi";
                        } catch (Exception failure) {
                            message = "Cihaz değiştirilemedi";
                        }
                        String result = message;
                        runOnUiThread(() -> {
                            power.setEnabled(true);
                            feedback.setText(result);
                        });
                    });
                });
            } else {
                panel.addView(text("Salt okunur", 14));
            }
            addTile(homeDevices, panel, i);
        }
        if (wasVisible != available) arrangeDashboard();
    }

    private LinearLayout dataTile(String title) {
        LinearLayout panel = column();
        panel.setPadding(dp(12), dp(8), dp(12), dp(8));
        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.rgb(25, 31, 41));
        background.setCornerRadius(dp(12));
        background.setStroke(dp(1), Color.rgb(48, 59, 74));
        panel.setBackground(background);
        panel.addView(text(title, 16));
        return panel;
    }

    private void addTile(GridLayout list, LinearLayout panel, int index) {
        int columns = list.getColumnCount();
        GridLayout.LayoutParams placement = new GridLayout.LayoutParams(
                GridLayout.spec(index / columns, GridLayout.TOP),
                GridLayout.spec(index % columns, GridLayout.FILL, 1f));
        placement.width = 0;
        placement.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        placement.setMargins(dp(4), dp(4), dp(4), dp(4));
        list.addView(panel, placement);
    }

    private void appendUsage(StringBuilder line, String label, JSONObject usage) {
        if (usage == null || usage.optLong("total") <= 0) return;
        int percentage = (int) Math.round(100.0 * usage.optLong("used") / usage.optLong("total"));
        line.append("  ·  ").append(label).append(' ').append(percentage).append('%');
    }

    private final Runnable refresh = this::pollComputers;

    private void pollComputers() {
        if (!monitoring || polling || rows.isEmpty()) return;
        timer.removeCallbacks(refresh);
        polling = true;
        ArrayList<ComputerRow> batch = new ArrayList<>(rows);
        monitor.execute(() -> {
            try {
                for (ComputerRow row : batch) {
                    if (Thread.currentThread().isInterrupted()) return;
                    try {
                        ConnectionStatus connected = connect(row);
                        runOnUiThread(() -> { if (monitoring) updateRow(row, connected); });
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        return;
                    } catch (Exception offline) {
                        runOnUiThread(() -> {
                            if (monitoring && rows.contains(row)) row.details.setText("Çevrimdışı");
                        });
                    }
                }
            } finally {
                runOnUiThread(() -> {
                    polling = false;
                    if (monitoring) timer.postDelayed(refresh, 8000);
                });
            }
        });
    }

    private void updateQuickControls(InetSocketAddress address, String pin, String token,
                                     boolean desktopAudio, JSONArray shortcuts) {
        quickControls.removeAllViews();
        Button playback = stripButton("Oynat / duraklat", R.drawable.ic_play);
        playback.setOnClickListener(view -> {
            if (player.getVisibility() != android.view.View.VISIBLE) {
                status.setText("Önce bir video seç.");
            } else if (player.isPlaying()) {
                player.pause();
            } else {
                player.start();
            }
        });
        String[] labels = {"Ses −", "Ses +", "Sessiz"};
        String[] actions = {"quieter", "louder", "mute"};
        int[] icons = {R.drawable.ic_volume_down, R.drawable.ic_volume_up, R.drawable.ic_mute};
        for (int i = 0; desktopAudio && i < labels.length; i++) {
            String action = actions[i];
            Button control = stripButton(labels[i], icons[i]);
            control.setOnClickListener(view -> {
                int current = selection;
                control.setEnabled(false);
                worker.execute(() -> {
                    try {
                        request(open(address, "/v1/audio", pin), token, new JSONObject().put("action", action));
                    } catch (Exception failure) {
                        runOnUiThread(() -> {
                            if (current == selection) status.setText("Bilgisayarın sesi değiştirilemedi.");
                        });
                    } finally {
                        runOnUiThread(() -> control.setEnabled(true));
                    }
                });
            });
        }
        for (int i = 0; shortcuts != null && i < shortcuts.length(); i++) {
            JSONObject shortcut = shortcuts.optJSONObject(i);
            if (shortcut == null || shortcut.optString("id").isEmpty()) continue;
            String id = shortcut.optString("id");
            String title = shortcut.optString("title", "Uygulamayı aç");
            Button launch = stripButton(title, R.drawable.ic_mark);
            launch.setOnClickListener(view -> {
                int current = selection;
                launch.setEnabled(false);
                worker.execute(() -> {
                    String message;
                    try {
                        request(open(address, "/v1/shortcut", pin), token, new JSONObject().put("id", id));
                        message = title + " açma isteği gönderildi.";
                    } catch (Exception failure) {
                        message = "Kısayol çalıştırılamadı.";
                    }
                    String feedback = message;
                    runOnUiThread(() -> {
                        launch.setEnabled(true);
                        if (current == selection) status.setText(feedback);
                    });
                });
            });
        }
    }

    private Button stripButton(String title, int icon) {
        Button button = button(title);
        int blue = Color.rgb(41, 52, 73);
        button.setTextColor(INK);
        button.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
        button.setCompoundDrawablePadding(dp(8));
        style.setButtonBackground(button, blue, WorkspaceStyle.STROKE);
        LinearLayout.LayoutParams margins = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(52));
        margins.setMargins(dp(4), 0, dp(4), 0);
        quickControls.addView(button, margins);
        return button;
    }

    private void showVideos(JSONObject videos, InetSocketAddress address, String pin, String token) {
        videoSources.removeAllViews();
        JSONArray files = videos.optJSONArray("files");
        JSONArray links = videos.optJSONArray("links");
        for (int i = 0; files != null && i < files.length(); i++) {
            JSONObject file = files.optJSONObject(i);
            if (file == null) continue;
            String path = file.optString("path");
            if (!path.matches("/v1/video/[A-Za-z0-9._~%+-]+")) continue;
            Button play = button(file.optString("title", "Bilgisayar videosu"));
            videoSources.addView(play);
            play.setOnClickListener(view -> {
                status.setText(file.optString("title", "Bilgisayar videosu"));
                player.play(new RangeVideo(() -> open(address, path, pin), token));
            });
        }
        for (int i = 0; links != null && i < links.length(); i++) {
            JSONObject link = links.optJSONObject(i);
            if (link == null) continue;
            String raw = link.optString("url");
            boolean direct = "stream".equals(link.optString("kind"));
            if (!VideoLink.accepts(raw, direct)) continue;
            Uri uri = Uri.parse(raw).normalizeScheme();
            String title = link.optString("title", "Video");
            Button openLink = button(title + " · " + (direct ? "Oynat" : uri.getHost()));
            videoSources.addView(openLink);
            openLink.setOnClickListener(view -> {
                if (direct) {
                    status.setText(title);
                    player.play(uri);
                    return;
                }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (android.content.ActivityNotFoundException missing) {
                    status.setText("Bu bağlantıyı açacak tarayıcı bulunamadı.");
                }
            });
        }
    }

    private HttpURLConnection open(InetSocketAddress address, String path, String pin) throws Exception {
        return address == null ? usb(path) : WifiAgent.connect(address, path, pin);
    }

    private HttpURLConnection usb(String path) throws IOException {
        return (HttpURLConnection) new URL("http://127.0.0.1:8767" + path).openConnection(Proxy.NO_PROXY);
    }

    private JSONObject request(HttpURLConnection http, String token, JSONObject body) throws Exception {
        http.setInstanceFollowRedirects(false);
        http.setConnectTimeout(3000);
        http.setReadTimeout(3000);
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
            if (http.getResponseCode() / 100 != 2) throw new IOException("Ajan isteği reddetti");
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

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == SCAN_PAIRING && result == RESULT_OK && data != null) {
            String key = data.getStringExtra(QrActivity.RESULT_KEY);
            if (key != null) {
                pairingInput.setText(key);
                showPage(SETTINGS);
                pairingStatus.setText("Anahtar okundu. Bilgisayarı eşleştir düğmesine dokun.");
            }
        } else if (request == PICK_VIDEO && result == RESULT_OK && data != null && data.getData() != null) {
            player.play(data.getData());
        }
    }

    @Override protected void onStart() {
        super.onStart();
        monitoring = true;
        deskTools.setActive(true);
        pollComputers();
    }

    @Override protected void onStop() {
        monitoring = false;
        deskTools.setActive(false);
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

    private int dp(int size) { return Math.round(size * getResources().getDisplayMetrics().density); }
    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }
    private TextView text(String value, int size) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextColor(INK);
        view.setTextSize(size);
        view.setPadding(0, dp(8), 0, dp(10));
        return view;
    }
    private Button button(String value) {
        Button button = new Button(this);
        button.setText(value);
        button.setTextColor(Color.rgb(34, 27, 14));
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        button.setAllCaps(false);
        return button;
    }
}
