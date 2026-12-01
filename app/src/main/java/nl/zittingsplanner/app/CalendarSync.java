package nl.zittingsplanner.app;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;

import org.json.JSONException;
import org.json.JSONObject;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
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
        long now = System.currentTimeMillis();
        Uri.Builder ub = CalendarContract.Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(ub, now);
        ContentUris.appendId(ub, now + 400L * 24 * 3600 * 1000);
        StringBuilder sel = new StringBuilder(CalendarContract.Instances.CALENDAR_ID + " IN (");
        for (int i = 0; i < ids.size(); i++) sel.append(i == 0 ? "" : ",").append(ids.get(i));
        sel.append(")");

        List<JSONObject> all = Store.all(c);
        Set<String> dismissed = Store.dismissed(c);
        int added = 0, count = 0;
        boolean changed = false;

        try (Cursor cur = cr.query(ub.build(),
                new String[]{CalendarContract.Instances.EVENT_ID,
                        CalendarContract.Instances.BEGIN,
                        CalendarContract.Instances.TITLE,
                        CalendarContract.Instances.RRULE,
                        CalendarContract.Instances.ALL_DAY},
                sel.toString(), null, CalendarContract.Instances.BEGIN + " ASC")) {
            while (cur != null && cur.moveToNext()) {
                String title = cur.getString(2) == null ? "" : cur.getString(2).trim();
                if (!title.toUpperCase(Locale.ROOT).startsWith("MK")) continue;
                long begin = cur.getLong(1);
                if (begin < now) continue;
                count++;
                long eventId = cur.getLong(0);
                boolean allDay = cur.getInt(4) == 1;
                LocalDateTime dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(begin),
                        allDay ? ZoneOffset.UTC : ZoneId.systemDefault());
                String date = dt.toLocalDate().toString();
                String time = allDay ? "" : String.format(Locale.ROOT, "%02d:%02d", dt.getHour(), dt.getMinute());
                String rrule = cur.getString(3);
                String key = (rrule == null || rrule.isEmpty()) ? "e" + eventId : "e" + eventId + ":" + date;

                JSONObject existing = null;
                for (JSONObject z : all) if (key.equals(z.optString("cal"))) { existing = z; break; }
                try {
                    if (existing != null) {
                        // Afspraak verplaatst of hernoemd: bijwerken
                        if (!date.equals(existing.optString("date")) || !time.equals(existing.optString("time"))
                                || !title.equals(existing.optString("title"))) {
                            existing.put("date", date);
                            existing.put("time", time);
                            existing.put("title", title);
                            changed = true;
                        }
                    } else if (!dismissed.contains(key)) {
                        all.add(Store.create(date, time, title, key));
                        added++;
                        changed = true;
                    }
                } catch (JSONException ignored) {}
            }
        }
        upcoming = count;
        if (changed) Store.saveAll(c, all);
        return added;
    }
}
