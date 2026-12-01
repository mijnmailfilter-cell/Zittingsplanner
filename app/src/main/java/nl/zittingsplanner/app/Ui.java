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

/** Kleine hulpmiddelen voor kleuren, vormen en tekst. */
final class Ui {
    private Ui() {}

    static final int BG = 0xFF10141C;
    static final int CARD = 0xFF1A202B;
    static final int CARD2 = 0xFF232B38;
    static final int STROKE = 0x22FFFFFF;
    static final int TEXT = 0xFFF2F4F8;
    static final int DIM = 0xFF8F9AAB;
    static final int ACCENT = 0xFF7C8CFF;
    static final int PROFORMA = 0xFFE0A85A;
    static final int OK = 0xFF5BD68A;
    static final int DANGER = 0xFFFF7B7B;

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
        return new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF),
                round(c, color, radiusDp, strokeColor), mask);
    }

    static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        return t;
    }

    /** Grote, aanklikbare knop. */
    static TextView button(Context c, String s, int color, float sp) {
        TextView t = text(c, s, sp, TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(ripple(c, color, 14, 0));
        int p = dp(c, 14);
        t.setPadding(p, p, p, p);
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    /** Ronde letter-badge, bijv. "A". */
    static TextView badge(Context c, String letter, boolean inhoudelijk) {
        TextView t = text(c, letter, 17, inhoudelijk ? 0xFF10141C : 0xFF10141C, true);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(inhoudelijk ? ACCENT : PROFORMA);
        t.setBackground(g);
        return t;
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
