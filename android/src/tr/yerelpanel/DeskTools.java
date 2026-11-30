package tr.yerelpanel;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class DeskTools extends LinearLayout {
    private static final int INK = Color.rgb(237, 240, 247);
    private static final int MUTED = Color.rgb(174, 186, 205);
    private static final int ACCENT = Color.rgb(245, 200, 120);
    private static final int SURFACE = Color.rgb(25, 31, 41);
    private static final int BORDER = Color.rgb(48, 59, 74);
    private final SharedPreferences storage;
    private final Handler timer = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::refreshClock;
    private final ArrayList<Task> tasks = new ArrayList<>();
    private final LinearLayout taskList;
    private final TextView phase;
    private final TextView clock;
    private final ProgressBar progress;
    private final TextView taskStatus;
    private final Button toggle;
    private FocusSession session;
    private boolean active;

    private static final class Task {
        final String label;
        boolean done;
        Task(String label, boolean done) { this.label = label; this.done = done; }
    }

    DeskTools(Context context) {
        super(context);
        setOrientation(VERTICAL);
        storage = context.getSharedPreferences("desk-tools", Context.MODE_PRIVATE);
        boolean isRest = storage.getBoolean("rest", false);
        session = new FocusSession(isRest, storage.getLong("deadline", 0),
                storage.getLong("paused", isRest ? FocusSession.REST : FocusSession.FOCUS));
        loadTasks();

        TextView title = label("Masa araçları", 22, INK);
        title.setTypeface(null, Typeface.BOLD);
        addView(title);

        boolean wide = getResources().getConfiguration().screenWidthDp >= 780;
        LinearLayout body = new LinearLayout(context);
        body.setOrientation(wide ? HORIZONTAL : VERTICAL);
        addView(body);
        LinearLayout left = new LinearLayout(context);
        left.setOrientation(VERTICAL);
        LinearLayout right = new LinearLayout(context);
        right.setOrientation(VERTICAL);
        if (wide) {
            body.addView(left, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
            LayoutParams other = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
            other.setMarginStart(dp(10));
            body.addView(right, other);
        } else {
            body.addView(left);
            body.addView(right);
        }
        LinearLayout focus = card(left, "Pomodoro");
        phase = label("", 14, MUTED);
        clock = label("", 42, INK);
        clock.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        focus.addView(phase);
        focus.addView(clock);
        progress = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgressTintList(ColorStateList.valueOf(ACCENT));
        progress.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        focus.addView(progress, new LayoutParams(LayoutParams.MATCH_PARENT, dp(4)));
        LinearLayout actions = new LinearLayout(context);
        focus.addView(actions);
        toggle = action("");
        toggle.setOnClickListener(view -> {
            session = session.toggle(System.currentTimeMillis());
            saveSession();
        });
        toggle.setTextColor(Color.rgb(34, 27, 14));
        toggle.setBackgroundTintList(ColorStateList.valueOf(ACCENT));
        actions.addView(toggle, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        Button reset = action("Sıfırla");
        reset.setOnClickListener(view -> {
            session = FocusSession.fresh(session.rest);
            saveSession();
        });
        actions.addView(reset, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        Button mode = action("Odak / mola");
        mode.setOnClickListener(view -> {
            session = FocusSession.fresh(!session.rest);
            saveSession();
        });
        actions.addView(mode, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));

        LinearLayout notes = card(right, "Not defteri");
        EditText note = input("Bir not yaz", 8000, false);
        note.setMinLines(wide ? 8 : 3);
        note.setGravity(Gravity.TOP | Gravity.START);
        note.setText(storage.getString("note", ""));
        note.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence value, int start, int before, int count) {
                storage.edit().putString("note", value.toString()).apply();
            }
            @Override public void afterTextChanged(Editable text) {}
        });
        notes.addView(note);

        LinearLayout checklist = card(left, "Kontrol listesi");
        taskStatus = label("", 14, MUTED);
        checklist.addView(taskStatus);
        taskList = new LinearLayout(context);
        taskList.setOrientation(VERTICAL);
        checklist.addView(taskList);
        LinearLayout entry = new LinearLayout(context);
        EditText task = input("Yeni madde", 120, true);
        task.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        entry.addView(task, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        Button add = action("Ekle");
        entry.addView(add);
        checklist.addView(entry);
        add.setOnClickListener(view -> addTask(task));
        task.setOnEditorActionListener((view, action, event) -> {
            if (action != android.view.inputmethod.EditorInfo.IME_ACTION_DONE) return false;
            addTask(task);
            return true;
        });

        renderTasks();
        refreshClock();
    }

    void setActive(boolean active) {
        this.active = active;
        refreshClock();
    }

    private void refreshClock() {
        timer.removeCallbacks(tick);
        long remaining = session.remaining(System.currentTimeMillis());
        long seconds = (remaining + 999) / 1000;
        clock.setText(String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60));
        progress.setProgress((int) (100 - remaining * 100 / session.duration()));
        boolean complete = remaining == 0;
        phase.setText((session.rest ? "Mola" : "Odak") + (complete ? " tamamlandı" : ""));
        toggle.setText(complete ? (session.rest ? "Odağa geç" : "Molaya geç")
                : session.deadline != 0 ? "Duraklat" : remaining < session.duration() ? "Sürdür" : "Başlat");
        if (active && session.deadline != 0 && !complete) timer.postDelayed(tick, (remaining - 1) % 1000 + 1);
    }

    private void saveSession() {
        storage.edit().putBoolean("rest", session.rest).putLong("deadline", session.deadline)
                .putLong("paused", session.paused).apply();
        refreshClock();
    }

    private void loadTasks() {
        try {
            JSONArray items = new JSONArray(storage.getString("tasks", "[]"));
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.optJSONObject(i);
                if (item != null && !item.optString("label").isEmpty()) {
                    tasks.add(new Task(item.optString("label"), item.optBoolean("done")));
                }
            }
        } catch (JSONException ignored) {}
    }

    private void saveTasks() {
        JSONArray items = new JSONArray();
        for (Task task : tasks) {
            JSONObject item = new JSONObject();
            try { item.put("label", task.label).put("done", task.done); }
            catch (JSONException ignored) { continue; }
            items.put(item);
        }
        storage.edit().putString("tasks", items.toString()).apply();
    }

    private void addTask(EditText entry) {
        String value = entry.getText().toString().trim();
        if (value.isEmpty()) return;
        if (tasks.size() >= 50) {
            entry.setError("Liste en fazla 50 madde içerebilir.");
            return;
        }
        tasks.add(new Task(value, false));
        entry.setText("");
        saveTasks();
        renderTasks();
    }

    private void renderTasks() {
        taskList.removeAllViews();
        updateTaskStatus();
        for (Task task : tasks) {
            LinearLayout row = new LinearLayout(getContext());
            row.setGravity(Gravity.CENTER_VERTICAL);
            CheckBox check = new CheckBox(getContext());
            check.setText(task.label);
            check.setTextColor(INK);
            check.setButtonTintList(ColorStateList.valueOf(ACCENT));
            check.setChecked(task.done);
            styleTask(check, task.done);
            check.setOnCheckedChangeListener((view, checked) -> {
                task.done = checked;
                styleTask(check, checked);
                saveTasks();
                updateTaskStatus();
            });
            row.addView(check, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
            Button remove = action("Sil");
            remove.setContentDescription(task.label + " maddesini sil");
            remove.setOnClickListener(view -> {
                tasks.remove(task);
                saveTasks();
                renderTasks();
            });
            row.addView(remove);
            taskList.addView(row);
        }
    }

    private void updateTaskStatus() {
        int done = 0;
        for (Task task : tasks) if (task.done) done++;
        taskStatus.setText(tasks.isEmpty() ? "Henüz madde yok" : done + " / " + tasks.size() + " tamamlandı");
    }

    private void styleTask(CheckBox check, boolean checked) {
        int flags = check.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG;
        check.setPaintFlags(checked ? flags | Paint.STRIKE_THRU_TEXT_FLAG : flags);
    }

    private LinearLayout card(LinearLayout parent, String name) {
        LinearLayout block = new LinearLayout(getContext());
        block.setOrientation(VERTICAL);
        block.setPadding(dp(16), dp(12), dp(16), dp(12));
        GradientDrawable background = new GradientDrawable();
        background.setColor(SURFACE);
        background.setCornerRadius(dp(14));
        background.setStroke(dp(1), BORDER);
        block.setBackground(background);
        LayoutParams placement = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        placement.topMargin = dp(8);
        parent.addView(block, placement);
        TextView heading = label(name, 18, ACCENT);
        heading.setTypeface(null, Typeface.BOLD);
        block.addView(heading);
        return block;
    }

    private TextView label(String value, int size, int color) {
        TextView view = new TextView(getContext());
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private EditText input(String hint, int limit, boolean oneLine) {
        EditText view = new EditText(getContext());
        view.setHint(hint);
        view.setHintTextColor(MUTED);
        view.setTextColor(INK);
        view.setSingleLine(oneLine);
        view.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | (oneLine ? 0 : InputType.TYPE_TEXT_FLAG_MULTI_LINE));
        view.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
        return view;
    }

    private Button action(String value) {
        Button button = new Button(getContext());
        button.setText(value);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setAllCaps(false);
        button.setTextColor(INK);
        button.setBackgroundTintList(ColorStateList.valueOf(Color.rgb(41, 52, 73)));
        return button;
    }

    private int dp(int size) { return Math.round(size * getResources().getDisplayMetrics().density); }
}
