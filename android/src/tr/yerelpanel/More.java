package tr.yerelpanel;

import android.animation.ValueAnimator;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.BatteryManager;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONObject;

/** Second batch of widgets: more time tools on the tablet and local readings from the computer. */
final class More {
    private More() {}

    static View create(Context context, WorkspaceStyle style, Widgets.Host host, Board.Widget widget) {
        switch (widget.kind) {
            case WORLD: return world(context, style, widget);
            case COUNTDOWN: return countdown(context, style, widget);
            case TIMER: return timer(context, style, widget.id);
            case WORD_CLOCK: return Widgets.framed(style, new WordClock(context), WorkspaceStyle.ACCENT);
            case CALENDAR: return Widgets.framed(style, new Month(context), WorkspaceStyle.TEAL);
            case BREATHE: return Widgets.framed(style, new Breathe(context), WorkspaceStyle.SKY);
            case TABLET_BATTERY: return tabletBattery(context, style);
            case PROCESSES: return processes(context, style);
            case VOLUME: return volume(context, style, host);
            case DISKS: return disks(context, style);
            case DOCKER: return docker(context, style);
            default: return devices(context, style);
        }
    }

    private static LinearLayout.LayoutParams fill() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
    }

    private static JSONObject extras(Widgets.Snapshot s) {
        return s.data == null ? null : s.data.optJSONObject("extras");
    }

    /** Wraps a tile so it receives snapshots like the other live widgets. */
    private static final class LiveHolder extends LinearLayout implements Widgets.Live {
        private final Widgets.Live target;
        LiveHolder(View child, Widgets.Live target) {
            super(child.getContext());
            this.target = target;
            setOrientation(VERTICAL);
            addView(child, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        @Override public void update(Widgets.Snapshot snapshot) { target.update(snapshot); }
    }

    // ---- time ----------------------------------------------------------------------------------

    private static View world(Context context, WorkspaceStyle style, Board.Widget widget) {
        Widgets.Tile tile = new Widgets.Tile(style, "Dünya saatleri", WorkspaceStyle.SKY);
        LinearLayout list = style.column();
        tile.body.addView(list, fill());
        JSONArray zones = WidgetOptions.zones(widget);
        ArrayList<TextView[]> rows = new ArrayList<>();
        for (int i = 0; i < zones.length(); i++) {
            LinearLayout row = new LinearLayout(context);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout names = style.column();
            TextView city = style.text(WidgetOptions.cityName(zones.optString(i)), 17, WorkspaceStyle.INK, true);
            city.setSingleLine(true);
            names.addView(city);
            TextView offset = style.text("", 13, WorkspaceStyle.MUTED, false);
            names.addView(offset);
            row.addView(names, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            TextView time = style.text("", 30, WorkspaceStyle.INK, false);
            time.setTypeface(Charts.LIGHT);
            row.addView(time);
            list.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
            rows.add(new TextView[]{offset, time});
        }
        Personal.everySecond(tile, () -> {
            long now = System.currentTimeMillis();
            Calendar here = Calendar.getInstance();
            int localOffset = TimeZone.getDefault().getOffset(now);
            for (int i = 0; i < rows.size(); i++) {
                TimeZone zone = TimeZone.getTimeZone(zones.optString(i));
                Calendar there = Calendar.getInstance(zone);
                int hour = there.get(Calendar.HOUR_OF_DAY);
                rows.get(i)[1].setText(String.format(Locale.ROOT, "%02d:%02d", hour, there.get(Calendar.MINUTE)));
                rows.get(i)[1].setTextColor(hour >= 7 && hour < 20 ? WorkspaceStyle.INK : WorkspaceStyle.MUTED);
                int difference = (zone.getOffset(now) - localOffset) / 60000;
                String shift = difference == 0 ? L.t("Burada") : L.f("{0} sa", (difference > 0 ? "+" : "−")
                        + Math.abs(difference) / 60
                        + (Math.abs(difference) % 60 == 0 ? "" : ":" + String.format(Locale.ROOT, "%02d", Math.abs(difference) % 60)));
                int dayShift = there.get(Calendar.DAY_OF_YEAR) - here.get(Calendar.DAY_OF_YEAR);
                if (dayShift != 0 && Math.abs(dayShift) < 2) shift += " · " + L.t(dayShift > 0 ? "yarın" : "dün");
                rows.get(i)[0].setText((hour >= 7 && hour < 20 ? "☀  " : "☾  ") + shift);
            }
        });
        return tile;
    }

    private static View countdown(Context context, WorkspaceStyle style, Board.Widget widget) {
        Widgets.Tile tile = new Widgets.Tile(style, widget.options.optString("title", L.t("Yılbaşı")), WorkspaceStyle.ORANGE);
        TextView days = style.text("", 64, WorkspaceStyle.INK, false);
        days.setTypeface(Charts.LIGHT);
        days.setGravity(Gravity.CENTER_VERTICAL);
        days.setMaxLines(1);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            days.setAutoSizeTextTypeUniformWithConfiguration(20, 110, 2, android.util.TypedValue.COMPLEX_UNIT_SP);
        }
        tile.body.addView(days, fill());
        TextView rest = style.text("", 16, WorkspaceStyle.MUTED, false);
        tile.body.addView(rest);
        long target = widget.options.optLong("target", WidgetOptions.defaultTarget());
        tile.aside.setText(java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM, L.locale()).format(new java.util.Date(target)));
        Personal.everySecond(tile, () -> {
            long left = (target - System.currentTimeMillis()) / 1000;
            if (left <= 0) {
                days.setText(L.t("Geldi"));
                rest.setText("");
                return;
            }
            long d = left / 86400;
            SpannableStringBuilder text = new SpannableStringBuilder(String.valueOf(d));
            int unit = text.length();
            text.append(" ").append(L.t("gün"));
            text.setSpan(new android.text.style.RelativeSizeSpan(0.45f), unit, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            text.setSpan(new ForegroundColorSpan(WorkspaceStyle.MUTED), unit, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            days.setText(text);
            rest.setText(L.f("{0} sa {1} dk {2} sn", left / 3600 % 24, String.format(Locale.ROOT, "%02d", left / 60 % 60),
                    String.format(Locale.ROOT, "%02d", left % 60)));
        });
        return tile;
    }

    private static View timer(Context context, WorkspaceStyle style, String id) {
        SharedPreferences store = Personal.storage(context);
        String deadlineKey = "timer:" + id, lengthKey = "timerLength:" + id;
        Widgets.Tile tile = new Widgets.Tile(style, "Zamanlayıcı", WorkspaceStyle.LIME);
        TextView clock = style.text("00:00", 48, WorkspaceStyle.INK, false);
        clock.setTypeface(Charts.LIGHT);
        clock.setGravity(Gravity.CENTER);
        clock.setMaxLines(1);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            clock.setAutoSizeTextTypeUniformWithConfiguration(18, 88, 2, android.util.TypedValue.COMPLEX_UNIT_SP);
        }
        tile.body.addView(clock, fill());
        FlowRow presets = new FlowRow(context, style.dp(6));
        tile.body.addView(presets);
        int[] minutes = {1, 3, 5, 10, 15, 30};
        boolean[] ringing = {false};
        for (int m : minutes) {
            Button preset = style.pill(L.f("{0} dk", m), false);
            preset.setOnClickListener(v -> {
                store.edit().putLong(deadlineKey, System.currentTimeMillis() + m * 60000L).putLong(lengthKey, m * 60000L).apply();
                ringing[0] = false;
            });
            presets.addView(preset, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(40)));
        }
        Button stop = style.pill("Durdur", true);
        stop.setOnClickListener(v -> store.edit().remove(deadlineKey).apply());
        presets.addView(stop, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(40)));
        Personal.everySecond(tile, () -> {
            long deadline = store.getLong(deadlineKey, 0);
            stop.setVisibility(deadline == 0 ? View.GONE : View.VISIBLE);
            if (deadline == 0) {
                clock.setText("00:00");
                clock.setTextColor(WorkspaceStyle.MUTED);
                tile.aside.setText("");
                return;
            }
            long left = Math.max(0, (deadline - System.currentTimeMillis() + 999) / 1000);
            clock.setText(String.format(Locale.ROOT, "%02d:%02d", left / 60, left % 60));
            clock.setTextColor(left == 0 ? WorkspaceStyle.LIME : WorkspaceStyle.INK);
            tile.aside.setText(left == 0 ? L.t("Süre doldu") : L.f("{0} dk", store.getLong(lengthKey, 0) / 60000));
            if (left == 0 && !ringing[0]) {
                ringing[0] = true;
                try {
                    android.media.Ringtone tone = android.media.RingtoneManager.getRingtone(context,
                            android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM));
                    if (tone != null) {
                        tone.play();
                        tile.postDelayed(tone::stop, 6000);
                    }
                } catch (RuntimeException silent) {
                    // No alarm sound available; the green time still shows it finished.
                }
                clock.animate().alpha(0.3f).setDuration(300).withEndAction(() -> clock.animate().alpha(1f).setDuration(300).start()).start();
            }
        });
        return tile;
    }

    /** Turkish word clock, rounded to five minutes: "SAAT ÜÇÜ ÇEYREK GEÇİYOR". */
    static final class WordClock extends View {
        private static final String[] BARE = {"ON İKİ", "BİR", "İKİ", "ÜÇ", "DÖRT", "BEŞ", "ALTI", "YEDİ", "SEKİZ",
                "DOKUZ", "ON", "ON BİR", "ON İKİ"};
        private static final String[] ACCUSATIVE = {"ON İKİYİ", "BİRİ", "İKİYİ", "ÜÇÜ", "DÖRDÜ", "BEŞİ", "ALTIYI",
                "YEDİYİ", "SEKİZİ", "DOKUZU", "ONU", "ON BİRİ", "ON İKİYİ"};
        private static final String[] DATIVE = {"ON İKİYE", "BİRE", "İKİYE", "ÜÇE", "DÖRDE", "BEŞE", "ALTIYA",
                "YEDİYE", "SEKİZE", "DOKUZA", "ONA", "ON BİRE", "ON İKİYE"};
        private static final String[] PAST = {"", "BEŞ", "ON", "ÇEYREK", "YİRMİ", "YİRMİ BEŞ"};
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Runnable tick = this::invalidate;

        WordClock(Context context) { super(context); }

        private static final String[] EN = {"TWELVE", "ONE", "TWO", "THREE", "FOUR", "FIVE", "SIX", "SEVEN", "EIGHT",
                "NINE", "TEN", "ELEVEN", "TWELVE"};
        private static final String[] EN_MIN = {"", "FIVE", "TEN", "QUARTER", "TWENTY", "TWENTY-FIVE"};
        private static final String[] DE = {"ZWÖLF", "EINS", "ZWEI", "DREI", "VIER", "FÜNF", "SECHS", "SIEBEN", "ACHT",
                "NEUN", "ZEHN", "ELF", "ZWÖLF"};
        private static final String[] DE_MIN = {"", "FÜNF", "ZEHN", "VIERTEL", "ZWANZIG", "FÜNF VOR HALB"};
        private static final String[] FR = {"DOUZE", "UNE", "DEUX", "TROIS", "QUATRE", "CINQ", "SIX", "SEPT", "HUIT",
                "NEUF", "DIX", "ONZE", "DOUZE"};
        private static final String[] FR_MIN = {"", "CINQ", "DIX", "ET QUART", "VINGT", "VINGT-CINQ"};
        private static final String[] ES = {"DOCE", "UNA", "DOS", "TRES", "CUATRO", "CINCO", "SEIS", "SIETE", "OCHO",
                "NUEVE", "DIEZ", "ONCE", "DOCE"};
        private static final String[] ES_MIN = {"", "CINCO", "DIEZ", "CUARTO", "VEINTE", "VEINTICINCO"};

        /** The phrase for the app language, rounded to five minutes, as lines. */
        static String[] phrase(int hour24, int minute) {
            int rounded = Math.round(minute / 5f) * 5;
            int hour = hour24 % 12;
            if (rounded == 60) {
                rounded = 0;
                hour = (hour + 1) % 12;
            }
            int next = (hour + 1) % 12;
            boolean past = rounded <= 30;
            int step = past ? rounded / 5 : (60 - rounded) / 5;
            switch (L.code()) {
                case "en":
                    if (rounded == 0) return new String[]{"IT IS", EN[hour], "O’CLOCK"};
                    if (rounded == 30) return new String[]{"IT IS", "HALF PAST", EN[hour]};
                    return new String[]{"IT IS", EN_MIN[step] + (past ? " PAST" : " TO"), past ? EN[hour] : EN[next]};
                case "de":
                    if (rounded == 0) return new String[]{"ES IST", hour == 1 ? "EIN" : DE[hour], "UHR"};
                    if (rounded == 30) return new String[]{"ES IST", "HALB", DE[next]};
                    if (rounded == 25) return new String[]{"ES IST", "FÜNF VOR HALB", DE[next]};
                    if (rounded == 35) return new String[]{"ES IST", "FÜNF NACH HALB", DE[next]};
                    return new String[]{"ES IST", DE_MIN[step] + (past ? " NACH" : " VOR"), past ? DE[hour] : DE[next]};
                case "fr": {
                    int shown = past ? hour : next;
                    String hours = FR[shown] + (shown == 1 ? " HEURE" : " HEURES");
                    if (rounded == 0) return new String[]{"IL EST", hours};
                    if (rounded == 30) return new String[]{"IL EST", hours, "ET DEMIE"};
                    if (!past && step == 3) return new String[]{"IL EST", hours, "MOINS LE QUART"};
                    return new String[]{"IL EST", hours, (past ? "" : "MOINS ") + FR_MIN[step]};
                }
                case "es": {
                    int shown = past ? hour : next;
                    String start = shown == 1 ? "ES LA" : "SON LAS";
                    if (rounded == 0) return new String[]{start, ES[shown], "EN PUNTO"};
                    if (rounded == 30) return new String[]{start, ES[shown], "Y MEDIA"};
                    return new String[]{start, ES[shown], (past ? "Y " : "MENOS ") + ES_MIN[step]};
                }
                default:
                    return turkish(hour24, minute);
            }
        }

        static String[] turkish(int hour24, int minute) {
            int rounded = Math.round(minute / 5f) * 5;
            int hour = hour24 % 12;
            if (rounded == 60) {
                rounded = 0;
                hour = (hour + 1) % 12;
            }
            int next = (hour + 1) % 12;
            if (rounded == 0) return new String[]{"SAAT", "TAM", BARE[hour]};
            if (rounded == 30) return new String[]{"SAAT", BARE[hour], "BUÇUK"};
            if (rounded < 30) return new String[]{"SAAT", ACCUSATIVE[hour], PAST[rounded / 5], "GEÇİYOR"};
            return new String[]{"SAAT", DATIVE[next], PAST[(60 - rounded) / 5], "VAR"};
        }

        @Override protected void onDraw(Canvas canvas) {
            Calendar now = Calendar.getInstance();
            String[] words = phrase(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE));
            float w = getWidth(), h = getHeight();
            paint.setTypeface(Charts.LIGHT);
            paint.setTextAlign(Paint.Align.LEFT);
            float size = h / (words.length * 1.25f);
            paint.setTextSize(size);
            float widest = 0;
            for (String word : words) widest = Math.max(widest, paint.measureText(word));
            if (widest > w * 0.9f) {
                size *= w * 0.9f / widest;
                paint.setTextSize(size);
            }
            float y = (h - words.length * size * 1.15f) / 2 + size;
            for (int i = 0; i < words.length; i++) {
                boolean key = i > 0 && !java.util.Arrays.asList("GEÇİYOR", "VAR", "TAM", "UHR", "O’CLOCK", "EN PUNTO")
                        .contains(words[i]);
                paint.setColor(i == 0 ? WorkspaceStyle.MUTED : key ? WorkspaceStyle.INK : WorkspaceStyle.ACCENT);
                canvas.drawText(words[i], w * 0.05f, y, paint);
                y += size * 1.15f;
            }
            setContentDescription(String.join(" ", words).toLowerCase(L.locale()));
            if (isAttachedToWindow()) postDelayed(tick, 60000 - now.get(Calendar.SECOND) * 1000 - now.get(Calendar.MILLISECOND));
        }

        @Override protected void onDetachedFromWindow() {
            removeCallbacks(tick);
            super.onDetachedFromWindow();
        }
    }

    /** This month, Monday first, today circled. */
    static final class Month extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Runnable tick = this::invalidate;

        Month(Context context) { super(context); }

        @Override protected void onDraw(Canvas canvas) {
            Calendar now = Calendar.getInstance();
            float w = getWidth(), h = getHeight();
            float pad = w * 0.03f;
            float header = h * 0.14f;
            paint.setTextAlign(Paint.Align.LEFT);
            paint.setTypeface(Charts.MEDIUM);
            paint.setColor(WorkspaceStyle.INK);
            paint.setTextSize(header * 0.6f);
            String title = new java.text.SimpleDateFormat("LLLL yyyy", L.locale()).format(now.getTime());
            canvas.drawText(title.substring(0, 1).toUpperCase(L.locale()) + title.substring(1), pad, header * 0.7f, paint);
            String[] week = new java.text.DateFormatSymbols(L.locale()).getShortWeekdays();
            String[] days = new String[7];
            for (int i = 0; i < 7; i++) {
                String day = week[i == 6 ? Calendar.SUNDAY : Calendar.MONDAY + i];
                days[i] = day.length() > 2 ? day.substring(0, 2) : day;
            }
            float cell = (w - pad * 2) / 7f;
            Calendar first = (Calendar) now.clone();
            first.set(Calendar.DAY_OF_MONTH, 1);
            int lead = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7;
            int total = now.getActualMaximum(Calendar.DAY_OF_MONTH);
            int rows = (lead + total + 6) / 7;
            float row = (h - header * 1.6f) / (rows + 0.2f);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Charts.BOLD);
            paint.setTextSize(Math.min(row, cell) * 0.32f);
            paint.setColor(WorkspaceStyle.MUTED);
            for (int i = 0; i < 7; i++) canvas.drawText(days[i], pad + cell * (i + 0.5f), header * 1.4f, paint);
            paint.setTypeface(android.graphics.Typeface.DEFAULT);
            float text = Math.min(row, cell) * 0.42f;
            paint.setTextSize(text);
            for (int day = 1; day <= total; day++) {
                int index = lead + day - 1;
                float cx = pad + cell * (index % 7 + 0.5f), cy = header * 1.6f + row * (index / 7 + 0.5f);
                boolean today = day == now.get(Calendar.DAY_OF_MONTH);
                if (today) {
                    paint.setColor(WorkspaceStyle.ACCENT);
                    canvas.drawCircle(cx, cy, Math.min(row, cell) * 0.4f, paint);
                }
                paint.setColor(today ? WorkspaceStyle.CANVAS : index % 7 >= 5 ? WorkspaceStyle.MUTED : WorkspaceStyle.INK);
                canvas.drawText(String.valueOf(day), cx, cy + text * 0.35f, paint);
            }
            setContentDescription(L.f("{0}, bugün {1}", title, now.get(Calendar.DAY_OF_MONTH)));
            Calendar midnight = (Calendar) now.clone();
            midnight.add(Calendar.DAY_OF_MONTH, 1);
            midnight.set(Calendar.HOUR_OF_DAY, 0);
            midnight.set(Calendar.MINUTE, 0);
            midnight.set(Calendar.SECOND, 1);
            if (isAttachedToWindow()) postDelayed(tick, Math.min(3600000, midnight.getTimeInMillis() - now.getTimeInMillis()));
        }

        @Override protected void onDetachedFromWindow() {
            removeCallbacks(tick);
            super.onDetachedFromWindow();
        }
    }

    /** Box breathing guide: a circle grows, holds, shrinks and holds, four seconds each. Tap to start. */
    static final class Breathe extends View {
        private static final String[] PHASES = {"Nefes al", "Tut", "Nefes ver", "Tut"};
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private ValueAnimator animator;
        private float progress;

        Breathe(Context context) {
            super(context);
            setClickable(true);
            setContentDescription(L.t("Nefes egzersizi. Başlatmak için dokun."));
            setOnClickListener(v -> toggle());
        }

        private void toggle() {
            if (animator != null) {
                animator.cancel();
                animator = null;
                invalidate();
                return;
            }
            animator = ValueAnimator.ofFloat(0, 4);
            animator.setDuration(16000);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new android.view.animation.LinearInterpolator());
            animator.addUpdateListener(a -> {
                progress = (float) a.getAnimatedValue();
                invalidate();
            });
            animator.start();
        }

        @Override protected void onDraw(Canvas canvas) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f, max = Math.min(cx, cy) * 0.82f;
            int phase = Math.min(3, (int) progress);
            float within = progress - phase;
            float eased = (float) (0.5 - Math.cos(Math.PI * within) / 2);
            float scale = animator == null ? 0.55f : phase == 0 ? 0.4f + 0.6f * eased : phase == 1 ? 1f
                    : phase == 2 ? 1f - 0.6f * eased : 0.4f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Charts.alpha(WorkspaceStyle.SKY, 40));
            canvas.drawCircle(cx, cy, max * scale, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(max * 0.03f);
            paint.setColor(WorkspaceStyle.SKY);
            canvas.drawCircle(cx, cy, max * scale, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(WorkspaceStyle.INK);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Charts.LIGHT);
            paint.setTextSize(max * 0.2f);
            String label = L.t(animator == null ? "Başla" : PHASES[phase]);
            canvas.drawText(label, cx, cy + max * 0.07f, paint);
            if (animator != null) {
                paint.setTextSize(max * 0.13f);
                paint.setColor(WorkspaceStyle.MUTED);
                canvas.drawText(String.valueOf(4 - (int) (within * 4)), cx, cy + max * 0.3f, paint);
            }
        }

        @Override protected void onDetachedFromWindow() {
            if (animator != null) animator.cancel();
            animator = null;
            super.onDetachedFromWindow();
        }
    }

    private static View tabletBattery(Context context, WorkspaceStyle style) {
        Charts.Gauge gauge = new Charts.Gauge(context, "Tablet", WorkspaceStyle.LIME);
        View frame = Widgets.framed(style, gauge, WorkspaceStyle.LIME);
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent intent) {
                int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                if (level < 0 || scale <= 0) return;
                int percent = Math.round(100f * level / scale);
                boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL;
                gauge.set(percent / 100f, String.valueOf(percent), "%",
                        L.t(status == BatteryManager.BATTERY_STATUS_FULL ? "Dolu" : charging ? "Şarj oluyor" : "Pilde"));
            }
        };
        frame.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {
                Intent sticky = context.registerReceiver(receiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                if (sticky != null) receiver.onReceive(context, sticky);
            }
            @Override public void onViewDetachedFromWindow(View v) {
                try { context.unregisterReceiver(receiver); } catch (IllegalArgumentException ignored) {}
            }
        });
        return frame;
    }

    // ---- computer ------------------------------------------------------------------------------

    private static View processes(Context context, WorkspaceStyle style) {
        Widgets.Tile tile = new Widgets.Tile(style, "Süreçler", WorkspaceStyle.ORANGE);
        LinearLayout list = style.column();
        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(list);
        tile.body.addView(scroll, fill());
        return new LiveHolder(tile, s -> {
            JSONObject extras = extras(s);
            JSONArray rows = extras == null ? null : extras.optJSONArray("processes");
            tile.aside.setText(s.online() ? L.t("İşlemci · bellek") : s.state);
            list.removeAllViews();
            if (rows == null) {
                list.addView(style.text(s.online() ? "Ölçülüyor…" : s.state, 15, WorkspaceStyle.MUTED, false));
                return;
            }
            double top = 1;
            for (int i = 0; i < rows.length(); i++) top = Math.max(top, rows.optJSONObject(i).optDouble("cpu"));
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.optJSONObject(i);
                LinearLayout line = new LinearLayout(context);
                line.setGravity(Gravity.CENTER_VERTICAL);
                line.setPadding(0, style.dp(5), 0, style.dp(5));
                TextView name = style.text(row.optString("name"), 15, WorkspaceStyle.INK, false);
                name.setSingleLine(true);
                name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                line.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                TextView cpu = style.text(String.format(L.locale(), "%.1f%%", row.optDouble("cpu")), 15,
                        WorkspaceStyle.ORANGE, true);
                cpu.setGravity(Gravity.END);
                line.addView(cpu, new LinearLayout.LayoutParams(style.dp(64), ViewGroup.LayoutParams.WRAP_CONTENT));
                TextView memory = style.text(Math.round(row.optLong("memory") / 1048576.0) + " MB", 14, WorkspaceStyle.MUTED, false);
                memory.setGravity(Gravity.END);
                line.addView(memory, new LinearLayout.LayoutParams(style.dp(80), ViewGroup.LayoutParams.WRAP_CONTENT));
                list.addView(line);
                View bar = new View(context);
                bar.setBackground(style.shape(Charts.alpha(WorkspaceStyle.ORANGE, 140), android.graphics.Color.TRANSPARENT, 99));
                LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, style.dp(3));
                size.width = 1;
                list.addView(bar, size);
                float share = (float) (row.optDouble("cpu") / top);
                bar.post(() -> {
                    ViewGroup.LayoutParams p = bar.getLayoutParams();
                    p.width = Math.max(style.dp(2), Math.round(list.getWidth() * share));
                    bar.setLayoutParams(p);
                });
            }
        });
    }

    private static View volume(Context context, WorkspaceStyle style, Widgets.Host host) {
        LinearLayout bar = new LinearLayout(context);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(style.tile(WorkspaceStyle.PINK));
        bar.setPadding(style.dp(14), style.dp(4), style.dp(14), style.dp(4));
        Button mute = Widgets.roundKey(style, R.drawable.ic_mute, "Mac sesini kapat veya aç", false);
        bar.addView(mute, new LinearLayout.LayoutParams(style.dp(44), style.dp(44)));
        SeekBar slider = new SeekBar(context);
        slider.setMax(100);
        slider.setProgressTintList(android.content.res.ColorStateList.valueOf(WorkspaceStyle.PINK));
        slider.setThumbTintList(android.content.res.ColorStateList.valueOf(0xfff3f5f9));
        slider.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0x40ffffff));
        slider.setContentDescription(L.t("Mac ses düzeyi"));
        LinearLayout.LayoutParams middle = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        middle.setMarginStart(style.dp(8));
        bar.addView(slider, middle);
        TextView value = style.text("—", 18, WorkspaceStyle.INK, true);
        value.setGravity(Gravity.END);
        bar.addView(value, new LinearLayout.LayoutParams(style.dp(56), ViewGroup.LayoutParams.WRAP_CONTENT));
        boolean[] dragging = {false};
        long[] lastSent = {0};
        mute.setOnClickListener(v -> host.audio("mute"));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (!fromUser) return;
                value.setText(progress + "%");
                long now = System.currentTimeMillis();
                if (now - lastSent[0] > 200) {
                    lastSent[0] = now;
                    host.volume(progress);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar s) {
                dragging[0] = true;
                s.getParent().requestDisallowInterceptTouchEvent(true);
            }
            @Override public void onStopTrackingTouch(SeekBar s) {
                dragging[0] = false;
                host.volume(s.getProgress());
            }
        });
        return new LiveHolder(bar, s -> {
            JSONObject extras = extras(s);
            JSONObject level = extras == null ? null : extras.optJSONObject("volume");
            slider.setEnabled(level != null);
            mute.setEnabled(level != null);
            if (level == null || dragging[0]) {
                if (level == null) value.setText("—");
                return;
            }
            boolean muted = level.optBoolean("muted");
            slider.setProgress(level.optInt("level"));
            value.setText(muted ? L.t("Kapalı") : level.optInt("level") + "%");
            value.setTextColor(muted ? WorkspaceStyle.MUTED : WorkspaceStyle.INK);
            mute.setAlpha(muted ? 1f : 0.6f);
        });
    }

    private static View disks(Context context, WorkspaceStyle style) {
        Widgets.Tile tile = new Widgets.Tile(style, "Diskler", WorkspaceStyle.VIOLET);
        Charts.Bars bars = new Charts.Bars(context);
        tile.body.addView(bars, fill());
        return new LiveHolder(tile, s -> {
            JSONObject extras = extras(s);
            JSONArray volumes = extras == null ? null : extras.optJSONArray("volumes");
            int count = volumes == null ? 0 : volumes.length();
            String[] labels = new String[count], values = new String[count];
            float[] fractions = new float[count];
            for (int i = 0; i < count; i++) {
                JSONObject v = volumes.optJSONObject(i);
                labels[i] = v.optString("name");
                double used = v.optLong("used") / 1e9, total = v.optLong("total") / 1e9;
                values[i] = String.format(L.locale(), "%.0f / %.0f GB", used, total);
                fractions[i] = total > 0 ? (float) (used / total) : 0;
            }
            bars.set(labels, values, fractions, new int[]{WorkspaceStyle.VIOLET, WorkspaceStyle.TEAL, WorkspaceStyle.LIME,
                    WorkspaceStyle.ORANGE, WorkspaceStyle.BLUE, WorkspaceStyle.PINK});
            tile.aside.setText(count == 0 ? s.state : s.computerName);
        });
    }

    private static View docker(Context context, WorkspaceStyle style) {
        Widgets.Tile tile = new Widgets.Tile(style, "Konteynerler", WorkspaceStyle.BLUE);
        LinearLayout list = style.column();
        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(list);
        tile.body.addView(scroll, fill());
        String[] shown = {null};
        return new LiveHolder(tile, s -> {
            JSONObject extras = extras(s);
            JSONObject docker = extras == null ? null : extras.optJSONObject("docker");
            String signature = String.valueOf(docker) + s.state;
            if (signature.equals(shown[0])) return;
            shown[0] = signature;
            list.removeAllViews();
            if (docker == null) {
                list.addView(style.text(extras == null ? s.state : "Bu bilgisayarda Docker bulunamadı.", 15,
                        WorkspaceStyle.MUTED, false));
                tile.aside.setText("");
                return;
            }
            if (!docker.optBoolean("running")) {
                list.addView(style.text("Docker çalışmıyor.", 15, WorkspaceStyle.MUTED, false));
                tile.aside.setText("");
                return;
            }
            JSONArray containers = docker.optJSONArray("containers");
            int up = 0;
            for (int i = 0; containers != null && i < containers.length(); i++) {
                JSONObject c = containers.optJSONObject(i);
                boolean running = "running".equals(c.optString("state"));
                if (running) up++;
                LinearLayout row = new LinearLayout(context);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, style.dp(6), 0, style.dp(6));
                View dot = new View(context);
                android.graphics.drawable.GradientDrawable circle = new android.graphics.drawable.GradientDrawable();
                circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
                circle.setColor(running ? WorkspaceStyle.LIME : 0x55ffffff);
                dot.setBackground(circle);
                row.addView(dot, new LinearLayout.LayoutParams(style.dp(9), style.dp(9)));
                LinearLayout text = style.column();
                text.setPadding(style.dp(12), 0, 0, 0);
                TextView name = style.text(c.optString("name"), 16, WorkspaceStyle.INK, true);
                name.setSingleLine(true);
                name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                text.addView(name);
                TextView detail = style.text(c.optString("status") + " · " + c.optString("image"), 13, WorkspaceStyle.MUTED, false);
                detail.setSingleLine(true);
                detail.setEllipsize(android.text.TextUtils.TruncateAt.END);
                text.addView(detail);
                row.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                list.addView(row);
            }
            if (containers == null || containers.length() == 0) {
                list.addView(style.text("Konteyner yok.", 15, WorkspaceStyle.MUTED, false));
            }
            tile.aside.setText(L.f("{0} çalışıyor", up));
        });
    }

    private static View devices(Context context, WorkspaceStyle style) {
        Widgets.Tile tile = new Widgets.Tile(style, "Cihaz pilleri", WorkspaceStyle.LIME);
        Charts.Bars bars = new Charts.Bars(context);
        tile.body.addView(bars, fill());
        TextView empty = style.text("", 15, WorkspaceStyle.MUTED, false);
        tile.body.addView(empty);
        return new LiveHolder(tile, s -> {
            JSONObject extras = extras(s);
            JSONArray devices = extras == null ? null : extras.optJSONArray("devices");
            int count = devices == null ? 0 : devices.length();
            String[] labels = new String[count], values = new String[count];
            float[] fractions = new float[count];
            int[] colors = new int[Math.max(1, count)];
            for (int i = 0; i < count; i++) {
                JSONObject d = devices.optJSONObject(i);
                int percent = d.optInt("percent");
                labels[i] = d.optString("name");
                values[i] = percent + "%";
                fractions[i] = percent / 100f;
                colors[i] = percent <= 15 ? WorkspaceStyle.RED : percent <= 35 ? WorkspaceStyle.ORANGE : WorkspaceStyle.LIME;
            }
            bars.set(labels, values, fractions, colors);
            bars.setVisibility(count == 0 ? View.GONE : View.VISIBLE);
            empty.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
            empty.setText(devices == null ? (extras == null ? s.state : L.t("Okunuyor…")) : L.t("Pil bilgisi veren bağlı cihaz yok."));
        });
    }
}
