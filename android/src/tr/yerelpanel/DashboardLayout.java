package tr.yerelpanel;

import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class DashboardLayout {
    enum Module {
        COMPUTERS("Bilgisayarlar"), CONTROLS("Hızlı kontroller"), VIDEO("Video"),
        WEBHOOKS("Webhook kartları"), HOME("Home Assistant");
        final String title;
        Module(String title) { this.title = title; }
    }

    static final int MAX_SCREENS = 8;
    final String id;
    String name;
    final ArrayList<Tile> tiles = new ArrayList<>();

    static final class Tile {
        final Module module;
        boolean shown = true;
        boolean wide;
        int height = 1;

        Tile(Module module) {
            this.module = module;
            wide = module == Module.COMPUTERS || module == Module.VIDEO;
        }

        String heightLabel() {
            return height == 0 ? "Kompakt" : height == 2 ? "Yüksek" : "Standart";
        }
    }

    DashboardLayout(String id, String name) {
        this.id = id;
        this.name = name;
    }

    static DashboardLayout empty(String name) {
        DashboardLayout layout = new DashboardLayout(UUID.randomUUID().toString(), name);
        layout.addMissingTiles();
        return layout;
    }

    void move(int from, int offset) {
        int to = from + offset;
        if (from >= 0 && from < tiles.size() && to >= 0 && to < tiles.size()) {
            Collections.swap(tiles, from, to);
        }
    }

    private void addMissingTiles() {
        for (Module module : Module.values()) {
            boolean found = false;
            for (Tile tile : tiles) if (tile.module == module) found = true;
            if (!found) tiles.add(new Tile(module));
        }
    }

    static ArrayList<DashboardLayout> read(SharedPreferences preferences) {
        ArrayList<DashboardLayout> layouts = new ArrayList<>();
        try {
            JSONArray saved = new JSONArray(preferences.getString("dashboardScreens", "[]"));
            for (int i = 0; i < Math.min(saved.length(), MAX_SCREENS); i++) {
                JSONObject screen = saved.optJSONObject(i);
                if (screen == null) continue;
                DashboardLayout layout = new DashboardLayout(screen.getString("id"), screen.getString("name"));
                JSONArray entries = screen.optJSONArray("tiles");
                for (int j = 0; entries != null && j < entries.length(); j++) {
                    JSONObject entry = entries.optJSONObject(j);
                    if (entry == null) continue;
                    try {
                        Module module = Module.valueOf(entry.getString("module"));
                        boolean known = false;
                        for (Tile existing : layout.tiles) if (existing.module == module) known = true;
                        if (known) continue;
                        Tile tile = new Tile(module);
                        tile.shown = entry.optBoolean("shown", true);
                        tile.wide = entry.optBoolean("wide", tile.wide);
                        tile.height = Math.max(0, Math.min(2, entry.optInt("height", 1)));
                        layout.tiles.add(tile);
                    } catch (IllegalArgumentException | JSONException obsolete) {
                        // Older or future clients may include modules this build does not have.
                    }
                }
                layout.addMissingTiles();
                layouts.add(layout);
            }
        } catch (JSONException ignored) {}
        if (layouts.isEmpty()) layouts.add(empty("Ana ekran"));
        return layouts;
    }

    static void write(SharedPreferences preferences, ArrayList<DashboardLayout> layouts, String activeId) {
        JSONArray saved = new JSONArray();
        for (DashboardLayout screen : layouts) {
            JSONArray entries = new JSONArray();
            try {
                for (Tile tile : screen.tiles) {
                    entries.put(new JSONObject().put("module", tile.module.name()).put("shown", tile.shown)
                            .put("wide", tile.wide).put("height", tile.height));
                }
                saved.put(new JSONObject().put("id", screen.id).put("name", screen.name).put("tiles", entries));
            } catch (JSONException impossible) {
                throw new IllegalStateException(impossible);
            }
        }
        preferences.edit().putString("dashboardScreens", saved.toString())
                .putString("activeDashboard", activeId).apply();
    }
}
