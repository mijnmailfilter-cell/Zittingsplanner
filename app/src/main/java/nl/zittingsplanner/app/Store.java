package nl.zittingsplanner.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Bewaart alle zittingen als JSON op de telefoon.
 *
 * Een zitting ziet er zo uit:
 * { id, date: "2026-12-01", time: "09:30", title: "MKC1", cal: "agenda-sleutel",
 *   done: false, uitspraak: "naam",
 *   zaken: [ { l: "A", inh: true, naam: "..." }, ... ],
 *   checks: { "appointeren": true, "griffier:0": true, ... } }
 */
final class Store {
    private Store() {}

    private static final String PREFS = "zittingen";
    private static final String KEY = "all";
    private static final String DISMISSED = "dismissed";
    static final Locale NL = new Locale("nl", "NL");
    static final String[] DAGDELEN = {"Hele dag", "Ochtend", "Middag"};

    /** Alleen de woorden MK, PR en Kanton. */
    static String soortLabel(JSONObject z) {
        String s = z.optString("soort").trim();
        if (s.isEmpty()) return "MK";
        if (s.toUpperCase(Locale.ROOT).startsWith("PR")) return "PR";
        return "Kanton";
    }

    static String dagdeel(JSONObject z) {
        return z.optString("dagdeel").trim();
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static synchronized List<JSONObject> all(Context c) {
        List<JSONObject> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString(KEY, "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject z = a.getJSONObject(i);
                migrate(z);
                out.add(z);
            }
        } catch (JSONException ignored) {}
        return out;
    }

    static synchronized void saveAll(Context c, List<JSONObject> list) {
        JSONArray a = new JSONArray();
        for (JSONObject o : list) a.put(o);
        prefs(c).edit().putString(KEY, a.toString()).apply();
    }

    /** Lopende zittingen op datum (eerstvolgende eerst). */
    static List<JSONObject> active(Context c) {
        List<JSONObject> out = new ArrayList<>();
        for (JSONObject z : all(c)) if (!z.optBoolean("done")) out.add(z);
        out.sort((x, y) -> {
            int r = x.optString("date").compareTo(y.optString("date"));
            return r != 0 ? r : x.optString("time").compareTo(y.optString("time"));
        });
        return out;
    }

    /** Plek in de kaartenbak (voor de kleur om de beurt); -1 = afgerond (grijs). */
    static int colorIndex(Context c, JSONObject z) {
        List<JSONObject> a = active(c);
        for (int i = 0; i < a.size(); i++) if (a.get(i).optLong("id") == z.optLong("id")) return i;
        return -1;
    }

    static JSONObject get(Context c, long id) {
        for (JSONObject o : all(c)) if (o.optLong("id") == id) return o;
        return null;
    }

    static synchronized void put(Context c, JSONObject z) {
        List<JSONObject> list = all(c);
        long id = z.optLong("id");
        boolean found = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).optLong("id") == id) { list.set(i, z); found = true; break; }
        }
        if (!found) list.add(z);
        saveAll(c, list);
    }

    static synchronized void delete(Context c, JSONObject z) {
        String cal = z.optString("cal");
        if (!cal.isEmpty()) {
            // Niet opnieuw uit de agenda halen
            Set<String> d = new HashSet<>(prefs(c).getStringSet(DISMISSED, new HashSet<>()));
            d.add(cal);
            prefs(c).edit().putStringSet(DISMISSED, d).apply();
        }
        List<JSONObject> list = all(c);
        long id = z.optLong("id");
        list.removeIf(o -> o.optLong("id") == id);
        saveAll(c, list);
    }

    static Set<String> dismissed(Context c) {
        return prefs(c).getStringSet(DISMISSED, new HashSet<>());
    }

    private static long lastId = 0;

    private static synchronized long newId() {
        long id = System.currentTimeMillis();
        if (id <= lastId) id = lastId + 1;
        lastId = id;
        return id;
    }

    static JSONObject create(String date, String time, String title, String cal) {
        JSONObject z = new JSONObject();
        try {
            z.put("id", newId());
            z.put("date", date);
            z.put("time", time);
            z.put("title", title);
            z.put("cal", cal);
            z.put("done", false);
            z.put("dagdeel", "");
            z.put("soort", "");
            z.put("uitspraak", "");
            z.put("zaken", new JSONArray());
            z.put("checks", new JSONObject());
        } catch (JSONException ignored) {}
        return z;
    }

    static void setZaken(JSONObject z, String[] letters, boolean[] inhoudelijk, String[] notes) {
        try {
            JSONArray zaken = new JSONArray();
            for (int i = 0; i < letters.length; i++) {
                JSONObject k = zaak(letters[i], inhoudelijk[i]);
                if (notes != null && notes[i] != null) k.put("oms", notes[i].trim());
                zaken.put(k);
            }
            z.put("zaken", zaken);
        } catch (JSONException ignored) {}
    }

    static JSONObject zaak(String letter, boolean inh) throws JSONException {
        JSONObject k = new JSONObject();
        k.put("l", letter);
        k.put("inh", inh);
        k.put("naam", "");
        k.put("oms", "");
        return k;
    }

    /** Tekst achter het letterrondje: de korte omschrijving (of leeg). */
    static String zaakLabel(JSONObject k, int i) {
        return k == null ? "" : k.optString("oms").trim();
    }

    /** Oude vinkjes "Vonnis / PV" verdelen over de nieuwe blokken Vonnis en PV. */
    private static void migrate(JSONObject z) {
        JSONObject checks = z.optJSONObject("checks");
        JSONArray zaken = z.optJSONArray("zaken");
        if (checks == null || zaken == null) return;
        try {
            for (int i = 0; i < zaken.length(); i++) {
                String old = "vonnispv:" + i;
                if (!checks.has(old)) continue;
                boolean inh = zaken.optJSONObject(i).optBoolean("inh");
                if (checks.optBoolean(old)) checks.put((inh ? "vonnis:" : "pv:") + i, true);
                checks.remove(old);
            }
        } catch (JSONException ignored) {}
    }

    /** "S (hond geslagen)" of "S". */
    static String letterLabel(JSONObject k) {
        String oms = k.optString("oms").trim();
        return k.optString("l") + (oms.isEmpty() ? "" : " (" + oms + ")");
    }

    /** Verwijdert zaak idx en schuift de vinkjes van latere zaken op. */
    static void removeZaak(JSONObject z, int idx) {
        try {
            JSONArray old = z.optJSONArray("zaken");
            JSONArray nieuw = new JSONArray();
            for (int i = 0; old != null && i < old.length(); i++) if (i != idx) nieuw.put(old.get(i));
            z.put("zaken", nieuw);

            JSONObject checks = z.optJSONObject("checks");
            JSONObject nc = new JSONObject();
            if (checks != null) {
                Iterator<String> it = checks.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    int colon = k.lastIndexOf(':');
                    if (colon < 0) { nc.put(k, checks.get(k)); continue; }
                    int i = Integer.parseInt(k.substring(colon + 1));
                    if (i == idx) continue;
                    String stage = k.substring(0, colon);
                    nc.put(i > idx ? stage + ":" + (i - 1) : k, checks.get(k));
                }
            }
            z.put("checks", nc);
        } catch (Exception ignored) {}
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

    /** "MKC1 · 09:30" of "" */
    static String subtitle(JSONObject z) {
        String t = z.optString("title").trim();
        String time = z.optString("time").trim();
        if (t.isEmpty()) return time;
        return time.isEmpty() ? t : t + "  ·  " + time;
    }
}
