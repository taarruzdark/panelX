package tr.yerelpanel;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.MediaController;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.VideoView;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int PICK_VIDEO = 2;
    private static final int INK = Color.rgb(237, 240, 247);
    private static final int ACCENT = Color.rgb(245, 200, 120);
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private JSONObject profiles;
    private LinearLayout profileList;
    private TextView status;
    private VideoView player;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(17, 21, 28));
        getWindow().setNavigationBarColor(Color.rgb(17, 21, 28));
        try {
            profiles = new JSONObject(getPreferences(MODE_PRIVATE).getString("profiles", "{}"));
        } catch (JSONException corrupt) {
            profiles = new JSONObject();
        }

        ScrollView scroll = new ScrollView(this);
        LinearLayout page = column();
        page.setBackgroundColor(Color.rgb(17, 21, 28));
        page.setPadding(dp(24), dp(38), dp(24), dp(30));
        scroll.addView(page);
        setContentView(scroll);
        page.addView(text("Yerel Panel", 32));
        page.addView(text("Bilgisayarlar", 22));
        profileList = column();
        page.addView(profileList);
        EditText name = new EditText(this);
        name.setHint("Tablet adı");
        name.setSingleLine(true);
        name.setText(android.os.Build.MODEL);
        page.addView(name);
        EditText code = new EditText(this);
        code.setHint("8 haneli USB eşleşme kodu");
        code.setInputType(InputType.TYPE_CLASS_NUMBER);
        code.setSingleLine(true);
        page.addView(code);
        Button pair = button("USB üzerinden eşleştir");
        page.addView(pair);
        status = text("", 16);
        page.addView(status);
        pair.setOnClickListener(view -> {
            String pin = code.getText().toString().trim();
            String label = name.getText().toString().trim();
            if (!pin.matches("[0-9]{8}") || label.isEmpty() || label.length() > 64) {
                status.setText("Tablet adını ve 8 haneli kodu gir.");
                return;
            }
            pair.setEnabled(false);
            worker.execute(() -> {
                try {
                    JSONObject body = new JSONObject().put("name", label).put("code", pin);
                    JSONObject result = request("/v1/pair", null, body);
                    String id = result.getJSONObject("agent").getString("id");
                    runOnUiThread(() -> {
                        try {
                            profiles.put(id, result);
                            getPreferences(MODE_PRIVATE).edit().putString("profiles", profiles.toString()).apply();
                            code.setText("");
                            showProfiles();
                            status.setText("Bilgisayar eşleşti.");
                        } catch (JSONException invalid) {
                            status.setText("Bilgisayar profili kaydedilemedi.");
                        } finally {
                            pair.setEnabled(true);
                        }
                    });
                } catch (Exception failed) {
                    runOnUiThread(() -> {
                        status.setText("Eşleşme başarısız. USB bağlantısını ve kodu kontrol et.");
                        pair.setEnabled(true);
                    });
                }
            });
        });
        page.addView(text("Video", 22));
        Button choose = button("Tabletten video seç");
        page.addView(choose);
        choose.setOnClickListener(view -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("video/*");
            startActivityForResult(intent, PICK_VIDEO);
        });
        player = new VideoView(this);
        player.setVisibility(VideoView.GONE);
        page.addView(player, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(250)));
        MediaController controls = new MediaController(this);
        controls.setAnchorView(player);
        player.setMediaController(controls);
        player.setOnErrorListener((media, what, extra) -> {
            status.setText("Video açılamadı. Farklı bir dosya seç.");
            return true;
        });
        showProfiles();
    }

    private void showProfiles() {
        profileList.removeAllViews();
        if (profiles.length() == 0) profileList.addView(text("Henüz eşleşmiş bilgisayar yok.", 16));
        Iterator<String> ids = profiles.keys();
        while (ids.hasNext()) {
            String id = ids.next();
            JSONObject profile = profiles.optJSONObject(id);
            if (profile == null || profile.optJSONObject("agent") == null) continue;
            Button host = button(profile.optJSONObject("agent").optString("name", "Bilgisayar"));
            profileList.addView(host);
            host.setOnClickListener(view -> {
                status.setText("Bilgisayara bağlanıyor…");
                worker.execute(() -> {
                    try {
                        JSONObject data = request("/v1/status", profile.getString("token"), null);
                        JSONObject agent = data.getJSONObject("agent");
                        if (!id.equals(agent.getString("id"))) throw new IOException("Ajan kimliği değişti");
                        String summary = agent.getString("name") + " · " + agent.getString("platform")
                                + " · " + data.getInt("cpuCount") + " mantıksal işlemci";
                        runOnUiThread(() -> status.setText(summary));
                    } catch (Exception failed) {
                        runOnUiThread(() -> status.setText("Bilgisayara erişilemedi."));
                    }
                });
            });
        }
    }

    private JSONObject request(String path, String token, JSONObject body) throws Exception {
        HttpURLConnection http = (HttpURLConnection) new URL("http://127.0.0.1:8767" + path).openConnection();
        http.setInstanceFollowRedirects(false);
        http.setConnectTimeout(3000);
        http.setReadTimeout(3000);
        try {
            if (token != null) http.setRequestProperty("Authorization", "Bearer " + token);
            if (body != null) {
                http.setRequestMethod("POST");
                http.setDoOutput(true);
                http.setRequestProperty("Content-Type", "application/json");
                try (java.io.OutputStream stream = http.getOutputStream()) {
                    stream.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
            }
            if (http.getResponseCode() / 100 != 2) throw new IOException("Ajan isteği reddetti");
            try (InputStream stream = http.getInputStream()) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buffer = new byte[1024];
                int count;
                while ((count = stream.read(buffer)) != -1) {
                    bytes.write(buffer, 0, count);
                    if (bytes.size() > 8192) throw new IOException("Yanıt çok büyük");
                }
                return new JSONObject(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
            }
        } finally {
            http.disconnect();
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == PICK_VIDEO && result == RESULT_OK && data != null && data.getData() != null) {
            player.setVisibility(VideoView.VISIBLE);
            player.setVideoURI(data.getData());
            player.start();
        }
    }

    @Override protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }

    private int dp(int size) { return Math.round(size * getResources().getDisplayMetrics().density); }
    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }
    private TextView text(String value, int size) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextColor(INK);
        view.setTextSize(size);
        view.setPadding(0, dp(8), 0, dp(10));
        return view;
    }
    private Button button(String value) {
        Button button = new Button(this);
        button.setText(value);
        button.setTextColor(Color.rgb(34, 27, 14));
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        button.setAllCaps(false);
        return button;
    }
}
