package nl.zittingsplanner.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** De afvinklijst van één zitting. */
public class ZittingActivity extends Activity {

    private JSONObject z;
    private JSONArray zaken;
    private JSONObject checks;

    private TextView dateView, totalView;
    private ProgressBar totalBar;

    /** Per stadium: de teller in de kop + titel. */
    private final List<Runnable> counterUpdaters = new ArrayList<>();
    /** Per zaak: de ondertitels die de naam tonen. */
    private final List<List<TextView>> subsPerZaak = new ArrayList<>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        z = Store.get(this, getIntent().getLongExtra("id", -1));
        if (z == null) { finish(); return; }
        zaken = z.optJSONArray("zaken");
        if (zaken == null) zaken = new JSONArray();
        checks = z.optJSONObject("checks");
        if (checks == null) {
            checks = new JSONObject();
            try { z.put("checks", checks); } catch (JSONException ignored) {}
        }
        for (int i = 0; i < zaken.length(); i++) subsPerZaak.add(new ArrayList<>());
        int[] col = Ui.color(Store.colorIndex(this, z));
        bg = col[0];
        ink = col[1];

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        root.addView(header());

        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 14);
        body.setPadding(p, Ui.dp(this, 4), p, Ui.dp(this, 32));
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));


        if (Stages.isSimple(z)) {
            body.addView(simpleList());
        } else {
            for (Stages.Stage s : Stages.LIST) {
                int[] c = Stages.count(s, z);
                if (c[1] == 0) continue; // bv. geen vonnissen: stadium weglaten
                body.addView(section(s));
            }
        }

        TextView del = Ui.button(this, "Zitting verwijderen", Ui.BG, 15);
        del.setTextColor(Ui.DANGER);
        del.setOnClickListener(v -> confirmDelete());
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dl.topMargin = Ui.dp(this, 20);
        body.addView(del, dl);

        Ui.applyInsets(root);
        setContentView(root);
        refreshCounts();
    }

    // ---------- kop ----------

    private int bg, ink;
    private TextView dagdeelChip;

    private View header() {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.VERTICAL);
        h.setBackground(Ui.round(this, bg, 30, 0));
        int p = Ui.dp(this, 22);
        h.setPadding(p, Ui.dp(this, 10), p, Ui.dp(this, 20));
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        int m = Ui.dp(this, 14);
        hl.setMargins(m, Ui.dp(this, 6), m, Ui.dp(this, 4));
        h.setLayoutParams(hl);

        // Terug + zitting afgerond
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = Ui.text(this, "‹", 34, ink, Ui.LIGHT);
        back.setPadding(0, 0, Ui.dp(this, 20), Ui.dp(this, 6));
        back.setOnClickListener(v -> finish());
        top.addView(back);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView doneChip = Ui.chip(this, "", ink, bg);
        Runnable paintDone = () -> {
            boolean on = z.optBoolean("done");
            doneChip.setText(on ? "✓  Zitting afgerond" : "○  Zitting afronden");
            doneChip.setBackground(Ui.ripple(this, on ? ink : Ui.alpha(ink, 0.12f), 100, 0));
            doneChip.setTextColor(on ? bg : ink);
        };
        paintDone.run();
        doneChip.setOnClickListener(v -> {
            try { z.put("done", !z.optBoolean("done")); } catch (JSONException ignored) {}
            save();
            paintDone.run();
        });
        top.addView(doneChip);
        h.addView(top);

        // Weekdag + dagdeel
        LocalDate d;
        try { d = LocalDate.parse(z.optString("date")); } catch (Exception e) { d = LocalDate.now(); }
        LinearLayout r1 = new LinearLayout(this);
        r1.setOrientation(LinearLayout.HORIZONTAL);
        r1.setGravity(Gravity.CENTER_VERTICAL);
        r1.setPadding(0, Ui.dp(this, 6), 0, 0);
        weekdayView = Ui.text(this, dayLine(d), 18, ink, Ui.REGULAR);
        r1.addView(weekdayView, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        dagdeelChip = Ui.chip(this, "", ink, bg);
        paintDagdeel();
        dagdeelChip.setOnClickListener(v -> pickDagdeel());
        r1.addView(dagdeelChip);
        h.addView(r1);

        // Grote datum + percentage
        LinearLayout r2 = new LinearLayout(this);
        r2.setOrientation(LinearLayout.HORIZONTAL);
        r2.setGravity(Gravity.BOTTOM);
        r2.setPadding(0, Ui.dp(this, 6), 0, 0);
        dateView = Ui.text(this, bigDate(d), 52, ink, Ui.LIGHT);
        dateView.setOnClickListener(v -> pickDate());
        r2.addView(dateView, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        totalView = Ui.text(this, "", 32, ink, Ui.DISPLAY);
        totalView.setPadding(0, 0, 0, Ui.dp(this, 6));
        r2.addView(totalView);
        h.addView(r2);

        totalBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        totalBar.setMax(100);
        totalBar.setProgressTintList(ColorStateList.valueOf(ink));
        totalBar.setProgressBackgroundTintList(ColorStateList.valueOf(Ui.alpha(ink, 0.25f)));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 6));
        blp.topMargin = Ui.dp(this, 14);
        h.addView(totalBar, blp);

        return h;
    }

    private TextView weekdayView;

    /** "Maandag" of, bij PR/Kanton, "Maandag  ·  PR". */
    private String dayLine(LocalDate d) {
        String soort = z.optString("soort").trim();
        return weekday(d) + (soort.isEmpty() ? "" : "  ·  " + soort);
    }

    /** PR / Kanton: één kaart met de hele afvinklijst. */
    private View simpleList() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(this, Ui.CARD, 24, 0));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 10);
        card.setLayoutParams(clp);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Ui.dp(this, 16), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        TextView title = Ui.text(this, "Afvinklijst", 17, Ui.TEXT, Ui.MEDIUM);
        head.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView counter = Ui.text(this, "", 14, Ui.DIM, true);
        head.addView(counter);
        final List<CheckBox> boxes = new ArrayList<>();
        final CheckBox all = new CheckBox(this);
        all.setButtonTintList(ColorStateList.valueOf(ink));
        all.setScaleX(1.25f);
        all.setScaleY(1.25f);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        alp.leftMargin = Ui.dp(this, 10);
        head.addView(all, alp);
        all.setOnClickListener(v -> {
            boolean on = all.isChecked();
            for (CheckBox cb : boxes) cb.setChecked(on);
        });
        card.addView(head);

        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), Ui.dp(this, 8));
        for (Stages.Stage st : Stages.SIMPLE) rows.addView(checkRow(st.id, null, st.title, null, -1, boxes));
        card.addView(rows);

        counterUpdaters.add(() -> {
            int[] c = Stages.countAll(z);
            boolean klaar = c[0] == c[1];
            counter.setText((klaar ? "✓  " : "") + c[0] + "/" + c[1]);
            counter.setTextColor(klaar ? Ui.OK : Ui.DIM);
            title.setTextColor(klaar ? Ui.OK : Ui.TEXT);
            all.setChecked(klaar);
        });
        return card;
    }

    private static String weekday(LocalDate d) {
        String w = d.getDayOfWeek().getDisplayName(java.time.format.TextStyle.FULL, Store.NL);
        return w.substring(0, 1).toUpperCase(Store.NL) + w.substring(1);
    }

    private static String bigDate(LocalDate d) {
        return d.getDayOfMonth() + " " + MainActivity.mon(java.time.YearMonth.from(d));
    }

    private void paintDagdeel() {
        String dd = Store.dagdeel(z);
        dagdeelChip.setText(dd.isEmpty() ? "+ Dagdeel" : dd);
        dagdeelChip.setBackground(Ui.ripple(this, dd.isEmpty() ? Ui.alpha(ink, 0.12f) : ink, 100, 0));
        dagdeelChip.setTextColor(dd.isEmpty() ? ink : bg);
    }

    private void pickDagdeel() {
        new AlertDialog.Builder(this, R.style.DialogTheme)
                .setTitle("Wanneer is de zitting?")
                .setItems(Store.DAGDELEN, (dlg, which) -> {
                    try { z.put("dagdeel", Store.DAGDELEN[which]); } catch (JSONException ignored) {}
                    save();
                    paintDagdeel();
                })
                .show();
    }

    private void pickDate() {
        LocalDate d;
        try { d = LocalDate.parse(z.optString("date")); } catch (Exception e) { d = LocalDate.now(); }
        new DatePickerDialog(this, R.style.DialogTheme,
                (view, y, m, day) -> {
                    LocalDate nd = LocalDate.of(y, m + 1, day);
                    try { z.put("date", nd.toString()); } catch (JSONException ignored) {}
                    save();
                    dateView.setText(bigDate(nd));
                    weekdayView.setText(dayLine(nd));
                }, d.getYear(), d.getMonthValue() - 1, d.getDayOfMonth()).show();
    }

    // ---------- stadium ----------

    private View section(Stages.Stage s) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(this, Ui.CARD, 24, 0));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 10);
        card.setLayoutParams(clp);

        // Kop: titel + teller. Tik = in-/uitklappen.
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        int p = Ui.dp(this, 16);
        head.setPadding(p, Ui.dp(this, 14), p, Ui.dp(this, 14));
        TextView title = Ui.text(this, s.title, 17, Ui.TEXT, Ui.MEDIUM);
        head.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView counter = Ui.text(this, "", 14, Ui.DIM, true);
        head.addView(counter);
        final List<CheckBox> rowBoxes = new ArrayList<>();
        final CheckBox all;
        if (s.type == Stages.ALL || s.type == Stages.VONNIS || s.type == Stages.PROFORMA) {
            // Eén vinkje dat de hele categorie in één keer (af)vinkt
            all = new CheckBox(this);
            all.setButtonTintList(ColorStateList.valueOf(ink));
            all.setScaleX(1.25f);
            all.setScaleY(1.25f);
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            alp.leftMargin = Ui.dp(this, 10);
            head.addView(all, alp);
            all.setOnClickListener(v -> {
                boolean on = all.isChecked();
                for (CheckBox cb : rowBoxes) cb.setChecked(on);
            });
            head.setPadding(head.getPaddingLeft(), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        } else {
            all = null;
        }
        card.addView(head);

        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), Ui.dp(this, 8));
        card.addView(rows);

        switch (s.type) {
            case Stages.APPOINT:
                rows.addView(appointRow());
                break;
            case Stages.ONE_NAME:
                rows.addView(oneNameRow());
                break;
            case Stages.NAMES:
                for (int i = 0; i < zaken.length(); i++) rows.addView(nameRow(i));
                break;
            default:
                for (int i = 0; i < zaken.length(); i++) {
                    JSONObject k = zaken.optJSONObject(i);
                    if (!Stages.applies(s, k)) continue;
                    rows.addView(checkRow(Stages.key(s, i), k, Store.zaakLabel(k, i),
                            null, i, rowBoxes));
                }
        }

        // Al afgeronde stadia beginnen ingeklapt
        int[] c0 = Stages.count(s, z);
        if (c0[0] == c0[1] && s.type != Stages.APPOINT) rows.setVisibility(View.GONE);

        counterUpdaters.add(() -> {
            int[] c = Stages.count(s, z);
            boolean klaar = c[0] == c[1];
            String arrow = rows.getVisibility() == View.VISIBLE ? "" : "   ▸";
            counter.setText((klaar ? "✓  " : "") + c[0] + "/" + c[1] + arrow);
            counter.setTextColor(klaar ? Ui.OK : Ui.DIM);
            title.setTextColor(klaar ? Ui.OK : Ui.TEXT);
            if (all != null) all.setChecked(klaar);
        });
        head.setOnClickListener(v -> {
            rows.setVisibility(rows.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            refreshCounts();
        });
        return card;
    }

    /** Appointeren: zaken invullen, of (als dat gedaan is) de letters + bewerken. */
    private View appointRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int p = Ui.dp(this, 8);
        row.setPadding(p, 0, p, p);
        if (zaken.length() == 0) {
            TextView b = Ui.button(this, "Zaken invullen", ink, 16);
            b.setTextColor(bg);
            b.setOnClickListener(v -> new NewFlow(this, x -> recreate()).fill(z));
            row.addView(b, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            return row;
        }
        LinearLayout letters = new LinearLayout(this);
        letters.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < zaken.length(); i++) {
            JSONObject k = zaken.optJSONObject(i);
            int s = Ui.dp(this, 28);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(s, s);
            lp.rightMargin = Ui.dp(this, 4);
            TextView bdg = Ui.badge(this, k.optString("l"), k.optBoolean("inh"), ink);
            bdg.setTextSize(13);
            letters.addView(bdg, lp);
        }
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(letters);
        row.addView(hs, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView edit = Ui.chip(this, "✎  Bewerken", Ui.alpha(ink, 0.12f), ink);
        edit.setOnClickListener(v -> new NewFlow(this, x -> {}).edit(z, this::recreate));
        LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        el.leftMargin = Ui.dp(this, 8);
        row.addView(edit, el);
        return row;
    }

    /** Badge + "Zaak 1" + ondertitel. */
    private LinearLayout zaakLabel(JSONObject k, String main, String extra, int index) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        if (k != null) {
            int s = Ui.dp(this, 34);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(s, s);
            lp.rightMargin = Ui.dp(this, 12);
            row.addView(Ui.badge(this, k.optString("l"), k.optBoolean("inh"), ink), lp);
        }
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        // Achter het letterrondje alleen de omschrijving (als die er is), daaronder soort + naam
        if (main != null && !main.isEmpty()) texts.addView(Ui.text(this, main, 16, Ui.TEXT, false));
        if (k != null) {
            boolean alone = main == null || main.isEmpty();
            TextView sub = Ui.text(this, "", alone ? 15 : 13, alone ? Ui.alpha(Ui.TEXT, 0.7f) : Ui.DIM, false);
            if (!alone) sub.setPadding(0, Ui.dp(this, 3), 0, 0);
            sub.setTag(extra);
            texts.addView(sub);
            if (index >= 0) subsPerZaak.get(index).add(sub);
            setSub(sub, k);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private void setSub(TextView sub, JSONObject k) {
        String extra = (String) sub.getTag();
        String s = extra != null ? extra : (k.optBoolean("inh") ? "inhoudelijk" : "proforma");
        String naam = k.optString("naam").trim();
        if (!naam.isEmpty()) s += "  ·  " + naam;
        sub.setText(s);
    }

    private View checkRow(String key, JSONObject k, String main, String extra, int index, List<CheckBox> boxes) {
        LinearLayout row = zaakLabel(k, main, extra, index);
        int p = Ui.dp(this, 8);
        row.setPadding(p, p, Ui.dp(this, 2), p);
        row.setBackground(Ui.ripple(this, Ui.CARD, 12, 0));

        CheckBox cb = new CheckBox(this);
        cb.setButtonTintList(ColorStateList.valueOf(ink));
        cb.setChecked(checks.optBoolean(key));
        cb.setScaleX(1.25f);
        cb.setScaleY(1.25f);
        cb.setOnCheckedChangeListener((v, on) -> {
            try {
                if (on) checks.put(key, true); else checks.remove(key);
            } catch (JSONException ignored) {}
            save();
            refreshCounts();
        });
        row.addView(cb);
        boxes.add(cb);
        row.setOnClickListener(v -> cb.toggle());
        return row;
    }

    private EditText field(String value, String hint) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setHint(hint);
        e.setTextColor(Ui.TEXT);
        e.setHintTextColor(Ui.FAINT);
        e.setTextSize(16);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE);
        e.setBackground(Ui.round(this, Ui.BG, 14, 0));
        e.setTypeface(Ui.font(this, Ui.REGULAR));
        int p = Ui.dp(this, 10);
        e.setPadding(Ui.dp(this, 12), p, Ui.dp(this, 12), p);
        return e;
    }

    private View nameRow(int i) {
        JSONObject k = zaken.optJSONObject(i);
        LinearLayout row = zaakLabel(k, Store.zaakLabel(k, i), null, -1);
        int p = Ui.dp(this, 8);
        row.setPadding(p, p, p, p);
        // ondertitel hier zonder naam (die staat al in het veld)
        EditText e = field(k.optString("naam"), "Naam");
        e.addTextChangedListener(new Watcher(text -> {
            try { k.put("naam", text); } catch (JSONException ignored) {}
            save();
            for (TextView sub : subsPerZaak.get(i)) setSub(sub, k);
            refreshCounts();
        }));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.3f);
        row.addView(e, lp);
        return row;
    }

    private View oneNameRow() {
        LinearLayout row = new LinearLayout(this);
        int p = Ui.dp(this, 8);
        row.setPadding(p, 0, p, p);
        EditText e = field(z.optString("uitspraak"), "Naam");
        e.addTextChangedListener(new Watcher(text -> {
            try { z.put("uitspraak", text); } catch (JSONException ignored) {}
            save();
            refreshCounts();
        }));
        row.addView(e, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        return row;
    }

    // ---------- opslaan / tellers ----------

    private void save() { Store.put(this, z); }

    private void refreshCounts() {
        for (Runnable r : counterUpdaters) r.run();
        int[] c = Stages.countAll(z);
        int pct = c[1] == 0 ? 0 : Math.round(100f * c[0] / c[1]);
        boolean klaar = c[0] == c[1];
        totalView.setText(klaar ? "✓" : pct + "%");
        totalBar.setProgress(pct);
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this, R.style.DialogTheme)
                .setTitle("Zitting verwijderen?")
                .setMessage(Store.niceDate(z.optString("date")))
                .setPositiveButton("Verwijderen", (d, w) -> {
                    Store.delete(this, z);
                    finish();
                })
                .setNegativeButton("Annuleren", null)
                .show();
    }

    private interface OnText { void on(String s); }

    private static final class Watcher implements TextWatcher {
        private final OnText cb;
        Watcher(OnText cb) { this.cb = cb; }
        @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
        @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
        @Override public void afterTextChanged(Editable s) { cb.on(s.toString()); }
    }
}
