package tr.yerelpanel;

import android.content.Context;
import android.graphics.SurfaceTexture;
import android.net.Uri;
import android.media.MediaDataSource;
import android.media.MediaPlayer;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.MediaController;
import java.io.IOException;

final class PanelPlayer extends FrameLayout
        implements TextureView.SurfaceTextureListener, MediaController.MediaPlayerControl {
    private final TextureView screen;
    private final MediaController controls;
    private final Runnable onError;
    private MediaPlayer media;
    private MediaDataSource networkSource;
    private Uri localSource;
    private boolean ready;

    PanelPlayer(Context context, Runnable onError) {
        super(context);
        this.onError = onError;
        screen = new TextureView(context);
        addView(screen, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.CENTER));
        screen.setSurfaceTextureListener(this);
        setBackgroundColor(android.graphics.Color.BLACK);
        controls = new MediaController(context);
        controls.setAnchorView(this);
        controls.setMediaPlayer(this);
        screen.setOnClickListener(view -> { if (ready) controls.show(); });
        setVisibility(GONE);
    }

    void play(Uri uri) {
        clear();
        localSource = uri;
        open();
    }

    void play(MediaDataSource source) {
        clear();
        networkSource = source;
        open();
    }

    private void open() {
        setVisibility(VISIBLE);
        if (!screen.isAvailable() || media != null || (localSource == null && networkSource == null)) return;
        MediaPlayer next = new MediaPlayer();
        media = next;
        try {
            if (networkSource != null) next.setDataSource(networkSource);
            else if ("http".equals(localSource.getScheme())) {
                next.setDataSource(getContext(), localSource,
                        java.util.Collections.singletonMap("android-allow-cross-domain-redirect", "0"));
            } else {
                next.setDataSource(getContext(), localSource);
            }
            Surface surface = new Surface(screen.getSurfaceTexture());
            try { next.setSurface(surface); }
            finally { surface.release(); }
            next.setOnPreparedListener(player -> {
                if (media != player) return;
                ready = true;
                if (hasWindowFocus()) player.start();
                fit();
                controls.show();
            });
            next.setOnVideoSizeChangedListener((player, width, height) -> fit());
            next.setOnErrorListener((player, what, extra) -> {
                if (media == player) fail();
                return true;
            });
            next.prepareAsync();
        } catch (IOException | RuntimeException failure) {
            fail();
        }
    }

    private void fit() {
        if (!ready || getWidth() == 0 || getHeight() == 0) return;
        int width = media.getVideoWidth(), height = media.getVideoHeight();
        if (width <= 0 || height <= 0) return;
        double scale = Math.min((double) getWidth() / width, (double) getHeight() / height);
        ViewGroup.LayoutParams layout = screen.getLayoutParams();
        int targetWidth = Math.max(1, (int) (scale * width));
        int targetHeight = Math.max(1, (int) (scale * height));
        if (layout.width != targetWidth || layout.height != targetHeight) {
            layout.width = targetWidth;
            layout.height = targetHeight;
            screen.setLayoutParams(layout);
        }
    }

    private void fail() {
        clear();
        onError.run();
    }

    void clear() {
        release();
        if (networkSource != null) {
            try { networkSource.close(); }
            catch (IOException ignored) {}
        }
        networkSource = null;
        localSource = null;
        setVisibility(GONE);
    }

    private void release() {
        controls.hide();
        ready = false;
        if (media != null) {
            media.release();
            media = null;
        }
    }

    @Override public void onSurfaceTextureAvailable(SurfaceTexture texture, int width, int height) {
        if (media == null) {
            open();
        } else {
            Surface surface = new Surface(texture);
            try { media.setSurface(surface); }
            finally { surface.release(); }
            fit();
        }
    }
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture texture, int width, int height) { fit(); }
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture texture) {
        if (media != null) media.setSurface(null);
        return true;
    }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture texture) {}

    @Override public void start() { if (ready) media.start(); }
    @Override public void pause() { if (ready) media.pause(); }
    @Override public int getDuration() { return ready ? media.getDuration() : 0; }
    @Override public int getCurrentPosition() { return ready ? media.getCurrentPosition() : 0; }
    @Override public void seekTo(int milliseconds) { if (ready) media.seekTo(milliseconds); }
    @Override public boolean isPlaying() { return ready && media.isPlaying(); }
    @Override public int getBufferPercentage() { return 0; }
    @Override public boolean canPause() { return ready; }
    @Override public boolean canSeekBackward() { return ready; }
    @Override public boolean canSeekForward() { return ready; }
    @Override public int getAudioSessionId() { return media == null ? 0 : media.getAudioSessionId(); }
}
