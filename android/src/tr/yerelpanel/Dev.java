package tr.yerelpanel;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/** Fourth batch: air quality, AI usage, Git repositories and the Mac's open apps. */
final class Dev {
    private Dev() {}

    static String tokens(double value) {
        if (value >= 1e9) return String.format(L.locale(), "%.1f B", value / 1e9);
        if (value >= 1e6) return String.format(L.locale(), "%.1f M", value / 1e6);
        if (value >= 1e3) return String.format(L.locale(), "%.0f K", value / 1e3);
        return String.valueOf((long) value);
    }

    static String ago(long epochSeconds) {
        long minutes = Math.max(0, (System.currentTimeMillis() / 1000 - epochSeconds) / 60);
        if (minutes < 1) return L.t("şimdi");
        if (minutes < 60) return L.f("{0} dk önce", String.valueOf(minutes));
        if (minutes < 60 * 24) return L.f("{0} sa önce", String.valueOf(minutes / 60));
        return L.f("{0} gün önce", String.valueOf(minutes / 60 / 24));
    }

    // ==== Air quality =======================================================================

    /** European AQI bands. */
    static Object[] band(int aqi) {
        if (aqi <= 20) return new Object[]{"İyi", 0xff4ade80};
        if (aqi <= 40) return new Object[]{"Makul", 0xffa3e635};
        if (aqi <= 60) return new Object[]{"Orta", 0xfffacc15};
        if (aqi <= 80) return new Object[]{"Kötü", 0xfffb923c};
        if (aqi <= 100) return new Object[]{"Çok kötü", 0xfff87171};
        return new Object[]{"Son derece kötü", 0xffc084fc};
    }

    static final class Air extends LinearLayout implements Widgets.Live {
        private final WorkspaceStyle style;
        private final Widgets.Host host;
        private final Board.Widget widget;
        private final TextView aqi, label, aside, details;
        private final Ring ring;
        private final Bars hours;
        private JSONObject data;
        private String loadedKey = "";
        private long fetchedAt, failedAt;
        private boolean loading;

        Air(Context context, WorkspaceStyle style, Widgets.Host host, Board.Widget widget) {
            super(context);
            this.style = style;
            this.host = host;
            this.widget = widget;
            setOrientation(VERTICAL);
            setBackground(style.tile(WorkspaceStyle.LIME));
            setPadding(style.dp(18), style.dp(14), style.dp(18), style.dp(14));
            LinearLayout header = new LinearLayout(context);
            header.addView(style.caption("Hava kalitesi", WorkspaceStyle.LIME), new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            aside = style.text("", 12, WorkspaceStyle.MUTED, false);
            header.addView(aside);
            addView(header);
            LinearLayout main = new LinearLayout(context);
            main.setGravity(Gravity.CENTER_VERTICAL);
            FrameLayout gauge = new FrameLayout(context);
            ring = new Ring(context);
            gauge.addView(ring);
            aqi = style.text("—", 28, WorkspaceStyle.INK, false);
            aqi.setTypeface(Charts.LIGHT);
            aqi.setGravity(Gravity.CENTER);
            gauge.addView(aqi, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            main.addView(gauge, new LayoutParams(style.dp(84), style.dp(84)));
            LinearLayout words = style.column();
            label = style.text("", 18, WorkspaceStyle.INK, true);
            words.addView(label);
            details = style.text("", 13, WorkspaceStyle.MUTED, false);
            words.addView(details);
            LayoutParams gap = new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            gap.setMarginStart(style.dp(14));
            main.addView(words, gap);
            LayoutParams top = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            top.topMargin = style.dp(8);
            addView(main, top);
            hours = new Bars(context);
            LayoutParams under = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
            under.topMargin = style.dp(10);
            addView(hours, under);
        }

        private String key(String computer) {
            Object[] p = Weather.place(widget);
            return computer + "|" + p[1] + "," + p[2];
        }

        @Override public void update(Widgets.Snapshot snapshot) {
            if (!snapshot.online()) {
                if (data == null) details.setText(L.t(snapshot.state));
                return;
            }
            String wanted = key(snapshot.computerId);
            long now = SystemClock.elapsedRealtime();
            boolean stale = !wanted.equals(loadedKey) || now - fetchedAt > Weather.REFRESH;
            if (loading || !stale || (failedAt != 0 && now - failedAt < Weather.RETRY && wanted.equals(loadedKey))) return;
            loading = true;
            Object[] p = Weather.place(widget);
            host.fetch(String.format(Locale.ROOT, "/v1/weather/air?lat=%.3f&lon=%.3f", (Double) p[1], (Double) p[2]), reply -> {
                loading = false;
                if (reply != null && reply.has("eaqi")) {
                    data = reply;
                    loadedKey = wanted;
                    fetchedAt = SystemClock.elapsedRealtime();
                    failedAt = 0;
                } else {
                    failedAt = SystemClock.elapsedRealtime();
                    if (data == null) details.setText(L.t("Hava kalitesi alınamadı."));
                }
                render();
            });
        }

        private void render() {
            if (data == null) return;
            Object[] p = Weather.place(widget);
            int value = data.optInt("eaqi");
            Object[] b = band(value);
            aqi.setText(String.valueOf(value));
            ring.set(Math.min(1f, value / 100f), (Integer) b[1]);
            label.setText(L.t((String) b[0]));
            aside.setText(p[0] + " · " + data.optString("time") + " · Open-Meteo");
            details.setText(L.f("PM2,5 {0} · PM10 {1} · O₃ {2} · NO₂ {3} µg/m³", number(data.optDouble("pm25")),
                    number(data.optDouble("pm10")), number(data.optDouble("o3")), number(data.optDouble("no2")))
                    + "\n" + L.f("ABD AQI {0} · UV {1}", String.valueOf(data.optInt("usaqi")),
                    String.valueOf(Math.round(data.optDouble("uv")))));
            hours.set(data.optJSONArray("hours"));
        }

        private static String number(double value) {
            return Double.isNaN(value) ? "—" : String.valueOf(Math.round(value));
        }

        final class Ring extends View {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF box = new RectF();
            private float fraction;
            private int color = WorkspaceStyle.LIME;

            Ring(Context context) {
                super(context);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeCap(Paint.Cap.ROUND);
            }

            void set(float value, int tone) {
                fraction = value;
                color = tone;
                invalidate();
            }

            @Override protected void onDraw(Canvas canvas) {
                float stroke = style.dp(7);
                box.set(stroke, stroke, getWidth() - stroke, getHeight() - stroke);
                paint.setStrokeWidth(stroke);
                paint.setColor(0x1fffffff);
                canvas.drawArc(box, 135, 270, false, paint);
                paint.setColor(color);
                canvas.drawArc(box, 135, Math.max(4, 270 * fraction), false, paint);
            }
        }

        /** The next hours' AQI as small coloured bars. */
        final class Bars extends View {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private JSONArray values;

            Bars(Context context) { super(context); }

            void set(JSONArray hours) {
                values = hours;
                invalidate();
            }

            @Override protected void onDraw(Canvas canvas) {
                if (values == null || values.length() == 0 || getHeight() < style.dp(44)) return;
                int count = values.length();
                float label = style.dp(16), gap = style.dp(6), width = (getWidth() - gap * (count - 1)) / count;
                float room = getHeight() - label - style.dp(4);
                paint.setTextSize(style.dp(11));
                paint.setTextAlign(Paint.Align.CENTER);
                for (int i = 0; i < count; i++) {
                    JSONObject hour = values.optJSONObject(i);
                    int aqi = hour.optInt("eaqi");
                    float h = Math.max(style.dp(4), room * Math.min(1f, aqi / 100f));
                    float x = i * (width + gap);
                    paint.setColor((Integer) band(aqi)[1]);
                    canvas.drawRoundRect(x, room - h, x + width, room, style.dp(4), style.dp(4), paint);
                    if (i % 3 == 0) {
                        paint.setColor(WorkspaceStyle.MUTED);
                        canvas.drawText(hour.optString("time"), x + width / 2, getHeight() - style.dp(2), paint);
                    }
                }
            }
        }
    }

    // ==== AI usage ==========================================================================

    static final class Usage extends LinearLayout implements Widgets.Live {
        private final WorkspaceStyle style;
        private final TextView aside, claude, codex;
        private final Week week;

        Usage(Context context, WorkspaceStyle style) {
            super(context);
            this.style = style;
            setOrientation(VERTICAL);
            setBackground(style.tile(WorkspaceStyle.VIOLET));
            setPadding(style.dp(18), style.dp(14), style.dp(18), style.dp(14));
            LinearLayout header = new LinearLayout(context);
            header.addView(style.caption("Yapay zekâ kullanımı", WorkspaceStyle.VIOLET), new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            aside = style.text(L.t("Bugün"), 13, WorkspaceStyle.MUTED, false);
            header.addView(aside);
            addView(header);
            LinearLayout today = new LinearLayout(context);
            claude = style.text("", 13, WorkspaceStyle.MUTED, false);
            codex = style.text("", 13, WorkspaceStyle.MUTED, false);
            today.addView(claude, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            LayoutParams second = new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            second.setMarginStart(style.dp(12));
            today.addView(codex, second);
            LayoutParams top = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            top.topMargin = style.dp(10);
            addView(today, top);
            week = new Week(context);
            LayoutParams fill = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
            fill.topMargin = style.dp(12);
            addView(week, fill);
        }

        static double total(JSONObject t) {
            return t == null ? 0 : t.optDouble("input") + t.optDouble("output") + t.optDouble("cacheRead") + t.optDouble("cacheWrite");
        }

        private CharSequence summary(String name, int color, JSONObject t) {
            android.text.SpannableStringBuilder text = new android.text.SpannableStringBuilder();
            int start = text.length();
            text.append(name).append("  ").append(tokens(total(t)));
            text.setSpan(new android.text.style.ForegroundColorSpan(color), start, start + name.length(), 0);
            text.setSpan(new android.text.style.RelativeSizeSpan(1.5f), start + name.length() + 2, text.length(), 0);
            text.setSpan(new android.text.style.ForegroundColorSpan(WorkspaceStyle.INK), start + name.length() + 2, text.length(), 0);
            text.append("\n").append(L.f("{0} yanıt · {1} çıktı · {2} önbellekten", String.valueOf(t == null ? 0 : t.optInt("replies")),
                    tokens(t == null ? 0 : t.optDouble("output")), tokens(t == null ? 0 : t.optDouble("cacheRead"))));
            return text;
        }

        @Override public void update(Widgets.Snapshot snapshot) {
            JSONObject usage = snapshot.online() && snapshot.data != null ? snapshot.data.optJSONObject("usage") : null;
            JSONArray days = usage == null ? null : usage.optJSONArray("days");
            if (days == null || days.length() == 0) {
                claude.setText(L.t(snapshot.online() ? "Kullanım okunuyor…" : snapshot.state));
                codex.setText("");
                week.set(null);
                return;
            }
            JSONObject today = days.optJSONObject(days.length() - 1);
            claude.setText(summary("Claude", WorkspaceStyle.VIOLET, today.optJSONObject("claude")));
            codex.setText(summary("Codex", WorkspaceStyle.TEAL, today.optJSONObject("codex")));
            week.set(days);
        }

        /** Seven days as stacked bars: Claude below, Codex on top, in tokens. */
        final class Week extends View {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private JSONArray days;

            Week(Context context) { super(context); }

            void set(JSONArray value) {
                days = value;
                invalidate();
            }

            @Override protected void onDraw(Canvas canvas) {
                if (days == null || getHeight() < style.dp(50)) return;
                double max = 1;
                for (int i = 0; i < days.length(); i++) {
                    JSONObject d = days.optJSONObject(i);
                    max = Math.max(max, total(d.optJSONObject("claude")) + total(d.optJSONObject("codex")));
                }
                int count = days.length();
                float label = style.dp(18), gap = style.dp(10), width = (getWidth() - gap * (count - 1)) / count;
                float room = getHeight() - label - style.dp(16);
                SimpleDateFormat parse = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT), weekday = new SimpleDateFormat("EEE", L.locale());
                paint.setTextAlign(Paint.Align.CENTER);
                for (int i = 0; i < count; i++) {
                    JSONObject d = days.optJSONObject(i);
                    double a = total(d.optJSONObject("claude")), b = total(d.optJSONObject("codex"));
                    float x = i * (width + gap), base = style.dp(16) + room;
                    float ha = (float) (room * a / max), hb = (float) (room * b / max);
                    paint.setColor(0x14ffffff);
                    canvas.drawRoundRect(x, style.dp(16), x + width, base, style.dp(6), style.dp(6), paint);
                    paint.setColor(WorkspaceStyle.VIOLET);
                    if (ha > 0) canvas.drawRoundRect(x, base - ha, x + width, base, style.dp(6), style.dp(6), paint);
                    paint.setColor(WorkspaceStyle.TEAL);
                    if (hb > 0) canvas.drawRoundRect(x, base - ha - hb, x + width, base - ha - (ha > 0 ? style.dp(2) : 0), style.dp(6), style.dp(6), paint);
                    paint.setTextSize(style.dp(11));
                    paint.setColor(WorkspaceStyle.MUTED);
                    if (a + b > 0) canvas.drawText(tokens(a + b), x + width / 2, base - ha - hb - style.dp(4), paint);
                    String day;
                    try {
                        day = i == count - 1 ? L.t("Bugün") : weekday.format(parse.parse(d.optString("date")));
                    } catch (java.text.ParseException bad) {
                        day = "";
                    }
                    paint.setTextSize(style.dp(12));
                    paint.setColor(i == count - 1 ? WorkspaceStyle.INK : WorkspaceStyle.MUTED);
                    canvas.drawText(day, x + width / 2, getHeight() - style.dp(2), paint);
                }
            }
        }
    }

    // ==== Git repositories ==================================================================

    static final class Repos extends LinearLayout implements Widgets.Live {
        private final WorkspaceStyle style;
        private final LinearLayout list;
        private final TextView aside;
        private String shown = "";

        Repos(Context context, WorkspaceStyle style) {
            super(context);
            this.style = style;
            setOrientation(VERTICAL);
            setBackground(style.tile(WorkspaceStyle.ORANGE));
            setPadding(style.dp(18), style.dp(14), style.dp(18), style.dp(14));
            LinearLayout header = new LinearLayout(context);
            header.addView(style.caption("Git depoları", WorkspaceStyle.ORANGE), new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            aside = style.text("", 13, WorkspaceStyle.MUTED, false);
            header.addView(aside);
            addView(header);
            list = style.column();
            LayoutParams fill = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
            fill.topMargin = style.dp(8);
            addView(list, fill);
        }

        @Override public void update(Widgets.Snapshot snapshot) {
            JSONObject data = snapshot.online() && snapshot.data != null ? snapshot.data.optJSONObject("repos") : null;
            String signature = snapshot.online() + "|" + data + "|" + System.currentTimeMillis() / 60_000;
            if (signature.equals(shown)) return;
            shown = signature;
            aside.setText(snapshot.online() ? snapshot.computerName : snapshot.state);
            list.removeAllViews();
            JSONArray repos = data == null ? null : data.optJSONArray("repos");
            if (data != null && !data.optBoolean("git", true)) {
                list.addView(style.text("Bu Mac’te Git yüklü değil.", 14, WorkspaceStyle.MUTED, false));
                return;
            }
            if (repos == null || repos.length() == 0) {
                list.addView(style.text(snapshot.online() ? "Mac yönetim ekranındaki Git depoları bölümünden klasör ekle." : "", 14,
                        WorkspaceStyle.MUTED, false));
                return;
            }
            for (int i = 0; i < repos.length(); i++) list.addView(row(repos.optJSONObject(i)), rowParams(i));
        }

        private LayoutParams rowParams(int index) {
            LayoutParams params = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (index > 0) params.topMargin = style.dp(8);
            return params;
        }

        private View row(JSONObject repo) {
            LinearLayout row = style.column();
            row.setBackground(style.shape(0x0dffffff, android.graphics.Color.TRANSPARENT, 14));
            row.setPadding(style.dp(12), style.dp(9), style.dp(12), style.dp(9));
            LinearLayout top = new LinearLayout(getContext());
            top.setGravity(Gravity.CENTER_VERTICAL);
            TextView name = style.text(repo.optString("name"), 15, WorkspaceStyle.INK, true);
            name.setSingleLine(true);
            top.addView(name);
            TextView branch = style.text(repo.optBoolean("error") ? L.t("okunamadı") : "⎇ " + repo.optString("branch"), 13,
                    repo.optBoolean("error") ? WorkspaceStyle.RED : WorkspaceStyle.MUTED, false);
            branch.setSingleLine(true);
            branch.setEllipsize(TextUtils.TruncateAt.END);
            LayoutParams after = new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            after.setMarginStart(style.dp(10));
            top.addView(branch, after);
            if (!repo.optBoolean("error")) {
                if (repo.optInt("conflicts") > 0) top.addView(badge(L.f("{0} çakışma", String.valueOf(repo.optInt("conflicts"))), WorkspaceStyle.RED));
                int changed = repo.optInt("changed") + repo.optInt("untracked");
                top.addView(badge(changed == 0 ? L.t("temiz") : L.f("{0} değişiklik", String.valueOf(changed)),
                        changed == 0 ? WorkspaceStyle.LIME : WorkspaceStyle.ORANGE));
                if (repo.optInt("ahead") > 0) top.addView(badge("↑" + repo.optInt("ahead"), WorkspaceStyle.SKY));
                if (repo.optInt("behind") > 0) top.addView(badge("↓" + repo.optInt("behind"), WorkspaceStyle.VIOLET));
            }
            row.addView(top);
            if (!repo.isNull("lastCommit") && repo.has("lastCommit")) {
                TextView last = style.text(repo.optString("subject") + " · " + ago(repo.optLong("lastCommit")), 13,
                        WorkspaceStyle.MUTED, false);
                last.setSingleLine(true);
                last.setEllipsize(TextUtils.TruncateAt.END);
                row.addView(last);
            }
            return row;
        }

        private View badge(String value, int color) {
            TextView badge = style.text(value, 12, color, true);
            badge.setBackground(style.shape(WorkspaceStyle.blend(0xff15181e, color, 0.18f), android.graphics.Color.TRANSPARENT, 10));
            badge.setPadding(style.dp(8), style.dp(2), style.dp(8), style.dp(2));
            LayoutParams params = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.setMarginStart(style.dp(6));
            badge.setLayoutParams(params);
            return badge;
        }
    }

    // ==== Open apps =========================================================================

    static final class Apps extends LinearLayout implements Widgets.Live {
        private final WorkspaceStyle style;
        private final Widgets.Host host;
        private final LinearLayout grid;
        private final TextView aside;
        private final Map<String, Bitmap> icons = new HashMap<>();
        private JSONArray apps;
        private String shown = "";

        Apps(Context context, WorkspaceStyle style, Widgets.Host host) {
            super(context);
            this.style = style;
            this.host = host;
            setOrientation(VERTICAL);
            setBackground(style.tile(WorkspaceStyle.BLUE));
            setPadding(style.dp(16), style.dp(14), style.dp(16), style.dp(14));
            LinearLayout header = new LinearLayout(context);
            header.addView(style.caption("Açık uygulamalar", WorkspaceStyle.BLUE), new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            aside = style.text("", 13, WorkspaceStyle.MUTED, false);
            header.addView(aside);
            addView(header);
            grid = style.column();
            LayoutParams fill = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
            fill.topMargin = style.dp(8);
            addView(grid, fill);
        }

        @Override public void update(Widgets.Snapshot snapshot) {
            JSONObject data = snapshot.online() && snapshot.data != null ? snapshot.data.optJSONObject("apps") : null;
            apps = data == null ? null : data.optJSONArray("apps");
            aside.setText(snapshot.online() ? (data == null ? L.t("Yalnızca macOS") : snapshot.computerName) : snapshot.state);
            String signature = String.valueOf(apps) + getWidth();
            if (signature.equals(shown)) return;
            shown = signature;
            lay();
        }

        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            shown = "";
            post(this::lay);
        }

        private void lay() {
            grid.removeAllViews();
            if (apps == null || getWidth() == 0) return;
            int cell = style.dp(92);
            int columns = Math.max(2, (getWidth() - getPaddingLeft() - getPaddingRight()) / cell);
            LinearLayout row = null;
            for (int i = 0; i < apps.length(); i++) {
                if (i % columns == 0) {
                    row = new LinearLayout(getContext());
                    grid.addView(row, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                }
                row.addView(tile(apps.optJSONObject(i)), new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            }
            int rest = apps.length() % columns;
            if (rest > 0 && row != null) for (int i = rest; i < columns; i++) row.addView(new View(getContext()), new LayoutParams(0, 1, 1));
        }

        private View tile(JSONObject app) {
            LinearLayout tile = style.column();
            tile.setGravity(Gravity.CENTER_HORIZONTAL);
            tile.setPadding(style.dp(4), style.dp(8), style.dp(4), style.dp(8));
            boolean front = app.optBoolean("front");
            GradientDrawable face = new GradientDrawable();
            face.setCornerRadius(style.dp(16));
            face.setColor(front ? WorkspaceStyle.blend(0xff1b1f28, WorkspaceStyle.BLUE, 0.35f) : 0x00000000);
            tile.setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(0x33ffffff), face, null));
            FrameLayout iconFrame = new FrameLayout(getContext());
            ImageView image = new ImageView(getContext());
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            TextView letter = style.text(app.optString("name").isEmpty() ? "?" : app.optString("name").substring(0, 1), 22,
                    WorkspaceStyle.INK, true);
            letter.setGravity(Gravity.CENTER);
            letter.setBackground(style.shape(WorkspaceStyle.LAYER, android.graphics.Color.TRANSPARENT, 14));
            iconFrame.addView(letter, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            iconFrame.addView(image, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            tile.addView(iconFrame, new LayoutParams(style.dp(52), style.dp(52)));
            String icon = app.isNull("icon") ? "" : app.optString("icon");
            if (!icon.isEmpty()) {
                Bitmap cached = icons.get(icon);
                if (cached != null) {
                    image.setImageBitmap(cached);
                    letter.setVisibility(GONE);
                } else {
                    host.image("/v1/apps/icon/" + icon, bitmap -> {
                        if (bitmap == null) return;
                        icons.put(icon, bitmap);
                        image.setImageBitmap(bitmap);
                        letter.setVisibility(GONE);
                    });
                }
            }
            TextView name = style.text(app.optString("name"), 12, front ? WorkspaceStyle.INK : WorkspaceStyle.MUTED, front);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setGravity(Gravity.CENTER);
            LayoutParams below = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            below.topMargin = style.dp(6);
            tile.addView(name, below);
            tile.setContentDescription(app.optString("name"));
            String bundle = app.optString("bundle");
            tile.setOnClickListener(v -> host.activateApp(bundle));
            return tile;
        }
    }
}
