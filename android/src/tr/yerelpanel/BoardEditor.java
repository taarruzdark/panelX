package tr.yerelpanel;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/** Pages and widget placement: pick a page, drag widgets to move them and drag a corner to resize. */
final class BoardEditor extends LinearLayout {
    private final WorkspaceStyle style;
    private final ArrayList<Board> boards;
    private final Runnable changed;
    private final LinearLayout tabs, selection;
    private final GridCanvas canvas;
    private Board board;
    private Board.Widget selected;

    BoardEditor(Context context, WorkspaceStyle style, ArrayList<Board> boards, Runnable changed) {
        super(context);
        this.style = style;
        this.boards = boards;
        this.changed = changed;
        setOrientation(VERTICAL);
        board = boards.get(0);

        HorizontalScrollView tabStrip = new HorizontalScrollView(context);
        tabStrip.setHorizontalScrollBarEnabled(false);
        tabs = new LinearLayout(context);
        tabStrip.addView(tabs);
        addView(tabStrip);

        LinearLayout pageActions = new LinearLayout(context);
        pageActions.setGravity(Gravity.CENTER_VERTICAL);
        action(pageActions, "Yeniden adlandır", () -> nameDialog(board));
        action(pageActions, "← Öne al", () -> movePage(-1));
        action(pageActions, "Sona al →", () -> movePage(1));
        action(pageActions, "Şablon uygula", this::templateDialog);
        action(pageActions, "Sayfayı sil", this::deletePage);
        HorizontalScrollView actionStrip = new HorizontalScrollView(context);
        actionStrip.setHorizontalScrollBarEnabled(false);
        actionStrip.addView(pageActions);
        add(actionStrip, 12);

        canvas = new GridCanvas(context);
        add(canvas, 14);
        TextView hint = style.text("Bir widget’ı sürükleyerek taşı, sağ alt köşesinden çekerek boyutlandır. "
                + "Widget’lar üst üste binemez. Değişiklikler hemen kaydedilir.", 14, WorkspaceStyle.MUTED, false);
        add(hint, 8);

        selection = new LinearLayout(context);
        selection.setGravity(Gravity.CENTER_VERTICAL);
        add(selection, 10);

        TextView catalogTitle = style.text("Widget ekle", 22, WorkspaceStyle.INK, true);
        add(catalogTitle, 26);
        Map<String, ArrayList<Board.Kind>> groups = new LinkedHashMap<>();
        for (Board.Kind kind : Board.Kind.values()) {
            if (!groups.containsKey(kind.category)) groups.put(kind.category, new ArrayList<>());
            groups.get(kind.category).add(kind);
        }
        for (Map.Entry<String, ArrayList<Board.Kind>> group : groups.entrySet()) {
            add(style.caption(group.getKey(), WorkspaceStyle.MUTED), 16);
            FlowRow row = new FlowRow(context, style.dp(8));
            for (Board.Kind kind : group.getValue()) {
                Button chip = style.pill("+  " + L.t(kind.title), false);
                chip.setContentDescription(L.f("{0} ekle. {1}", L.t(kind.title), L.t(kind.summary)));
                chip.setOnClickListener(v -> addWidget(kind));
                row.addView(chip, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(44)));
            }
            add(row, 8);
        }
        render();
    }

    private void add(View view, int top) {
        LayoutParams p = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = style.dp(top);
        addView(view, p);
    }

    private Button action(LinearLayout row, String text, Runnable run) {
        Button button = style.pill(text, false);
        button.setSingleLine(true);
        button.setOnClickListener(v -> run.run());
        LayoutParams p = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(44));
        if (row.getChildCount() > 0) p.setMarginStart(style.dp(8));
        row.addView(button, p);
        return button;
    }

    void render() {
        if (!boards.contains(board)) board = boards.get(0);
        if (selected != null && !board.widgets.contains(selected)) selected = null;
        tabs.removeAllViews();
        for (Board page : boards) {
            Button tab = style.pill(page.name, page == board);
            tab.setSingleLine(true);
            tab.setMaxWidth(style.dp(220));
            tab.setEllipsize(android.text.TextUtils.TruncateAt.END);
            tab.setSelected(page == board);
            tab.setOnClickListener(v -> {
                board = page;
                selected = null;
                render();
            });
            LayoutParams p = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(44));
            if (tabs.getChildCount() > 0) p.setMarginStart(style.dp(8));
            tabs.addView(tab, p);
        }
        if (boards.size() < Board.MAX_PAGES) {
            Button create = style.pill("+  Yeni sayfa", false);
            create.setTextColor(WorkspaceStyle.ACCENT);
            create.setOnClickListener(v -> nameDialog(null));
            LayoutParams p = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(44));
            p.setMarginStart(style.dp(8));
            tabs.addView(create, p);
        }
        selection.removeAllViews();
        if (selected == null) {
            selection.addView(style.text(board.widgets.isEmpty() ? "Bu sayfa boş. Aşağıdan widget ekle."
                    : "Ayarlarını görmek için bir widget’a dokun.", 15, WorkspaceStyle.MUTED, false));
        } else {
            TextView name = style.text(L.f("{0}   {1} × {2}   ·   sütun {3}, satır {4}", L.t(selected.kind.title),
                    selected.width, selected.height, selected.column + 1, selected.row + 1), 16, WorkspaceStyle.INK, true);
            selection.addView(name, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            if (WidgetOptions.configurable(selected.kind)) {
                Button settings = style.pill("Ayarlar", false);
                Board.Widget target = selected;
                settings.setOnClickListener(v -> WidgetOptions.configure(getContext(), style, target, this::commit));
                LayoutParams p = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(44));
                p.setMarginEnd(style.dp(8));
                selection.addView(settings, p);
            }
            Button remove = style.pill("Kaldır", false);
            remove.setTextColor(WorkspaceStyle.RED);
            remove.setOnClickListener(v -> {
                board.widgets.remove(selected);
                selected = null;
                commit();
            });
            selection.addView(remove, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(44)));
        }
        canvas.invalidate();
        canvas.setContentDescription(L.f("{0} sayfası, {1} widget", L.t(board.name), board.widgets.size()));
    }

    private void commit() {
        changed.run();
        render();
    }

    private void addWidget(Board.Kind kind) {
        Board.Widget widget = board.add(kind);
        if (widget == null) {
            new AlertDialog.Builder(getContext()).setTitle(L.t("Sayfada yer yok"))
                    .setMessage(L.f("{0} için en az {1} × {2} boş alan gerekli. Bir widget’ı küçült veya kaldır.",
                            L.t(kind.title), kind.minWidth, kind.minHeight))
                    .setPositiveButton(L.t("Tamam"), null).show();
            return;
        }
        selected = widget;
        commit();
        canvas.announceForAccessibility(L.f("{0} eklendi", L.t(kind.title)));
    }

    private void movePage(int offset) {
        int from = boards.indexOf(board), to = from + offset;
        if (to < 0 || to >= boards.size()) return;
        java.util.Collections.swap(boards, from, to);
        commit();
    }

    private void deletePage() {
        if (boards.size() < 2) {
            new AlertDialog.Builder(getContext()).setMessage(L.t("En az bir sayfa kalmalı.")).setPositiveButton(L.t("Tamam"), null).show();
            return;
        }
        new AlertDialog.Builder(getContext()).setTitle(L.t("Sayfayı sil?")).setMessage(board.name)
                .setNegativeButton(L.t("Vazgeç"), null)
                .setPositiveButton(L.t("Sil"), (d, w) -> {
                    boards.remove(board);
                    board = boards.get(0);
                    selected = null;
                    commit();
                }).show();
    }

    private void templateDialog() {
        new AlertDialog.Builder(getContext()).setTitle(L.t("Şablon uygula"))
                .setItems(translated(Board.TEMPLATES), (dialog, index) -> new AlertDialog.Builder(getContext())
                        .setTitle(L.f("{0} uygulansın mı?", L.t(Board.TEMPLATES[index])))
                        .setMessage(L.f("“{0}” sayfasındaki widget’lar şablonla değiştirilir.", L.t(board.name)))
                        .setNegativeButton(L.t("Vazgeç"), null)
                        .setPositiveButton(L.t("Uygula"), (d, w) -> {
                            board.widgets.clear();
                            board.widgets.addAll(Board.template(index, board.name).widgets);
                            selected = null;
                            commit();
                        }).show())
                .setNegativeButton(L.t("Kapat"), null).show();
    }

    private void nameDialog(Board existing) {
        EditText input = style.input("Sayfa adı");
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(32)});
        if (existing != null) input.setText(existing.name);
        LinearLayout inset = style.column();
        inset.setPadding(style.dp(24), style.dp(8), style.dp(24), 0);
        inset.addView(input);
        int[] template = {existing == null ? Board.EMPTY_TEMPLATE : -1};
        if (existing == null) {
            TextView label = style.text("Başlangıç", 14, WorkspaceStyle.MUTED, false);
            label.setPadding(0, style.dp(14), 0, style.dp(4));
            inset.addView(label);
            FlowRow choices = new FlowRow(getContext(), style.dp(6));
            Button[] buttons = new Button[Board.TEMPLATES.length];
            for (int i = 0; i < buttons.length; i++) {
                int index = i;
                buttons[i] = style.pill(Board.TEMPLATES[i], i == template[0]);
                buttons[i].setOnClickListener(v -> {
                    template[0] = index;
                    for (int k = 0; k < buttons.length; k++) {
                        Button b = buttons[k];
                        Button fresh = style.pill(Board.TEMPLATES[k], k == index);
                        b.setBackground(fresh.getBackground());
                        b.setTextColor(fresh.getTextColors());
                    }
                });
                choices.addView(buttons[i], new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(40)));
            }
            inset.addView(choices);
        }
        AlertDialog dialog = new AlertDialog.Builder(getContext())
                .setTitle(L.t(existing == null ? "Yeni sayfa" : "Sayfa adı"))
                .setView(inset).setNegativeButton(L.t("Vazgeç"), null).setPositiveButton(L.t("Kaydet"), null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) {
                input.setError(L.t("Sayfa adı gerekli."));
                return;
            }
            if (existing == null) {
                Board created = Board.template(template[0], name);
                boards.add(created);
                board = created;
                selected = null;
            } else {
                existing.name = name;
            }
            dialog.dismiss();
            commit();
        }));
        dialog.show();
    }

    private static String[] translated(String[] values) {
        String[] out = new String[values.length];
        for (int i = 0; i < values.length; i++) out[i] = L.t(values[i]);
        return out;
    }

    static int color(Board.Kind kind) {
        switch (kind.category) {
            case Board.TIME: return WorkspaceStyle.LIME;
            case Board.COMPUTER: return WorkspaceStyle.TEAL;
            case Board.PERSONAL: return WorkspaceStyle.ACCENT;
            case Board.AI: return WorkspaceStyle.PINK;
            default: return WorkspaceStyle.SKY;
        }
    }

    /** Scaled-down 12 × 6 tablet frame that edits placement by touch. */
    final class GridCanvas extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final float handle;
        private Board.Widget dragging;
        private boolean resizing;
        private float downX, downY;
        private int startColumn, startRow, startWidth, startHeight;
        private boolean moved;

        GridCanvas(Context context) {
            super(context);
            handle = style.dp(34);
            setFocusable(true);
        }

        /** Keeps the tablet's proportions but never taller than half the screen, so the page still scrolls. */
        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec);
            int limit = Math.round(getResources().getDisplayMetrics().heightPixels * 0.5f);
            setMeasuredDimension(width, Math.min(Math.round(width * 0.52f), limit));
        }

        private float frameWidth() { return Math.min(getWidth(), getHeight() / 0.52f); }
        private float left() { return (getWidth() - frameWidth()) / 2f + inset(); }
        private float inset() { return style.dp(12); }
        private float cellW() { return (frameWidth() - inset() * 2) / Board.COLUMNS; }
        private float cellH() { return (getHeight() - inset() * 2) / Board.ROWS; }

        private void bounds(Board.Widget w) {
            float g = style.dp(3);
            rect.set(left() + w.column * cellW() + g, inset() + w.row * cellH() + g,
                    left() + (w.column + w.width) * cellW() - g, inset() + (w.row + w.height) * cellH() - g);
        }

        @Override protected void onDraw(Canvas canvas) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xff05060a);
            rect.set(left() - inset(), 0, left() - inset() + frameWidth(), getHeight());
            canvas.drawRoundRect(rect, style.dp(20), style.dp(20), paint);
            paint.setColor(0x14ffffff);
            for (int c = 0; c <= Board.COLUMNS; c++) {
                for (int r = 0; r <= Board.ROWS; r++) {
                    canvas.drawCircle(left() + c * cellW(), inset() + r * cellH(), style.dp(2), paint);
                }
            }
            for (Board.Widget w : board.widgets) {
                int color = color(w.kind);
                bounds(w);
                boolean active = w == selected;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(WorkspaceStyle.blend(0xff161a22, color, active ? 0.22f : 0.1f));
                float radius = style.dp(12);
                canvas.drawRoundRect(rect, radius, radius, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(style.dp(active ? 2 : 1));
                paint.setColor(active ? WorkspaceStyle.ACCENT : Charts.alpha(color, 90));
                canvas.drawRoundRect(rect, radius, radius, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(active ? WorkspaceStyle.ACCENT : Charts.alpha(color, 160));
                Path corner = new Path();
                float s = style.dp(14);
                corner.moveTo(rect.right - style.dp(4), rect.bottom - s - style.dp(4));
                corner.lineTo(rect.right - style.dp(4), rect.bottom - style.dp(4));
                corner.lineTo(rect.right - s - style.dp(4), rect.bottom - style.dp(4));
                corner.close();
                canvas.drawPath(corner, paint);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setColor(WorkspaceStyle.INK);
                paint.setTypeface(Charts.MEDIUM);
                float size = Math.min(style.dp(15), rect.width() / 7f);
                paint.setTextSize(size);
                String full = L.t(w.kind.title), title = full;
                int keep = title.length();
                while (keep > 1 && paint.measureText(title) > rect.width() - style.dp(10)) {
                    title = full.substring(0, --keep) + "…";
                }
                canvas.drawText(title, rect.centerX(), rect.centerY(), paint);
                paint.setTypeface(android.graphics.Typeface.DEFAULT);
                paint.setTextSize(size * 0.8f);
                paint.setColor(WorkspaceStyle.MUTED);
                canvas.drawText(w.width + " × " + w.height, rect.centerX(), rect.centerY() + size * 1.3f, paint);
            }
        }

        private Board.Widget at(float x, float y) {
            for (int i = board.widgets.size() - 1; i >= 0; i--) {
                Board.Widget w = board.widgets.get(i);
                bounds(w);
                if (rect.contains(x, y)) return w;
            }
            return null;
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = event.getX();
                    downY = event.getY();
                    moved = false;
                    dragging = at(downX, downY);
                    if (dragging == null) {
                        selected = null;
                        render();
                        return true;
                    }
                    bounds(dragging);
                    resizing = downX > rect.right - handle && downY > rect.bottom - handle;
                    startColumn = dragging.column;
                    startRow = dragging.row;
                    startWidth = dragging.width;
                    startHeight = dragging.height;
                    getParent().requestDisallowInterceptTouchEvent(true);
                    selected = dragging;
                    render();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (dragging == null) return true;
                    int dc = Math.round((event.getX() - downX) / cellW());
                    int dr = Math.round((event.getY() - downY) / cellH());
                    if (resizing) {
                        int w = Math.max(dragging.kind.minWidth, startWidth + dc);
                        int h = Math.max(dragging.kind.minHeight, startHeight + dr);
                        if ((w != dragging.width || h != dragging.height) && board.fits(dragging, dragging.column, dragging.row, w, h)) {
                            dragging.width = w;
                            dragging.height = h;
                            moved = true;
                            render();
                        }
                    } else {
                        int c = startColumn + dc, r = startRow + dr;
                        if ((c != dragging.column || r != dragging.row) && board.fits(dragging, c, r, dragging.width, dragging.height)) {
                            dragging.column = c;
                            dragging.row = r;
                            moved = true;
                            render();
                        }
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (dragging != null && moved) {
                        changed.run();
                        announceForAccessibility(L.t(dragging.kind.title) + ", " + dragging.width + " × " + dragging.height);
                    }
                    dragging = null;
                    getParent().requestDisallowInterceptTouchEvent(false);
                    if (event.getActionMasked() == MotionEvent.ACTION_UP) performClick();
                    return true;
            }
            return super.onTouchEvent(event);
        }

        @Override public boolean performClick() { return super.performClick(); }
    }
}
