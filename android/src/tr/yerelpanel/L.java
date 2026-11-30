package tr.yerelpanel;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Translations keyed by the Turkish source text. Turkish needs no table; every other language reads
 * assets/i18n/<code>.json, and a missing entry falls back to the Turkish text instead of failing.
 */
final class L {
    static final String[] CODES = {"", "tr", "en", "de", "fr", "es"};
    static final String[] NAMES = {"Sistem dili", "Türkçe", "English", "Deutsch", "Français", "Español"};
    private static Map<String, String> table = new HashMap<>();
    private static Locale locale = Locale.forLanguageTag("tr");
    private static String code = "tr";

    private L() {}

    static SharedPreferences settings(Context context) {
        return context.getSharedPreferences("language", Context.MODE_PRIVATE);
    }

    /** "" follows the device; unsupported device languages fall back to English. */
    static void init(Context context) {
        String chosen = settings(context).getString("code", "");
        if (chosen.isEmpty()) {
            String device = Locale.getDefault().getLanguage();
            chosen = "en";
            for (String candidate : CODES) if (!candidate.isEmpty() && candidate.equals(device)) chosen = candidate;
        }
        code = chosen;
        locale = Locale.forLanguageTag(chosen);
        table = new HashMap<>();
        if (chosen.equals("tr")) return;
        try (InputStream stream = context.getAssets().open("i18n/" + chosen + ".json")) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = stream.read(buffer)) != -1) bytes.write(buffer, 0, count);
            JSONObject json = new JSONObject(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
            for (Iterator<String> keys = json.keys(); keys.hasNext(); ) {
                String key = keys.next();
                table.put(key, json.optString(key, key));
            }
        } catch (IOException | JSONException missing) {
            table = new HashMap<>();
        }
    }

    static String code() { return code; }
    static Locale locale() { return locale; }

    static String t(String turkish) {
        if (turkish == null || table.isEmpty()) return turkish;
        String value = table.get(turkish);
        return value == null || value.isEmpty() ? turkish : value;
    }

    /** Pattern with {0}, {1}… placeholders, translated first. */
    static String f(String pattern, Object... values) {
        String text = t(pattern);
        for (int i = 0; i < values.length; i++) text = text.replace("{" + i + "}", String.valueOf(values[i]));
        return text;
    }

    static String upper(String value) { return value.toUpperCase(locale); }
}
