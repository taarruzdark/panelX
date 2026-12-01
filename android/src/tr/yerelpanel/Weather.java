package tr.yerelpanel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Weather card. The Mac fetches the forecast (the tablet stays offline) for the place chosen in the widget's
 * settings, or for the city of the tablet's time zone. Small, it shows the temperature and sky; wider it adds the
 * next hours; taller it adds the coming days.
 */
final class Weather extends FrameLayout implements Widgets.Live {
    static final long REFRESH = 15 * 60_000L, RETRY = 60_000L;
    /** Places for the default location, matched by time zone. */
    private static final Object[][] ZONES = {
            {"Europe/Istanbul", "İstanbul", 41.01, 28.98}, {"Europe/London", "Londra", 51.51, -0.13},
            {"Europe/Berlin", "Berlin", 52.52, 13.41}, {"Europe/Paris", "Paris", 48.85, 2.35},
            {"Europe/Madrid", "Madrid", 40.42, -3.70}, {"Europe/Amsterdam", "Amsterdam", 52.37, 4.90},
            {"Europe/Moscow", "Moskova", 55.76, 37.62}, {"Asia/Dubai", "Dubai", 25.20, 55.27},
            {"Asia/Baku", "Bakü", 40.41, 49.87}, {"Asia/Tokyo", "Tokyo", 35.68, 139.69},
            {"America/New_York", "New York", 40.71, -74.01}, {"America/Los_Angeles", "San Francisco", 37.77, -122.42},
            {"America/Chicago", "Chicago", 41.88, -87.63}, {"America/Toronto", "Toronto", 43.65, -79.38},
            {"America/Mexico_City", "Mexico City", 19.43, -99.13}, {"America/Sao_Paulo", "São Paulo", -23.55, -46.63},
            {"Australia/Sydney", "Sidney", -33.87, 151.21}};

    private final WorkspaceStyle style;
    private final Widgets.Host host;
    private final Board.Widget widget;
    private final LinearLayout content;
    private JSONObject forecast;
    private String computer = "", loadedKey = "";
    private long fetchedAt, failedAt;
    private boolean loading;
    private String message = "Yükleniyor…";

    Weather(Context context, WorkspaceStyle style, Widgets.Host host, Board.Widget widget) {
        super(context);
        this.style = style;
        this.host = host;
        this.widget = widget;
        setBackground(style.tile(WorkspaceStyle.SKY));
        setPadding(style.dp(18), style.dp(14), style.dp(18), style.dp(14));
        content = style.column();
        addView(content, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /** The chosen place, or the time zone's city; [name, lat, lon]. */
    static Object[] place(Board.Widget widget) {
        JSONObject o = widget.options;
        if (o.has("lat") && o.has("lon")) return new Object[]{o.optString("place"), o.optDouble("lat"), o.optDouble("lon")};
        String zone = TimeZone.getDefault().getID();
        for (Object[] row : ZONES) if (row[0].equals(zone)) return new Object[]{row[1], row[2], row[3]};
        return new Object[]{ZONES[0][1], ZONES[0][2], ZONES[0][3]};
    }

    private String key() {
        Object[] p = place(widget);
        return computer + "|" + p[1] + "," + p[2] + "|" + widget.options.optString("unit", "c");
    }

    @Override public void update(Widgets.Snapshot snapshot) {
        computer = snapshot.online() ? snapshot.computerId : "";
        if (!snapshot.online()) {
            if (forecast == null) { message = snapshot.state; render(); }
            return;
        }
        long now = SystemClock.elapsedRealtime();
        boolean stale = !key().equals(loadedKey) || now - fetchedAt > REFRESH;
        if (!loading && stale && (failedAt == 0 || now - failedAt > RETRY || !key().equals(loadedKey))) load();
    }

    private void load() {
        loading = true;
        String wanted = key();
        Object[] p = place(widget);
        String path = String.format(Locale.ROOT, "/v1/weather?lat=%.3f&lon=%.3f&unit=%s", (Double) p[1], (Double) p[2],
                "f".equals(widget.options.optString("unit")) ? "f" : "c");
        host.fetch(path, reply -> {
            loading = false;
            if (reply != null && reply.has("current")) {
                forecast = reply;
                loadedKey = wanted;
                fetchedAt = SystemClock.elapsedRealtime();
                failedAt = 0;
            } else {
                failedAt = SystemClock.elapsedRealtime();
                if (!wanted.equals(loadedKey)) forecast = null;
                message = "Hava durumu alınamadı.";
            }
            render();
        });
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        post(this::render);
    }

    // ---- drawing --------------------------------------------------------------------------

    private void render() {
        content.removeAllViews();
        int w = getWidth() - getPaddingLeft() - getPaddingRight(), h = getHeight() - getPaddingTop() - getPaddingBottom();
        if (w <= 0 || h <= 0) return;
        Object[] p = place(widget);
        LinearLayout header = new LinearLayout(getContext());
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = style.caption((String) p[0], WorkspaceStyle.SKY);
        header.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (forecast == null) {
            content.addView(header);
            TextView wait = style.text(message, 15, WorkspaceStyle.MUTED, false);
            wait.setGravity(Gravity.CENTER);
            content.addView(wait, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
            return;
        }
        JSONObject now = forecast.optJSONObject("current");
        JSONArray hours = forecast.optJSONArray("hours"), days = forecast.optJSONArray("days");
        JSONObject today = days != null && days.length() > 0 ? days.optJSONObject(0) : null;
        boolean small = w < style.dp(300) || h < style.dp(150);
        boolean showHours = !small && h >= style.dp(230) && hours != null;
        boolean showDays = !small && h >= style.dp(380) && days != null;
        // Open-Meteo's data is CC BY 4.0, so the card names its source.
        TextView updated = style.text(now.optString("time") + " · Open-Meteo", 12, WorkspaceStyle.MUTED, false);
        if (!small) header.addView(updated);
        content.addView(header);

        // Now: sky, temperature, condition, high and low.
        LinearLayout main = new LinearLayout(getContext());
        main.setGravity(Gravity.CENTER_VERTICAL);
        boolean large = showDays && w >= style.dp(520);
        int iconSize = small ? Math.min(style.dp(64), h / 2) : style.dp(large ? 116 : h >= style.dp(230) ? 92 : 72);
        main.addView(new Sky(getContext(), now.optInt("code"), now.optBoolean("day", true)),
                new LinearLayout.LayoutParams(iconSize, iconSize));
        TextView temp = style.text(degrees(now.optDouble("temp")), small ? 40 : large ? 76 : 54, WorkspaceStyle.INK, false);
        temp.setTypeface(Charts.LIGHT);
        temp.setIncludeFontPadding(false);
        LinearLayout.LayoutParams tempGap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        tempGap.setMarginStart(style.dp(10));
        main.addView(temp, tempGap);
        LinearLayout words = style.column();
        TextView condition = style.text(condition(now.optInt("code")), small ? 14 : large ? 22 : 17, WorkspaceStyle.INK, true);
        condition.setSingleLine(true);
        condition.setEllipsize(TextUtils.TruncateAt.END);
        words.addView(condition);
        if (today != null) {
            words.addView(style.text(L.f("En yüksek {0} · En düşük {1}", degrees(today.optDouble("max")),
                    degrees(today.optDouble("min"))), 13, WorkspaceStyle.MUTED, false));
        }
        if (!small) {
            words.addView(style.text(L.f("Hissedilen {0} · Nem %{1} · Rüzgâr {2} km/sa", degrees(now.optDouble("feels")),
                    String.valueOf(now.optInt("humidity")), String.valueOf(Math.round(now.optDouble("wind")))),
                    13, WorkspaceStyle.MUTED, false));
        }
        if (!small && today != null && h >= style.dp(230)) {
            words.addView(style.text(L.f("Gün doğumu {0} · Gün batımı {1} · UV {2}", today.optString("sunrise"),
                    today.optString("sunset"), String.valueOf(Math.round(today.optDouble("uv")))), 13,
                    WorkspaceStyle.MUTED, false));
        }
        LinearLayout.LayoutParams wordsGap = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        wordsGap.setMarginStart(style.dp(14));
        if (small) {
            LinearLayout stack = style.column();
            stack.addView(main);
            stack.addView(words);
            content.addView(stack, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
            ((LinearLayout.LayoutParams) words.getLayoutParams()).topMargin = style.dp(4);
            return;
        }
        main.addView(words, wordsGap);
        LinearLayout.LayoutParams mainGap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        mainGap.topMargin = style.dp(6);
        content.addView(main, mainGap);

        if (showHours) {
            LinearLayout strip = new LinearLayout(getContext());
            int cells = Math.max(3, Math.min(hours.length(), w / style.dp(64)));
            for (int i = 0; i < cells; i++) {
                JSONObject hour = hours.optJSONObject(i);
                LinearLayout cell = style.column();
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                TextView at = style.text(i == 0 ? L.t("Şimdi") : hour.optString("time"), 12, WorkspaceStyle.MUTED, false);
                cell.addView(at);
                cell.addView(new Sky(getContext(), hour.optInt("code"), hour.optBoolean("day", true)),
                        new LinearLayout.LayoutParams(style.dp(30), style.dp(30)));
                cell.addView(style.text(degrees(hour.optDouble("temp")), 15, WorkspaceStyle.INK, true));
                int rain = hour.optInt("rain");
                TextView chance = style.text(rain >= 20 ? L.f("%{0}", String.valueOf(rain)) : " ", 11, WorkspaceStyle.BLUE, false);
                cell.addView(chance);
                strip.addView(cell, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            }
            LinearLayout.LayoutParams stripGap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            stripGap.topMargin = style.dp(12);
            strip.setBackground(style.shape(0x0dffffff, android.graphics.Color.TRANSPARENT, 14));
            strip.setPadding(0, style.dp(8), 0, style.dp(8));
            content.addView(strip, stripGap);
        }

        if (showDays) {
            double low = Double.MAX_VALUE, high = -Double.MAX_VALUE;
            for (int i = 0; i < days.length(); i++) {
                low = Math.min(low, days.optJSONObject(i).optDouble("min"));
                high = Math.max(high, days.optJSONObject(i).optDouble("max"));
            }
            int rows = Math.min(days.length(), Math.max(3, (h - style.dp(330)) / style.dp(34)));
            LinearLayout list = style.column();
            SimpleDateFormat parse = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
            SimpleDateFormat weekday = new SimpleDateFormat("EEE", L.locale());
            for (int i = 0; i < rows; i++) {
                JSONObject day = days.optJSONObject(i);
                LinearLayout line = new LinearLayout(getContext());
                line.setGravity(Gravity.CENTER_VERTICAL);
                String label;
                try {
                    Date date = parse.parse(day.optString("date"));
                    label = i == 0 ? L.t("Bugün") : weekday.format(date);
                } catch (java.text.ParseException bad) {
                    label = day.optString("date");
                }
                line.addView(style.text(label, 14, WorkspaceStyle.INK, false),
                        new LinearLayout.LayoutParams(style.dp(64), ViewGroup.LayoutParams.WRAP_CONTENT));
                line.addView(new Sky(getContext(), day.optInt("code"), true), new LinearLayout.LayoutParams(style.dp(26), style.dp(26)));
                int rain = day.optInt("rain");
                line.addView(style.text(rain >= 20 ? L.f("%{0}", String.valueOf(rain)) : "", 12, WorkspaceStyle.BLUE, false),
                        new LinearLayout.LayoutParams(style.dp(46), ViewGroup.LayoutParams.WRAP_CONTENT));
                TextView min = style.text(degrees(day.optDouble("min")), 14, WorkspaceStyle.MUTED, false);
                min.setGravity(Gravity.END);
                line.addView(min, new LinearLayout.LayoutParams(style.dp(40), ViewGroup.LayoutParams.WRAP_CONTENT));
                LinearLayout.LayoutParams barSize = new LinearLayout.LayoutParams(0, style.dp(6), 1);
                barSize.setMargins(style.dp(10), 0, style.dp(10), 0);
                line.addView(new Range(getContext(), low, high, day.optDouble("min"), day.optDouble("max")), barSize);
                line.addView(style.text(degrees(day.optDouble("max")), 14, WorkspaceStyle.INK, true),
                        new LinearLayout.LayoutParams(style.dp(40), ViewGroup.LayoutParams.WRAP_CONTENT));
                // Rows share the room left, so a tall card is filled evenly.
                list.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
            }
            LinearLayout.LayoutParams listGap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    Math.min(style.dp(52) * rows, h), 0);
            listGap.weight = 1;
            listGap.height = 0;
            listGap.topMargin = style.dp(12);
            content.addView(list, listGap);
        }
    }

    private static String degrees(double value) {
        return Double.isNaN(value) ? "—" : Math.round(value) + "°";
    }

    /** WMO weather codes as Open-Meteo reports them. */
    static String condition(int code) {
        if (code == 0) return L.t("Açık gökyüzü");
        if (code == 1) return L.t("Çoğunlukla açık");
        if (code == 2) return L.t("Parçalı bulutlu");
        if (code == 3) return L.t("Çok bulutlu");
        if (code == 45 || code == 48) return L.t("Sisli");
        if (code >= 51 && code <= 57) return L.t("Çisenti");
        if (code == 66 || code == 67) return L.t("Dondurucu yağmur");
        if (code >= 61 && code <= 65) return L.t("Yağmurlu");
        if (code >= 71 && code <= 77) return L.t("Karlı");
        if (code >= 80 && code <= 82) return L.t("Sağanak");
        if (code == 85 || code == 86) return L.t("Kar sağanağı");
        if (code >= 95) return L.t("Gök gürültülü fırtına");
        return L.t("Bilinmiyor");
    }

    static String kind(int code) {
        if (code == 0 || code == 1) return "clear";
        if (code == 2) return "partly";
        if (code == 3) return "cloudy";
        if (code == 45 || code == 48) return "fog";
        if (code >= 51 && code <= 57) return "drizzle";
        if ((code >= 61 && code <= 67) || (code >= 80 && code <= 82)) return "rain";
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return "snow";
        if (code >= 95) return "storm";
        return "cloudy";
    }

    /** Colour weather icon drawn on a 48-unit grid. */
    static final class Sky extends View {
        private final String kind;
        private final boolean day;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF oval = new RectF();

        Sky(Context context, int code, boolean day) {
            super(context);
            this.kind = kind(code);
            this.day = day;
            setContentDescription(condition(code));
        }

        @Override protected void onDraw(Canvas canvas) {
            float s = Math.min(getWidth(), getHeight()) / 48f;
            canvas.save();
            canvas.translate((getWidth() - 48 * s) / 2, (getHeight() - 48 * s) / 2);
            canvas.scale(s, s);
            switch (kind) {
                case "clear":
                    if (day) sun(24, 24, 9); else moon(24, 24, 12);
                    break;
                case "partly":
                    if (day) sun(17, 17, 7); else moon(17, 17, 9);
                    cloud(6, 0xffe5e9f0);
                    break;
                case "fog":
                    cloud(-4, 0xffaab3c2);
                    bars(0xffaab3c2);
                    break;
                case "drizzle":
                    cloud(-2, 0xffd1d7e0);
                    drops(0xff7cc4fa, false);
                    break;
                case "rain":
                    cloud(-2, 0xffc3cad6);
                    drops(0xff60a5fa, true);
                    break;
                case "snow":
                    cloud(-2, 0xffe5e9f0);
                    flakes();
                    break;
                case "storm":
                    cloud(-2, 0xff8f99ab);
                    bolt();
                    break;
                default:
                    cloud(2, 0xffd1d7e0);
                    break;
            }
            canvas.restore();
        }

        private void sun(float x, float y, float r) {
            Canvas c = canvasRef;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xfffbbf24);
            c.drawCircle(x, y, r, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(2.6f);
            for (int i = 0; i < 8; i++) {
                double a = Math.PI / 4 * i;
                float in = r + 3.5f, out = r + 7.5f;
                c.drawLine(x + (float) Math.cos(a) * in, y + (float) Math.sin(a) * in,
                        x + (float) Math.cos(a) * out, y + (float) Math.sin(a) * out, paint);
            }
        }

        private void moon(float x, float y, float r) {
            path.reset();
            path.addCircle(x, y, r, Path.Direction.CW);
            Path bite = new Path();
            bite.addCircle(x + r * 0.55f, y - r * 0.35f, r * 0.85f, Path.Direction.CW);
            path.op(bite, Path.Op.DIFFERENCE);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xffe2e8f0);
            canvasRef.drawPath(path, paint);
        }

        /** A soft cloud; {@code lift} moves it down (+) or up (−). */
        private void cloud(float lift, int color) {
            path.reset();
            path.addCircle(18, 26 + lift, 8, Path.Direction.CW);
            path.addCircle(28, 22 + lift, 10, Path.Direction.CW);
            path.addCircle(36, 28 + lift, 6.5f, Path.Direction.CW);
            path.addRoundRect(10, 26 + lift, 42, 34.5f + lift, 4.5f, 4.5f, Path.Direction.CW);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            canvasRef.drawPath(path, paint);
        }

        private void drops(int color, boolean heavy) {
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(heavy ? 2.8f : 2.4f);
            for (int i = 0; i < 3; i++) {
                float x = 17 + i * 8;
                if (heavy) canvasRef.drawLine(x, 37, x - 3, 44, paint);
                else canvasRef.drawPoint(x - 1, 40, paint);
            }
        }

        private void flakes() {
            paint.setColor(0xffbfe3ff);
            paint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 3; i++) canvasRef.drawCircle(17 + i * 8, 39 + (i % 2) * 4, 2.2f, paint);
        }

        private void bolt() {
            path.reset();
            path.moveTo(26, 30);
            path.lineTo(19, 40);
            path.lineTo(24, 40);
            path.lineTo(21, 47);
            path.lineTo(30, 36);
            path.lineTo(25, 36);
            path.close();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xfffacc15);
            canvasRef.drawPath(path, paint);
        }

        private void bars(int color) {
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(2.6f);
            canvasRef.drawLine(10, 38, 38, 38, paint);
            canvasRef.drawLine(14, 43, 34, 43, paint);
        }

        private Canvas canvasRef;

        @Override public void draw(Canvas canvas) {
            canvasRef = canvas;
            super.draw(canvas);
        }
    }

    /** Where a day's low and high sit within the week's range. */
    static final class Range extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final double low, high, min, max;

        Range(Context context, double low, double high, double min, double max) {
            super(context);
            this.low = low;
            this.high = high;
            this.min = min;
            this.max = max;
        }

        @Override protected void onDraw(Canvas canvas) {
            float r = getHeight() / 2f, span = (float) Math.max(1, high - low);
            paint.setColor(0x1fffffff);
            canvas.drawRoundRect(0, 0, getWidth(), getHeight(), r, r, paint);
            float a = (float) ((min - low) / span) * getWidth(), b = (float) ((max - low) / span) * getWidth();
            b = Math.max(a + getHeight(), b);
            paint.setShader(new android.graphics.LinearGradient(a, 0, b, 0, tone(min), tone(max),
                    android.graphics.Shader.TileMode.CLAMP));
            canvas.drawRoundRect(a, 0, b, getHeight(), r, r, paint);
            paint.setShader(null);
        }

        /** Cold blue through green to warm orange, by temperature in °C (°F is converted first). */
        private int tone(double value) {
            double c = high > 60 ? (value - 32) / 1.8 : value;
            if (c <= 0) return 0xff60a5fa;
            if (c <= 12) return 0xff38bdf8;
            if (c <= 20) return 0xff4ade80;
            if (c <= 28) return 0xfffbbf24;
            return 0xfffb923c;
        }
    }
}
