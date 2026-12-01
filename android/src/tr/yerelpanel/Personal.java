package tr.yerelpanel;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Paint;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Calendar;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Time and personal widgets that work without a computer. Data stays on the tablet. */
final class Personal {
    private Personal() {}

    /** Same store the earlier Desk screen used, so notes, tasks and timers carry over. */
    static SharedPreferences storage(Context context) {
        return context.getSharedPreferences("desk-tools", Context.MODE_PRIVATE);
    }

    static View create(Context context, WorkspaceStyle style, Widgets.Host host, Board.Widget widget) {
        switch (widget.kind) {
            case PROGRESS: return progress(context, style);
            case POMODORO: return pomodoro(context, style);
            case STOPWATCH: return stopwatch(context, style);
            case NOTE: return note(context, style);
            case CHECKLIST: return new Checklist(context, style);
            case COUNTER: return counter(context, style, widget.id);
            case TITLE: return title(context, style, host);
            default:
                TextView unknown = style.text(widget.kind.title, 16, WorkspaceStyle.MUTED, false);
                return Widgets.framed(style, unknown, 0);
        }
    }

    /** Repeats an action every second while the view is on screen. */
    static void everySecond(View view, Runnable action) {
        Runnable[] loop = new Runnable[1];
        loop[0] = () -> {
            action.run();
            if (view.isAttachedToWindow()) view.postDelayed(loop[0], 1000 - System.currentTimeMillis() % 1000);
        };
        view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { loop[0].run(); }
            @Override public void onViewDetachedFromWindow(View v) { v.removeCallbacks(loop[0]); }
        });
        action.run();
    }

    private static TextView bigNumber(WorkspaceStyle style, String value) {
        TextView view = style.text(value, 52, WorkspaceStyle.INK, false);
        view.setTypeface(Charts.LIGHT);
        view.setMaxLines(1);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            view.setAutoSizeTextTypeUniformWithConfiguration(18, 96, 2, android.util.TypedValue.COMPLEX_UNIT_SP);
        }
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    private static LinearLayout.LayoutParams fill() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
    }

    private static LinearLayout pills(Context context) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private static Button addPill(WorkspaceStyle style, LinearLayout row, String text, boolean filled) {
        Button pill = style.pill(text, filled);
        pill.setMaxLines(1);  // not setSingleLine: horizontal scrolling would switch auto-sizing off
        pill.setPadding(style.dp(8), 0, style.dp(8), 0);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            // Narrow tiles at large system font sizes shrink the label instead of clipping it.
            pill.setAutoSizeTextTypeUniformWithConfiguration(8, 15, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, style.dp(44), 1);
        if (row.getChildCount() > 0) p.setMarginStart(style.dp(8));
        row.addView(pill, p);
        return pill;
    }

    private static View progress(Context context, WorkspaceStyle style) {
        Widgets.Tile tile = new Widgets.Tile(style, "Zaman ilerlemesi", WorkspaceStyle.LIME);
        Charts.Bars bars = new Charts.Bars(context);
        tile.body.addView(bars, fill());
        everySecond(bars, () -> {
            Calendar now = Calendar.getInstance();
            float day = (now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)) / 1440f;
            int weekday = (now.get(Calendar.DAY_OF_WEEK) + 5) % 7;
            float week = (weekday + day) / 7f;
            float month = (now.get(Calendar.DAY_OF_MONTH) - 1 + day) / now.getActualMaximum(Calendar.DAY_OF_MONTH);
            float year = (now.get(Calendar.DAY_OF_YEAR) - 1 + day) / now.getActualMaximum(Calendar.DAY_OF_YEAR);
            float[] f = {day, week, month, year};
            String[] values = new String[4];
            for (int i = 0; i < 4; i++) values[i] = Math.round(f[i] * 100) + "%";
            bars.set(new String[]{"Gün", "Hafta", "Ay", "Yıl"}, values, f,
                    new int[]{WorkspaceStyle.LIME, WorkspaceStyle.TEAL, WorkspaceStyle.VIOLET, WorkspaceStyle.ORANGE});
        });
        return tile;
    }

    private static View pomodoro(Context context, WorkspaceStyle style) {
        SharedPreferences store = storage(context);
        Widgets.Tile tile = new Widgets.Tile(style, "Pomodoro", WorkspaceStyle.RED);
        TextView clock = bigNumber(style, "25:00");
        tile.body.addView(clock, fill());
        android.widget.ProgressBar bar = new android.widget.ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        bar.setProgressTintList(ColorStateList.valueOf(WorkspaceStyle.RED));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(0x33ffffff));
        bar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        tile.body.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, style.dp(6)));
        LinearLayout row = pills(context);
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        gap.topMargin = style.dp(10);
        tile.body.addView(row, gap);
        Button toggle = addPill(style, row, "Başlat", true);
        Button reset = addPill(style, row, "Sıfırla", false);
        Button mode = addPill(style, row, "Mola", false);
        Runnable[] render = new Runnable[1];
        java.util.function.Supplier<FocusSession> read = () -> {
            boolean rest = store.getBoolean("rest", false);
            return new FocusSession(rest, store.getLong("deadline", 0),
                    store.getLong("paused", rest ? FocusSession.REST : FocusSession.FOCUS));
        };
        java.util.function.Consumer<FocusSession> save = session -> {
            store.edit().putBoolean("rest", session.rest).putLong("deadline", session.deadline)
                    .putLong("paused", session.paused).apply();
            render[0].run();
        };
        render[0] = () -> {
            FocusSession session = read.get();
            long remaining = session.remaining(System.currentTimeMillis());
            long seconds = (remaining + 999) / 1000;
            clock.setText(String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60));
            bar.setProgress((int) (1000 - remaining * 1000 / session.duration()));
            boolean complete = remaining == 0;
            tile.aside.setText(L.t(session.rest ? (complete ? "Mola tamamlandı" : "Mola") : (complete ? "Odak tamamlandı" : "Odak")));
            toggle.setText(L.t(complete ? (session.rest ? "Odağa geç" : "Molaya geç")
                    : session.deadline != 0 ? "Duraklat" : remaining < session.duration() ? "Sürdür" : "Başlat"));
            mode.setText(L.t(session.rest ? "Odak" : "Mola"));
        };
        toggle.setOnClickListener(v -> save.accept(read.get().toggle(System.currentTimeMillis())));
        reset.setOnClickListener(v -> save.accept(FocusSession.fresh(read.get().rest)));
        mode.setOnClickListener(v -> save.accept(FocusSession.fresh(!read.get().rest)));
        everySecond(tile, render[0]);
        return tile;
    }

    private static View stopwatch(Context context, WorkspaceStyle style) {
        SharedPreferences store = storage(context);
        Widgets.Tile tile = new Widgets.Tile(style, "Kronometre", WorkspaceStyle.SKY);
        TextView time = bigNumber(style, "00:00");
        tile.body.addView(time, fill());
        LinearLayout row = pills(context);
        tile.body.addView(row);
        Button toggle = addPill(style, row, "Başlat", true);
        Button reset = addPill(style, row, "Sıfırla", false);
        // Wall-clock start so the stopwatch keeps running across restarts.
        Runnable render = () -> {
            long started = store.getLong("stopwatchStart", 0), kept = store.getLong("stopwatchKept", 0);
            long total = kept + (started == 0 ? 0 : System.currentTimeMillis() - started);
            long s = total / 1000;
            time.setText(s >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
                    : String.format(Locale.ROOT, "%02d:%02d", s / 60, s % 60));
            toggle.setText(L.t(started != 0 ? "Duraklat" : total > 0 ? "Sürdür" : "Başlat"));
        };
        toggle.setOnClickListener(v -> {
            long started = store.getLong("stopwatchStart", 0), kept = store.getLong("stopwatchKept", 0);
            if (started == 0) store.edit().putLong("stopwatchStart", System.currentTimeMillis()).apply();
            else store.edit().putLong("stopwatchStart", 0)
                    .putLong("stopwatchKept", kept + System.currentTimeMillis() - started).apply();
            render.run();
        });
        reset.setOnClickListener(v -> {
            store.edit().putLong("stopwatchStart", 0).putLong("stopwatchKept", 0).apply();
            render.run();
        });
        everySecond(tile, render);
        return tile;
    }

    private static View note(Context context, WorkspaceStyle style) {
        SharedPreferences store = storage(context);
        Widgets.Tile tile = new Widgets.Tile(style, "Not", WorkspaceStyle.ACCENT);
        EditText note = new EditText(context);
        note.setBackground(null);
        note.setPadding(0, 0, 0, 0);
        note.setTextColor(WorkspaceStyle.INK);
        note.setHintTextColor(WorkspaceStyle.MUTED);
        note.setHint(L.t("Bir not yaz…"));
        note.setTextSize(17);
        note.setGravity(Gravity.TOP | Gravity.START);
        note.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        note.setFilters(new InputFilter[]{new InputFilter.LengthFilter(8000)});
        note.setText(store.getString("note", ""));
        note.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                store.edit().putString("note", s.toString()).apply();
            }
            @Override public void afterTextChanged(Editable e) {}
        });
        // Other pages may hold the same note; reload when this page comes back on screen.
        note.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {
                String saved = store.getString("note", "");
                if (!saved.contentEquals(note.getText())) note.setText(saved);
            }
            @Override public void onViewDetachedFromWindow(View v) {}
        });
        tile.body.addView(note, fill());
        return tile;
    }

    private static View counter(Context context, WorkspaceStyle style, String id) {
        SharedPreferences store = storage(context);
        String key = "counter:" + id;
        Widgets.Tile tile = new Widgets.Tile(style, "Sayaç", WorkspaceStyle.PINK);
        TextView value = bigNumber(style, "0");
        value.setGravity(Gravity.CENTER);
        tile.body.addView(value, fill());
        LinearLayout row = pills(context);
        tile.body.addView(row);
        Button minus = addPill(style, row, "−", false);
        Button plus = addPill(style, row, "+", true);
        Runnable render = () -> {
            value.setText(String.valueOf(store.getInt(key, 0)));
            value.setContentDescription(L.t("Sayaç ") + store.getInt(key, 0));
        };
        minus.setContentDescription(L.t("Bir azalt"));
        plus.setContentDescription(L.t("Bir artır"));
        minus.setOnClickListener(v -> { store.edit().putInt(key, store.getInt(key, 0) - 1).apply(); render.run(); });
        plus.setOnClickListener(v -> { store.edit().putInt(key, store.getInt(key, 0) + 1).apply(); render.run(); });
        value.setOnLongClickListener(v -> { store.edit().putInt(key, 0).apply(); render.run(); return true; });
        render.run();
        return tile;
    }

    private static View title(Context context, WorkspaceStyle style, Widgets.Host host) {
        TextView title = style.text("", 40, WorkspaceStyle.INK, false);
        title.setTypeface(Charts.LIGHT);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setMaxLines(1);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            title.setAutoSizeTextTypeUniformWithConfiguration(16, 64, 2, android.util.TypedValue.COMPLEX_UNIT_SP);
        }
        title.setPadding(style.dp(8), 0, style.dp(8), 0);
        title.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { title.setText(L.t(host.pageName(title))); }
            @Override public void onViewDetachedFromWindow(View v) {}
        });
        return title;
    }

    /** Checklist with tasks shared across pages; checked items are struck through. */
    static final class Checklist extends LinearLayout {
        private final WorkspaceStyle style;
        private final SharedPreferences store;
        private final LinearLayout list;
        private final Widgets.Tile tile;

        Checklist(Context context, WorkspaceStyle style) {
            super(context);
            this.style = style;
            store = storage(context);
            setOrientation(VERTICAL);
            tile = new Widgets.Tile(style, "Kontrol listesi", WorkspaceStyle.TEAL);
            addView(tile, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            ScrollView scroll = new ScrollView(context);
            list = style.column();
            scroll.addView(list);
            tile.body.addView(scroll, fill());
            LinearLayout entry = new LinearLayout(context);
            entry.setGravity(Gravity.CENTER_VERTICAL);
            EditText input = style.input("Yeni madde");
            input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(120)});
            input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
            entry.addView(input, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            Button add = style.pill("+", true);
            add.setContentDescription(L.t("Madde ekle"));
            LayoutParams addSize = new LayoutParams(style.dp(48), style.dp(48));
            addSize.setMarginStart(style.dp(8));
            entry.addView(add, addSize);
            LayoutParams under = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            under.topMargin = style.dp(8);
            tile.body.addView(entry, under);
            add.setOnClickListener(v -> add(input));
            input.setOnEditorActionListener((v, action, event) -> {
                add(input);
                return true;
            });
            addOnAttachStateChangeListener(new OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View v) { render(); }
                @Override public void onViewDetachedFromWindow(View v) {}
            });
            render();
        }

        private JSONArray tasks() {
            try { return new JSONArray(store.getString("tasks", "[]")); }
            catch (JSONException corrupt) { return new JSONArray(); }
        }

        private void add(EditText input) {
            String value = input.getText().toString().trim();
            if (value.isEmpty()) return;
            JSONArray tasks = tasks();
            if (tasks.length() >= 50) {
                input.setError(L.t("Liste en fazla 50 madde içerebilir."));
                return;
            }
            try { tasks.put(new JSONObject().put("label", value).put("done", false)); }
            catch (JSONException impossible) { return; }
            store.edit().putString("tasks", tasks.toString()).apply();
            input.setText("");
            render();
        }

        private void render() {
            list.removeAllViews();
            JSONArray tasks = tasks();
            int done = 0;
            for (int i = 0; i < tasks.length(); i++) {
                JSONObject task = tasks.optJSONObject(i);
                if (task == null) continue;
                int index = i;
                if (task.optBoolean("done")) done++;
                LinearLayout row = new LinearLayout(getContext());
                row.setGravity(Gravity.CENTER_VERTICAL);
                CheckBox check = new CheckBox(getContext());
                check.setText(task.optString("label"));
                check.setTextColor(task.optBoolean("done") ? WorkspaceStyle.MUTED : WorkspaceStyle.INK);
                check.setTextSize(16);
                check.setButtonTintList(ColorStateList.valueOf(WorkspaceStyle.TEAL));
                check.setChecked(task.optBoolean("done"));
                int flags = check.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG;
                check.setPaintFlags(task.optBoolean("done") ? flags | Paint.STRIKE_THRU_TEXT_FLAG : flags);
                check.setOnCheckedChangeListener((v, checked) -> {
                    JSONArray current = tasks();
                    JSONObject item = current.optJSONObject(index);
                    if (item == null) return;
                    try { item.put("done", checked); } catch (JSONException ignored) {}
                    store.edit().putString("tasks", current.toString()).apply();
                    post(this::render);
                });
                row.addView(check, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                Button remove = new Button(getContext());
                remove.setText("×");
                remove.setTextSize(20);
                remove.setTextColor(WorkspaceStyle.MUTED);
                remove.setBackground(null);
                remove.setMinWidth(0);
                remove.setMinimumWidth(0);
                remove.setContentDescription(task.optString("label") + " maddesini sil");
                remove.setOnClickListener(v -> {
                    JSONArray current = tasks();
                    current.remove(index);
                    store.edit().putString("tasks", current.toString()).apply();
                    render();
                });
                row.addView(remove, new LayoutParams(style.dp(44), style.dp(44)));
                list.addView(row);
            }
            if (tasks.length() == 0) list.addView(style.text("Henüz madde yok.", 15, WorkspaceStyle.MUTED, false));
            tile.aside.setText(tasks.length() == 0 ? "" : done + " / " + tasks.length());
        }
    }
}
