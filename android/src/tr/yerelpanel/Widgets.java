package tr.yerelpanel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.graphics.Paint;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/** Builds the view for each widget kind. Live widgets redraw from the latest computer snapshot. */
final class Widgets {
    private Widgets() {}

    interface Live { void update(Snapshot snapshot); }

    /** What the panel knows about the selected computer, plus short histories for charts. */
    static final class Snapshot {
        String computerId = "", computerName = "", transport = "", state = "Bilgisayar seçilmedi";
        JSONObject data, videos;
        float[] cpu = new float[0], gpu = new float[0], memory = new float[0], received = new float[0], sent = new float[0];
        final List<String[]> computers = new ArrayList<>();

        boolean online() { return data != null && !transport.isEmpty(); }
        JSONObject metrics() { return data == null ? null : data.optJSONObject("metrics"); }
    }

    interface Host {
        Snapshot snapshot();
        void audio(String action);
        void launch(String id, String title);
        void home(String id, boolean on, java.util.function.Consumer<String> result);
        void selectComputer(String id);
        void pickTabletVideo();
        void play(JSONObject source, boolean file);
        void claimPlayer(FrameLayout stage);
        PanelPlayer player();
        void say(String message);
        void openSettings();
        void touchbar(String bundle, String key, Runnable done);
        void volume(int level);
        /** Flips one of the Mac's quick toggles or runs its action (ids from Controls.TOGGLES). */
        void toggle(String id);
        /** Brings a Mac app from the running-apps list forward. */
        void activateApp(String bundle);
        /** Loads a small image (cover, app icon) from the Mac; the callback gets null when it failed. */
        void image(String path, java.util.function.Consumer<android.graphics.Bitmap> done);
        /** GET from the selected Mac; the callback gets the JSON reply, or null when it failed. */
        void fetch(String path, java.util.function.Consumer<JSONObject> done);
        /** Transport command for the Mac's player: playpause, next, previous, or seek to {@code position}. */
        void media(String action, double position);
        /** Loads a cover image from the Mac; the callback runs on the UI thread, with null when it failed. */
        void artwork(String id, java.util.function.Consumer<android.graphics.Bitmap> done);
        /** Answers an open Claude Code question; the callback gets an error message or null. */
        void aiAnswer(JSONObject answer, java.util.function.Consumer<String> done);
        String pageName(View widget);
    }

    static View create(Context context, WorkspaceStyle style, Host host, Board.Widget widget) {
        switch (widget.kind) {
            case CLOCK: return new Clock(context, host);
            case ANALOG: return framed(style, new Charts.Analog(context), 0);
            case CPU: return gauge(context, style, "İşlemci", WorkspaceStyle.TEAL, s -> {
                JSONObject m = s.metrics();
                if (m == null || !m.has("cpuPercent")) return null;
                double cpu = m.optDouble("cpuPercent");
                return new Object[]{(float) (cpu / 100), String.valueOf(Math.round(cpu)), "%", s.computerName};
            });
            case MEMORY: return gauge(context, style, "Bellek", WorkspaceStyle.VIOLET, s -> usage(s, "memory"));
            case GPU: return gauge(context, style, "GPU", WorkspaceStyle.ORANGE, s -> {
                JSONObject m = s.metrics();
                JSONObject g = m == null ? null : m.optJSONObject("gpu");
                if (g == null) return null;
                int cores = g.optInt("cores");
                return new Object[]{g.optInt("percent") / 100f, String.valueOf(g.optInt("percent")), "%",
                        g.optString("name", "GPU") + (cores > 0 ? " · " + L.f("{0} çekirdek", String.valueOf(cores)) : "")};
            });
            case DISK: return gauge(context, style, "Disk", WorkspaceStyle.LIME, s -> usage(s, "disk"));
            case NETWORK: return network(context, style);
            case CPU_CHART: return cpuChart(context, style);
            case SYSTEM: return system(context, style);
            case HARDWARE: return hardware(context, style);
            case COMPUTERS: return computers(context, style, host);
            case SHORTCUTS: return shortcuts(context, style, host);
            case MEDIA: return new Media(context, style, host);
            case VIDEO: return video(context, style, host);
            case WEBHOOKS: return webhooks(context, style);
            case HOME: return home(context, style, host);
            case AI_SESSIONS: return aiSessions(context, style, host);
            case TOUCHBAR: return new TouchStrip(context, style, host, host::touchbar);
            case WORLD: case COUNTDOWN: case TIMER: case WORD_CLOCK: case CALENDAR: case BREATHE:
            case TABLET_BATTERY: case PROCESSES: case VOLUME: case DISKS: case DOCKER: case DEVICES:
                return More.create(context, style, host, widget);
            case AI_QUOTA: return aiQuota(context, style);
            case WEATHER: return new Weather(context, style, host, widget);
            case SUNMOON: return new Controls.SunMoon(context, style, widget);
            case AIR: return new Dev.Air(context, style, host, widget);
            case AI_USAGE: return new Dev.Usage(context, style);
            case REPOS: return new Dev.Repos(context, style);
            case APPS: return new Dev.Apps(context, style, host);
            case TOGGLES: return new Controls.Toggles(context, style, host);
            case BATTERY: return new Controls.Battery(context, style);
            default: return Personal.create(context, style, host, widget);
        }
    }

    // ---- shared pieces -------------------------------------------------------------------------

    /** A tile with a caption row; the returned body holds the content. */
    static final class Tile extends LinearLayout {
        final TextView caption, aside;
        final LinearLayout body;

        Tile(WorkspaceStyle style, String title, int color) {
            super(style.column().getContext());
            setOrientation(VERTICAL);
            setBackground(style.tile(color));
            setPadding(style.dp(18), style.dp(14), style.dp(18), style.dp(14));
            LinearLayout header = new LinearLayout(getContext());
            header.setGravity(Gravity.CENTER_VERTICAL);
            caption = style.caption(title, color);
            header.addView(caption, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            aside = style.text("", 13, WorkspaceStyle.MUTED, false);
            aside.setSingleLine(true);
            aside.setEllipsize(android.text.TextUtils.TruncateAt.END);
            header.addView(aside);
            addView(header);
            body = style.column();
            LayoutParams fill = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
            fill.topMargin = style.dp(8);
            addView(body, fill);
        }
    }

    static FrameLayout framed(WorkspaceStyle style, View content, int color) {
        FrameLayout frame = new FrameLayout(content.getContext());
        frame.setBackground(style.tile(color));
        int inset = style.dp(10);
        frame.setPadding(inset, inset, inset, inset);
        frame.addView(content, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        return frame;
    }

    private interface Reading { Object[] read(Snapshot snapshot); }

    private static final class LiveFrame extends FrameLayout implements Live {
        private final Live target;
        LiveFrame(Context context, Live target) {
            super(context);
            this.target = target;
        }
        @Override public void update(Snapshot snapshot) { target.update(snapshot); }
    }

    private static final class LiveTile extends LinearLayout implements Live {
        private Live target;
        LiveTile(Context context) { super(context); }
        @Override public void update(Snapshot snapshot) { if (target != null) target.update(snapshot); }
    }

    private static View gauge(Context context, WorkspaceStyle style, String title, int color, Reading reading) {
        Charts.Gauge gauge = new Charts.Gauge(context, title, color);
        LiveFrame frame = new LiveFrame(context, s -> {
            Object[] value = reading.read(s);
            if (value == null) gauge.set(-1, "—", "", s.state);
            else gauge.set((Float) value[0], (String) value[1], (String) value[2], (String) value[3]);
        });
        frame.setBackground(style.tile(color));
        int inset = style.dp(12);
        frame.setPadding(inset, inset, inset, inset);
        frame.addView(gauge);
        return frame;
    }

    private static Object[] usage(Snapshot s, String key) {
        JSONObject m = s.metrics();
        JSONObject usage = m == null ? null : m.optJSONObject(key);
        if (usage == null || usage.optLong("total") <= 0) return null;
        long used = usage.optLong("used"), total = usage.optLong("total");
        double gb = used / 1073741824.0;
        return new Object[]{(float) used / total, String.format(L.locale(), gb >= 100 ? "%.0f" : "%.1f", gb), "GB",
                "/ " + Math.round(total / 1073741824.0) + " GB"};
    }

    static String rate(double bytesPerSecond) {
        if (bytesPerSecond >= 1048576) return L.f("{0} MB/sn", String.format(L.locale(), "%.1f", bytesPerSecond / 1048576));
        return L.f("{0} KB/sn", String.format(L.locale(), "%.0f", bytesPerSecond / 1024));
    }

    private static LiveTile wrap(Tile tile, Live live) {
        LiveTile holder = new LiveTile(tile.getContext());
        holder.target = live;
        holder.setOrientation(LinearLayout.VERTICAL);
        holder.addView(tile, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        return holder;
    }

    // ---- computer widgets ----------------------------------------------------------------------

    private static View network(Context context, WorkspaceStyle style) {
        Tile tile = new Tile(style, "Ağ", WorkspaceStyle.ORANGE);
        TextView values = style.text("—", 24, WorkspaceStyle.ORANGE, true);
        tile.body.addView(values);
        Charts.Spark spark = new Charts.Spark(context);
        LinearLayout.LayoutParams chart = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
        chart.topMargin = style.dp(6);
        tile.body.addView(spark, chart);
        return wrap(tile, s -> {
            JSONObject network = s.metrics() == null ? null : s.metrics().optJSONObject("network");
            if (network == null) {
                values.setText("—");
                tile.aside.setText(s.state);
            } else {
                SpannableStringBuilder line = new SpannableStringBuilder("↓ " + rate(network.optDouble("receivedPerSecond")));
                int split = line.length();
                boolean narrow = tile.getWidth() > 0 && tile.getWidth() < style.dp(330);
                line.append(narrow ? "\n↑ " : "   ↑ ").append(rate(network.optDouble("sentPerSecond")));
                line.setSpan(new ForegroundColorSpan(WorkspaceStyle.BLUE), split, line.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                line.setSpan(new RelativeSizeSpan(0.7f), split, line.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                values.setText(line);
                tile.aside.setText(s.transport);
            }
            spark.set(0, s.received, WorkspaceStyle.ORANGE);
            spark.set(1, s.sent, WorkspaceStyle.BLUE);
        });
    }

    private static View cpuChart(Context context, WorkspaceStyle style) {
        Tile tile = new Tile(style, "İşlemci", WorkspaceStyle.TEAL);
        TextView value = style.text("—", 34, WorkspaceStyle.INK, true);
        tile.body.addView(value);
        Charts.Spark spark = new Charts.Spark(context);
        spark.setCeiling(100);
        LinearLayout.LayoutParams chart = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
        chart.topMargin = style.dp(6);
        tile.body.addView(spark, chart);
        return wrap(tile, s -> {
            JSONObject m = s.metrics();
            tile.aside.setText(s.online() ? s.computerName : s.state);
            if (m != null && m.has("cpuPercent")) {
                SpannableStringBuilder line = new SpannableStringBuilder(String.valueOf(Math.round(m.optDouble("cpuPercent"))));
                int unit = line.length();
                line.append(" %");
                line.setSpan(new RelativeSizeSpan(0.5f), unit, line.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                line.setSpan(new ForegroundColorSpan(WorkspaceStyle.MUTED), unit, line.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                value.setText(line);
            } else value.setText("—");
            spark.set(0, s.cpu, WorkspaceStyle.TEAL);
        });
    }

    private static View system(Context context, WorkspaceStyle style) {
        Tile tile = new Tile(style, "Bellek ve disk", WorkspaceStyle.VIOLET);
        Charts.Bars bars = new Charts.Bars(context);
        tile.body.addView(bars, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        return wrap(tile, s -> {
            ArrayList<String> labels = new ArrayList<>(), values = new ArrayList<>();
            ArrayList<Float> fractions = new ArrayList<>();
            String[] keys = {"memory", "disk"}, names = {"Bellek", "Disk"};
            for (int i = 0; i < keys.length; i++) {
                JSONObject usage = s.metrics() == null ? null : s.metrics().optJSONObject(keys[i]);
                if (usage == null || usage.optLong("total") <= 0) continue;
                labels.add(names[i]);
                values.add(String.format(L.locale(), "%.1f / %d GB", usage.optLong("used") / 1073741824.0,
                        Math.round(usage.optLong("total") / 1073741824.0)));
                fractions.add((float) usage.optLong("used") / usage.optLong("total"));
            }
            float[] f = new float[fractions.size()];
            for (int i = 0; i < f.length; i++) f[i] = fractions.get(i);
            bars.set(labels.toArray(new String[0]), values.toArray(new String[0]), f,
                    new int[]{WorkspaceStyle.VIOLET, WorkspaceStyle.LIME});
            tile.aside.setText(labels.isEmpty() ? s.state : s.computerName);
        });
    }

    /** One usage line: label, thin bar and percentage, optionally with a history trace underneath. */
    private static final class UsageRow extends LinearLayout {
        final TextView label, value;
        final View fill;
        final Charts.Spark spark;
        private final View track;

        UsageRow(Context context, WorkspaceStyle style, String title, int color, boolean history) {
            super(context);
            setOrientation(VERTICAL);
            LinearLayout line = new LinearLayout(context);
            line.setGravity(Gravity.CENTER_VERTICAL);
            label = style.text(title, 15, WorkspaceStyle.INK, false);
            line.addView(label, new LayoutParams(style.dp(78), ViewGroup.LayoutParams.WRAP_CONTENT));
            FrameLayout bar = new FrameLayout(context);
            track = new View(context);
            track.setBackground(style.shape(0x1affffff, android.graphics.Color.TRANSPARENT, 99));
            bar.addView(track, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, style.dp(6), Gravity.CENTER_VERTICAL));
            fill = new View(context);
            fill.setBackground(style.shape(color, android.graphics.Color.TRANSPARENT, 99));
            bar.addView(fill, new FrameLayout.LayoutParams(0, style.dp(6), Gravity.CENTER_VERTICAL));
            line.addView(bar, new LayoutParams(0, style.dp(20), 1));
            value = style.text("—", 15, WorkspaceStyle.INK, true);
            value.setGravity(Gravity.END);
            value.setSingleLine(true);
            value.setMinWidth(style.dp(64));
            value.setPadding(style.dp(8), 0, 0, 0);
            line.addView(value, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addView(line);
            spark = history ? new Charts.Spark(context) : null;
            if (spark != null) {
                spark.setCeiling(100);
                addView(spark, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, style.dp(26)));
            }
        }

        void set(float fraction, String text) {
            value.setText(text);
            post(() -> {
                ViewGroup.LayoutParams p = fill.getLayoutParams();
                p.width = Math.round(track.getWidth() * Math.max(0, Math.min(1, fraction)));
                fill.setLayoutParams(p);
            });
        }
    }

    /** Hardware list: usage bars with traces, memory pressure, battery and uptime. */
    private static View hardware(Context context, WorkspaceStyle style) {
        Tile tile = new Tile(style, "Donanım", WorkspaceStyle.BLUE);
        UsageRow cpu = new UsageRow(context, style, "İşlemci", WorkspaceStyle.BLUE, true);
        UsageRow gpu = new UsageRow(context, style, "GPU", WorkspaceStyle.ORANGE, true);
        UsageRow memory = new UsageRow(context, style, "Bellek", WorkspaceStyle.TEAL, true);
        UsageRow disk = new UsageRow(context, style, "Disk", WorkspaceStyle.VIOLET, false);
        UsageRow battery = new UsageRow(context, style, "Pil", WorkspaceStyle.LIME, false);
        LinearLayout pressureRow = new LinearLayout(context);
        pressureRow.setGravity(Gravity.CENTER_VERTICAL);
        pressureRow.addView(style.text("Bellek baskısı", 15, WorkspaceStyle.INK, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView pressure = style.text("", 14, WorkspaceStyle.LIME, true);
        pressure.setPadding(style.dp(12), style.dp(3), style.dp(12), style.dp(3));
        pressureRow.addView(pressure);
        TextView uptime = style.text("", 13, WorkspaceStyle.MUTED, false);
        android.widget.ScrollView scroll = new android.widget.ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout rows = style.column();
        scroll.addView(rows);
        gpu.setVisibility(View.GONE);
        for (View row : new View[]{cpu, gpu, memory, disk, battery, pressureRow, uptime}) {
            LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            gap.bottomMargin = style.dp(10);
            rows.addView(row, gap);
        }
        tile.body.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        return wrap(tile, s -> {
            JSONObject m = s.metrics();
            tile.aside.setText(s.online() ? s.computerName : s.state);
            if (m == null) return;
            double c = m.optDouble("cpuPercent", 0);
            cpu.set((float) c / 100, Math.round(c) + "%");
            cpu.spark.set(0, s.cpu, WorkspaceStyle.BLUE);
            JSONObject g = m.optJSONObject("gpu");
            gpu.setVisibility(g == null ? View.GONE : View.VISIBLE);
            if (g != null) {
                gpu.set(g.optInt("percent") / 100f, g.optInt("percent") + "%");
                gpu.spark.set(0, s.gpu, WorkspaceStyle.ORANGE);
            }
            for (Object[] item : new Object[][]{{memory, "memory"}, {disk, "disk"}}) {
                JSONObject usage = m.optJSONObject((String) item[1]);
                if (usage == null || usage.optLong("total") <= 0) continue;
                float f = (float) usage.optLong("used") / usage.optLong("total");
                ((UsageRow) item[0]).set(f, Math.round(f * 100) + "%");
            }
            memory.spark.set(0, s.memory, WorkspaceStyle.TEAL);
            JSONObject power = m.optJSONObject("battery");
            battery.setVisibility(power == null ? View.GONE : View.VISIBLE);
            if (power != null) {
                battery.set(power.optInt("percent") / 100f, (power.optBoolean("charging") ? "⚡" : "") + power.optInt("percent") + "%");
            }
            String level = m.optString("memoryPressure");
            pressureRow.setVisibility(level.isEmpty() ? View.GONE : View.VISIBLE);
            int color = "critical".equals(level) ? WorkspaceStyle.RED : "warning".equals(level) ? WorkspaceStyle.ORANGE : WorkspaceStyle.LIME;
            pressure.setText("●  " + L.t("critical".equals(level) ? "Kritik" : "warning".equals(level) ? "Uyarı" : "Normal"));
            pressure.setTextColor(color);
            pressure.setBackground(style.shape(Charts.alpha(color, 40), android.graphics.Color.TRANSPARENT, 99));
            long up = m.optLong("uptime");
            uptime.setVisibility(up > 0 ? View.VISIBLE : View.GONE);
            uptime.setText(L.f("Açık: {0}", until(System.currentTimeMillis() / 1000 + up)));
        });
    }

    private static View computers(Context context, WorkspaceStyle style, Host host) {
        Tile tile = new Tile(style, "Bilgisayarlar", WorkspaceStyle.SKY);
        LinearLayout list = style.column();
        android.widget.ScrollView scroll = new android.widget.ScrollView(context);
        scroll.addView(list);
        tile.body.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        String[] shown = {""};
        return wrap(tile, s -> {
            StringBuilder signature = new StringBuilder(s.computerId);
            for (String[] c : s.computers) signature.append('|').append(String.join(",", c));
            if (signature.toString().equals(shown[0])) return;
            shown[0] = signature.toString();
            list.removeAllViews();
            if (s.computers.isEmpty()) {
                Button pair = style.pill("Bilgisayar eşleştir", true);
                pair.setOnClickListener(v -> host.openSettings());
                list.addView(pair);
                return;
            }
            for (String[] computer : s.computers) {
                boolean selected = computer[0].equals(s.computerId);
                Button row = style.button((selected ? "●  " : "○  ") + computer[1]
                        + (computer[2].isEmpty() ? "" : "  ·  " + computer[2]), false);
                row.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
                row.setSingleLine(true);
                row.setEllipsize(android.text.TextUtils.TruncateAt.END);
                row.setTextColor(selected ? WorkspaceStyle.SKY : WorkspaceStyle.INK);
                style.setButtonBackground(row, selected ? 0x1438bdf8 : 0x00000000, 0x00000000);
                row.setOnClickListener(v -> host.selectComputer(computer[0]));
                list.addView(row);
            }
        });
    }

    /** Uniform grid of keys that picks its column count from the space it has. */
    static final class KeyGrid extends ViewGroup {
        private final int gap, target, maxHeight;

        KeyGrid(Context context, int gap, int targetWidth, int maxHeight) {
            super(context);
            this.gap = gap;
            this.target = targetWidth;
            this.maxHeight = maxHeight;
        }

        private int columns(int width) {
            int count = 0;
            for (int i = 0; i < getChildCount(); i++) if (getChildAt(i).getVisibility() != GONE) count++;
            return Math.max(1, Math.min(Math.max(1, count), Math.round((float) width / target)));
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
            int columns = columns(width), count = getChildCount();
            int rows = Math.max(1, (count + columns - 1) / columns);
            int cell = (width - gap * (columns - 1)) / columns;
            int rowHeight = MeasureSpec.getMode(heightSpec) == MeasureSpec.UNSPECIFIED ? maxHeight
                    : Math.min(maxHeight, Math.max(0, (height - gap * (rows - 1)) / rows));
            for (int i = 0; i < count; i++) {
                getChildAt(i).measure(MeasureSpec.makeMeasureSpec(cell, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(rowHeight, MeasureSpec.EXACTLY));
            }
            setMeasuredDimension(width, MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY ? height
                    : rows * rowHeight + gap * (rows - 1));
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int columns = columns(r - l);
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                int x = (i % columns) * (child.getMeasuredWidth() + gap), y = (i / columns) * (child.getMeasuredHeight() + gap);
                if (y + child.getMeasuredHeight() > b - t + 1) {
                    child.layout(0, 0, 0, 0);
                    continue;
                }
                child.layout(x, y, x + child.getMeasuredWidth(), y + child.getMeasuredHeight());
            }
        }
    }

    /** Monogram badge drawn above a key label. */
    static final class Monogram extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String letter;
        private final int color;

        Monogram(Context context, String title, int color) {
            super(context);
            String trimmed = title.trim();
            letter = trimmed.isEmpty() ? "•" : trimmed.substring(0, trimmed.offsetByCodePoints(0, 1)).toUpperCase(L.locale());
            this.color = color;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onDraw(Canvas canvas) {
            float size = Math.min(getWidth(), getHeight());
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            paint.setColor(Charts.alpha(color, 60));
            canvas.drawRoundRect(cx - size / 2, cy - size / 2, cx + size / 2, cy + size / 2, size * 0.28f, size * 0.28f, paint);
            paint.setColor(color);
            paint.setTypeface(Charts.BOLD);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(size * 0.52f);
            canvas.drawText(letter, cx, cy - (paint.descent() + paint.ascent()) / 2, paint);
        }
    }

    static View deckKey(Context context, WorkspaceStyle style, String title, int color, View.OnClickListener action) {
        LinearLayout key = style.column();
        key.setGravity(Gravity.CENTER);
        key.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(Charts.alpha(color, 80)),
                style.shape(WorkspaceStyle.blend(0xff171a21, color, 0.14f), Charts.alpha(color, 140), 16), null));
        key.setPadding(style.dp(6), style.dp(6), style.dp(6), style.dp(6));
        key.addView(new Monogram(context, title, color), new LinearLayout.LayoutParams(style.dp(26), style.dp(26)));
        TextView label = style.text(title, 14, WorkspaceStyle.INK, true);
        label.setSingleLine(true);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        label.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams under = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        under.topMargin = style.dp(4);
        key.addView(label, under);
        key.setClickable(true);
        key.setFocusable(true);
        key.setContentDescription(title);
        key.setOnClickListener(action);
        return key;
    }

    private static View shortcuts(Context context, WorkspaceStyle style, Host host) {
        Tile tile = new Tile(style, "Kısayollar", WorkspaceStyle.ACCENT);
        KeyGrid grid = new KeyGrid(context, style.dp(10), style.dp(150), style.dp(96));
        tile.body.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        TextView empty = style.text("", 15, WorkspaceStyle.MUTED, false);
        tile.body.addView(empty);
        String[] shown = {null};
        return wrap(tile, s -> {
            JSONArray items = s.data == null ? null : s.data.optJSONArray("shortcuts");
            String signature = s.computerId + "|" + items;
            if (signature.equals(shown[0])) return;
            shown[0] = signature;
            grid.removeAllViews();
            for (int i = 0; items != null && i < items.length(); i++) {
                JSONObject item = items.optJSONObject(i);
                if (item == null || item.optString("id").isEmpty()) continue;
                String title = item.optString("title", "Uygulama");
                String id = item.optString("id");
                grid.addView(deckKey(context, style, title, WorkspaceStyle.KEYS[i % WorkspaceStyle.KEYS.length],
                        v -> host.launch(id, title)));
            }
            empty.setVisibility(grid.getChildCount() == 0 ? View.VISIBLE : View.GONE);
            empty.setText(s.online() ? L.t("Mac yönetim ekranından uygulama kısayolu ekle.") : s.state);
            tile.aside.setText(s.online() ? s.computerName : "");
        });
    }

    /** Round icon button used by the media and video controls. */
    static Button roundKey(WorkspaceStyle style, int icon, String description, boolean primary) {
        Button button = new Button(style.column().getContext());
        button.setText("");
        button.setContentDescription(description);
        button.setStateListAnimator(null);
        button.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x33ffffff),
                ovalShape(primary ? 0xfff3f5f9 : 0x14ffffff), null));
        android.graphics.drawable.Drawable glyph = style.column().getContext().getDrawable(icon);
        if (glyph != null) {
            glyph = glyph.mutate();
            glyph.setTint(primary ? 0xff0b0d12 : WorkspaceStyle.INK);
            int size = style.dp(primary ? 30 : 24);
            glyph.setBounds(0, 0, size, size);
            button.setCompoundDrawables(glyph, null, null, null);
            button.setPadding(0, 0, 0, 0);
            button.setGravity(Gravity.CENTER);
        }
        return button;
    }

    private static android.graphics.drawable.GradientDrawable ovalShape(int color) {
        android.graphics.drawable.GradientDrawable shape = new android.graphics.drawable.GradientDrawable();
        shape.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        shape.setColor(color);
        return shape;
    }

    private static View video(Context context, WorkspaceStyle style, Host host) {
        Tile tile = new Tile(style, "Video", WorkspaceStyle.RED);
        FrameLayout stage = new FrameLayout(context);
        stage.setBackground(style.shape(0xff05060a, android.graphics.Color.TRANSPARENT, 14));
        stage.setClipToOutline(true);
        TextView idle = style.text("Bir kaynak seç", 16, WorkspaceStyle.MUTED, false);
        idle.setGravity(Gravity.CENTER);
        stage.addView(idle, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        stage.setTag("video-stage");
        tile.body.addView(stage, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        HorizontalScrollView strip = new HorizontalScrollView(context);
        strip.setHorizontalScrollBarEnabled(false);
        LinearLayout sources = new LinearLayout(context);
        strip.addView(sources);
        LinearLayout.LayoutParams under = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        under.topMargin = style.dp(10);
        tile.body.addView(strip, under);
        String[] shown = {null};
        return wrap(tile, s -> {
            String signature = s.computerId + "|" + s.videos;
            if (signature.equals(shown[0])) return;
            shown[0] = signature;
            sources.removeAllViews();
            addSource(style, sources, "Tabletten seç", false, v -> host.pickTabletVideo());
            JSONArray files = s.videos == null ? null : s.videos.optJSONArray("files");
            JSONArray links = s.videos == null ? null : s.videos.optJSONArray("links");
            for (int i = 0; files != null && i < files.length(); i++) {
                JSONObject file = files.optJSONObject(i);
                if (file != null) addSource(style, sources, "▶  " + file.optString("title", "Video"), true,
                        v -> host.play(file, true));
            }
            for (int i = 0; links != null && i < links.length(); i++) {
                JSONObject link = links.optJSONObject(i);
                if (link == null) continue;
                boolean direct = "stream".equals(link.optString("kind"));
                addSource(style, sources, (direct ? "▶  " : "↗  ") + link.optString("title", L.t("Bağlantı")), direct,
                        v -> host.play(link, false));
            }
            tile.aside.setText(s.online() ? s.computerName + " · " + s.transport : "");
        });
    }

    private static void addSource(WorkspaceStyle style, LinearLayout row, String title, boolean filled,
                                  View.OnClickListener action) {
        Button chip = style.pill(title, false);
        if (filled) chip.setTextColor(WorkspaceStyle.INK);
        chip.setSingleLine(true);
        chip.setMaxWidth(style.dp(260));
        chip.setEllipsize(android.text.TextUtils.TruncateAt.END);
        chip.setOnClickListener(action);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(44));
        if (row.getChildCount() > 0) p.setMarginStart(style.dp(8));
        row.addView(chip, p);
    }

    // ---- data widgets --------------------------------------------------------------------------

    private static View valueCell(WorkspaceStyle style, String title, String value, String detail, int color) {
        LinearLayout cell = style.column();
        cell.setGravity(Gravity.CENTER_VERTICAL);
        cell.setPadding(style.dp(2), 0, style.dp(2), 0);
        TextView name = style.text(title, 14, WorkspaceStyle.MUTED, false);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        cell.addView(name);
        TextView reading = style.text(value, 26, color, true);
        reading.setSingleLine(true);
        reading.setEllipsize(android.text.TextUtils.TruncateAt.END);
        cell.addView(reading);
        if (!detail.isEmpty()) {
            TextView small = style.text(detail, 12, WorkspaceStyle.MUTED, false);
            small.setSingleLine(true);
            cell.addView(small);
        }
        return cell;
    }

    private static View webhooks(Context context, WorkspaceStyle style) {
        Tile tile = new Tile(style, "Gelen değerler", WorkspaceStyle.BLUE);
        KeyGrid grid = new KeyGrid(context, style.dp(14), style.dp(200), style.dp(96));
        tile.body.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        TextView empty = style.text("", 15, WorkspaceStyle.MUTED, false);
        tile.body.addView(empty);
        String[] shown = {null};
        return wrap(tile, s -> {
            JSONArray cards = s.data == null ? null : s.data.optJSONArray("webhooks");
            String signature = String.valueOf(cards);
            if (signature.equals(shown[0])) return;
            shown[0] = signature;
            grid.removeAllViews();
            for (int i = 0; cards != null && i < cards.length(); i++) {
                JSONObject card = cards.optJSONObject(i);
                if (card == null) continue;
                Object data = card.opt("value");
                String value = data == null || data == JSONObject.NULL ? "—"
                        : data instanceof Boolean ? L.t((Boolean) data ? "Evet" : "Hayır") : data.toString();
                String unit = card.optString("unit");
                if (data != null && data != JSONObject.NULL && !unit.isEmpty()) value += " " + unit;
                long updated = card.optLong("updatedAt");
                String when = updated <= 0 ? "" : android.text.format.DateUtils.getRelativeTimeSpanString(updated).toString();
                grid.addView(valueCell(style, card.optString("title"), value, when,
                        WorkspaceStyle.KEYS[i % WorkspaceStyle.KEYS.length]));
            }
            empty.setVisibility(grid.getChildCount() == 0 ? View.VISIBLE : View.GONE);
            empty.setText(s.online() ? L.t("Henüz webhook kartı yok. Mac yönetim ekranından ekle.") : s.state);
        });
    }

    private static View home(Context context, WorkspaceStyle style, Host host) {
        Tile tile = new Tile(style, "Home Assistant", WorkspaceStyle.SKY);
        KeyGrid grid = new KeyGrid(context, style.dp(10), style.dp(190), style.dp(96));
        tile.body.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        TextView empty = style.text("", 15, WorkspaceStyle.MUTED, false);
        tile.body.addView(empty);
        String[] shown = {null};
        return wrap(tile, s -> {
            JSONArray devices = s.data == null ? null : s.data.optJSONArray("home");
            String signature = String.valueOf(devices);
            if (signature.equals(shown[0])) return;
            shown[0] = signature;
            grid.removeAllViews();
            for (int i = 0; devices != null && i < devices.length(); i++) {
                JSONObject device = devices.optJSONObject(i);
                if (device == null) continue;
                String title = device.optString("title");
                String state = device.isNull("state") ? null : device.optString("state");
                String unit = device.optString("unit");
                boolean on = "on".equals(state);
                String label = on ? L.t("Açık") : "off".equals(state) ? L.t("Kapalı") : state == null ? "—" : state;
                if (device.optBoolean("control") && (on || "off".equals(state))) {
                    int color = on ? WorkspaceStyle.ACCENT : WorkspaceStyle.MUTED;
                    View key = deckKey(context, style, title + " · " + label, color, null);
                    key.setOnClickListener(v -> {
                        v.setEnabled(false);
                        host.home(device.optString("id"), !on, message -> {
                            v.setEnabled(true);
                            host.say(message);
                        });
                    });
                    key.setContentDescription(title + ", " + label + ". " + L.t(on ? "Kapat" : "Aç"));
                    grid.addView(key);
                } else {
                    grid.addView(valueCell(style, title, label + (unit.isEmpty() || state == null ? "" : " " + unit), "",
                            WorkspaceStyle.SKY));
                }
            }
            empty.setVisibility(grid.getChildCount() == 0 ? View.VISIBLE : View.GONE);
            empty.setText(s.online() ? L.t("Mac’te Home Assistant bağlantısı kurulmadı.") : s.state);
        });
    }

    // ---- AI tools ------------------------------------------------------------------------------

    static int waiting(Snapshot s) {
        JSONObject ai = s.data == null ? null : s.data.optJSONObject("ai");
        return ai == null ? 0 : ai.optInt("waiting");
    }

    static String ago(long epochSeconds) {
        if (epochSeconds <= 0) return "";
        long minutes = Math.max(0, (System.currentTimeMillis() / 1000 - epochSeconds) / 60);
        if (minutes < 1) return L.t("şimdi");
        if (minutes < 60) return L.f("{0} dk", minutes);
        if (minutes < 1440) return minutes / 60 + " sa";
        return L.f("{0} gün", minutes / 1440);
    }

    static String until(long epochSeconds) {
        long minutes = (epochSeconds - System.currentTimeMillis() / 1000) / 60;
        if (epochSeconds <= 0 || minutes <= 0) return "";
        if (minutes < 60) return L.f("{0} dk", minutes);
        if (minutes < 1440) return L.f("{0} sa {1} dk", minutes / 60, minutes % 60);
        return L.f("{0} gün {1} sa", minutes / 1440, minutes % 1440 / 60);
    }

    /** One row per session; waiting ones are lit amber and listed first by the agent. */
    private static View aiSessions(Context context, WorkspaceStyle style, Host host) {
        Tile tile = new Tile(style, "Yapay zekâ", WorkspaceStyle.PINK);
        LinearLayout content = style.column();
        LinearLayout questions = style.column();
        LinearLayout list = style.column();
        content.addView(questions);
        content.addView(list);
        android.widget.ScrollView scroll = new android.widget.ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(content);
        tile.body.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        String[] shown = {null};
        java.util.Map<String, View> cards = new java.util.LinkedHashMap<>();
        return wrap(tile, s -> {
            JSONObject ai = s.data == null ? null : s.data.optJSONObject("ai");
            syncQuestions(context, style, host, questions, cards, ai == null ? null : ai.optJSONArray("requests"));
            JSONArray sessions = ai == null ? null : ai.optJSONArray("sessions");
            int waiting = waiting(s);
            tile.aside.setText(waiting > 0 ? L.f("{0} cevap bekliyor", waiting) : "");
            tile.aside.setTextColor(WorkspaceStyle.ACCENT);
            String signature = String.valueOf(sessions) + "|" + System.currentTimeMillis() / 60000 + "|" + s.state;
            if (signature.equals(shown[0])) return;
            shown[0] = signature;
            list.removeAllViews();
            if (ai == null) {
                list.addView(style.text(s.online() ? "Bu Mac ajanı yapay zekâ durumunu göndermiyor. Ajanı güncelle."
                        : s.state, 15, WorkspaceStyle.MUTED, false));
                return;
            }
            if (sessions == null || sessions.length() == 0) {
                list.addView(style.text("Açık Claude Code veya Codex oturumu yok.", 15, WorkspaceStyle.MUTED, false));
                return;
            }
            for (int i = 0; i < sessions.length(); i++) {
                JSONObject session = sessions.optJSONObject(i);
                if (session == null) continue;
                boolean wait = "waiting".equals(session.optString("state"));
                boolean done = "done".equals(session.optString("state"));
                LinearLayout row = new LinearLayout(context);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(style.dp(12), style.dp(10), style.dp(12), style.dp(10));
                if (wait) row.setBackground(style.shape(0x1ff5c878, 0x40f5c878, 14));
                View dot = new View(context);
                android.graphics.drawable.GradientDrawable circle = new android.graphics.drawable.GradientDrawable();
                circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
                circle.setColor(wait ? WorkspaceStyle.ACCENT : done ? 0xff5b6472 : WorkspaceStyle.TEAL);
                dot.setBackground(circle);
                if (!wait && !done) {
                    android.animation.ObjectAnimator pulse = android.animation.ObjectAnimator.ofFloat(dot, "alpha", 1f, 0.25f);
                    pulse.setDuration(900);
                    pulse.setRepeatMode(android.animation.ValueAnimator.REVERSE);
                    pulse.setRepeatCount(android.animation.ValueAnimator.INFINITE);
                    pulse.start();
                    dot.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                        @Override public void onViewAttachedToWindow(View v) { if (!pulse.isStarted()) pulse.start(); }
                        @Override public void onViewDetachedFromWindow(View v) { pulse.cancel(); }
                    });
                }
                row.addView(dot, new LinearLayout.LayoutParams(style.dp(10), style.dp(10)));
                LinearLayout text = style.column();
                text.setPadding(style.dp(12), 0, style.dp(8), 0);
                TextView title = style.text(session.optString("title"), 17, WorkspaceStyle.INK, true);
                title.setSingleLine(true);
                title.setEllipsize(android.text.TextUtils.TruncateAt.END);
                text.addView(title);
                String project = session.optString("project");
                TextView meta = style.text(session.optString("tool")
                        + (project.isEmpty() || project.equals(session.optString("title")) ? "" : " · " + project)
                        + " · " + ago(session.optLong("since")), 13, WorkspaceStyle.MUTED, false);
                meta.setSingleLine(true);
                meta.setEllipsize(android.text.TextUtils.TruncateAt.END);
                text.addView(meta);
                row.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                TextView badge = style.text(wait ? "Cevap bekliyor" : done ? "Bitti" : "Çalışıyor", 13,
                        wait ? WorkspaceStyle.ACCENT : done ? WorkspaceStyle.MUTED : WorkspaceStyle.TEAL, true);
                badge.setSingleLine(true);
                row.addView(badge);
                row.setContentDescription(session.optString("tool") + ", " + session.optString("title") + ", "
                        + L.t(wait ? "cevap bekliyor" : done ? "bitti" : "çalışıyor"));
                LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                gap.bottomMargin = style.dp(6);
                list.addView(row, gap);
            }
        });
    }

    /** Keeps one card per open question; existing cards survive refreshes so typed replies are not lost. */
    private static void syncQuestions(Context context, WorkspaceStyle style, Host host, LinearLayout box,
                                      java.util.Map<String, View> cards, JSONArray requests) {
        java.util.Set<String> open = new java.util.HashSet<>();
        for (int i = 0; requests != null && i < requests.length(); i++) {
            JSONObject request = requests.optJSONObject(i);
            if (request == null) continue;
            String id = request.optString("id");
            open.add(id);
            if (!cards.containsKey(id)) {
                View card = questionCard(context, style, host, request);
                cards.put(id, card);
                LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                gap.bottomMargin = style.dp(10);
                box.addView(card, gap);
            }
        }
        for (String id : new ArrayList<>(cards.keySet())) {
            if (!open.contains(id)) box.removeView(cards.remove(id));
        }
    }

    private static View questionCard(Context context, WorkspaceStyle style, Host host, JSONObject request) {
        boolean permission = "permission".equals(request.optString("kind"));
        String id = request.optString("id");
        LinearLayout card = style.column();
        card.setPadding(style.dp(14), style.dp(12), style.dp(14), style.dp(12));
        card.setBackground(style.shape(0x26f5c878, 0x80f5c878, 16));
        TextView heading = style.text(L.t(permission ? "İzin istiyor" : "Cevabını bekliyor") + " · " + request.optString("project"),
                16, WorkspaceStyle.ACCENT, true);
        card.addView(heading);
        if (permission) card.addView(style.text(request.optString("tool"), 14, WorkspaceStyle.INK, true));
        TextView detail = style.text(request.optString("detail"), 14, WorkspaceStyle.INK, false);
        detail.setMaxLines(permission ? 6 : 5);
        detail.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if (permission) detail.setTypeface(android.graphics.Typeface.MONOSPACE);
        detail.setPadding(0, style.dp(4), 0, style.dp(8));
        if (detail.getText().length() > 0) card.addView(detail);
        TextView feedback = style.text("", 13, WorkspaceStyle.RED, false);
        java.util.function.Consumer<JSONObject> send = body -> {
            card.setAlpha(0.5f);
            host.aiAnswer(body, error -> {
                if (error != null) {
                    card.setAlpha(1f);
                    feedback.setText(error);
                } else {
                    feedback.setTextColor(WorkspaceStyle.LIME);
                    feedback.setText(L.t("Gönderildi"));
                }
            });
        };
        if (permission) {
            LinearLayout row = new LinearLayout(context);
            Button allow = style.pill("İzin ver", true);
            Button deny = style.pill("Reddet", false);
            deny.setTextColor(WorkspaceStyle.RED);
            allow.setOnClickListener(v -> send.accept(answer(id, "allow", true)));
            deny.setOnClickListener(v -> send.accept(answer(id, "allow", false)));
            row.addView(allow, new LinearLayout.LayoutParams(0, style.dp(46), 1));
            LinearLayout.LayoutParams second = new LinearLayout.LayoutParams(0, style.dp(46), 1);
            second.setMarginStart(style.dp(8));
            row.addView(deny, second);
            card.addView(row);
        } else {
            FlowRow quick = new FlowRow(context, style.dp(6));
            for (String text : new String[]{"Devam et", "Evet", "Hayır"}) {
                Button chip = style.pill(text, false);
                chip.setOnClickListener(v -> send.accept(answer(id, "reply", text)));
                quick.addView(chip, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(40)));
            }
            card.addView(quick);
            LinearLayout row = new LinearLayout(context);
            row.setGravity(Gravity.CENTER_VERTICAL);
            android.widget.EditText input = style.input("Cevabını yaz");
            input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1000)});
            input.setSingleLine(false);
            input.setMaxLines(4);
            row.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            Button go = style.pill("Gönder", true);
            go.setOnClickListener(v -> {
                String text = input.getText().toString().trim();
                if (!text.isEmpty()) send.accept(answer(id, "reply", text));
            });
            LinearLayout.LayoutParams goSize = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(46));
            goSize.setMarginStart(style.dp(8));
            row.addView(go, goSize);
            LinearLayout.LayoutParams top = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            top.topMargin = style.dp(8);
            card.addView(row, top);
            Button finish = style.pill("Bitir, cevap verme", false);
            finish.setOnClickListener(v -> send.accept(answer(id, "dismiss", true)));
            LinearLayout.LayoutParams under = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(40));
            under.topMargin = style.dp(6);
            card.addView(finish, under);
        }
        card.addView(feedback);
        return card;
    }

    private static JSONObject answer(String id, String key, Object value) {
        try {
            return new JSONObject().put("id", id).put(key, value);
        } catch (org.json.JSONException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static View aiQuota(Context context, WorkspaceStyle style) {
        Tile tile = new Tile(style, "Kalan kota", WorkspaceStyle.LIME);
        Charts.Bars bars = new Charts.Bars(context);
        tile.body.addView(bars, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        TextView note = style.text("", 13, WorkspaceStyle.MUTED, false);
        tile.body.addView(note);
        return wrap(tile, s -> {
            JSONObject ai = s.data == null ? null : s.data.optJSONObject("ai");
            JSONArray quotas = ai == null ? null : ai.optJSONArray("quotas");
            ArrayList<String> labels = new ArrayList<>(), values = new ArrayList<>(), resets = new ArrayList<>();
            ArrayList<Float> fractions = new ArrayList<>();
            ArrayList<Integer> colors = new ArrayList<>();
            String plan = "", stale = "", reached = "";
            for (int i = 0; quotas != null && i < quotas.length(); i++) {
                JSONObject quota = quotas.optJSONObject(i);
                if (quota == null) continue;
                JSONArray windows = quota.optJSONArray("windows");
                if (!quota.optString("plan").isEmpty()) plan = quota.optString("tool") + " " + quota.optString("plan");
                long updated = quota.optLong("updatedAt");
                if (updated > 0) {
                    stale += (stale.isEmpty() ? "" : "   ·   ") + quota.optString("tool") + " "
                            + L.f("{0} itibarıyla", android.text.format.DateFormat.format("HH:mm", updated * 1000L));
                    if (System.currentTimeMillis() / 1000 - updated > 300) stale += " (" + L.f("{0} önce", ago(updated)) + ")";
                }
                if (quota.optBoolean("limitReached")) reached += (reached.isEmpty() ? "" : ", ") + quota.optString("tool");
                for (int k = 0; windows != null && k < windows.length(); k++) {
                    JSONObject window = windows.optJSONObject(k);
                    if (window == null) continue;
                    // Shown as what is left, like a fuel gauge: the bar shrinks as the limit is used.
                    double left = Math.max(0, Math.min(100, 100 - window.optDouble("usedPercent")));
                    labels.add(quota.optString("tool") + " · " + L.t(window.optString("label")));
                    values.add(L.f("%{0} kaldı", Math.round(left)));
                    String reset = until(window.optLong("resetsAt"));
                    resets.add(reset.isEmpty() ? "" : "↻ " + reset);
                    fractions.add((float) (left / 100));
                    colors.add(left <= 10 ? WorkspaceStyle.RED : left <= 30 ? WorkspaceStyle.ORANGE : WorkspaceStyle.LIME);
                }
            }
            float[] f = new float[fractions.size()];
            int[] c = new int[Math.max(1, colors.size())];
            for (int i = 0; i < f.length; i++) {
                f[i] = fractions.get(i);
                c[i] = colors.get(i);
            }
            bars.set(labels.toArray(new String[0]), values.toArray(new String[0]), f, c);
            bars.setNotes(resets.toArray(new String[0]));
            tile.aside.setText(!reached.isEmpty() ? L.f("{0} limiti doldu", reached) : plan);
            tile.aside.setTextColor(!reached.isEmpty() ? WorkspaceStyle.RED : WorkspaceStyle.MUTED);
            note.setText(labels.isEmpty() ? (ai == null ? s.state : L.t("Kota henüz okunmadı.")) : stale);
            note.setVisibility(note.getText().length() == 0 ? View.GONE : View.VISIBLE);
        });
    }

    // ---- clock ---------------------------------------------------------------------------------

    /** Bare big clock with a status line, scaled to its cell. */
    /**
     * The big clock: connection line, the time in fixed-width light digits with a soft colon, a thin bar that fills
     * through each minute, the weekday and date, and the selected computer's battery. Everything is sized from the
     * widget's width and height, so it reads well from 3 × 2 to a full page; it follows the tablet's 12/24-hour setting.
     */
    static final class Clock extends View implements Live {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF box = new android.graphics.RectF();
        private final Runnable tick = this::invalidate;
        private String status = "", alert = "";
        private boolean online;
        private JSONObject battery;

        Clock(Context context, Host host) {
            super(context);
            setOnLongClickListener(v -> {
                host.openSettings();
                return true;
            });
        }

        @Override public void update(Snapshot snapshot) {
            online = snapshot.online();
            status = online ? snapshot.computerName + " · " + snapshot.transport : snapshot.state;
            int waiting = waiting(snapshot);
            alert = waiting > 0 ? L.f("{0} cevap bekliyor", waiting) : "";
            battery = online && snapshot.data != null ? snapshot.data.optJSONObject("battery") : null;
            invalidate();
        }

        private float dp(float value) { return value * getResources().getDisplayMetrics().density; }

        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            Calendar now = Calendar.getInstance();
            boolean h24 = android.text.format.DateFormat.is24HourFormat(getContext());
            int hour = now.get(h24 ? Calendar.HOUR_OF_DAY : Calendar.HOUR);
            if (!h24 && hour == 0) hour = 12;
            String hours = h24 ? String.format(L.locale(), "%02d", hour) : String.valueOf(hour);
            String minutes = String.format(L.locale(), "%02d", now.get(Calendar.MINUTE));
            String suffix = h24 ? "" : (now.get(Calendar.AM_PM) == Calendar.AM ? "AM" : "PM");
            String weekday = new java.text.SimpleDateFormat("EEEE", L.locale()).format(now.getTime());
            String date = new java.text.SimpleDateFormat(dayPattern(), L.locale()).format(now.getTime());
            String power = batteryText();
            boolean showBattery = power != null;

            float pad = Math.min(dp(18), w * 0.05f);
            // Fit the time to the width first, then shrink everything together if the height is short.
            paint.setTypeface(Charts.THIN);
            paint.setFontFeatureSettings("tnum");
            paint.setTextSize(100);
            float timeUnits = paint.measureText(hours + ":" + minutes) + (suffix.isEmpty() ? 0 : paint.measureText(" PM") * 0.32f);
            float big = (w - pad * 2) * 100 / timeUnits;
            float small = Math.max(dp(11), Math.min(dp(17), big * 0.13f));
            float stack = small * 1.9f + big * 0.86f + dp(10) + big * 0.2f * 1.5f + (showBattery ? small * 2.2f : 0);
            if (stack > h - pad) {
                big *= (h - pad - small * 1.9f - (showBattery ? small * 2.2f : 0) - dp(10)) / (big * 0.86f + big * 0.3f);
            }
            big = Math.max(dp(28), big);

            // Connection line.
            float y = pad + small;
            paint.setFontFeatureSettings(null);
            paint.setTypeface(Charts.MEDIUM);
            paint.setTextSize(small);
            paint.setColor(online ? WorkspaceStyle.LIME : WorkspaceStyle.MUTED);
            canvas.drawCircle(pad + small * 0.32f, y - small * 0.34f, small * 0.28f, paint);
            float tx = pad + small * 1.05f;
            String line = status;
            float room = w - pad - tx;
            paint.setColor(0xffb8c1cf);
            String shown = android.text.TextUtils.ellipsize(line, new android.text.TextPaint(paint),
                    alert.isEmpty() ? room : room * 0.6f, android.text.TextUtils.TruncateAt.END).toString();
            canvas.drawText(shown, tx, y, paint);
            if (!alert.isEmpty()) {
                float ax = tx + paint.measureText(shown) + small * 0.8f;
                paint.setColor(WorkspaceStyle.ACCENT);
                canvas.drawText(android.text.TextUtils.ellipsize(alert, new android.text.TextPaint(paint), w - pad - ax,
                        android.text.TextUtils.TruncateAt.END).toString(), ax, y, paint);
            }

            // The time, date and battery block sits centred in the room under the connection line.
            float thickness = Math.max(dp(2), big * 0.018f);
            float dateSize = Math.max(small * 1.05f, big * 0.2f);
            float powerSize = Math.max(small, dateSize * 0.72f);
            float base = y + small * 0.9f + big * 0.86f;
            float bottom = base + dp(10) + thickness + dateSize * 1.3f + (showBattery ? powerSize * 2.4f : dateSize * 0.35f);
            float lift = Math.max(0, (h - pad - bottom) / 2);
            canvas.save();
            canvas.translate(0, lift);

            // Time: thin (light when small), fixed-width digits; the colon a little quieter than the digits.
            Typeface face = big < dp(90) ? Charts.LIGHT : Charts.THIN;
            paint.setTypeface(face);
            paint.setFontFeatureSettings("tnum");
            paint.setTextSize(big);
            float x = pad - big * 0.02f;
            paint.setColor(0xfff5f7fb);
            canvas.drawText(hours, x, base, paint);
            x += paint.measureText(hours);
            paint.setColor(0x99f5f7fb);
            canvas.drawText(":", x, base - big * 0.04f, paint);
            x += paint.measureText(":");
            paint.setColor(0xfff5f7fb);
            canvas.drawText(minutes, x, base, paint);
            x += paint.measureText(minutes);
            float timeRight = x;
            if (!suffix.isEmpty()) {
                paint.setTypeface(Charts.MEDIUM);
                paint.setFontFeatureSettings(null);
                paint.setTextSize(big * 0.2f);
                paint.setColor(0xff98a3b3);
                canvas.drawText(suffix, x + big * 0.06f, base, paint);
                timeRight = x + big * 0.06f + paint.measureText(suffix);
            }

            // Seconds: a hairline that fills across the minute.
            float bar = base + dp(10);
            float barRight = Math.min(w - pad, Math.max(timeRight, pad + big * 2));
            float fraction = (now.get(Calendar.SECOND) + now.get(Calendar.MILLISECOND) / 1000f) / 60f;
            paint.setColor(0x1fffffff);
            box.set(pad, bar, barRight, bar + thickness);
            canvas.drawRoundRect(box, thickness, thickness, paint);
            paint.setColor(WorkspaceStyle.ACCENT);
            box.right = pad + (barRight - pad) * fraction;
            canvas.drawRoundRect(box, thickness, thickness, paint);

            // Weekday in full strength, the date beside it softer.
            float dateY = bar + thickness + dateSize * 1.3f;
            paint.setFontFeatureSettings(null);
            paint.setTypeface(Charts.MEDIUM);
            paint.setTextSize(dateSize);
            paint.setColor(0xfff0f3f8);
            canvas.drawText(weekday, pad, dateY, paint);
            float dx = pad + paint.measureText(weekday + "  ");
            paint.setTypeface(Charts.LIGHT);
            paint.setColor(0xffa9b3c2);
            canvas.drawText(date, dx, dateY, paint);

            // Battery of the selected computer.
            if (showBattery) {
                float size = powerSize;
                float by = dateY + size * 2.1f;
                drawBattery(canvas, pad, by - size * 0.82f, size);
                paint.setTypeface(Charts.MEDIUM);
                paint.setTextSize(size);
                paint.setColor(0xffdfe4ea);
                canvas.drawText(power, pad + size * 2.35f, by, paint);
            }
            canvas.restore();
            setContentDescription(hours + ":" + minutes + " " + suffix + ", " + weekday + " " + date + ". " + status
                    + (alert.isEmpty() ? "" : ", " + alert) + (power == null ? "" : ". " + power));
            if (isAttachedToWindow()) postDelayed(tick, 1000 - now.get(Calendar.MILLISECOND));
        }

        /** "%76 · Şarj oluyor", "%54 · 3 sa 10 dk kaldı" … or null when there is nothing to say. */
        private String batteryText() {
            if (battery == null || !battery.optBoolean("present")) return null;
            int level = battery.optInt("percent", -1);
            if (level < 0) return null;
            String percent = L.f("%{0}", String.valueOf(level));
            if (battery.optBoolean("charging")) return percent + " · " + L.t("Şarj oluyor");
            if (battery.optBoolean("external")) return percent + " · " + L.t("Prize takılı");
            int left = battery.optInt("minutesLeft", -1);
            if (left > 0) {
                String time = left >= 60 ? L.f("{0} sa {1} dk", String.valueOf(left / 60), String.valueOf(left % 60))
                        : L.f("{0} dk", String.valueOf(left));
                return percent + " · " + L.f("{0} kaldı", time);
            }
            return percent;
        }

        private void drawBattery(Canvas canvas, float left, float top, float size) {
            int level = battery.optInt("percent");
            boolean charging = battery.optBoolean("charging");
            float width = size * 1.9f, height = size * 0.95f, r = height * 0.28f, stroke = Math.max(1.5f, size * 0.08f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(stroke);
            paint.setColor(0x99ffffff);
            box.set(left, top, left + width, top + height);
            canvas.drawRoundRect(box, r, r, paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawRoundRect(left + width + stroke * 0.8f, top + height * 0.3f, left + width + stroke * 2.4f,
                    top + height * 0.7f, stroke, stroke, paint);
            float inset = stroke * 1.6f;
            int color = charging || battery.optBoolean("external") ? WorkspaceStyle.LIME
                    : level <= 10 ? WorkspaceStyle.RED : level <= 20 ? 0xfffbbf24 : 0xfff0f3f8;
            paint.setColor(color);
            box.set(left + inset, top + inset, left + inset + (width - inset * 2) * Math.max(0.06f, level / 100f),
                    top + height - inset);
            canvas.drawRoundRect(box, r * 0.6f, r * 0.6f, paint);
            if (charging) {
                android.graphics.Path bolt = new android.graphics.Path();
                float cx = left + width / 2, cy = top + height / 2, u = height * 0.42f;
                bolt.moveTo(cx + u * 0.15f, cy - u);
                bolt.lineTo(cx - u * 0.55f, cy + u * 0.12f);
                bolt.lineTo(cx - u * 0.02f, cy + u * 0.12f);
                bolt.lineTo(cx - u * 0.15f, cy + u);
                bolt.lineTo(cx + u * 0.55f, cy - u * 0.12f);
                bolt.lineTo(cx + u * 0.02f, cy - u * 0.12f);
                bolt.close();
                paint.setColor(0xff0e1014);
                canvas.drawPath(bolt, paint);
            }
        }

        /** Day and month in each language's own order; the weekday is drawn separately. */
        private static String dayPattern() {
            switch (L.code()) {
                case "en": return "MMMM d";
                case "de": return "d. MMMM";
                case "fr": return "d MMMM";
                case "es": return "d 'de' MMMM";
                default: return "d MMMM";
            }
        }

        @Override protected void onDetachedFromWindow() {
            removeCallbacks(tick);
            super.onDetachedFromWindow();
        }
    }
}
