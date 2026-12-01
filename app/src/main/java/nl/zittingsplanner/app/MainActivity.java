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

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/** Overzicht van alle zittingen + knop voor een nieuwe zitting. */
public class MainActivity extends Activity {

    private LinearLayout list;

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
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void open(long id) {
        startActivity(new Intent(this, ZittingActivity.class).putExtra("id", id));
    }

    private void render() {
        list.removeAllViews();
        List<JSONObject> all = Store.all(this);
        if (all.isEmpty()) {
            TextView e = Ui.text(this,
                    "Nog geen zittingen.\n\nTik op  ＋ Nieuwe zitting  om te beginnen.",
                    16, Ui.DIM, false);
            e.setGravity(Gravity.CENTER);
            e.setPadding(0, Ui.dp(this, 80), 0, 0);
            list.addView(e);
            return;
        }
        for (JSONObject z : all) list.addView(card(z));
    }

    private View card(JSONObject z) {
        long id = z.optLong("id");
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 16);
        c.setPadding(p, p, p, p);
        c.setBackground(Ui.ripple(this, Ui.CARD, 18, Ui.STROKE));
        c.setClickable(true);
        c.setOnClickListener(v -> open(id));
        c.setOnLongClickListener(v -> { confirmDelete(z); return true; });

        c.addView(Ui.text(this, Store.niceDate(z.optString("date")), 18, Ui.TEXT, true));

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
        c.addView(letters);

        int n = inh + pf;
        c.addView(Ui.text(this, n + (n == 1 ? " zaak" : " zaken") + "  ·  "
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
        String status = klaar ? "✓  Helemaal klaar" : pct + "%   ·   Volgende: " + next.title;
        TextView st = Ui.text(this, status, 14, klaar ? Ui.OK : Ui.TEXT, false);
        st.setPadding(0, Ui.dp(this, 8), 0, 0);
        c.addView(st);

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
                    Store.delete(this, z.optLong("id"));
                    render();
                })
                .setNegativeButton("Annuleren", null)
                .show();
    }
}
