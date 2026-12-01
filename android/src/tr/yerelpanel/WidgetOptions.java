package tr.yerelpanel;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import java.util.Calendar;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Settings dialogs for widgets that need a choice of their own, opened from the layout editor. */
final class WidgetOptions {
    private WidgetOptions() {}

    static final String[][] CITIES = {
            {"İstanbul", "Europe/Istanbul"}, {"Londra", "Europe/London"}, {"Berlin", "Europe/Berlin"},
            {"Paris", "Europe/Paris"}, {"Amsterdam", "Europe/Amsterdam"}, {"Moskova", "Europe/Moscow"},
            {"Dubai", "Asia/Dubai"}, {"Bakü", "Asia/Baku"}, {"Delhi", "Asia/Kolkata"}, {"Singapur", "Asia/Singapore"},
            {"Şanghay", "Asia/Shanghai"}, {"Tokyo", "Asia/Tokyo"}, {"Seul", "Asia/Seoul"}, {"Sidney", "Australia/Sydney"},
            {"New York", "America/New_York"}, {"Chicago", "America/Chicago"}, {"Denver", "America/Denver"},
            {"San Francisco", "America/Los_Angeles"}, {"Toronto", "America/Toronto"}, {"São Paulo", "America/Sao_Paulo"},
            {"UTC", "UTC"}};
    static final String[] DEFAULT_CITIES = {"Europe/Istanbul", "Europe/London", "America/New_York", "Asia/Tokyo"};

    static boolean configurable(Board.Kind kind) {
        return kind == Board.Kind.WORLD || kind == Board.Kind.COUNTDOWN || kind == Board.Kind.WEATHER
                || kind == Board.Kind.SUNMOON || kind == Board.Kind.AIR;
    }

    static void configure(Context context, WorkspaceStyle style, Board.Widget widget, Runnable saved) {
        if (widget.kind == Board.Kind.WORLD) cities(context, widget, saved);
        else if (widget.kind == Board.Kind.COUNTDOWN) countdown(context, style, widget, saved);
        else if (widget.kind == Board.Kind.WEATHER || widget.kind == Board.Kind.SUNMOON || widget.kind == Board.Kind.AIR) {
            weather(context, style, widget, saved);
        }
    }

    static JSONArray zones(Board.Widget widget) {
        JSONArray zones = widget.options.optJSONArray("zones");
        if (zones != null && zones.length() > 0) return zones;
        JSONArray fallback = new JSONArray();
        for (String zone : DEFAULT_CITIES) fallback.put(zone);
        return fallback;
    }

    static String cityName(String zone) {
        for (String[] city : CITIES) if (city[1].equals(zone)) return city[0];
        int slash = zone.lastIndexOf('/');
        return (slash < 0 ? zone : zone.substring(slash + 1)).replace('_', ' ');
    }

    private static void cities(Context context, Board.Widget widget, Runnable saved) {
        JSONArray current = zones(widget);
        String[] names = new String[CITIES.length];
        boolean[] checked = new boolean[CITIES.length];
        for (int i = 0; i < CITIES.length; i++) {
            names[i] = CITIES[i][0];
            for (int k = 0; k < current.length(); k++) if (CITIES[i][1].equals(current.optString(k))) checked[i] = true;
        }
        new AlertDialog.Builder(context).setTitle(L.t("Şehirler (en fazla 6)"))
                .setMultiChoiceItems(names, checked, (dialog, which, isChecked) -> checked[which] = isChecked)
                .setNegativeButton(L.t("Vazgeç"), null)
                .setPositiveButton(L.t("Kaydet"), (dialog, which) -> {
                    JSONArray chosen = new JSONArray();
                    for (int i = 0; i < CITIES.length && chosen.length() < 6; i++) if (checked[i]) chosen.put(CITIES[i][1]);
                    if (chosen.length() == 0) return;
                    try { widget.options.put("zones", chosen); } catch (JSONException ignored) { return; }
                    saved.run();
                }).show();
    }

    static long defaultTarget() {
        Calendar next = Calendar.getInstance();
        next.set(next.get(Calendar.YEAR) + 1, Calendar.JANUARY, 1, 0, 0, 0);
        next.set(Calendar.MILLISECOND, 0);
        return next.getTimeInMillis();
    }

    private static void countdown(Context context, WorkspaceStyle style, Board.Widget widget, Runnable saved) {
        EditText title = style.input("Başlık");
        title.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)});
        title.setText(widget.options.optString("title", L.t("Yılbaşı")));
        Calendar when = Calendar.getInstance();
        when.setTimeInMillis(widget.options.optLong("target", defaultTarget()));
        Button date = style.pill("", false);
        Runnable label = () -> date.setText(java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.LONG, java.text.DateFormat.SHORT, L.locale()).format(when.getTime()));
        label.run();
        date.setOnClickListener(v -> new DatePickerDialog(context, (picker, year, month, day) -> {
            when.set(year, month, day);
            new TimePickerDialog(context, (clock, hour, minute) -> {
                when.set(Calendar.HOUR_OF_DAY, hour);
                when.set(Calendar.MINUTE, minute);
                when.set(Calendar.SECOND, 0);
                label.run();
            }, when.get(Calendar.HOUR_OF_DAY), when.get(Calendar.MINUTE), true).show();
        }, when.get(Calendar.YEAR), when.get(Calendar.MONTH), when.get(Calendar.DAY_OF_MONTH)).show());
        LinearLayout body = style.column();
        body.setPadding(style.dp(24), style.dp(8), style.dp(24), 0);
        body.addView(title);
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, style.dp(48));
        gap.topMargin = style.dp(12);
        body.addView(date, gap);
        new AlertDialog.Builder(context).setTitle(L.t("Geri sayım")).setView(body)
                .setNegativeButton(L.t("Vazgeç"), null)
                .setPositiveButton(L.t("Kaydet"), (dialog, which) -> {
                    try {
                        String name = title.getText().toString().trim();
                        widget.options.put("title", name.isEmpty() ? L.t("Geri sayım") : name);
                        widget.options.put("target", when.getTimeInMillis());
                    } catch (JSONException ignored) {
                        return;
                    }
                    saved.run();
                }).show();
    }

    /** Place search (the Mac asks Open-Meteo) and the temperature unit. */
    private static void weather(Context context, WorkspaceStyle style, Board.Widget widget, Runnable saved) {
        Widgets.Host host = context instanceof Widgets.Host ? (Widgets.Host) context : null;
        LinearLayout body = style.column();
        body.setPadding(style.dp(24), style.dp(8), style.dp(24), 0);
        android.widget.TextView current = style.text(L.f("Şu an: {0}", (String) Weather.place(widget)[0]), 14,
                WorkspaceStyle.MUTED, false);
        body.addView(current);
        LinearLayout searchRow = new LinearLayout(context);
        EditText query = style.input("Şehir ara");
        query.setSingleLine(true);
        searchRow.addView(query, new LinearLayout.LayoutParams(0, style.dp(52), 1));
        Button find = style.button("Ara", true);
        LinearLayout.LayoutParams findSize = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, style.dp(52));
        findSize.setMarginStart(style.dp(8));
        searchRow.addView(find, findSize);
        LinearLayout.LayoutParams rowGap = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rowGap.topMargin = style.dp(10);
        body.addView(searchRow, rowGap);
        LinearLayout results = style.column();
        body.addView(results, rowGap);
        String[] unit = {"f".equals(widget.options.optString("unit")) ? "f" : "c"};
        LinearLayout units = new LinearLayout(context);
        Button celsius = style.pill("°C", unit[0].equals("c")), fahrenheit = style.pill("°F", unit[0].equals("f"));
        units.addView(celsius);
        LinearLayout.LayoutParams second = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        second.setMarginStart(style.dp(8));
        units.addView(fahrenheit, second);
        body.addView(units, rowGap);
        AlertDialog dialog = new AlertDialog.Builder(context).setTitle(L.t("Hava durumu")).setView(body)
                .setNegativeButton(L.t("Kapat"), null).create();
        Runnable chooseUnit = () -> {
            try { widget.options.put("unit", unit[0]); } catch (JSONException ignored) { return; }
            saved.run();
            dialog.dismiss();
        };
        celsius.setOnClickListener(v -> { unit[0] = "c"; chooseUnit.run(); });
        fahrenheit.setOnClickListener(v -> { unit[0] = "f"; chooseUnit.run(); });
        find.setOnClickListener(v -> {
            String text = query.getText().toString().trim();
            if (host == null || text.length() < 2) return;
            results.removeAllViews();
            results.addView(style.text("Aranıyor…", 14, WorkspaceStyle.MUTED, false));
            String path = "/v1/weather/search?lang=" + L.code() + "&q=" + android.net.Uri.encode(text);
            host.fetch(path, reply -> {
                results.removeAllViews();
                JSONArray places = reply == null ? null : reply.optJSONArray("places");
                if (places == null || places.length() == 0) {
                    results.addView(style.text(reply == null ? "Arama yapılamadı. Mac bağlı mı?" : "Sonuç yok.", 14,
                            WorkspaceStyle.MUTED, false));
                    return;
                }
                for (int i = 0; i < places.length(); i++) {
                    JSONObject place = places.optJSONObject(i);
                    String region = place.optString("region");
                    Button pick = style.button(place.optString("name") + (region.isEmpty() ? "" : " · " + region), false);
                    pick.setAllCaps(false);
                    pick.setOnClickListener(choice -> {
                        try {
                            widget.options.put("place", place.optString("name"));
                            widget.options.put("lat", place.optDouble("lat"));
                            widget.options.put("lon", place.optDouble("lon"));
                        } catch (JSONException ignored) {
                            return;
                        }
                        saved.run();
                        dialog.dismiss();
                    });
                    LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT);
                    gap.topMargin = style.dp(6);
                    results.addView(pick, gap);
                }
            });
        });
        dialog.show();
    }
}
