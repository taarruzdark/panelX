package tr.yerelpanel;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.net.Uri;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.HorizontalScrollView;
import android.widget.MediaController;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.VideoView;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.URL;
import java.net.Proxy;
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
    private LinearLayout videoSources;
    private File cachedVideo;
    private int selection;
    private LinearLayout quickControls;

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
                    JSONObject result = request(usb("/v1/pair"), null, body);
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
        page.addView(text("Hızlı Kontroller", 22));
        HorizontalScrollView strip = new HorizontalScrollView(this);
        strip.setFillViewport(true);
        quickControls = new LinearLayout(this);
        quickControls.setBackgroundColor(Color.rgb(9, 13, 20));
        quickControls.setPadding(dp(8), dp(6), dp(8), dp(6));
        strip.addView(quickControls);
        page.addView(strip);
        updateQuickControls(null, "", "", false);
        page.addView(text("Video", 22));
        Button choose = button("Tabletten video seç");
        page.addView(choose);
        videoSources = column();
        page.addView(videoSources);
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
                int current = ++selection;
                videoSources.removeAllViews();
                updateQuickControls(null, "", "", false);
                worker.execute(() -> {
                    try {
                        String pin = profile.optString("wifiPin", "");
                        JSONObject data = null;
                        String transport = "USB";
                        InetSocketAddress endpoint = null;
                        if (pin.matches("[a-f0-9]{64}")) {
                            try {
                                WifiAgent wifi = new WifiAgent(this);
                                InetSocketAddress discovered = wifi.locate(id);
                                data = request(WifiAgent.connect(discovered, "/v1/status", pin),
                                        profile.getString("token"), null);
                                endpoint = discovered;
                                transport = "Wi-Fi";
                            } catch (InterruptedException interrupted) {
                                Thread.currentThread().interrupt();
                                return;
                            } catch (Exception unavailable) {
                                // A user may move the tablet out of Wi-Fi range while it is docked.
                            }
                        }
                        if (data == null) {
                            JSONObject identity = request(usb("/v1/identify"), null, null);
                            if (!id.equals(identity.getString("id"))) throw new IOException("Wrong USB agent");
                            data = request(usb("/v1/status"), profile.getString("token"), null);
                        }
                        JSONObject agent = data.getJSONObject("agent");
                        if (!id.equals(agent.getString("id"))) throw new IOException("Ajan kimliği değişti");
                        String summary = agent.getString("name") + " · " + agent.getString("platform")
                                + " · " + data.getInt("cpuCount") + " mantıksal işlemci · " + transport;
                        String token = profile.getString("token");
                        InetSocketAddress connection = endpoint;
                        boolean desktopAudio = data.optBoolean("desktopAudio");
                        JSONObject videos = request(open(connection, "/v1/videos", pin), token, null);
                        runOnUiThread(() -> {
                            if (current != selection) return;
                            status.setText(summary);
                            showVideos(videos, connection, pin, token);
                            updateQuickControls(connection, pin, token, desktopAudio);
                        });
                    } catch (Exception failed) {
                        runOnUiThread(() -> {
                            if (current == selection) status.setText("Bilgisayara erişilemedi.");
                        });
                    }
                });
            });
        }
    }

    private void updateQuickControls(InetSocketAddress address, String pin, String token, boolean desktopAudio) {
        quickControls.removeAllViews();
        Button playback = stripButton("Video · Oynat / duraklat");
        playback.setOnClickListener(view -> {
            if (player.getVisibility() != VideoView.VISIBLE) {
                status.setText("Önce bir video seç.");
            } else if (player.isPlaying()) {
                player.pause();
            } else {
                player.start();
            }
        });
        if (!desktopAudio) return;
        String[] labels = {"Ses −", "Ses +", "Sessiz"};
        String[] actions = {"quieter", "louder", "mute"};
        for (int i = 0; i < labels.length; i++) {
            String action = actions[i];
            Button control = stripButton(labels[i]);
            control.setOnClickListener(view -> {
                int current = selection;
                control.setEnabled(false);
                worker.execute(() -> {
                    try {
                        request(open(address, "/v1/audio", pin), token, new JSONObject().put("action", action));
                    } catch (Exception failure) {
                        runOnUiThread(() -> {
                            if (current == selection) status.setText("Bilgisayarın sesi değiştirilemedi.");
                        });
                    } finally {
                        runOnUiThread(() -> control.setEnabled(true));
                    }
                });
            });
        }
    }

    private Button stripButton(String title) {
        Button button = button(title);
        int blue = Color.rgb(41, 52, 73);
        button.setTextColor(INK);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(blue));
        LinearLayout.LayoutParams margins = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(52));
        margins.setMargins(dp(4), 0, dp(4), 0);
        quickControls.addView(button, margins);
        return button;
    }

    private void showVideos(JSONObject videos, InetSocketAddress address, String pin, String token) {
        videoSources.removeAllViews();
        JSONArray files = videos.optJSONArray("files");
        JSONArray links = videos.optJSONArray("links");
        for (int i = 0; files != null && i < files.length(); i++) {
            JSONObject file = files.optJSONObject(i);
            if (file == null) continue;
            String path = file.optString("path");
            if (!path.matches("/v1/video/[A-Za-z0-9._~%+-]+")) continue;
            Button play = button(file.optString("title", "Bilgisayar videosu"));
            videoSources.addView(play);
            play.setOnClickListener(view -> {
                int current = selection;
                play.setEnabled(false);
                status.setText("Video bilgisayardan alınıyor…");
                worker.execute(() -> {
                    try {
                        File downloaded = download(open(address, path, pin), token);
                        runOnUiThread(() -> {
                            play.setEnabled(true);
                            if (current != selection || isDestroyed()) {
                                downloaded.delete();
                                return;
                            }
                            showVideo(Uri.fromFile(downloaded));
                            cachedVideo = downloaded;
                            status.setText("");
                        });
                    } catch (Exception failure) {
                        runOnUiThread(() -> {
                            play.setEnabled(true);
                            if (current == selection) status.setText("Video alınamadı. Bağlantıyı ve depolama alanını kontrol et.");
                        });
                    }
                });
            });
        }
        for (int i = 0; links != null && i < links.length(); i++) {
            JSONObject link = links.optJSONObject(i);
            if (link == null) continue;
            Uri uri = Uri.parse(link.optString("url"));
            if (!"https".equals(uri.getScheme()) || uri.getHost() == null) continue;
            Button openLink = button(link.optString("title", "Web videosu") + " · " + uri.getHost());
            videoSources.addView(openLink);
            openLink.setOnClickListener(view -> {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (android.content.ActivityNotFoundException missing) {
                    status.setText("Bu bağlantıyı açacak tarayıcı bulunamadı.");
                }
            });
        }
    }

    private HttpURLConnection open(InetSocketAddress address, String path, String pin) throws Exception {
        return address == null ? usb(path) : WifiAgent.connect(address, path, pin);
    }

    private File download(HttpURLConnection http, String token) throws IOException {
        http.setInstanceFollowRedirects(false);
        http.setConnectTimeout(3000);
        http.setReadTimeout(10000);
        http.setRequestProperty("Authorization", "Bearer " + token);
        File file = null;
        boolean complete = false;
        try {
            if (http.getResponseCode() != 200) throw new IOException("Video unavailable");
            long size = Long.parseLong(http.getHeaderField("Content-Length"));
            if (size <= 0 || size > getCacheDir().getUsableSpace() / 2) throw new IOException("Not enough space");
            file = File.createTempFile("yerel-video-", ".media", getCacheDir());
            try (InputStream input = http.getInputStream(); FileOutputStream output = new FileOutputStream(file)) {
                byte[] buffer = new byte[65536];
                long copied = 0;
                int count;
                while ((count = input.read(buffer)) != -1) {
                    copied += count;
                    if (copied > size || Thread.currentThread().isInterrupted()) throw new IOException("Transfer stopped");
                    output.write(buffer, 0, count);
                }
                if (copied != size) throw new IOException("Incomplete video");
            }
            complete = true;
            return file;
        } finally {
            http.disconnect();
            if (!complete && file != null) file.delete();
        }
    }

    private void showVideo(Uri uri) {
        player.stopPlayback();
        if (cachedVideo != null) {
            cachedVideo.delete();
            cachedVideo = null;
        }
        player.setVisibility(VideoView.VISIBLE);
        player.setVideoURI(uri);
        player.start();
    }

    private HttpURLConnection usb(String path) throws IOException {
        return (HttpURLConnection) new URL("http://127.0.0.1:8767" + path).openConnection(Proxy.NO_PROXY);
    }

    private JSONObject request(HttpURLConnection http, String token, JSONObject body) throws Exception {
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
                    if (bytes.size() > 262144) throw new IOException("Yanıt çok büyük");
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
            showVideo(data.getData());
        }
    }

    @Override protected void onDestroy() {
        worker.shutdownNow();
        if (player != null) player.stopPlayback();
        if (cachedVideo != null) cachedVideo.delete();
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
