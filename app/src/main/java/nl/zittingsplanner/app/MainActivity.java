package nl.zittingsplanner.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Overzicht: maandkiezer bovenaan en de zittingen als kaartenbak. */
public class MainActivity extends Activity {

    private static final int REQ_CAL = 7;
    /** Hoeveel van elke kaart onder de volgende verdwijnt. */
    private static final int OVERLAP_DP = 46;

    private ScrollView scroll;
    private LinearLayout list;
    private TextView prevMonth, curMonth, nextMonth, curYear;
    private YearMonth month = YearMonth.now();
    private boolean showDone = false;
    private boolean askedFromCard = false;
    private int syncResult = 0;

    /** Kaarten van lopende zittingen met hun datum, voor de maandkiezer. */
    private final List<View> cards = new ArrayList<>();
    private final List<LocalDate> cardDates = new ArrayList<>();
    private boolean firstRender = true;
    private boolean jumping = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        int p = Ui.dp(this, 18);
        root.setPadding(p, Ui.dp(this, 10), p, 0);

        // Titel + ronde plusknop
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(this, "Zittingen", 26, Ui.TEXT, Ui.MEDIUM);
        top.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView plus = Ui.text(this, "+", 28, Ui.TEXT, Ui.LIGHT);
        plus.setGravity(Gravity.CENTER);
        plus.setBackground(Ui.ripple(this, Ui.CARD2, 100, 0));
        plus.setOnClickListener(v -> new NewFlow(this, z -> open(z, 0)).start());
        int s = Ui.dp(this, 52);
        top.addView(plus, new LinearLayout.LayoutParams(s, s));
        root.addView(top);

        root.addView(monthBar());

        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 40));
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        scroll.setOnScrollChangeListener((v, x, y, ox, oy) -> followScroll(y));

        Ui.applyInsets(root);
        setContentView(root);

        if (!CalendarSync.hasPermission(this)) {
            requestPermissions(new String[]{Manifest.permission.READ_CALENDAR}, REQ_CAL);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        syncAndRender();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code != REQ_CAL) return;
        boolean ok = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
        if (!ok && askedFromCard && !shouldShowRequestPermissionRationale(Manifest.permission.READ_CALENDAR)) {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        }
        askedFromCard = false;
        syncAndRender();
    }

    private void syncAndRender() {
        try {
            syncResult = CalendarSync.sync(this);
        } catch (Exception e) {
            syncResult = 0;
        }
        render();
    }

    private void open(JSONObject z, int colorIndex) {
        startActivity(new Intent(this, ZittingActivity.class)
                .putExtra("id", z.optLong("id"))
                .putExtra("color", colorIndex));
    }

    // ---------- maandkiezer ----------

    private View monthBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(Ui.round(this, Ui.CARD, 28, 0));
        int p = Ui.dp(this, 18);
        bar.setPadding(p, Ui.dp(this, 14), p, Ui.dp(this, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 16);
        lp.bottomMargin = Ui.dp(this, 10);
        bar.setLayoutParams(lp);

        prevMonth = Ui.text(this, "", 26, Ui.FAINT, Ui.REGULAR);
        prevMonth.setOnClickListener(v -> jump(month.minusMonths(1)));
        bar.addView(prevMonth, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView left = Ui.text(this, "‹", 26, Ui.DIM, Ui.LIGHT);
        left.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 3));
        left.setOnClickListener(v -> jump(month.minusMonths(1)));
        bar.addView(left);

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setGravity(Gravity.CENTER_HORIZONTAL);
        curMonth = Ui.text(this, "", 34, Ui.TEXT, Ui.DISPLAY);
        mid.addView(curMonth);
        curYear = Ui.text(this, "", 12, Ui.DIM, Ui.MEDIUM);
        curYear.setVisibility(View.GONE);
        mid.addView(curYear);
        mid.setMinimumWidth(Ui.dp(this, 96));
        bar.addView(mid);

        TextView right = Ui.text(this, "›", 26, Ui.DIM, Ui.LIGHT);
        right.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 3));
        right.setOnClickListener(v -> jump(month.plusMonths(1)));
        bar.addView(right);

        nextMonth = Ui.text(this, "", 26, Ui.FAINT, Ui.REGULAR);
        nextMonth.setGravity(Gravity.END);
        nextMonth.setOnClickListener(v -> jump(month.plusMonths(1)));
        bar.addView(nextMonth, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return bar;
    }

    static String mon(YearMonth m) {
        return m.getMonth().getDisplayName(TextStyle.SHORT, Store.NL).replace(".", "").toUpperCase(Store.NL);
    }

    private void showMonth(YearMonth m) {
        month = m;
        prevMonth.setText(mon(m.minusMonths(1)));
        curMonth.setText(mon(m));
        nextMonth.setText(mon(m.plusMonths(1)));
        boolean otherYear = m.getYear() != LocalDate.now().getYear();
        curYear.setText(String.valueOf(m.getYear()));
        curYear.setVisibility(otherYear ? View.VISIBLE : View.GONE);
    }

    /** Maand kiezen en naar de eerste zitting in (of na) die maand scrollen. */
    private void jump(YearMonth m) {
        showMonth(m);
        jumping = true;
        int target = -1;
        for (int i = 0; i < cardDates.size(); i++) {
            if (!cardDates.get(i).isBefore(m.atDay(1))) { target = i; break; }
        }
        int y;
        if (target >= 0) y = cards.get(target).getTop();
        else if (!cards.isEmpty()) y = cards.get(cards.size() - 1).getTop();
        else y = 0;
        scroll.smoothScrollTo(0, Math.max(0, y - Ui.dp(this, 4)));
        scroll.postDelayed(() -> jumping = false, 700);
    }

    /** Tijdens scrollen de maand van de bovenste kaart tonen. */
    private void followScroll(int y) {
        if (jumping || cards.isEmpty()) return;
        int idx = 0;
        for (int i = 0; i < cards.size(); i++) {
            if (cards.get(i).getTop() <= y + Ui.dp(this, 30)) idx = i;
        }
        YearMonth m = YearMonth.from(cardDates.get(idx));
        if (!m.equals(month)) showMonth(m);
    }

    // ---------- lijst ----------

    private void render() {
        list.removeAllViews();
        cards.clear();
        cardDates.clear();
        list.addView(calendarStatus());

        List<JSONObject> all = Store.all(this);
        List<JSONObject> active = new ArrayList<>(), done = new ArrayList<>();
        for (JSONObject z : all) (z.optBoolean("done") ? done : active).add(z);
        Comparator<JSONObject> byDate = (x, y) -> {
            int c = x.optString("date").compareTo(y.optString("date"));
            return c != 0 ? c : x.optString("time").compareTo(y.optString("time"));
        };
        active.sort(byDate);
        done.sort(byDate.reversed());

        if (all.isEmpty()) {
            TextView e = Ui.text(this, "Nog geen zittingen.\n\nTik op  +  om er een te maken.", 16, Ui.DIM, false);
            e.setGravity(Gravity.CENTER);
            e.setPadding(0, Ui.dp(this, 60), 0, 0);
            list.addView(e);
            showMonth(YearMonth.now());
            return;
        }

        for (int i = 0; i < active.size(); i++) {
            JSONObject z = active.get(i);
            View card = card(z, i, i == 0);
            list.addView(card);
            cards.add(card);
            LocalDate d;
            try { d = LocalDate.parse(z.optString("date")); } catch (Exception ex) { d = LocalDate.now(); }
            cardDates.add(d);
        }

        if (!done.isEmpty()) {
            TextView head = Ui.text(this, (showDone ? "▾  " : "▸  ") + "Afgerond (" + done.size() + ")",
                    16, Ui.DIM, Ui.MEDIUM);
            head.setPadding(Ui.dp(this, 6), Ui.dp(this, active.isEmpty() ? 8 : 26), 0, Ui.dp(this, 14));
            head.setOnClickListener(v -> { showDone = !showDone; render(); });
            list.addView(head);
            if (showDone) {
                for (int i = 0; i < done.size(); i++) list.addView(card(done.get(i), -1, i == 0));
            }
        }

        // Eerste keer: naar de eerstvolgende zitting springen
        if (firstRender) {
            firstRender = false;
            LocalDate today = LocalDate.now();
            int idx = -1;
            for (int i = 0; i < cardDates.size(); i++) if (!cardDates.get(i).isBefore(today)) { idx = i; break; }
            if (idx < 0 && !cardDates.isEmpty()) idx = cardDates.size() - 1;
            if (idx >= 0) {
                final YearMonth m = YearMonth.from(cardDates.get(idx));
                showMonth(m);
                list.post(() -> jump(m));
            } else {
                showMonth(YearMonth.now());
            }
        } else {
            showMonth(month);
        }
    }

    private View calendarStatus() {
        String msg;
        boolean clickable = false;
        if (syncResult == CalendarSync.NO_PERMISSION) {
            msg = "Agenda niet gekoppeld — tik om toegang te geven";
            clickable = true;
        } else if (syncResult == CalendarSync.NO_CALENDAR) {
            msg = "Geen agenda 'WERK' gevonden. Wel: " + CalendarSync.foundCalendars;
        } else {
            int n = CalendarSync.upcoming;
            msg = "WERK-agenda  ·  " + n + (n == 1 ? " komende zitting" : " komende zittingen")
                    + (syncResult > 0 ? "  ·  " + syncResult + " nieuw" : "");
        }
        TextView t = Ui.text(this, msg, 13, clickable ? Ui.TEXT : Ui.DIM, clickable);
        t.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), Ui.dp(this, 12));
        if (clickable) {
            t.setOnClickListener(v -> {
                askedFromCard = true;
                requestPermissions(new String[]{Manifest.permission.READ_CALENDAR}, REQ_CAL);
            });
        }
        return t;
    }

    /** Eén kaart: weekdag, grote datum, dagdeel, percentage en volgende stap. */
    private View card(JSONObject z, int colorIndex, boolean first) {
        // Alle zittingen (MK, PR, Kanton) als smalle kaart: "ma 18 jan  |  MK" + dagdeel
        if (true) return smallCard(z, colorIndex, first);
        int[] col = Ui.color(colorIndex);
        int bg = col[0], ink = col[1];

        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        int px = Ui.dp(this, 24);
        c.setPadding(px, Ui.dp(this, 20), px, Ui.dp(this, 20 + OVERLAP_DP));
        c.setBackground(Ui.ripple(this, bg, 30, 0));
        c.setElevation(Ui.dp(this, 3));
        c.setClickable(true);
        c.setOnClickListener(v -> open(z, colorIndex));
        c.setOnLongClickListener(v -> { confirmDelete(z); return true; });

        LocalDate d;
        try { d = LocalDate.parse(z.optString("date")); } catch (Exception e) { d = LocalDate.now(); }
        String weekday = d.getDayOfWeek().getDisplayName(TextStyle.FULL, Store.NL);
        weekday = weekday.substring(0, 1).toUpperCase(Store.NL) + weekday.substring(1);

        // Rij 1: weekdag + dagdeel
        LinearLayout r1 = new LinearLayout(this);
        r1.setOrientation(LinearLayout.HORIZONTAL);
        r1.setGravity(Gravity.CENTER_VERTICAL);
        r1.addView(Ui.text(this, weekday, 17, ink, Ui.REGULAR),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        String dd = Store.dagdeel(z);
        if (!dd.isEmpty()) r1.addView(Ui.chip(this, dd, ink, bg));
        c.addView(r1);

        // Rij 2: grote datum + percentage
        int[] cnt = Stages.countAll(z);
        int pct = cnt[1] == 0 ? 0 : Math.round(100f * cnt[0] / cnt[1]);
        boolean klaar = cnt[1] > 0 && cnt[0] == cnt[1];
        LinearLayout r2 = new LinearLayout(this);
        r2.setOrientation(LinearLayout.HORIZONTAL);
        r2.setGravity(Gravity.BOTTOM);
        r2.setPadding(0, Ui.dp(this, 6), 0, 0);
        String date = d.getDayOfMonth() + " " + mon(YearMonth.from(d));
        r2.addView(Ui.text(this, date, 46, ink, Ui.LIGHT),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView pctView = Ui.text(this, klaar ? "✓" : pct + "%", 30, ink, Ui.DISPLAY);
        pctView.setPadding(0, 0, 0, Ui.dp(this, 4));
        r2.addView(pctView);
        c.addView(r2);

        // Rij 3: volgende stap
        JSONArray zaken = z.optJSONArray("zaken");
        String next;
        if (klaar) next = "Alles afgevinkt";
        else next = "Volgende  ·  " + Stages.next(z).title;
        TextView nv = Ui.text(this, next, 15, Ui.alpha(ink, 0.85f), Ui.MEDIUM);
        nv.setPadding(0, Ui.dp(this, 12), 0, 0);
        c.addView(nv);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        if (!first) lp.topMargin = -Ui.dp(this, OVERLAP_DP);
        c.setLayoutParams(lp);
        return c;
    }

    /** Smalle kaart met alleen "Maandag 18 jan  |  PR ochtend". */
    private View smallCard(JSONObject z, int colorIndex, boolean first) {
        int[] col = Ui.color(colorIndex);
        int bg = col[0], ink = col[1];
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.HORIZONTAL);
        c.setGravity(Gravity.CENTER_VERTICAL);
        int px = Ui.dp(this, 24);
        c.setPadding(px, Ui.dp(this, 16), px, Ui.dp(this, 16 + OVERLAP_DP));
        c.setBackground(Ui.ripple(this, bg, 26, 0));
        c.setElevation(Ui.dp(this, 3));
        c.setClickable(true);
        c.setOnClickListener(v -> open(z, colorIndex));
        c.setOnLongClickListener(v -> { confirmDelete(z); return true; });

        LocalDate d;
        try { d = LocalDate.parse(z.optString("date")); } catch (Exception e) { d = LocalDate.now(); }
        // "ma 18 jan  |  PR" met rechts het donkere dagdeel-knopje, net als bij MK
        String wd = d.getDayOfWeek().getDisplayName(TextStyle.SHORT, Store.NL).replace(".", "").toLowerCase(Store.NL);
        if (wd.length() > 2) wd = wd.substring(0, 2);
        String mon = d.getMonth().getDisplayName(TextStyle.SHORT, Store.NL).replace(".", "");
        // Vaste kolommen, zodat alles op elke kaart precies onder elkaar staat
        addCol(c, wd, ink, 30, Gravity.START);
        addCol(c, String.valueOf(d.getDayOfMonth()), ink, 26, Gravity.END);
        addCol(c, mon, ink, 46, Gravity.START).setPadding(Ui.dp(this, 7), 0, 0, 0);
        View line = new View(this);
        line.setBackgroundColor(Ui.alpha(ink, 0.35f));
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(Ui.dp(this, 1.5f), Ui.dp(this, 22));
        ll.leftMargin = Ui.dp(this, 6);
        ll.rightMargin = Ui.dp(this, 16);
        c.addView(line, ll);
        TextView so = Ui.text(this, Store.soortLabel(z), 17, ink, Ui.MEDIUM);
        c.addView(so, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        String dd = Store.dagdeel(z);
        if (!dd.isEmpty()) {
            TextView chip = Ui.chip(this, dd, ink, bg);
            c.addView(chip, new LinearLayout.LayoutParams(Ui.dp(this, 92), LinearLayout.LayoutParams.WRAP_CONTENT));
        }

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        if (!first) lp.topMargin = -Ui.dp(this, OVERLAP_DP);
        c.setLayoutParams(lp);
        return c;
    }

    private TextView addCol(LinearLayout row, String text, int color, int widthDp, int gravity) {
        TextView t = Ui.text(this, text, 17, color, Ui.REGULAR);
        t.setFontFeatureSettings("tnum");
        t.setGravity(gravity);
        t.setSingleLine(true);
        row.addView(t, new LinearLayout.LayoutParams(Ui.dp(this, widthDp), LinearLayout.LayoutParams.WRAP_CONTENT));
        return t;
    }

    private void confirmDelete(JSONObject z) {
        new AlertDialog.Builder(this, R.style.DialogTheme)
                .setTitle("Zitting verwijderen?")
                .setMessage(Store.niceDate(z.optString("date")))
                .setPositiveButton("Verwijderen", (dlg, w) -> {
                    Store.delete(this, z);
                    render();
                })
                .setNegativeButton("Annuleren", null)
                .show();
    }
}
