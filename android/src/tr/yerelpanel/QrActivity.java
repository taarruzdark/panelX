package tr.yerelpanel;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.ImageFormat;
import android.hardware.Camera;
import android.os.Bundle;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@SuppressWarnings("deprecation")
public final class QrActivity extends Activity implements SurfaceHolder.Callback {
    private static final int REQUEST_CAMERA = 1;
    static final String RESULT_KEY = "pairingKey";

    private final ExecutorService decoder = Executors.newSingleThreadExecutor();
    private SurfaceView preview;
    private TextView message;
    private Camera camera;
    private boolean active;
    private boolean surfaceReady;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        message = new TextView(this);
        message.setText(L.t("Merkeze yönetim ekranındaki eşleştirme QR kodunu getir."));
        float density = getResources().getDisplayMetrics().density;
        int padding = Math.round(16 * density);
        message.setPadding(padding, padding, padding, padding);
        message.setTextSize(18);
        layout.addView(message);
        preview = new SurfaceView(this);
        preview.getHolder().addCallback(this);
        layout.addView(preview, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        Button manual = new Button(this);
        manual.setText(L.t("Anahtarı elle gir"));
        manual.setOnClickListener(view -> finish());
        layout.addView(manual);
        setContentView(layout);
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQUEST_CAMERA);
        }
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(code, permissions, grantResults);
        if (code != REQUEST_CAMERA) return;
        if (grantResults.length != 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) startCamera();
        else message.setText(L.t("QR taramak için kamera izni gerekiyor. Anahtarı elle girebilirsin."));
    }

    @Override protected void onResume() {
        super.onResume();
        active = true;
        startCamera();
    }

    @Override protected void onPause() {
        active = false;
        stopCamera();
        super.onPause();
    }

    @Override protected void onDestroy() {
        stopCamera();
        decoder.shutdownNow();
        super.onDestroy();
    }

    @Override public void surfaceCreated(SurfaceHolder holder) {
        surfaceReady = true;
        startCamera();
    }

    @Override public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {}

    @Override public void surfaceDestroyed(SurfaceHolder holder) {
        surfaceReady = false;
        stopCamera();
    }

    private void startCamera() {
        if (!active || !surfaceReady || camera != null ||
                checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return;
        try {
            int id = backCamera();
            camera = Camera.open(id);
            Camera.Parameters parameters = camera.getParameters();
            parameters.setPreviewFormat(ImageFormat.NV21);
            java.util.List<String> focus = parameters.getSupportedFocusModes();
            if (focus != null && focus.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) {
                parameters.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            }
            camera.setParameters(parameters);
            camera.setDisplayOrientation(orientation(id));
            camera.setPreviewDisplay(preview.getHolder());
            camera.startPreview();
            Camera.Size size = camera.getParameters().getPreviewSize();
            next(camera, size.width, size.height);
        } catch (IOException | RuntimeException unavailable) {
            stopCamera();
            message.setText(L.t("Kamera açılamadı. Eşleştirme anahtarını elle girebilirsin."));
        }
    }

    private int backCamera() {
        Camera.CameraInfo info = new Camera.CameraInfo();
        int count = Camera.getNumberOfCameras();
        if (count == 0) throw new IllegalStateException("Camera unavailable");
        for (int id = 0; id < count; id++) {
            Camera.getCameraInfo(id, info);
            if (info.facing == Camera.CameraInfo.CAMERA_FACING_BACK) return id;
        }
        return 0;
    }

    private int orientation(int id) {
        Camera.CameraInfo info = new Camera.CameraInfo();
        Camera.getCameraInfo(id, info);
        int rotation = getWindowManager().getDefaultDisplay().getRotation();
        int degrees = 90 * rotation;
        if (info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT) {
            return (720 - info.orientation - degrees) % 360;
        }
        return (360 + info.orientation - degrees) % 360;
    }

    private void next(Camera expected, int width, int height) {
        if (camera != expected || !active) return;
        expected.setOneShotPreviewCallback((frame, origin) -> {
            if (frame == null || camera != origin || !active) {
                preview.postDelayed(() -> next(expected, width, height), 100);
                return;
            }
            decoder.execute(() -> {
                String key = PairingQr.read(frame, width, height);
                runOnUiThread(() -> {
                    if (camera != origin || !active) return;
                    if (key != null) {
                        setResult(RESULT_OK, new Intent().putExtra(RESULT_KEY, key));
                        finish();
                    } else {
                        preview.postDelayed(() -> next(expected, width, height), 100);
                    }
                });
            });
        });
    }

    private void stopCamera() {
        Camera previous = camera;
        camera = null;
        if (previous != null) {
            previous.setPreviewCallback(null);
            previous.release();
        }
    }
}
