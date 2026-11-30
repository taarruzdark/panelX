package tr.yerelpanel;

import android.app.AlertDialog;
import android.content.Context;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class LayoutEditor extends LinearLayout {
    private final WorkspaceStyle style;
    private final ArrayList<DashboardLayout> screens;
    private final Supplier<DashboardLayout> active;
    private final Consumer<DashboardLayout> select;
    private final Runnable changed;

    LayoutEditor(Context context, WorkspaceStyle style, ArrayList<DashboardLayout> screens,
                 Supplier<DashboardLayout> active, Consumer<DashboardLayout> select, Runnable changed) {
        super(context);
        this.style = style;
        this.screens = screens;
        this.active = active;
        this.select = select;
        this.changed = changed;
        setOrientation(VERTICAL);
    }

    void render() {
        removeAllViews();
        DashboardLayout screen = active.get();
        LinearLayout header = style.card("Panel ekranları");
        TextView current = style.text(screen.name, 20, WorkspaceStyle.ACCENT, true);
        header.addView(current);
        LinearLayout actions = line(header);
        add(actions, "Ekran seç", this::showPicker);
        Button newScreen = add(actions, "Yeni ekran", () -> nameDialog(null));
        newScreen.setEnabled(screens.size() < DashboardLayout.MAX_SCREENS);
        LinearLayout edit = line(header);
        add(edit, "Adını değiştir", () -> nameDialog(screen));
        Button delete = add(edit, "Ekranı sil", () -> new AlertDialog.Builder(getContext())
                .setTitle("Ekranı sil?")
                .setMessage(screen.name)
                .setNegativeButton("Vazgeç", null)
                .setPositiveButton("Sil", (dialog, which) -> {
                    screens.remove(screen);
                    select.accept(screens.get(0));
                }).show());
        delete.setEnabled(screens.size() > 1);
        addBlock(header);

        LinearLayout arrangement = style.card("Kart düzeni");
        TextView guidance = style.text("Yukarı ve aşağı düğmeleri panel sırasını değiştirir. Yarım genişlik geniş ekranda uygulanır.",
                14, WorkspaceStyle.MUTED, false);
        arrangement.addView(guidance);
        for (int i = 0; i < screen.tiles.size(); i++) {
            DashboardLayout.Tile tile = screen.tiles.get(i);
            int index = i;
            LinearLayout module = style.card(tile.module.title);
            LinearLayout order = line(module);
            Button up = add(order, "↑ Yukarı", () -> mutate(() -> screen.move(index, -1)));
            Button down = add(order, "↓ Aşağı", () -> mutate(() -> screen.move(index, 1)));
            up.setContentDescription(tile.module.title + " kartını yukarı taşı");
            down.setContentDescription(tile.module.title + " kartını aşağı taşı");
            up.setEnabled(index > 0);
            down.setEnabled(index + 1 < screen.tiles.size());
            Button visibility = add(order, tile.shown ? "Görünür" : "Gizli",
                    () -> mutate(() -> tile.shown = !tile.shown));
            visibility.setContentDescription(tile.module.title + (tile.shown ? " kartını gizle" : " kartını göster"));
            LinearLayout sizing = line(module);
            Button width = add(sizing, tile.wide ? "Tam genişlik" : "Yarım genişlik",
                    () -> mutate(() -> tile.wide = !tile.wide));
            Button height = add(sizing, tile.heightLabel(), () -> mutate(() -> tile.height = (tile.height + 1) % 3));
            width.setContentDescription(tile.module.title + " genişliği: " + width.getText());
            height.setContentDescription(tile.module.title + " yüksekliği: " + height.getText());
            LayoutParams params = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.topMargin = style.dp(10);
            arrangement.addView(module, params);
        }
        addBlock(arrangement);
    }

    void showPicker() {
        String[] names = new String[screens.size()];
        int current = 0;
        for (int i = 0; i < names.length; i++) {
            DashboardLayout item = screens.get(i);
            names[i] = item.name;
            if (item == active.get()) current = i;
        }
        new AlertDialog.Builder(getContext()).setTitle("Panel ekranı")
                .setSingleChoiceItems(names, current, (dialog, index) -> {
                    dialog.dismiss();
                    select.accept(screens.get(index));
                }).setNegativeButton("Kapat", null).show();
    }

    private void nameDialog(DashboardLayout existing) {
        EditText input = style.input("Ekran adı");
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(32)});
        if (existing != null) input.setText(existing.name);
        LinearLayout inset = style.column();
        inset.setPadding(style.dp(24), style.dp(8), style.dp(24), 0);
        inset.addView(input);
        AlertDialog dialog = new AlertDialog.Builder(getContext())
                .setTitle(existing == null ? "Yeni panel ekranı" : "Ekran adını değiştir")
                .setView(inset).setNegativeButton("Vazgeç", null).setPositiveButton("Kaydet", null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) {
                input.setError("Ekran adı gerekli.");
                return;
            }
            if (existing == null) {
                DashboardLayout created = DashboardLayout.empty(name);
                screens.add(created);
                select.accept(created);
            } else {
                existing.name = name;
                changed.run();
            }
            dialog.dismiss();
        }));
        dialog.show();
    }

    private LinearLayout line(LinearLayout parent) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(HORIZONTAL);
        LayoutParams margin = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        margin.topMargin = style.dp(6);
        parent.addView(row, margin);
        return row;
    }

    private Button add(LinearLayout row, String text, Runnable action) {
        Button button = style.button(text, false);
        LayoutParams params = new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        if (row.getChildCount() > 0) params.setMarginStart(style.dp(6));
        row.addView(button, params);
        button.setOnClickListener(view -> action.run());
        return button;
    }

    private void mutate(Runnable action) {
        action.run();
        changed.run();
    }

    private void addBlock(LinearLayout card) {
        LayoutParams params = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = style.dp(12);
        addView(card, params);
    }
}
