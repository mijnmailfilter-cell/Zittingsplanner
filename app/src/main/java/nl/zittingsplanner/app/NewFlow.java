package nl.zittingsplanner.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * De pop-ups voor een nieuwe zitting:
 * aantal zaken -> eerste letter per zaak -> inhoudelijk of proforma per zaak.
 */
final class NewFlow {

    interface Done { void onDone(JSONObject zitting); }

    private final Activity a;
    private final Done done;
    private AlertDialog dialog;
    private int n;
    private String[] letters;
    private boolean[] inh;
    private String[] notes;
    /** Bestaande zitting (uit de agenda) waar de zaken in moeten; null = nieuwe zitting. */
    private JSONObject target;

    NewFlow(Activity a, Done done) {
        this.a = a;
        this.done = done;
    }

    /** Zaken invullen voor een bestaande zitting (bv. uit de agenda). */
    void fill(JSONObject z) {
        target = z;
        askCount();
    }

    private String chosenDate;

    /** Nieuwe zitting: eerst de datum kiezen, dan de zaken. */
    void start() {
        java.time.LocalDate d = java.time.LocalDate.now().plusDays(1);
        android.app.DatePickerDialog dp = new android.app.DatePickerDialog(a, R.style.DialogTheme,
                (view, y, m, day) -> {
                    chosenDate = java.time.LocalDate.of(y, m + 1, day).toString();
                    askKind();
                }, d.getYear(), d.getMonthValue() - 1, d.getDayOfMonth());
        dp.setTitle("Datum van de zitting");
        dp.show();
    }

    // ---------- algemene pop-up ----------

    private LinearLayout box(String title, String sub) {
        LinearLayout v = new LinearLayout(a);
        v.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(a, 20);
        v.setPadding(p, p, p, Ui.dp(a, 12));
        TextView t = Ui.text(a, title, 22, Ui.TEXT, Ui.MEDIUM);
        v.addView(t);
        if (sub != null) {
            TextView s = Ui.text(a, sub, 14, Ui.DIM, false);
            s.setPadding(0, Ui.dp(a, 6), 0, 0);
            v.addView(s);
        }
        return v;
    }

    private GridLayout grid(int cols) {
        GridLayout g = new GridLayout(a);
        g.setColumnCount(cols);
        g.setUseDefaultMargins(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(a, 16);
        g.setLayoutParams(lp);
        return g;
    }

    private void addCell(GridLayout g, View cell) {
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED, 1f),
                GridLayout.spec(GridLayout.UNDEFINED, 1f));
        lp.width = 0;
        int m = Ui.dp(a, 4);
        lp.setMargins(m, m, m, m);
        g.addView(cell, lp);
    }

    /** Onderste rij met "Terug" en "Annuleren". */
    private LinearLayout footer(Runnable back) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);
        row.setPadding(0, Ui.dp(a, 14), 0, 0);
        if (back != null) {
            TextView b = Ui.button(a, "‹ Terug", Ui.CARD2, 15);
            b.setOnClickListener(x -> back.run());
            row.addView(b);
            View gap = new View(a);
            row.addView(gap, new LinearLayout.LayoutParams(0, 1, 1f));
        }
        TextView c = Ui.button(a, "Annuleren", Ui.CARD2, 15);
        c.setTextColor(Ui.DIM);
        c.setOnClickListener(x -> {
            close();
            if (onEditClose != null) onEditClose.run();
        });
        row.addView(c);
        return row;
    }

    private void show(View content) {
        close();
        dialog = new AlertDialog.Builder(a, R.style.DialogTheme)
                .setView(content)
                .create();
        dialog.setCanceledOnTouchOutside(false);
        // Terugknop tijdens bewerken telt als "Klaar"
        dialog.setOnCancelListener(d -> { if (onEditClose != null) onEditClose.run(); });
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(Ui.round(a, Ui.BG, 28, 0));
        }
    }

    private void close() {
        if (dialog != null) dialog.dismiss();
        dialog = null;
    }

    private String chosenSoort = "";

    /** Soort zitting: MK (met zaken) of PR / PR gedetineerd / Kanton (korte lijst). */
    private void askKind() {
        LinearLayout v = box("Wat voor zitting?", Store.niceDate(chosenDate));
        GridLayout g = grid(2);
        String[] kinds = {"MK", "PR", "PR gedetineerd", "Kanton"};
        for (String k : kinds) {
            TextView b = Ui.button(a, k, Ui.CARD, 17);
            b.setPadding(0, Ui.dp(a, 18), 0, Ui.dp(a, 18));
            b.setOnClickListener(x -> {
                chosenSoort = k.equals("MK") ? "" : k;
                if (chosenSoort.isEmpty()) askCount();
                else askDagdeel();
            });
            addCell(g, b);
        }
        v.addView(g);
        v.addView(footer(null));
        show(v);
    }

    // ---------- stap 1: aantal ----------

    private void askCount() {
        LinearLayout v = box("Hoeveel zaken?",
                target == null ? (chosenDate == null ? null : Store.niceDate(chosenDate))
                        : Store.niceDate(target.optString("date"))
                        + (Store.dagdeel(target).isEmpty() ? "" : "  ·  " + Store.dagdeel(target)));
        GridLayout g = grid(5);
        for (int i = 1; i <= 10; i++) {
            final int count = i;
            TextView b = Ui.button(a, String.valueOf(i), Ui.CARD, 22);
            b.setPadding(0, Ui.dp(a, 16), 0, Ui.dp(a, 16));
            b.setOnClickListener(x -> {
                n = count;
                letters = new String[n];
                inh = new boolean[n];
                notes = new String[n];
                askLetter(0);
            });
            addCell(g, b);
        }
        v.addView(g);
        v.addView(footer(null));
        show(v);
    }

    // ---------- stap 2: letters ----------

    private void askLetter(int i) {
        StringBuilder sofar = new StringBuilder();
        for (int k = 0; k < i; k++) sofar.append(k == 0 ? "" : "  ").append(letters[k]);
        String sub = "Zaak " + (i + 1) + " van " + n
                + (i > 0 ? "   ·   tot nu toe: " + sofar : "");
        LinearLayout v = box("Wat is de eerste letter van zaak " + (i + 1) + "?", sub);
        // Optioneel: korte omschrijving om zaken met dezelfde letter uit elkaar te houden
        EditText note = noteField(notes[i]);
        v.addView(note);
        GridLayout g = grid(7);
        for (char ch = 'A'; ch <= 'Z'; ch++) {
            final String l = String.valueOf(ch);
            TextView b = Ui.button(a, l, Ui.CARD, 19);
            int p = Ui.dp(a, 10);
            b.setPadding(0, p, 0, p);
            b.setOnClickListener(x -> {
                letters[i] = l;
                notes[i] = note.getText().toString().trim();
                if (i + 1 < n) askLetter(i + 1);
                else askType(0);
            });
            addCell(g, b);
        }
        v.addView(g);
        v.addView(footer(() -> {
            if (i == 0) askCount();
            else askLetter(i - 1);
        }));
        show(v);
        // Toetsenbord pas tonen als je zelf op het omschrijvingsveld tikt
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        }
    }

    // ---------- stap 3: inhoudelijk of proforma ----------

    private void askType(int i) {
        LinearLayout v = box("Zaak " + (i + 1) + "  ·  " + letters[i]
                        + (notes[i] == null || notes[i].isEmpty() ? "" : " (" + notes[i] + ")"),
                "Inhoudelijk of proforma?   (" + (i + 1) + " van " + n + ")");
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, Ui.dp(a, 18), 0, 0);

        TextView ja = Ui.button(a, "Inhoudelijk", Ui.ACCENT, 18);
        ja.setTextColor(Ui.BG);
        TextView pf = Ui.button(a, "Proforma", Ui.PROFORMA, 18);
        pf.setTextColor(Ui.TEXT);
        int h = Ui.dp(a, 22);
        ja.setPadding(0, h, 0, h);
        pf.setPadding(0, h, 0, h);

        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        l1.rightMargin = Ui.dp(a, 6);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        l2.leftMargin = Ui.dp(a, 6);
        row.addView(ja, l1);
        row.addView(pf, l2);

        View.OnClickListener pick = x -> {
            inh[i] = (x == ja);
            if (i + 1 < n) askType(i + 1);
            else if (target == null) askDagdeel();
            else finish(null);
        };
        ja.setOnClickListener(pick);
        pf.setOnClickListener(pick);

        v.addView(row);
        v.addView(footer(() -> {
            if (i == 0) askLetter(n - 1);
            else askType(i - 1);
        }));
        show(v);
    }

    // ---------- stap 4 (alleen zelf aangemaakte zitting): dagdeel ----------

    private void askDagdeel() {
        LinearLayout v = box("Wanneer is de zitting?", null);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, Ui.dp(a, 14), 0, 0);
        for (String d : Store.DAGDELEN) {
            TextView b = Ui.button(a, d, Ui.CARD, 18);
            b.setPadding(0, Ui.dp(a, 18), 0, Ui.dp(a, 18));
            b.setOnClickListener(x -> finish(d));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(a, 8);
            col.addView(b, lp);
        }
        v.addView(col);
        v.addView(footer(() -> { if (chosenSoort.isEmpty()) askType(n - 1); else askKind(); }));
        show(v);
    }

    private void finish(String dagdeel) {
        close();
        JSONObject z = target != null ? target
                : Store.create(chosenDate != null ? chosenDate : java.time.LocalDate.now().toString(), "", "", "");
        if (dagdeel != null) {
            try { z.put("dagdeel", dagdeel); } catch (JSONException ignored) {}
        }
        if (target == null && !chosenSoort.isEmpty()) {
            try { z.put("soort", chosenSoort); } catch (JSONException ignored) {}
        } else {
            Store.setZaken(z, letters, inh, notes);
        }
        Store.put(a, z);
        done.onDone(z);
    }
    // ---------- zaken achteraf wijzigen ----------

    private Runnable onEditClose;
    private int armedDelete = -1;

    /** Pop-up om letters, inhoudelijk/proforma te wijzigen, zaken te verwijderen of toe te voegen. */
    void edit(JSONObject z, Runnable onClose) {
        target = z;
        onEditClose = onClose;
        armedDelete = -1;
        showEditor();
    }

    private void showEditor() {
        final JSONObject z = target;
        final JSONArray zaken = z.optJSONArray("zaken") == null ? new JSONArray() : z.optJSONArray("zaken");
        LinearLayout v = box("Zaken bewerken", "Tik op de letter om die te wijzigen");

        LinearLayout rows = new LinearLayout(a);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setPadding(0, Ui.dp(a, 12), 0, 0);
        for (int i = 0; i < zaken.length(); i++) {
            final int idx = i;
            final JSONObject k = zaken.optJSONObject(i);
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(a, 5), 0, Ui.dp(a, 5));

            TextView badge = Ui.badge(a, k.optString("l"), k.optBoolean("inh"));
            int s = Ui.dp(a, 40);
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(s, s);
            bl.rightMargin = Ui.dp(a, 10);
            badge.setOnClickListener(x -> pickLetter("Nieuwe letter voor zaak " + (idx + 1) + "?", l -> {
                try { k.put("l", l); } catch (JSONException ignored) {}
                Store.put(a, z);
                showEditor();
            }, this::showEditor));
            row.addView(badge, bl);

            LinearLayout lbl = new LinearLayout(a);
            lbl.setOrientation(LinearLayout.VERTICAL);
            String oms = k.optString("oms").trim();
            TextView omsView = Ui.text(a, oms.isEmpty() ? "+ omschrijving" : oms, 15,
                    oms.isEmpty() ? Ui.FAINT : Ui.TEXT, false);
            omsView.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
            lbl.addView(omsView);
            lbl.setOnClickListener(x -> editNote(k, idx));
            row.addView(lbl, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            boolean isInh = k.optBoolean("inh");
            TextView type = Ui.button(a, isInh ? "Inhoudelijk" : "Proforma", isInh ? Ui.ACCENT : Ui.PROFORMA, 14);
            type.setTextColor(isInh ? Ui.BG : Ui.TEXT);
            int py = Ui.dp(a, 9);
            type.setPadding(Ui.dp(a, 12), py, Ui.dp(a, 12), py);
            type.setOnClickListener(x -> {
                try { k.put("inh", !k.optBoolean("inh")); } catch (JSONException ignored) {}
                Store.put(a, z);
                armedDelete = -1;
                showEditor();
            });
            row.addView(type);

            boolean armed = armedDelete == idx;
            TextView del = Ui.button(a, armed ? "Zeker?" : "✕", armed ? Ui.DANGER : Ui.CARD2, 14);
            del.setTextColor(armed ? Ui.BG : Ui.DIM);
            del.setPadding(Ui.dp(a, 12), py, Ui.dp(a, 12), py);
            del.setOnClickListener(x -> {
                if (armedDelete == idx) {
                    Store.removeZaak(z, idx);
                    Store.put(a, z);
                    armedDelete = -1;
                } else {
                    armedDelete = idx;
                }
                showEditor();
            });
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            dl.leftMargin = Ui.dp(a, 8);
            row.addView(del, dl);
            rows.addView(row);
        }
        android.widget.ScrollView sv = new android.widget.ScrollView(a);
        sv.addView(rows);
        v.addView(sv);

        LinearLayout bottom = new LinearLayout(a);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setPadding(0, Ui.dp(a, 14), 0, 0);
        TextView add = Ui.button(a, "＋ Zaak toevoegen", Ui.CARD2, 15);
        add.setOnClickListener(x -> pickLetter("Eerste letter van de nieuwe zaak?", l -> {
            close();
            LinearLayout tv = box("Zaak " + (zaken.length() + 1) + "  ·  " + l, "Inhoudelijk of proforma?");
            LinearLayout r = new LinearLayout(a);
            r.setPadding(0, Ui.dp(a, 18), 0, 0);
            TextView ja = Ui.button(a, "Inhoudelijk", Ui.ACCENT, 18);
            TextView pf = Ui.button(a, "Proforma", Ui.PROFORMA, 18);
            ja.setTextColor(Ui.BG);
            pf.setTextColor(Ui.TEXT);
            LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            l1.rightMargin = Ui.dp(a, 6);
            LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            l2.leftMargin = Ui.dp(a, 6);
            r.addView(ja, l1);
            r.addView(pf, l2);
            View.OnClickListener pick = y -> {
                try {
                    JSONArray zk = z.optJSONArray("zaken");
                    if (zk == null) { zk = new JSONArray(); z.put("zaken", zk); }
                    zk.put(Store.zaak(l, y == ja));
                } catch (JSONException ignored) {}
                Store.put(a, z);
                showEditor();
            };
            ja.setOnClickListener(pick);
            pf.setOnClickListener(pick);
            tv.addView(r);
            tv.addView(footer(this::showEditor));
            show(tv);
        }, this::showEditor));
        bottom.addView(add, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView ok = Ui.button(a, "Klaar", Ui.ACCENT, 15);
        ok.setTextColor(Ui.BG);
        ok.setOnClickListener(x -> {
            close();
            if (onEditClose != null) onEditClose.run();
        });
        LinearLayout.LayoutParams okl = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        okl.leftMargin = Ui.dp(a, 10);
        bottom.addView(ok, okl);
        v.addView(bottom);
        show(v);
    }

    private EditText noteField(String value) {
        EditText e = new EditText(a);
        e.setText(value == null ? "" : value);
        e.setHint("Korte omschrijving (optioneel), bijv. hond geslagen");
        e.setTextColor(Ui.TEXT);
        e.setHintTextColor(Ui.FAINT);
        e.setTextSize(15);
        e.setTypeface(Ui.font(a, Ui.REGULAR));
        e.setSingleLine(true);
        e.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        e.setBackground(Ui.round(a, Ui.CARD, 14, 0));
        int p = Ui.dp(a, 12);
        e.setPadding(Ui.dp(a, 14), p, Ui.dp(a, 14), p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(a, 14);
        e.setLayoutParams(lp);
        return e;
    }

    /** Omschrijving van een bestaande zaak wijzigen. */
    private void editNote(JSONObject k, int idx) {
        LinearLayout v = box("Omschrijving zaak " + (idx + 1) + "  ·  " + k.optString("l"), null);
        EditText e = noteField(k.optString("oms"));
        v.addView(e);
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, Ui.dp(a, 14), 0, 0);
        TextView back = Ui.button(a, "‹ Terug", Ui.CARD2, 15);
        back.setOnClickListener(x -> showEditor());
        row.addView(back);
        row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView save = Ui.button(a, "Opslaan", Ui.ACCENT, 15);
        save.setTextColor(Ui.BG);
        save.setOnClickListener(x -> {
            try { k.put("oms", e.getText().toString().trim()); } catch (JSONException ignored) {}
            Store.put(a, target);
            showEditor();
        });
        row.addView(save);
        v.addView(row);
        show(v);
        e.requestFocus();
        e.setSelection(e.getText().length());
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
    }

    private interface OnLetter { void on(String l); }

    private void pickLetter(String title, OnLetter cb, Runnable back) {
        LinearLayout v = box(title, null);
        GridLayout g = grid(7);
        for (char ch = 'A'; ch <= 'Z'; ch++) {
            final String l = String.valueOf(ch);
            TextView b = Ui.button(a, l, Ui.CARD, 19);
            int p = Ui.dp(a, 10);
            b.setPadding(0, p, 0, p);
            b.setOnClickListener(x -> cb.on(l));
            addCell(g, b);
        }
        v.addView(g);
        v.addView(footer(back));
        show(v);
    }
}
