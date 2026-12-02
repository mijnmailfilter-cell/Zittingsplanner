package nl.zittingsplanner.app;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.TextView;

/** Kleuren, lettertypes, vormen en tekst. Lichte stijl met pastelkaarten. */
final class Ui {
    private Ui() {}

    static final int BG = 0xFFFFFFFF;
    static final int CARD = 0xFFF4F3F1;
    static final int CARD2 = 0xFFEAE8E4;
    static final int STROKE = 0;
    static final int TEXT = 0xFF161616;
    static final int DIM = 0xFF8C8883;
    static final int FAINT = 0xFFC9C6C1;
    static final int ACCENT = 0xFF161616;
    static final int PROFORMA = 0xFFE6C17A;
    static final int OK = 0xFF2E8B67;
    static final int DANGER = 0xFFCC4444;

    /** Kaartkleuren om de beurt: {achtergrond, inkt}. Lila, roze, mint, zand. */
    static final int[][] PALETTE = {
            {0xFFC3BBDA, 0xFF483D69},
            {0xFFDFA6A9, 0xFF6C2A30},
            {0xFF98D1C9, 0xFF1D5E56},
            {0xFFE7D09E, 0xFF65501F},
    };
    /** Afgeronde zittingen. */
    static final int[] GREY = {0xFFE6E4E1, 0xFF7A7671};

    static int[] color(int index) {
        if (index < 0) return GREY;
        return PALETTE[index % PALETTE.length];
    }

    /** Kleur met doorzichtigheid (0..1). */
    static int alpha(int color, float a) {
        return (Math.round(a * 255) << 24) | (color & 0x00FFFFFF);
    }

    // ---------- lettertypes ----------

    static final int LIGHT = 0, REGULAR = 1, MEDIUM = 2, SEMIBOLD = 3, DISPLAY = 4;
    private static final Typeface[] cache = new Typeface[5];

    static Typeface font(Context c, int w) {
        if (cache[w] == null) {
            int[] ids = {R.font.interdisplay_light, R.font.inter_regular, R.font.inter_medium,
                    R.font.inter_semibold, R.font.interdisplay_regular};
            try {
                cache[w] = c.getResources().getFont(ids[w]);
            } catch (Exception e) {
                cache[w] = Typeface.DEFAULT;
            }
        }
        return cache[w];
    }

    static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics()));
    }

    static GradientDrawable round(Context c, int color, float radiusDp, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        if (strokeColor != 0) g.setStroke(dp(c, 1), strokeColor);
        return g;
    }

    static Drawable ripple(Context c, int color, float radiusDp, int strokeColor) {
        GradientDrawable mask = round(c, 0xFFFFFFFF, radiusDp, 0);
        return new RippleDrawable(ColorStateList.valueOf(0x22000000),
                round(c, color, radiusDp, strokeColor), mask);
    }

    static TextView text(Context c, String s, float sp, int color, boolean bold) {
        return text(c, s, sp, color, bold ? MEDIUM : REGULAR);
    }

    static TextView text(Context c, String s, float sp, int color, int weight) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(font(c, weight));
        t.setIncludeFontPadding(false);
        return t;
    }

    /** Pil-vormige knop. */
    static TextView button(Context c, String s, int color, float sp) {
        TextView t = text(c, s, sp, TEXT, MEDIUM);
        t.setGravity(Gravity.CENTER);
        t.setBackground(ripple(c, color, 100, 0));
        int p = dp(c, 14);
        t.setPadding(dp(c, 18), p, dp(c, 18), p);
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    /** Klein label in een pil, zoals "Ochtend". */
    static TextView chip(Context c, String s, int bg, int fg) {
        TextView t = text(c, s, 13, fg, MEDIUM);
        t.setGravity(Gravity.CENTER);
        t.setBackground(ripple(c, bg, 100, 0));
        t.setPadding(dp(c, 12), dp(c, 7), dp(c, 12), dp(c, 7));
        return t;
    }

    /** Ronde letter-badge: inhoudelijk = inkt, proforma = oker. */
    static TextView badge(Context c, String letter, boolean inhoudelijk, int ink) {
        TextView t = text(c, letter, 16, inhoudelijk ? 0xFFFFFFFF : TEXT, SEMIBOLD);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(inhoudelijk ? ink : PROFORMA);
        t.setBackground(g);
        return t;
    }

    static TextView badge(Context c, String letter, boolean inhoudelijk) {
        return badge(c, letter, inhoudelijk, ACCENT);
    }

    /** Houdt rekening met statusbalk, navigatiebalk en toetsenbord (edge-to-edge). */
    static void applyInsets(View root) {
        final int l = root.getPaddingLeft(), t = root.getPaddingTop(),
                r = root.getPaddingRight(), b = root.getPaddingBottom();
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            android.graphics.Insets ime = insets.getInsets(WindowInsets.Type.ime());
            v.setPadding(l + bars.left, t + bars.top, r + bars.right,
                    b + Math.max(bars.bottom, ime.bottom));
            return WindowInsets.CONSUMED;
        });
    }
}
