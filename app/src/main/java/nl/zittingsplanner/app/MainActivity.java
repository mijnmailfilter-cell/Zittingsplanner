package nl.zittingsplanner.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.content.res.ColorStateList;
import android.Manifest;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.Settings;
import android.widget.CheckBox;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/** Overzicht van alle zittingen + knop voor een nieuwe zitting. */
public class MainActivity extends Activity {

    private LinearLayout list;
    private boolean showDone = false;
    private int syncResult = 0;
    private static final int REQ_CAL = 7;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        int p = Ui.dp(this, 16);
        root.setPadding(p, p, p, p);

        TextView title = Ui.text(this, "Zittingsplanner", 28, Ui.TEXT, true);
        title.setPadding(Ui.dp(this, 4), Ui.dp(this, 8), 0, Ui.dp(this, 12));
        root.addView(title);

        ScrollView sv = new ScrollView(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView add = Ui.button(this, "＋  Nieuwe zitting", Ui.ACCENT, 19);
        add.setTextColor(Ui.BG);
        int h = Ui.dp(this, 18);
        add.setPadding(0, h, 0, h);
        add.setOnClickListener(v -> new NewFlow(this, z -> open(z.optLong("id"))).start());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 12);
        root.addView(add, lp);

        Ui.applyInsets(root);
        setContentView(root);

        if (!CalendarSync.hasPermission(this)) {
            requestPermissions(new String[]{Manifest.permission.READ_CALENDAR}, REQ_CAL);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == REQ_CAL) {
            boolean ok = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
            if (!ok && !shouldShowRequestPermissionRationale(Manifest.permission.READ_CALENDAR)
                    && askedFromCard) {
                // Definitief geweigerd: naar de app-instellingen
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
            }
            askedFromCard = false;
            syncAndRender();
        }
    }

    private boolean askedFromCard = false;

    private void syncAndRender() {
        try {
            syncResult = CalendarSync.sync(this);
        } catch (Exception e) {
            syncResult = 0;
        }
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        syncAndRender();
    }

    private void open(long id) {
        startActivity(new Intent(this, ZittingActivity.class).putExtra("id", id));
    }

    private void render() {
        list.removeAllViews();
        list.addView(calendarStatus());

        List<JSONObject> all = Store.all(this);
        List<JSONObject> active = new java.util.ArrayList<>(), done = new java.util.ArrayList<>();
        for (JSONObject z : all) (z.optBoolean("done") ? done : active).add(z);
        // Lopend: eerstvolgende bovenaan. Afgerond: meest recente bovenaan.
        java.util.Comparator<JSONObject> byDate = (x, y) -> {
            int c = x.optString("date").compareTo(y.optString("date"));
            return c != 0 ? c : x.optString("time").compareTo(y.optString("time"));
        };
        active.sort(byDate);
        done.sort(byDate.reversed());

        if (all.isEmpty()) {
            TextView e = Ui.text(this,
                    "Nog geen zittingen.\n\nTik op  ＋ Nieuwe zitting  om te beginnen.",
                    16, Ui.DIM, false);
            e.setGravity(Gravity.CENTER);
            e.setPadding(0, Ui.dp(this, 60), 0, 0);
            list.addView(e);
            return;
        }
        for (JSONObject z : active) list.addView(card(z, false));

        if (!done.isEmpty()) {
            TextView head = Ui.text(this, (showDone ? "▾  " : "▸  ") + "Afgerond (" + done.size() + ")",
                    17, Ui.DIM, true);
            int p = Ui.dp(this, 6);
            head.setPadding(p, Ui.dp(this, 14), p, Ui.dp(this, 14));
            head.setOnClickListener(v -> { showDone = !showDone; render(); });
            list.addView(head);
            if (showDone) for (JSONObject z : done) list.addView(card(z, true));
        }
    }

    private View calendarStatus() {
        String msg;
        boolean clickable = false;
        if (syncResult == CalendarSync.NO_PERMISSION) {
            msg = "📅  Agenda niet gekoppeld — tik om toegang te geven";
            clickable = true;
        } else if (syncResult == CalendarSync.NO_CALENDAR) {
            msg = "📅  Geen agenda 'WERK' gevonden. Wel: " + CalendarSync.foundCalendars;
        } else {
            int n = CalendarSync.upcoming;
            msg = "📅  WERK-agenda  ·  " + n + (n == 1 ? " komende MK-zitting" : " komende MK-zittingen")
                    + (syncResult > 0 ? "  ·  " + syncResult + " nieuw" : "");
        }
        TextView t = Ui.text(this, msg, 13, clickable ? Ui.ACCENT : Ui.DIM, clickable);
        int p = Ui.dp(this, 6);
        t.setPadding(p, 0, p, Ui.dp(this, 10));
        if (clickable) {
            t.setOnClickListener(v -> {
                askedFromCard = true;
                requestPermissions(new String[]{Manifest.permission.READ_CALENDAR}, REQ_CAL);
            });
        }
        return t;
    }

    private View card(JSONObject z, boolean isDone) {
        long id = z.optLong("id");
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 16);
        c.setPadding(p, p, p, p);
        c.setBackground(Ui.ripple(this, Ui.CARD, 18, Ui.STROKE));
        c.setClickable(true);
        c.setOnClickListener(v -> open(id));
        c.setOnLongClickListener(v -> { confirmDelete(z); return true; });

        // Bovenste regel: (MKC1 · 09:30) + datum, rechts het afvinkje voor de hele zitting
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        String sub = Store.subtitle(z);
        if (!sub.isEmpty()) titles.addView(Ui.text(this, sub, 14, Ui.ACCENT, true));
        titles.addView(Ui.text(this, Store.niceDate(z.optString("date")), 18, Ui.TEXT, true));
        top.addView(titles, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        CheckBox doneCb = new CheckBox(this);
        doneCb.setButtonTintList(ColorStateList.valueOf(Ui.OK));
        doneCb.setScaleX(1.3f);
        doneCb.setScaleY(1.3f);
        doneCb.setChecked(isDone);
        doneCb.setOnClickListener(v -> {
            try { z.put("done", doneCb.isChecked()); } catch (org.json.JSONException ignored) {}
            Store.put(this, z);
            render();
        });
        top.addView(doneCb);
        c.addView(top);

        // Zaken als letters, met aantallen
        JSONArray zaken = z.optJSONArray("zaken");
        int inh = 0, pf = 0;
        LinearLayout letters = new LinearLayout(this);
        letters.setOrientation(LinearLayout.HORIZONTAL);
        letters.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        for (int i = 0; zaken != null && i < zaken.length(); i++) {
            JSONObject k = zaken.optJSONObject(i);
            boolean isInh = k.optBoolean("inh");
            if (isInh) inh++; else pf++;
            TextView bdg = Ui.badge(this, k.optString("l"), isInh);
            bdg.setTextSize(13);
            int s = Ui.dp(this, 26);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(s, s);
            lp.rightMargin = Ui.dp(this, 5);
            letters.addView(bdg, lp);
        }
        if (zaken == null || zaken.length() == 0) {
            TextView todo = Ui.text(this, "Zaken nog invullen  ›", 15, Ui.ACCENT, true);
            todo.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 6));
            c.addView(todo);
        } else {
            c.addView(letters);
        }

        int n = inh + pf;
        if (n > 0) c.addView(Ui.text(this, n + (n == 1 ? " zaak" : " zaken") + "  ·  "
                + inh + " inhoudelijk  ·  " + pf + " proforma", 13, Ui.DIM, false));

        int[] cnt = Stages.countAll(z);
        int pct = cnt[1] == 0 ? 0 : Math.round(100f * cnt[0] / cnt[1]);
        boolean klaar = cnt[0] == cnt[1];

        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(pct);
        bar.setProgressTintList(ColorStateList.valueOf(klaar ? Ui.OK : Ui.ACCENT));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF2E3746));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 8));
        blp.topMargin = Ui.dp(this, 12);
        c.addView(bar, blp);

        Stages.Stage next = Stages.next(z);
        String status = isDone ? "✓  Zitting afgerond" + (klaar ? "" : "   ·   " + pct + "% afgevinkt")
                : klaar ? "✓  Alles afgevinkt" : pct + "%   ·   Volgende: " + next.title;
        TextView st = Ui.text(this, status, 14, (klaar || isDone) ? Ui.OK : Ui.TEXT, false);
        st.setPadding(0, Ui.dp(this, 8), 0, 0);
        c.addView(st);

        if (isDone) c.setAlpha(0.5f);
        FrameLayout wrap = new FrameLayout(this);
        wrap.setPadding(0, 0, 0, Ui.dp(this, 12));
        wrap.addView(c);
        return wrap;
    }

    private void confirmDelete(JSONObject z) {
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Zitting verwijderen?")
                .setMessage(Store.niceDate(z.optString("date")))
                .setPositiveButton("Verwijderen", (d, w) -> {
                    Store.delete(this, z);
                    render();
                })
                .setNegativeButton("Annuleren", null)
                .show();
    }
}
