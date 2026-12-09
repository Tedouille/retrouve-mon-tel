package fr.outils.sonnerie;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Petite charte graphique : rouge nuit + jaune « faisceau de phare ». */
final class Ui {
    static final int NIGHT = Color.parseColor("#3A1619");
    static final int PANEL = Color.parseColor("#4D2024");
    static final int LINE = Color.parseColor("#6B3439");
    static final int BEAM = Color.parseColor("#FFC93C");
    static final int TEXT = Color.parseColor("#F2F5F9");
    static final int MUTED = Color.parseColor("#BD9396");
    static final int OK = Color.parseColor("#5CD6A0");
    static final int ALERT = Color.parseColor("#FFB37A");

    static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    static final Typeface BLACK = Typeface.create("sans-serif-black", Typeface.NORMAL);

    private Ui() {}

    static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    static GradientDrawable round(Context c, int fill, float radiusDp, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, radiusDp));
        if (strokeColor != 0) g.setStroke(dp(c, 1.5f), strokeColor);
        return g;
    }

    static TextView text(Context c, String s, float sp, int color, Typeface tf) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (tf != null) t.setTypeface(tf);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    /** Bouton « pilule » : plein (primary) ou contour. */
    static TextView pill(Context c, String s, boolean primary) {
        TextView b = text(c, s, 16, primary ? NIGHT : TEXT, MEDIUM);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(c, 20), dp(c, 13), dp(c, 20), dp(c, 13));
        b.setMinHeight(dp(c, 48));
        GradientDrawable bg = round(c, primary ? BEAM : Color.TRANSPARENT, 26, primary ? 0 : LINE);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(primary ? 0x33000000 : 0x33FFFFFF), bg, null));
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }

    static void restyle(TextView b, boolean primary, String s) {
        Context c = b.getContext();
        b.setText(s);
        b.setTextColor(primary ? NIGHT : TEXT);
        GradientDrawable bg = round(c, primary ? BEAM : Color.TRANSPARENT, 26, primary ? 0 : LINE);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(primary ? 0x33000000 : 0x33FFFFFF), bg, null));
    }

    static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(round(c, PANEL, 24, 0));
        l.setPadding(dp(c, 22), dp(c, 20), dp(c, 22), dp(c, 22));
        return l;
    }

    static LinearLayout.LayoutParams wrap(Context c, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, topDp);
        return lp;
    }

    static LinearLayout.LayoutParams weight(Context c, int leftDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = dp(c, leftDp);
        return lp;
    }
}
