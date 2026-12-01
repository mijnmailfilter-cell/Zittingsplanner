package nl.zittingsplanner.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Bewaart alle zittingen als JSON op de telefoon.
 *
 * Een zitting ziet er zo uit:
 * { id, date: "2026-12-01", uitspraak: "naam",
 *   zaken: [ { l: "A", inh: true, naam: "..." }, ... ],
 *   checks: { "appointeren": true, "griffier:0": true, ... } }
 */
final class Store {
    private Store() {}

    private static final String PREFS = "zittingen";
    private static final String KEY = "all";
    static final Locale NL = new Locale("nl", "NL");

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static List<JSONObject> all(Context c) {
        List<JSONObject> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString(KEY, "[]"));
            for (int i = 0; i < a.length(); i++) out.add(a.getJSONObject(i));
        } catch (JSONException ignored) {}
        // Nieuwste datum bovenaan
        out.sort((x, y) -> y.optString("date").compareTo(x.optString("date")));
        return out;
    }

    private static void saveAll(Context c, List<JSONObject> list) {
        JSONArray a = new JSONArray();
        for (JSONObject o : list) a.put(o);
        prefs(c).edit().putString(KEY, a.toString()).apply();
    }

    static JSONObject get(Context c, long id) {
        for (JSONObject o : all(c)) if (o.optLong("id") == id) return o;
        return null;
    }

    static void put(Context c, JSONObject z) {
        List<JSONObject> list = all(c);
        long id = z.optLong("id");
        boolean found = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).optLong("id") == id) { list.set(i, z); found = true; break; }
        }
        if (!found) list.add(z);
        saveAll(c, list);
    }

    static void delete(Context c, long id) {
        List<JSONObject> list = all(c);
        list.removeIf(o -> o.optLong("id") == id);
        saveAll(c, list);
    }

    static JSONObject create(String[] letters, boolean[] inhoudelijk) {
        JSONObject z = new JSONObject();
        try {
            z.put("id", System.currentTimeMillis());
            z.put("date", LocalDate.now().toString());
            z.put("uitspraak", "");
            JSONArray zaken = new JSONArray();
            for (int i = 0; i < letters.length; i++) {
                JSONObject k = new JSONObject();
                k.put("l", letters[i]);
                k.put("inh", inhoudelijk[i]);
                k.put("naam", "");
                zaken.put(k);
            }
            z.put("zaken", zaken);
            z.put("checks", new JSONObject());
        } catch (JSONException ignored) {}
        return z;
    }

    static String niceDate(String iso) {
        try {
            String s = LocalDate.parse(iso)
                    .format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", NL));
            return s.substring(0, 1).toUpperCase(NL) + s.substring(1);
        } catch (Exception e) {
            return iso;
        }
    }
}
