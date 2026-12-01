package tr.yerelpanel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.DateFormat;
import java.util.Calendar;
import java.util.Date;
import org.json.JSONObject;

/** Third batch of widgets: sun and moon (worked out on the tablet), quick toggles and the Mac's battery. */
final class Controls {
    private Controls() {}

    // ==== Sun and moon ======================================================================

    /** Sunrise and sunset by the standard sunrise equation; times in epoch milliseconds, NaN for polar day/night. */
    static double[] sun(double lat, double lon, long when) {
        double jd = when / 86_400_000.0 + 2440587.5;
        double n = Math.ceil(jd - 2451545.0 + 0.0008 - 0.5);
        double jStar = n - lon / 360.0;
        double m = Math.toRadians((357.5291 + 0.98560028 * jStar) % 360);
        double c = 1.9148 * Math.sin(m) + 0.02 * Math.sin(2 * m) + 0.0003 * Math.sin(3 * m);
        double lambda = Math.toRadians((Math.toDegrees(m) + c + 180 + 102.9372) % 360);
        double transit = 2451545.0 + jStar + 0.0053 * Math.sin(m) - 0.0069 * Math.sin(2 * lambda);
        double declination = Math.asin(Math.sin(lambda) * Math.sin(Math.toRadians(23.4397)));
        double phi = Math.toRadians(lat);
        double cosHour = (Math.sin(Math.toRadians(-0.833)) - Math.sin(phi) * Math.sin(declination))
                / (Math.cos(phi) * Math.cos(declination));
        if (cosHour < -1 || cosHour > 1) return new double[]{Double.NaN, Double.NaN};
        double hour = Math.toDegrees(Math.acos(cosHour)) / 360.0;
        return new double[]{((transit - hour) - 2440587.5) * 86_400_000.0, ((transit + hour) - 2440587.5) * 86_400_000.0};
    }

    /** Moon age as a fraction of the synodic month: 0 new, 0.5 full. */
    static double moonAge(long when) {
        double days = when / 86_400_000.0 + 2440587.5 - 2451550.1;
        double age = (days / 29.530588853) % 1;
        return age < 0 ? age + 1 : age;
    }

    static String moonName(double age) {
        String[] names = {"Yeni ay", "Hilal", "İlk dördün", "Şişkin ay", "Dolunay", "Şişkin ay", "Son dördün", "Hilal"};
        return L.t(names[(int) Math.floor((age * 8 + 0.5)) % 8]);
    }

    static final class SunMoon extends View implements Widgets.Live {
        private final WorkspaceStyle style;
        private final Board.Widget widget;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF arc = new RectF();
        private final Path path = new Path();
        private final Runnable tick = new Runnable() {
            @Override public void run() { invalidate(); postDelayed(this, 60_000); }
        };

        SunMoon(Context context, WorkspaceStyle style, Board.Widget widget) {
            super(context);
            this.style = style;
            this.widget = widget;
            setBackground(style.tile(WorkspaceStyle.ORANGE));
            text.setColor(WorkspaceStyle.INK);
        }

        @Override public void update(Widgets.Snapshot snapshot) {}

        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); post(tick); }
        @Override protected void onDetachedFromWindow() { removeCallbacks(tick); super.onDetachedFromWindow(); }

        @Override protected void onDraw(Canvas canvas) {
            Object[] place = Weather.place(widget);
            double lat = (Double) place[1], lon = (Double) place[2];
            long now = System.currentTimeMillis();
            double[] times = sun(lat, lon, now);
            float pad = style.dp(18), w = getWidth(), h = getHeight();
            boolean wide = w > h * 1.6f;
            float sunWidth = wide ? w * 0.6f : w;
            float moonTop = wide ? 0 : h * 0.55f;

            // Caption.
            caption(canvas, L.upper(L.t("Güneş ve ay")) + " · " + L.upper((String) place[0]), pad, pad + style.dp(12));

            // Sun arc: the day as a half circle, the sun where it is now.
            float left = pad, right = sunWidth - pad;
            float bottom = (wide ? h : moonTop) - pad - style.dp(26);
            float radius = Math.min((right - left) / 2, bottom - pad - style.dp(30));
            float cx = (left + right) / 2;
            arc.set(cx - radius, bottom - radius, cx + radius, bottom + radius);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(style.dp(2));
            paint.setColor(0x33ffffff);
            paint.setPathEffect(new DashPathEffect(new float[]{style.dp(4), style.dp(5)}, 0));
            canvas.drawArc(arc, 180, 180, false, paint);
            paint.setPathEffect(null);
            paint.setColor(0x26ffffff);
            canvas.drawLine(left, bottom, right, bottom, paint);
            DateFormat clock = DateFormat.getTimeInstance(DateFormat.SHORT, L.locale());
            if (!Double.isNaN(times[0])) {
                double progress = (now - times[0]) / (times[1] - times[0]);
                if (progress >= 0 && progress <= 1) {
                    paint.setColor(WorkspaceStyle.ORANGE);
                    paint.setStrokeWidth(style.dp(3));
                    canvas.drawArc(arc, 180, (float) (180 * progress), false, paint);
                    double angle = Math.PI * (1 - progress);
                    float sx = cx + (float) Math.cos(angle) * radius, sy = bottom - (float) Math.sin(angle) * radius;
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(0x55fbbf24);
                    canvas.drawCircle(sx, sy, style.dp(14), paint);
                    paint.setColor(0xfffbbf24);
                    canvas.drawCircle(sx, sy, style.dp(8), paint);
                }
                label(canvas, "↑ " + clock.format(new Date((long) times[0])), left, bottom + style.dp(20), Paint.Align.LEFT);
                label(canvas, clock.format(new Date((long) times[1])) + " ↓", right, bottom + style.dp(20), Paint.Align.RIGHT);
                long length = (long) ((times[1] - times[0]) / 60_000);
                // Day length sits inside the arc, so the rise and set times keep the line below to themselves.
                label(canvas, L.f("Gün {0} sa {1} dk", String.valueOf(length / 60), String.valueOf(length % 60)), cx,
                        bottom - style.dp(10), Paint.Align.CENTER);
            } else {
                label(canvas, L.t("Güneş bugün doğup batmıyor"), cx, bottom + style.dp(20), Paint.Align.CENTER);
            }

            // Moon: lit disc, phase name, illumination and next full moon.
            double age = moonAge(now);
            float moonX, moonY, moonR;
            if (wide) {
                moonR = Math.min(h * 0.22f, (w - sunWidth) * 0.26f);
                moonX = sunWidth + (w - sunWidth) / 2;
                moonY = h * 0.42f;
            } else {
                moonR = Math.min((h - moonTop) * 0.26f, w * 0.12f);
                moonX = pad + moonR;
                moonY = moonTop + (h - moonTop) / 2;
            }
            drawMoon(canvas, moonX, moonY, moonR, age);
            int lit = (int) Math.round((1 - Math.cos(2 * Math.PI * age)) / 2 * 100);
            double daysToFull = ((0.5 - age + 1) % 1) * 29.530588853;
            Calendar full = Calendar.getInstance();
            full.setTimeInMillis(now + (long) (daysToFull * 86_400_000));
            String next = DateFormat.getDateInstance(DateFormat.MEDIUM, L.locale()).format(full.getTime());
            if (wide) {
                label(canvas, moonName(age), moonX, moonY + moonR + style.dp(26), Paint.Align.CENTER, 15, WorkspaceStyle.INK);
                label(canvas, L.f("%{0} aydınlık", String.valueOf(lit)), moonX, moonY + moonR + style.dp(46), Paint.Align.CENTER);
                label(canvas, L.f("Dolunay {0}", next), moonX, moonY + moonR + style.dp(64), Paint.Align.CENTER);
            } else {
                float tx = moonX + moonR + style.dp(14);
                label(canvas, moonName(age), tx, moonY - style.dp(6), Paint.Align.LEFT, 15, WorkspaceStyle.INK);
                label(canvas, L.f("%{0} aydınlık", String.valueOf(lit)) + " · " + L.f("Dolunay {0}", next), tx,
                        moonY + style.dp(14), Paint.Align.LEFT);
            }
        }

        private void drawMoon(Canvas canvas, float x, float y, float r, double age) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xff2a2f3a);
            canvas.drawCircle(x, y, r, paint);
            // Lit part: half disc on the lit side plus or minus an ellipse for the terminator.
            boolean waxing = age < 0.5;
            double f = Math.cos(2 * Math.PI * age); // 1 new, -1 full
            float bulge = (float) Math.abs(f) * r;
            path.reset();
            RectF half = new RectF(x - r, y - r, x + r, y + r);
            path.addArc(half, waxing ? -90 : 90, 180);
            RectF ellipse = new RectF(x - bulge, y - r, x + bulge, y + r);
            Path terminator = new Path();
            terminator.addOval(ellipse, Path.Direction.CW);
            if (f > 0) path.op(terminator, Path.Op.DIFFERENCE);
            else path.op(terminator, Path.Op.UNION);
            paint.setColor(0xffe8ecf3);
            canvas.drawPath(path, paint);
        }

        private void caption(Canvas canvas, String value, float x, float y) {
            text.setTextSize(style.dp(13));
            text.setTypeface(Charts.BOLD);
            text.setLetterSpacing(0.12f);
            text.setColor(WorkspaceStyle.ORANGE);
            text.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(TextUtils.ellipsize(value, new android.text.TextPaint(text), getWidth() - x * 2,
                    TextUtils.TruncateAt.END).toString(), x, y, text);
            text.setLetterSpacing(0);
        }

        private void label(Canvas canvas, String value, float x, float y, Paint.Align align) {
            label(canvas, value, x, y, align, 13, WorkspaceStyle.MUTED);
        }

        private void label(Canvas canvas, String value, float x, float y, Paint.Align align, int size, int color) {
            text.setTextSize(style.dp(size));
            text.setTypeface(size > 13 ? Charts.MEDIUM : android.graphics.Typeface.DEFAULT);
            text.setColor(color);
            text.setTextAlign(align);
            canvas.drawText(value, x, y, text);
        }
    }

    // ==== Quick toggles =====================================================================

    static final String[][] TOGGLES = {
            {"dark", "moon", "Karanlık mod"}, {"mic", "mic", "Mikrofon"}, {"awake", "coffee", "Uyku engeli"},
            {"display", "display", "Ekranı uyut"}, {"lock", "lock", "Kilitle"}};

    static final class Toggles extends LinearLayout implements Widgets.Live {
        private final WorkspaceStyle style;
        private final Widgets.Host host;
        private final View[] tiles = new View[TOGGLES.length];
        private final TextView[] states = new TextView[TOGGLES.length];
        private final TouchStrip.Glyph[] icons = new TouchStrip.Glyph[TOGGLES.length];
        private final GradientDrawable[] faces = new GradientDrawable[TOGGLES.length];
        private final LinearLayout grid;
        private final TextView aside;
        private int columns = -1;

        Toggles(Context context, WorkspaceStyle style, Widgets.Host host) {
            super(context);
            this.style = style;
            this.host = host;
            setOrientation(VERTICAL);
            setBackground(style.tile(WorkspaceStyle.VIOLET));
            setPadding(style.dp(16), style.dp(14), style.dp(16), style.dp(14));
            LinearLayout header = new LinearLayout(context);
            header.addView(style.caption("Hızlı anahtarlar", WorkspaceStyle.VIOLET),
                    new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            aside = style.text("", 13, WorkspaceStyle.MUTED, false);
            header.addView(aside);
            addView(header);
            grid = new LinearLayout(context);
            grid.setOrientation(VERTICAL);
            LayoutParams fill = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
            fill.topMargin = style.dp(10);
            addView(grid, fill);
            for (int i = 0; i < TOGGLES.length; i++) tiles[i] = tile(i);
        }

        private View tile(int index) {
            String[] item = TOGGLES[index];
            LinearLayout tile = new LinearLayout(getContext());
            tile.setOrientation(VERTICAL);
            tile.setGravity(Gravity.CENTER);
            faces[index] = new GradientDrawable();
            faces[index].setCornerRadius(style.dp(16));
            faces[index].setColor(0x12ffffff);
            tile.setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(0x33ffffff), faces[index], null));
            icons[index] = new TouchStrip.Glyph(getContext(), item[1]);
            tile.addView(icons[index], new LayoutParams(style.dp(30), style.dp(30)));
            TextView name = style.text(item[2], 14, WorkspaceStyle.INK, true);
            name.setGravity(Gravity.CENTER);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            LayoutParams below = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            below.topMargin = style.dp(6);
            tile.addView(name, below);
            states[index] = style.text("", 12, WorkspaceStyle.MUTED, false);
            states[index].setGravity(Gravity.CENTER);
            tile.addView(states[index], new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            tile.setContentDescription(L.t(item[2]));
            tile.setOnClickListener(v -> {
                host.toggle(item[0]);
                v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(80)
                        .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(120)).start();
            });
            return tile;
        }

        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            int wanted = w >= style.dp(560) ? 5 : w >= style.dp(330) ? 3 : 2;
            if (wanted != columns) {
                columns = wanted;
                post(this::lay);
            }
        }

        private void lay() {
            grid.removeAllViews();
            LinearLayout row = null;
            for (int i = 0; i < tiles.length; i++) {
                if (i % columns == 0) {
                    row = new LinearLayout(getContext());
                    LayoutParams rowSize = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
                    if (i > 0) rowSize.topMargin = style.dp(8);
                    grid.addView(row, rowSize);
                }
                if (tiles[i].getParent() != null) ((ViewGroup) tiles[i].getParent()).removeView(tiles[i]);
                LayoutParams cell = new LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
                if (i % columns > 0) cell.setMarginStart(style.dp(8));
                row.addView(tiles[i], cell);
            }
            int rest = tiles.length % columns;
            if (rest > 0 && row != null) {
                for (int i = rest; i < columns; i++) {
                    LayoutParams cell = new LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
                    cell.setMarginStart(style.dp(8));
                    row.addView(new View(getContext()), cell);
                }
            }
        }

        @Override public void update(Widgets.Snapshot snapshot) {
            JSONObject state = snapshot.online() && snapshot.data != null ? snapshot.data.optJSONObject("toggles") : null;
            aside.setText(snapshot.online() ? (state == null ? L.t("Yalnızca macOS") : snapshot.computerName) : snapshot.state);
            for (int i = 0; i < TOGGLES.length; i++) {
                String id = TOGGLES[i][0];
                tiles[i].setEnabled(state != null);
                tiles[i].setAlpha(state == null ? 0.4f : 1f);
                boolean switchable = !"display".equals(id) && !"lock".equals(id);
                boolean on = state != null && switchable && state.optBoolean(id);
                if ("mic".equals(id)) {
                    boolean muted = state != null && state.optBoolean("mic");
                    icons[i].setName(muted ? "mic_off" : "mic");
                    on = muted;
                    states[i].setText(L.t(muted ? "Kapalı" : "Açık"));
                } else if (switchable) {
                    states[i].setText(L.t(on ? "Açık" : "Kapalı"));
                } else {
                    states[i].setText(L.t("Dokun"));
                }
                faces[i].setColor(on ? WorkspaceStyle.blend(0xff1b1f28, WorkspaceStyle.VIOLET, 0.55f) : 0x12ffffff);
                icons[i].setColor(on ? Color.WHITE : WorkspaceStyle.INK);
            }
        }
    }

    // ==== Mac battery =======================================================================

    static final class Battery extends LinearLayout implements Widgets.Live {
        private final WorkspaceStyle style;
        private final Cell cell;
        private final TextView percent, status, details, aside;

        Battery(Context context, WorkspaceStyle style) {
            super(context);
            this.style = style;
            setOrientation(VERTICAL);
            setBackground(style.tile(WorkspaceStyle.LIME));
            setPadding(style.dp(18), style.dp(14), style.dp(18), style.dp(14));
            LinearLayout header = new LinearLayout(context);
            header.addView(style.caption("Mac pili", WorkspaceStyle.LIME), new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            aside = style.text("", 13, WorkspaceStyle.MUTED, false);
            header.addView(aside);
            addView(header);
            LinearLayout main = new LinearLayout(context);
            main.setGravity(Gravity.CENTER_VERTICAL);
            cell = new Cell(context);
            main.addView(cell, new LayoutParams(style.dp(92), style.dp(46)));
            percent = style.text("", 40, WorkspaceStyle.INK, false);
            percent.setTypeface(Charts.LIGHT);
            LayoutParams gap = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            gap.setMarginStart(style.dp(14));
            main.addView(percent, gap);
            LayoutParams top = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            top.topMargin = style.dp(10);
            addView(main, top);
            status = style.text("", 15, WorkspaceStyle.INK, true);
            addView(status, top);
            details = style.text("", 13, WorkspaceStyle.MUTED, false);
            LayoutParams small = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            small.topMargin = style.dp(4);
            addView(details, small);
        }

        private static String duration(int minutes) {
            return minutes >= 60 ? L.f("{0} sa {1} dk", String.valueOf(minutes / 60), String.valueOf(minutes % 60))
                    : L.f("{0} dk", String.valueOf(minutes));
        }

        @Override public void update(Widgets.Snapshot snapshot) {
            JSONObject b = snapshot.online() && snapshot.data != null ? snapshot.data.optJSONObject("battery") : null;
            aside.setText(snapshot.online() ? snapshot.computerName : snapshot.state);
            if (b == null || !b.optBoolean("present")) {
                cell.set(-1, false);
                percent.setText("—");
                status.setText(L.t(b == null ? "Pil bilgisi yok" : "Bu Mac pil kullanmıyor"));
                details.setText("");
                return;
            }
            int level = b.optInt("percent");
            boolean charging = b.optBoolean("charging"), external = b.optBoolean("external");
            cell.set(level, charging);
            percent.setText(L.f("%{0}", String.valueOf(level)));
            if (charging) {
                int full = b.optInt("minutesToFull", -1);
                status.setText(full > 0 ? L.f("Şarj oluyor · {0} sonra dolu", duration(full)) : L.t("Şarj oluyor"));
            } else if (external) {
                status.setText(L.t(b.optBoolean("full") || level >= 99 ? "Dolu · prize takılı" : "Prize takılı, şarj beklemede"));
            } else {
                int left = b.optInt("minutesLeft", -1);
                status.setText(left > 0 ? L.f("Pilde · {0} kaldı", duration(left)) : L.t("Pilde · süre hesaplanıyor"));
            }
            StringBuilder line = new StringBuilder();
            if (b.has("watts") && !b.isNull("watts")) {
                line.append(L.f(charging ? "{0} W giriyor" : "{0} W harcıyor", String.format(L.locale(), "%.1f", b.optDouble("watts"))));
            }
            if (b.has("adapterWatts") && !b.isNull("adapterWatts") && external) {
                line.append(line.length() > 0 ? " · " : "").append(L.f("{0} W adaptör", String.valueOf(b.optInt("adapterWatts"))));
            }
            if (b.has("cycles")) {
                line.append(line.length() > 0 ? "\n" : "").append(L.f("{0} / {1} döngü", String.valueOf(b.optInt("cycles")),
                        String.valueOf(b.optInt("designCycles", 1000))));
            }
            if (b.has("capacity")) {
                line.append(" · ").append(L.f("Sağlık %{0}", String.valueOf(b.optInt("capacity"))));
                String condition = b.optString("condition");
                if (!condition.isEmpty() && !"Normal".equalsIgnoreCase(condition)) line.append(" (").append(condition).append(")");
            }
            details.setText(line.toString());
        }

        /** Battery outline filled to the level, green, amber below 20 %, red below 10 %, with a bolt when charging. */
        final class Cell extends View {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF box = new RectF();
            private int level = -1;
            private boolean charging;
            private final TouchStrip.Glyph bolt;

            Cell(Context context) {
                super(context);
                bolt = new TouchStrip.Glyph(context, "bolt");
            }

            void set(int value, boolean charge) {
                level = value;
                charging = charge;
                invalidate();
            }

            @Override protected void onDraw(Canvas canvas) {
                float stroke = style.dp(2), nub = style.dp(5), r = style.dp(9);
                box.set(stroke, stroke, getWidth() - nub - stroke, getHeight() - stroke);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(stroke);
                paint.setColor(0x80ffffff);
                canvas.drawRoundRect(box, r, r, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawRoundRect(getWidth() - nub, getHeight() * 0.33f, getWidth(), getHeight() * 0.67f, stroke, stroke, paint);
                if (level < 0) return;
                float inset = style.dp(4);
                RectF fill = new RectF(box.left + inset, box.top + inset,
                        box.left + inset + (box.width() - inset * 2) * Math.max(0.04f, level / 100f), box.bottom - inset);
                paint.setColor(charging ? WorkspaceStyle.LIME : level < 10 ? WorkspaceStyle.RED : level < 20 ? 0xfffbbf24
                        : WorkspaceStyle.LIME);
                canvas.drawRoundRect(fill, r - inset, r - inset, paint);
                if (charging) {
                    bolt.setColor(0xff101317);
                    bolt.layout(0, 0, (int) box.height(), (int) box.height());
                    canvas.save();
                    canvas.translate(box.centerX() - box.height() / 2, box.top);
                    bolt.draw(canvas);
                    canvas.restore();
                }
            }
        }
    }
}
