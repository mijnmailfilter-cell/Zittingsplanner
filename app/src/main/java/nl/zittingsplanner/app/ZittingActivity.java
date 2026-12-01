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

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        root.addView(header());

        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 14);
        body.setPadding(p, Ui.dp(this, 4), p, Ui.dp(this, 24));
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        for (Stages.Stage s : Stages.LIST) {
            int[] c = Stages.count(s, z);
            if (c[1] == 0) continue; // bv. geen vonnissen: stadium weglaten
            body.addView(section(s));
        }

        TextView del = Ui.button(this, "Zitting verwijderen", Ui.CARD, 15);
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

    private View header() {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 14);
        h.setPadding(p, Ui.dp(this, 8), p, Ui.dp(this, 10));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView back = Ui.text(this, "‹", 34, Ui.TEXT, false);
        back.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 14), Ui.dp(this, 4));
        back.setOnClickListener(v -> finish());
        top.addView(back);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        dateView = Ui.text(this, Store.niceDate(z.optString("date")), 20, Ui.TEXT, true);
        titles.addView(dateView);
        TextView hint = Ui.text(this, "tik om datum te wijzigen", 12, Ui.DIM, false);
        titles.addView(hint);
        titles.setOnClickListener(v -> pickDate());
        top.addView(titles, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        totalView = Ui.text(this, "", 15, Ui.TEXT, true);
        top.addView(totalView);
        h.addView(top);

        totalBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        totalBar.setMax(100);
        totalBar.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF2E3746));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 6));
        blp.topMargin = Ui.dp(this, 10);
        h.addView(totalBar, blp);
        return h;
    }

    private void pickDate() {
        LocalDate d;
        try { d = LocalDate.parse(z.optString("date")); } catch (Exception e) { d = LocalDate.now(); }
        new DatePickerDialog(this, android.R.style.Theme_DeviceDefault_Dialog_Alert,
                (view, y, m, day) -> {
                    String iso = LocalDate.of(y, m + 1, day).toString();
                    try { z.put("date", iso); } catch (JSONException ignored) {}
                    save();
                    dateView.setText(Store.niceDate(iso));
                }, d.getYear(), d.getMonthValue() - 1, d.getDayOfMonth()).show();
    }

    // ---------- stadium ----------

    private View section(Stages.Stage s) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(this, Ui.CARD, 18, Ui.STROKE));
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
        TextView title = Ui.text(this, s.title, 17, Ui.TEXT, true);
        head.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView counter = Ui.text(this, "", 14, Ui.DIM, true);
        head.addView(counter);
        card.addView(head);

        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), Ui.dp(this, 8));
        card.addView(rows);

        switch (s.type) {
            case Stages.SINGLE:
                rows.addView(checkRow(s.id, null, "Gedaan", null, -1));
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
                    rows.addView(checkRow(Stages.key(s, i), k, "Zaak " + (i + 1),
                            s.id.equals("vonnispv") ? (k.optBoolean("inh") ? "vonnis" : "PV") : null, i));
                }
        }

        // Al afgeronde stadia beginnen ingeklapt
        int[] c0 = Stages.count(s, z);
        if (c0[0] == c0[1]) rows.setVisibility(View.GONE);

        counterUpdaters.add(() -> {
            int[] c = Stages.count(s, z);
            boolean klaar = c[0] == c[1];
            String arrow = rows.getVisibility() == View.VISIBLE ? "" : "   ▸";
            counter.setText((klaar ? "✓  " : "") + c[0] + "/" + c[1] + arrow);
            counter.setTextColor(klaar ? Ui.OK : Ui.DIM);
            title.setTextColor(klaar ? Ui.OK : Ui.TEXT);
        });
        head.setOnClickListener(v -> {
            rows.setVisibility(rows.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            refreshCounts();
        });
        return card;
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
            row.addView(Ui.badge(this, k.optString("l"), k.optBoolean("inh")), lp);
        }
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(Ui.text(this, main, 16, Ui.TEXT, false));
        if (k != null) {
            TextView sub = Ui.text(this, "", 13, Ui.DIM, false);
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

    private View checkRow(String key, JSONObject k, String main, String extra, int index) {
        LinearLayout row = zaakLabel(k, main, extra, index);
        int p = Ui.dp(this, 8);
        row.setPadding(p, p, Ui.dp(this, 2), p);
        row.setBackground(Ui.ripple(this, Ui.CARD, 12, 0));

        CheckBox cb = new CheckBox(this);
        cb.setButtonTintList(ColorStateList.valueOf(Ui.ACCENT));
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
        row.setOnClickListener(v -> cb.toggle());
        return row;
    }

    private EditText field(String value, String hint) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setHint(hint);
        e.setTextColor(Ui.TEXT);
        e.setHintTextColor(0xFF5D6878);
        e.setTextSize(16);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE);
        e.setBackground(Ui.round(this, Ui.CARD2, 10, 0));
        int p = Ui.dp(this, 10);
        e.setPadding(Ui.dp(this, 12), p, Ui.dp(this, 12), p);
        return e;
    }

    private View nameRow(int i) {
        JSONObject k = zaken.optJSONObject(i);
        LinearLayout row = zaakLabel(k, "Zaak " + (i + 1), null, -1);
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
        totalView.setText(klaar ? "✓ klaar" : pct + "%");
        totalView.setTextColor(klaar ? Ui.OK : Ui.TEXT);
        totalBar.setProgress(pct);
        totalBar.setProgressTintList(ColorStateList.valueOf(klaar ? Ui.OK : Ui.ACCENT));
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Zitting verwijderen?")
                .setMessage(Store.niceDate(z.optString("date")))
                .setPositiveButton("Verwijderen", (d, w) -> {
                    Store.delete(this, z.optLong("id"));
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
