package tr.yerelpanel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * A Touch Bar for the Mac: keys follow the app in front, slide in when it changes, and the control strip on the
 * right keeps volume at hand. Keys are names from the agent's allowlist, never raw keystrokes.
 */
final class TouchStrip extends LinearLayout implements Widgets.Live {
    interface Press { void press(String bundle, String key, Runnable done); }

    private final WorkspaceStyle style;
    private final Widgets.Host host;
    private final Press press;
    private final TextView app;
    private final LinearLayout keys, controls;
    private final HorizontalScrollView scroller;
    private String shownSignature = "", bundle = "";
    private boolean audioShown;

    TouchStrip(Context context, WorkspaceStyle style, Widgets.Host host, Press press) {
        super(context);
        this.style = style;
        this.host = host;
        this.press = press;
        setGravity(Gravity.CENTER_VERTICAL);
        setBackground(style.shape(0xff000000, 0x22ffffff, 18));
        setPadding(style.dp(10), style.dp(6), style.dp(10), style.dp(6));
        setClipToPadding(false);

        app = style.text("", 13, WorkspaceStyle.MUTED, true);
        app.setTypeface(Charts.BOLD);
        app.setLetterSpacing(0.08f);
        app.setSingleLine(true);
        app.setEllipsize(android.text.TextUtils.TruncateAt.END);
        app.setMaxWidth(style.dp(150));
        app.setPadding(style.dp(8), 0, style.dp(14), 0);
        addView(app);

        scroller = new HorizontalScrollView(context);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setFillViewport(false);
        keys = new LinearLayout(context);
        keys.setGravity(Gravity.CENTER_VERTICAL);
        scroller.addView(keys, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        addView(scroller, new LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));

        controls = new LinearLayout(context);
        controls.setGravity(Gravity.CENTER_VERTICAL);
        controls.setPadding(style.dp(10), 0, 0, 0);
        addView(controls, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private int keyHeight() {
        int h = getHeight() - getPaddingTop() - getPaddingBottom();
        return h <= 0 ? style.dp(56) : Math.min(h, style.dp(64));
    }

    @Override public void update(Widgets.Snapshot snapshot) {
        JSONObject bar = snapshot.data == null ? null : snapshot.data.optJSONObject("touchbar");
        boolean audio = snapshot.data != null && snapshot.data.optBoolean("desktopAudio");
        if (audio != audioShown || controls.getChildCount() == 0 && audio) {
            audioShown = audio;
            controls.removeAllViews();
            if (audio) {
                addKey(controls, "Ses −", "volume_down", true, () -> host.audio("quieter"), null);
                addKey(controls, "Ses +", "volume_up", true, () -> host.audio("louder"), null);
                addKey(controls, "Sessiz", "mute", true, () -> host.audio("mute"), null);
            }
        }
        String signature = bar == null ? "none|" + snapshot.state : bar.toString();
        if (signature.equals(shownSignature)) return;
        boolean animate = !shownSignature.isEmpty() && isShown();
        shownSignature = signature;
        Runnable rebuild = () -> render(snapshot, bar);
        if (!animate) {
            rebuild.run();
            return;
        }
        keys.animate().cancel();
        keys.animate().alpha(0f).translationX(-style.dp(24)).setDuration(120).withEndAction(() -> {
            rebuild.run();
            keys.setTranslationX(style.dp(36));
            keys.animate().alpha(1f).translationX(0).setDuration(220)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator(2f)).start();
        }).start();
    }

    private void render(Widgets.Snapshot snapshot, JSONObject bar) {
        keys.removeAllViews();
        scroller.scrollTo(0, 0);
        if (bar == null) {
            app.setText("");
            TextView note = style.text(snapshot.online() ? "Touch Bar için Mac ajanını güncelle." : snapshot.state,
                    15, WorkspaceStyle.MUTED, false);
            keys.addView(note);
            bundle = "";
            return;
        }
        JSONObject front = bar.optJSONObject("app");
        bundle = front == null ? "" : front.optString("bundle");
        String name = front == null ? "" : front.optString("name");
        app.setText((name.isEmpty() ? bar.optString("profile") : name).toUpperCase(L.locale()));
        app.setContentDescription(L.t("Öndeki uygulama: ") + name);
        JSONArray list = bar.optJSONArray("keys");
        String target = bundle;
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject entry = list.optJSONObject(i);
            if (entry == null) continue;
            String id = entry.optString("id");
            addKey(keys, entry.optString("title"), entry.optString("icon"), false, null,
                    done -> press.press(target, id, done));
        }
    }

    private interface Async { void run(Runnable done); }

    private void addKey(LinearLayout row, String title, String icon, boolean compact, Runnable action, Async async) {
        LinearLayout key = new LinearLayout(getContext());
        key.setGravity(Gravity.CENTER);
        key.setPadding(style.dp(compact ? 12 : 16), 0, style.dp(compact ? 12 : 18), 0);
        key.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x40ffffff), style.shape(0xff2a2a2e, 0, 9), null));
        Glyph glyph = new Glyph(getContext(), icon);
        key.addView(glyph, new LayoutParams(style.dp(20), style.dp(20)));
        if (!compact || !glyph.drawable()) {
            TextView label = style.text(title, 15, WorkspaceStyle.INK, false);
            label.setSingleLine(true);
            label.setPadding(glyph.drawable() ? style.dp(8) : 0, 0, 0, 0);
            key.addView(label);
        }
        if (!glyph.drawable()) glyph.setVisibility(GONE);
        key.setContentDescription(title);
        key.setClickable(true);
        key.setFocusable(true);
        key.setOnTouchListener((view, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(0.93f).scaleY(0.93f).setDuration(60).start();
            } else if (event.getActionMasked() == MotionEvent.ACTION_UP || event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).setDuration(140).start();
            }
            return false;
        });
        key.setOnClickListener(view -> {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            if (action != null) action.run();
            if (async != null) {
                view.setEnabled(false);
                view.setAlpha(0.6f);
                async.run(() -> {
                    view.setEnabled(true);
                    view.setAlpha(1f);
                });
            }
        });
        LayoutParams size = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, keyHeight());
        if (row.getChildCount() > 0) size.setMarginStart(style.dp(compact ? 6 : 8));
        row.addView(key, size);
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        if (h == oldH) return;
        post(() -> {
            for (LinearLayout row : new LinearLayout[]{keys, controls}) {
                for (int i = 0; i < row.getChildCount(); i++) {
                    View child = row.getChildAt(i);
                    if (child.getLayoutParams() instanceof LayoutParams && child.isClickable()) {
                        child.getLayoutParams().height = keyHeight();
                        child.requestLayout();
                    }
                }
            }
        });
    }

    /** Small line icons drawn with paths so the strip needs no image assets. */
    static final class Glyph extends View {
        private String name;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF oval = new RectF();

        Glyph(Context context, String name) {
            super(context);
            this.name = name;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(WorkspaceStyle.INK);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void setName(String value) {
            if (!value.equals(name)) { name = value; invalidate(); }
        }

        void setColor(int color) { paint.setColor(color); invalidate(); }

        boolean drawable() {
            switch (name) {
                case "back": case "forward": case "reload": case "search": case "find": case "plus": case "close":
                case "undo": case "play": case "previous": case "next": case "stop": case "up": case "return":
                case "trash": case "folder": case "eye": case "save": case "lock": case "copy": case "paste":
                case "grid": case "camera": case "sidebar": case "panel": case "volume_down": case "volume_up":
                case "mute": case "info": case "escape": case "command": case "switch": case "clear":
                case "pause": case "music": case "mic": case "mic_off": case "coffee": case "moon": case "display":
                case "bolt":
                    return true;
                default:
                    return false;
            }
        }

        @Override protected void onDraw(Canvas canvas) {
            float s = Math.min(getWidth(), getHeight()) / 24f;
            canvas.save();
            canvas.translate((getWidth() - 24 * s) / 2, (getHeight() - 24 * s) / 2);
            canvas.scale(s, s);
            paint.setStrokeWidth(2f);
            paint.setStyle(Paint.Style.STROKE);
            path.reset();
            switch (name) {
                case "back": line(15, 5, 8, 12); line(8, 12, 15, 19); break;
                case "forward": line(9, 5, 16, 12); line(16, 12, 9, 19); break;
                case "reload": arc(5, 5, 19, 19, -60, 300); line(18.5f, 4, 18.5f, 9); line(18.5f, 9, 13.5f, 9); break;
                case "search": case "find": circle(10.5f, 10.5f, 6); line(15, 15, 20, 20); break;
                case "plus": line(12, 5, 12, 19); line(5, 12, 19, 12); break;
                case "close": case "escape": line(6, 6, 18, 18); line(18, 6, 6, 18); break;
                case "undo": arc(6, 7, 20, 19, 180, 200); line(6, 13, 5, 7); line(6, 13, 11, 11.5f); break;
                case "play": fill(); path.moveTo(8, 5.5f); path.lineTo(18.5f, 12); path.lineTo(8, 18.5f); path.close(); break;
                case "pause": fill(); path.addRoundRect(6.5f, 5, 10, 19, 1.2f, 1.2f, Path.Direction.CW);
                    path.addRoundRect(14, 5, 17.5f, 19, 1.2f, 1.2f, Path.Direction.CW); break;
                case "mic": case "mic_off":
                    path.addRoundRect(9, 3, 15, 14, 3, 3, Path.Direction.CW);
                    arc(6, 6, 18, 17, 0, 180); line(12, 17, 12, 21); line(8.5f, 21, 15.5f, 21);
                    if ("mic_off".equals(name)) line(4, 4, 20, 20);
                    break;
                case "coffee": path.moveTo(5, 9); path.lineTo(17, 9); path.lineTo(16, 19); path.lineTo(6, 19); path.close();
                    arc(14.5f, 10.5f, 20.5f, 16, -90, 180); line(9, 3, 9, 6); line(12.5f, 3, 12.5f, 6); break;
                case "moon": arc(4, 4, 20, 20, 60, 260);
                    path.moveTo(16.2f, 5.4f); path.quadTo(9, 8, 12, 15); path.quadTo(14.5f, 19.5f, 19.5f, 16.3f); break;
                case "display": rect(3, 4, 21, 16); line(12, 16, 12, 20); line(8, 20, 16, 20); break;
                case "bolt": fill(); path.moveTo(13, 2); path.lineTo(5, 13.5f); path.lineTo(11, 13.5f); path.lineTo(10, 22);
                    path.lineTo(19, 9.5f); path.lineTo(13, 9.5f); path.close(); break;
                case "music": line(9, 17, 9, 6); line(9, 6, 19, 4); line(19, 4, 19, 15);
                    circle(6.5f, 17, 2.5f); circle(16.5f, 15, 2.5f); break;
                case "previous": fill(); path.moveTo(18, 6); path.lineTo(18, 18); path.lineTo(9.5f, 12); path.close();
                    path.addRoundRect(5.5f, 6, 7.5f, 18, 1, 1, Path.Direction.CW); break;
                case "next": fill(); path.moveTo(6, 6); path.lineTo(14.5f, 12); path.lineTo(6, 18); path.close();
                    path.addRoundRect(16.5f, 6, 18.5f, 18, 1, 1, Path.Direction.CW); break;
                case "stop": fill(); canvas.drawRoundRect(6, 6, 18, 18, 2, 2, paint); break;
                case "up": line(12, 19, 12, 5); line(6, 11, 12, 5); line(18, 11, 12, 5); break;
                case "return": line(19, 5, 19, 13); line(19, 13, 6, 13); line(10, 9, 6, 13); line(10, 17, 6, 13); break;
                case "trash": rect(6, 7, 18, 20); line(4, 7, 20, 7); line(10, 4, 14, 4); line(10, 11, 10, 16); line(14, 11, 14, 16); break;
                case "folder": path.moveTo(3, 7); path.lineTo(9, 7); path.lineTo(11, 9); path.lineTo(21, 9);
                    path.lineTo(21, 19); path.lineTo(3, 19); path.close(); break;
                case "eye": arc(2, 5, 22, 19, 200, 140); arc(2, 5, 22, 19, 20, 140); circle(12, 12, 3); break;
                case "save": rect(5, 4, 19, 20); rect(8, 4, 16, 9); rect(8, 13, 16, 20); break;
                case "lock": rect(6, 11, 18, 20); arc(8, 4, 16, 14, 180, 180); break;
                case "copy": rect(8, 8, 19, 19); line(5, 15, 5, 5); line(5, 5, 15, 5); break;
                case "paste": rect(6, 5, 18, 20); rect(9, 3, 15, 7); break;
                case "grid": rect(4, 4, 11, 11); rect(13, 4, 20, 11); rect(4, 13, 11, 20); rect(13, 13, 20, 20); break;
                case "camera": rect(3, 7, 21, 19); circle(12, 13, 3.5f); line(9, 7, 10, 4); line(10, 4, 14, 4); line(14, 4, 15, 7); break;
                case "sidebar": rect(4, 5, 20, 19); line(10, 5, 10, 19); break;
                case "panel": rect(4, 5, 20, 19); line(4, 14, 20, 14); break;
                case "info": circle(12, 12, 9); line(12, 11, 12, 17); line(12, 7.5f, 12, 7.6f); break;
                case "clear": line(5, 19, 19, 19); line(8, 15, 16, 7); line(16, 7, 19, 10); line(19, 10, 11, 18); break;
                case "switch": line(4, 9, 20, 9); line(16, 5, 20, 9); line(20, 15, 4, 15); line(8, 19, 4, 15); break;
                case "command": circle(7, 7, 2.5f); circle(17, 7, 2.5f); circle(7, 17, 2.5f); circle(17, 17, 2.5f);
                    rect(9.5f, 9.5f, 14.5f, 14.5f); break;
                case "volume_down": case "volume_up": case "mute":
                    path.moveTo(4, 9); path.lineTo(8, 9); path.lineTo(13, 5); path.lineTo(13, 19); path.lineTo(8, 15);
                    path.lineTo(4, 15); path.close();
                    if ("volume_up".equals(name)) { arc(11, 8, 19, 16, -60, 120); arc(11, 4, 23, 20, -60, 120); }
                    else if ("volume_down".equals(name)) arc(11, 8, 19, 16, -60, 120);
                    else { line(16, 9, 21, 15); line(21, 9, 16, 15); }
                    break;
                default: break;
            }
            canvas.drawPath(path, paint);
            canvas.restore();
        }

        private void fill() { paint.setStyle(Paint.Style.FILL_AND_STROKE); paint.setStrokeWidth(1.6f); }
        private void line(float x1, float y1, float x2, float y2) { path.moveTo(x1, y1); path.lineTo(x2, y2); }
        private void rect(float l, float t, float r, float b) { path.addRoundRect(l, t, r, b, 1.5f, 1.5f, Path.Direction.CW); }
        private void circle(float x, float y, float r) { path.addCircle(x, y, r, Path.Direction.CW); }
        private void arc(float l, float t, float r, float b, float start, float sweep) {
            oval.set(l, t, r, b);
            path.addArc(oval, start, sweep);
        }
    }
}
