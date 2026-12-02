package nl.zittingsplanner.app;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Haalt komende afspraken uit de agenda "WERK" waarvan de titel met "MK" begint
 * en maakt daar automatisch een zitting van.
 */
final class CalendarSync {
    private CalendarSync() {}

    static final int NO_PERMISSION = -1;
    static final int NO_CALENDAR = -2;

    /** Namen van gevonden agenda's als WERK niet gevonden wordt (voor de melding). */
    static String foundCalendars = "";
    /** Aantal komende MK-afspraken bij de laatste keer zoeken. */
    static int upcoming = 0;

    static boolean hasPermission(Context c) {
        return c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED;
    }

    /** "" = MK-zitting, "PR" / "PR gedetineerd" / "Kanton" = korte lijst, null = geen zitting. */
    static String soort(String title) {
        String u = title.trim().toUpperCase(Locale.ROOT);
        if (u.startsWith("MK")) return "";
        // "PR" als los woord (dus niet "Privé")
        if (u.equals("PR") || (u.startsWith("PR") && !Character.isLetter(u.charAt(2)))) {
            return u.contains("GEDET") ? "PR gedetineerd" : "PR";
        }
        if (u.startsWith("KANTON")) return "Kanton";
        return null;
    }

    /** Afspraak-sleutels van een zitting (ook de oude losse sleutel uit versie 2). */
    private static Set<String> events(JSONObject z) {
        Set<String> out = new LinkedHashSet<>();
        String cal = z.optString("cal");
        if (cal.startsWith("e")) out.add(cal);
        JSONArray a = z.optJSONArray("events");
        for (int i = 0; a != null && i < a.length(); i++) out.add(a.optString(i));
        return out;
    }

    private static boolean intersects(Set<String> a, Set<String> b) {
        for (String x : b) if (a.contains(x)) return true;
        return false;
    }

    /** Nog niets ingevuld of afgevinkt. */
    private static boolean isEmpty(JSONObject z) {
        JSONArray zaken = z.optJSONArray("zaken");
        JSONObject checks = z.optJSONObject("checks");
        return (zaken == null || zaken.length() == 0) && (checks == null || checks.length() == 0)
                && z.optString("uitspraak").trim().isEmpty() && !z.optBoolean("done");
    }

    /** @return aantal nieuw aangemaakte zittingen, of NO_PERMISSION / NO_CALENDAR. */
    static synchronized int sync(Context c) {
        if (!hasPermission(c)) return NO_PERMISSION;
        ContentResolver cr = c.getContentResolver();

        // 1. Agenda('s) met de naam WERK zoeken
        List<Long> exact = new ArrayList<>(), loose = new ArrayList<>();
        Set<String> names = new LinkedHashSet<>();
        try (Cursor cur = cr.query(CalendarContract.Calendars.CONTENT_URI,
                new String[]{CalendarContract.Calendars._ID,
                        CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                        CalendarContract.Calendars.ACCOUNT_NAME},
                null, null, null)) {
            while (cur != null && cur.moveToNext()) {
                long id = cur.getLong(0);
                String name = cur.getString(1) == null ? "" : cur.getString(1).trim();
                String acc = cur.getString(2) == null ? "" : cur.getString(2).trim();
                names.add(name);
                if (name.equalsIgnoreCase("werk") || acc.equalsIgnoreCase("werk")) exact.add(id);
                else if (name.toLowerCase(Locale.ROOT).contains("werk")
                        || acc.toLowerCase(Locale.ROOT).contains("werk")) loose.add(id);
            }
        }
        List<Long> ids = exact.isEmpty() ? loose : exact;
        if (ids.isEmpty()) {
            foundCalendars = String.join(", ", names);
            return NO_CALENDAR;
        }

        // 2. Komende afspraken (een jaar vooruit)
        // Vanaf vandaag 00:00, zodat ochtend en middag van vandaag samen blijven
        long now = java.time.LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        Uri.Builder ub = CalendarContract.Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(ub, now);
        ContentUris.appendId(ub, now + 400L * 24 * 3600 * 1000);
        StringBuilder sel = new StringBuilder(CalendarContract.Instances.CALENDAR_ID + " IN (");
        for (int i = 0; i < ids.size(); i++) sel.append(i == 0 ? "" : ",").append(ids.get(i));
        sel.append(")");

        // 3. Afspraken per dag (en per soort) bundelen (ochtend + middag = één zitting).
        //    MK = zitting met zaken; PR / PR gedetineerd / Kanton = korte afvinklijst.
        Map<String, String[]> perDay = new LinkedHashMap<>();      // groep -> {tijd, titel, datum, soort}
        Map<String, Set<String>> evPerDay = new LinkedHashMap<>(); // datum -> afspraak-sleutels
        Map<String, boolean[]> partsPerDay = new LinkedHashMap<>(); // datum -> {ochtend, middag}
        try (Cursor cur = cr.query(ub.build(),
                new String[]{CalendarContract.Instances.EVENT_ID,
                        CalendarContract.Instances.BEGIN,
                        CalendarContract.Instances.TITLE,
                        CalendarContract.Instances.RRULE,
                        CalendarContract.Instances.ALL_DAY,
                        CalendarContract.Instances.END},
                sel.toString(), null, CalendarContract.Instances.BEGIN + " ASC")) {
            while (cur != null && cur.moveToNext()) {
                String title = cur.getString(2) == null ? "" : cur.getString(2).trim();
                String soort = soort(title);
                if (soort == null) continue;
                long begin = cur.getLong(1);
                if (begin < now) continue;
                long eventId = cur.getLong(0);
                boolean allDay = cur.getInt(4) == 1;
                LocalDateTime dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(begin),
                        allDay ? ZoneOffset.UTC : ZoneId.systemDefault());
                String date = dt.toLocalDate().toString();
                String time = allDay ? "" : String.format(Locale.ROOT, "%02d:%02d", dt.getHour(), dt.getMinute());
                String rrule = cur.getString(3);
                String ev = (rrule == null || rrule.isEmpty()) ? "e" + eventId : "e" + eventId + ":" + date;
                // Gesorteerd op begintijd, dus de eerste van de dag (ochtend) bepaalt tijd en titel
                String group = soort.isEmpty() ? date : date + ":" + soort;
                if (!perDay.containsKey(group)) perDay.put(group, new String[]{time, title, date, soort});
                evPerDay.computeIfAbsent(group, d -> new LinkedHashSet<>()).add(ev);

                // Ochtend = begint vóór 12:30; middag = loopt na 13:00 door. Hele-dag-afspraak = beide.
                boolean[] parts = partsPerDay.computeIfAbsent(group, d -> new boolean[2]);
                if (allDay) {
                    parts[0] = parts[1] = true;
                } else {
                    LocalDateTime end = LocalDateTime.ofInstant(Instant.ofEpochMilli(cur.getLong(5)), ZoneId.systemDefault());
                    int bMin = dt.getHour() * 60 + dt.getMinute();
                    int eMin = end.toLocalDate().isAfter(dt.toLocalDate()) ? 24 * 60 : end.getHour() * 60 + end.getMinute();
                    if (bMin < 12 * 60 + 30) parts[0] = true;
                    if (eMin > 13 * 60) parts[1] = true;
                }
            }
        }

        List<JSONObject> all = Store.all(c);
        Set<String> dismissed = Store.dismissed(c);
        int added = 0;
        boolean changed = false;

        for (Map.Entry<String, String[]> e : perDay.entrySet()) {
            String group = e.getKey(), time = e.getValue()[0], title = e.getValue()[1];
            String date = e.getValue()[2], soort = e.getValue()[3];
            Set<String> evs = evPerDay.get(group);
            boolean[] parts = partsPerDay.get(group);
            String dd = (parts[0] && parts[1]) ? "Hele dag" : parts[0] ? "Ochtend" : "Middag";
            String key = "d" + group;
            try {
                // Bestaande zitting: zelfde dag, of (verplaatst) een van dezelfde afspraken
                JSONObject match = null;
                for (JSONObject z : all) if (key.equals(z.optString("cal"))) { match = z; break; }
                if (match == null) {
                    for (JSONObject z : all) {
                        if (z.optString("cal").isEmpty()) continue;
                        if (intersects(events(z), evs)) { match = z; break; }
                    }
                }
                if (match != null) {
                    if (!date.equals(match.optString("date")) || !time.equals(match.optString("time"))
                            || !title.equals(match.optString("title")) || !key.equals(match.optString("cal"))) {
                        match.put("date", date);
                        match.put("time", time);
                        match.put("title", title);
                        match.put("cal", key);
                        changed = true;
                    }
                    if (!soort.equals(match.optString("soort"))) {
                        match.put("soort", soort);
                        changed = true;
                    }
                    match.put("events", new JSONArray(evs));
                    // Dagdeel uit de agenda, tenzij je het zelf hebt aangepast en de agenda niet veranderde
                    if (!dd.equals(match.optString("dagdeelCal"))) {
                        match.put("dagdeel", dd);
                        match.put("dagdeelCal", dd);
                        changed = true;
                    }
                } else if (!dismissed.contains(key) && !intersects(dismissed, evs)) {
                    JSONObject z = Store.create(date, time, title, key);
                    z.put("events", new JSONArray(evs));
                    z.put("soort", soort);
                    z.put("dagdeel", dd);
                    z.put("dagdeelCal", dd);
                    all.add(z);
                    match = z;
                    added++;
                    changed = true;
                }
                // Dubbele zittingen van dezelfde dag uit de vorige versie opruimen (alleen als ze leeg zijn)
                if (match != null) {
                    Iterator<JSONObject> it = all.iterator();
                    while (it.hasNext()) {
                        JSONObject z = it.next();
                        if (z == match || !z.optString("cal").startsWith("e")) continue;
                        if (!intersects(events(z), evs) || !isEmpty(z)) continue;
                        it.remove();
                        changed = true;
                    }
                }
            } catch (JSONException ignored) {}
        }
        int count = perDay.size();
        upcoming = count;
        if (changed) Store.saveAll(c, all);
        return added;
    }
}
