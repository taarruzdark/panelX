package tr.yerelpanel;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Locale;
import org.json.JSONObject;

/**
 * "Now playing" card: the track Music or Spotify is playing on the Mac, with its cover, progress and controls.
 * One row high it is a compact strip; taller, the cover grows and the progress bar and volume row appear.
 * Between status updates the progress runs on locally, so the bar moves smoothly.
 */
final class Media extends FrameLayout implements Widgets.Live {
    private final WorkspaceStyle style;
    private final Widgets.Host host;
    private final GradientDrawable backdrop = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0xff1b1f28, 0xff12151b});
    private final LinearLayout row, info, transport, volume;
    private final FrameLayout cover;
    private final ImageView art;
    private final TouchStrip.Glyph placeholder;
    private final TextView caption, title, subtitle, elapsed, remaining, level;
    private final Progress progress;
    private final LinearLayout times;
    private final View previous, next, quieter, louder, mute;
    private final FrameLayout play;
    private final TouchStrip.Glyph playGlyph;

    private JSONObject track;
    private String shownArt = "", requestedArt = "";
    private double basePosition;
    private long baseClock;
    private boolean playing, expanded;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            renderProgress();
            postDelayed(this, 500);
        }
    };

    Media(Context context, WorkspaceStyle style, Widgets.Host host) {
        super(context);
        this.style = style;
        this.host = host;
        backdrop.setCornerRadius(style.dp(22));
        backdrop.setStroke(style.dp(1), 0x1affffff);
        setBackground(backdrop);
        setPadding(style.dp(14), style.dp(12), style.dp(14), style.dp(12));

        row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        addView(row, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        cover = new FrameLayout(context);
        cover.setBackground(style.shape(WorkspaceStyle.LAYER, Color.TRANSPARENT, 14));
        cover.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), style.dp(expanded ? 16 : 12));
            }
        });
        cover.setClipToOutline(true);
        placeholder = new TouchStrip.Glyph(context, "music");
        placeholder.setColor(WorkspaceStyle.MUTED);
        int inset = style.dp(14);
        LayoutParams centered = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        centered.setMargins(inset, inset, inset, inset);
        cover.addView(placeholder, centered);
        art = new ImageView(context);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        art.setVisibility(GONE);
        cover.addView(art, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        row.addView(cover);

        info = style.column();
        info.setGravity(Gravity.CENTER_VERTICAL);
        caption = style.caption("Şimdi çalıyor", WorkspaceStyle.PINK);
        title = style.text("", 19, WorkspaceStyle.INK, true);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        subtitle = style.text("", 14, WorkspaceStyle.MUTED, false);
        subtitle.setSingleLine(true);
        subtitle.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(caption);
        info.addView(title);
        info.addView(subtitle);
        progress = new Progress(context);
        info.addView(progress, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, style.dp(22)));
        times = new LinearLayout(context);
        elapsed = style.text("", 12, WorkspaceStyle.MUTED, false);
        remaining = style.text("", 12, WorkspaceStyle.MUTED, false);
        remaining.setGravity(Gravity.END);
        times.addView(elapsed, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        times.addView(remaining, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        info.addView(times);
        LinearLayout.LayoutParams grow = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        grow.setMarginStart(style.dp(14));
        row.addView(info, grow);

        transport = new LinearLayout(context);
        transport.setGravity(Gravity.CENTER);
        previous = key("previous", "Önceki parça", () -> send("previous"));
        playGlyph = new TouchStrip.Glyph(context, "play");
        playGlyph.setColor(0xff111318);
        play = new FrameLayout(context);
        GradientDrawable disc = new GradientDrawable();
        disc.setShape(GradientDrawable.OVAL);
        disc.setColor(WorkspaceStyle.INK);
        play.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x33000000), disc, null));
        int glyphInset = style.dp(16);
        LayoutParams glyphFrame = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        glyphFrame.setMargins(glyphInset, glyphInset, glyphInset, glyphInset);
        play.addView(playGlyph, glyphFrame);
        play.setContentDescription(L.t("Oynat veya duraklat"));
        play.setOnClickListener(v -> {
            if (track == null) return;
            playing = !playing;
            basePosition = position();
            baseClock = SystemClock.elapsedRealtime();
            playGlyph.setName(playing ? "pause" : "play");
            send("playpause");
        });
        next = key("next", "Sonraki parça", () -> send("next"));
        transport.addView(previous, square(44));
        LinearLayout.LayoutParams big = square(58);
        big.setMargins(style.dp(8), 0, style.dp(8), 0);
        transport.addView(play, big);
        transport.addView(next, square(44));

        volume = new LinearLayout(context);
        volume.setGravity(Gravity.CENTER_VERTICAL);
        quieter = key("volume_down", "Mac sesini azalt", () -> host.audio("quieter"));
        louder = key("volume_up", "Mac sesini artır", () -> host.audio("louder"));
        mute = key("mute", "Mac sesini kapat veya aç", () -> host.audio("mute"));
        level = style.text("", 13, WorkspaceStyle.MUTED, false);
        level.setGravity(Gravity.CENTER);
        volume.addView(mute, square(40));
        volume.addView(quieter, square(40));
        volume.addView(level, new LinearLayout.LayoutParams(style.dp(46), ViewGroup.LayoutParams.WRAP_CONTENT));
        volume.addView(louder, square(40));
        arrange(false);
        show(null, null);
    }

    private LinearLayout.LayoutParams square(int dp) {
        return new LinearLayout.LayoutParams(style.dp(dp), style.dp(dp));
    }

    /** A round, quiet key holding one glyph. */
    private View key(String glyph, String description, Runnable action) {
        FrameLayout key = new FrameLayout(getContext());
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.OVAL);
        shape.setColor(0x14ffffff);
        key.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x33ffffff), shape, null));
        TouchStrip.Glyph icon = new TouchStrip.Glyph(getContext(), glyph);
        int inset = style.dp(11);
        LayoutParams frame = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        frame.setMargins(inset, inset, inset, inset);
        key.addView(icon, frame);
        key.setContentDescription(L.t(description));
        key.setOnClickListener(v -> action.run());
        return key;
    }

    private void send(String action) {
        host.media(action, -1);
    }

    // ---- layout ---------------------------------------------------------------------------

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        boolean tall = h >= style.dp(170);
        post(() -> arrange(tall));
    }

    /** Compact: cover · text · controls · volume in one row. Tall: cover · (text, progress, controls, volume). */
    private void arrange(boolean tall) {
        expanded = tall;
        detach(transport);
        detach(volume);
        int inner = getHeight() - getPaddingTop() - getPaddingBottom();
        int side = tall ? Math.max(style.dp(80), Math.min(inner, getWidth() / 3)) : Math.max(style.dp(40), inner);
        LinearLayout.LayoutParams coverSize = new LinearLayout.LayoutParams(side, side);
        cover.setLayoutParams(coverSize);
        cover.invalidateOutline();
        // The note stays a modest mark in the middle of the empty cover, whatever its size.
        int inset = Math.round(side * 0.3f);
        LayoutParams mark = (LayoutParams) placeholder.getLayoutParams();
        mark.setMargins(inset, inset, inset, inset);
        placeholder.setLayoutParams(mark);
        title.setTextSize(tall ? 22 : 17);
        boolean wide = getWidth() >= style.dp(640);
        if (tall) {
            previous.setVisibility(VISIBLE);
            caption.setVisibility(VISIBLE);
            progress.setVisibility(VISIBLE);
            times.setVisibility(VISIBLE);
            LinearLayout.LayoutParams below = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            below.topMargin = style.dp(6);
            LinearLayout controls = new LinearLayout(getContext());
            controls.setTag("controls");
            controls.setGravity(Gravity.CENTER_VERTICAL);
            controls.addView(transport);
            View spacer = new View(getContext());
            controls.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1));
            controls.addView(volume);
            removeControls();
            info.addView(controls, below);
        } else {
            removeControls();
            boolean narrow = getWidth() < style.dp(470);
            caption.setVisibility(getHeight() >= style.dp(90) && !narrow ? VISIBLE : GONE);
            previous.setVisibility(narrow ? GONE : VISIBLE);
            progress.setVisibility(GONE);
            times.setVisibility(GONE);
            LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            gap.setMarginStart(style.dp(10));
            row.addView(transport, gap);
            if (wide) row.addView(volume, gap);
        }
        renderProgress();
    }

    private void removeControls() {
        View old = info.findViewWithTag("controls");
        if (old != null) {
            ((ViewGroup) old).removeAllViews();
            info.removeView(old);
        }
    }

    private static void detach(View view) {
        if (view.getParent() instanceof ViewGroup) ((ViewGroup) view.getParent()).removeView(view);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        removeCallbacks(tick);
        post(tick);
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(tick);
        super.onDetachedFromWindow();
    }

    // ---- data -----------------------------------------------------------------------------

    @Override public void update(Widgets.Snapshot snapshot) {
        JSONObject data = snapshot.online() ? snapshot.data : null;
        show(data == null ? null : data.optJSONObject("nowPlaying"), data);
        if (!snapshot.online()) subtitle.setText(L.t(snapshot.state));
    }

    private void show(JSONObject now, JSONObject data) {
        boolean audio = data != null && data.optBoolean("desktopAudio");
        volume.setVisibility(audio ? VISIBLE : GONE);
        JSONObject sound = data == null || data.optJSONObject("extras") == null ? null
                : data.optJSONObject("extras").optJSONObject("volume");
        level.setText(sound == null ? "" : sound.optBoolean("muted") ? L.t("Sessiz") : sound.optInt("level") + "%");

        boolean changed = now == null || track == null
                || !now.optString("title").equals(track.optString("title"))
                || Math.abs(now.optDouble("position") - track.optDouble("position")) > 0.05
                || !now.optString("state").equals(track.optString("state"));
        track = now;
        float enabled = now == null ? 0.35f : 1f;
        for (View view : new View[]{previous, play, next}) {
            view.setAlpha(enabled);
            view.setEnabled(now != null);
        }
        if (now == null) {
            title.setText(L.t("Çalan bir şey yok"));
            subtitle.setText(L.t("Mac’te Müzik veya Spotify’da bir şey çal."));
            caption.setText(L.upper(L.t("Şimdi çalıyor")));
            playing = false;
            playGlyph.setName("play");
            setArt(null);
            tint(0);
            renderProgress();
            return;
        }
        title.setText(now.optString("title"));
        String artist = now.optString("artist"), album = now.optString("album");
        subtitle.setText(album.isEmpty() ? artist : artist.isEmpty() ? album : artist + " · " + album);
        caption.setText(L.upper(L.f("{0} · {1}", L.t("Şimdi çalıyor"), now.optString("app"))));
        if (changed) {
            playing = "playing".equals(now.optString("state"));
            basePosition = now.optDouble("position");
            baseClock = SystemClock.elapsedRealtime();
            playGlyph.setName(playing ? "pause" : "play");
        }
        String artId = now.optString("art", "");
        if (artId.isEmpty() || "null".equals(artId)) setArt(null);
        else if (!artId.equals(shownArt) && !artId.equals(requestedArt)) {
            requestedArt = artId;
            host.artwork(artId, bitmap -> {
                if (!artId.equals(requestedArt)) return;
                shownArt = artId;
                setArt(bitmap);
            });
        }
        renderProgress();
    }

    private void setArt(Bitmap bitmap) {
        if (bitmap == null) {
            shownArt = "";
            art.setImageDrawable(null);
            art.setVisibility(GONE);
            placeholder.setVisibility(VISIBLE);
            tint(0);
            return;
        }
        art.setImageBitmap(bitmap);
        art.setVisibility(VISIBLE);
        placeholder.setVisibility(GONE);
        Bitmap one = Bitmap.createScaledBitmap(bitmap, 1, 1, true);
        tint(one.getPixel(0, 0));
    }

    /** Washes the card with the cover's average colour. */
    private void tint(int color) {
        int top = color == 0 ? WorkspaceStyle.blend(0xff1b1f28, WorkspaceStyle.PINK, 0.07f)
                : WorkspaceStyle.blend(0xff161920, color | 0xff000000, 0.42f);
        int bottom = color == 0 ? 0xff12151b : WorkspaceStyle.blend(0xff101217, color | 0xff000000, 0.16f);
        backdrop.setColors(new int[]{top, bottom});
    }

    private double position() {
        if (track == null) return 0;
        double value = basePosition + (playing ? (SystemClock.elapsedRealtime() - baseClock) / 1000.0 : 0);
        double duration = track.optDouble("duration");
        return duration > 0 ? Math.min(value, duration) : value;
    }

    private void renderProgress() {
        double duration = track == null ? 0 : track.optDouble("duration");
        double now = position();
        progress.set(duration > 0 ? (float) (now / duration) : 0f);
        elapsed.setText(track == null ? "" : clock(now));
        remaining.setText(track == null || duration <= 0 ? "" : "−" + clock(Math.max(0, duration - now)));
    }

    private static String clock(double seconds) {
        int total = (int) Math.floor(seconds);
        return total >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", total / 3600, total / 60 % 60, total % 60)
                : String.format(Locale.ROOT, "%d:%02d", total / 60, total % 60);
    }

    /** Thin rounded bar; tap or drag to move through the track. */
    private final class Progress extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bar = new RectF();
        private float fraction;
        private Float dragging;

        Progress(Context context) {
            super(context);
            setContentDescription(L.t("Parça konumu"));
        }

        void set(float value) {
            if (dragging == null) fraction = Math.max(0f, Math.min(1f, value));
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            float thickness = style.dp(dragging == null ? 4 : 6);
            float y = getHeight() / 2f;
            bar.set(0, y - thickness / 2, getWidth(), y + thickness / 2);
            paint.setColor(0x26ffffff);
            canvas.drawRoundRect(bar, thickness, thickness, paint);
            float shown = dragging != null ? dragging : fraction;
            bar.right = getWidth() * shown;
            paint.setColor(WorkspaceStyle.INK);
            canvas.drawRoundRect(bar, thickness, thickness, paint);
            if (dragging != null) canvas.drawCircle(bar.right, y, style.dp(7), paint);
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            if (track == null || track.optDouble("duration") <= 0) return false;
            float value = Math.max(0f, Math.min(1f, event.getX() / Math.max(1, getWidth())));
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    getParent().requestDisallowInterceptTouchEvent(true);
                    dragging = value;
                    break;
                case MotionEvent.ACTION_MOVE:
                    dragging = value;
                    break;
                case MotionEvent.ACTION_UP:
                    double seconds = value * track.optDouble("duration");
                    dragging = null;
                    fraction = value;
                    basePosition = seconds;
                    baseClock = SystemClock.elapsedRealtime();
                    host.media("seek", seconds);
                    break;
                case MotionEvent.ACTION_CANCEL:
                    dragging = null;
                    break;
                default:
                    return true;
            }
            invalidate();
            renderProgress();
            return true;
        }
    }
}
