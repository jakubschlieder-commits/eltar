package cz.eltar.mail;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class Ui {
    static final int BG = Color.rgb(10, 22, 36);
    static final int CARD = Color.rgb(21, 37, 56);
    static final int TEXT = Color.rgb(239, 247, 255);
    static final int MUTED = Color.rgb(145, 164, 185);
    static final int BLUE = Color.rgb(43, 144, 249);
    static final int GREEN = Color.rgb(48, 202, 125);
    static final int RED = Color.rgb(255, 117, 121);
    private Ui() {}

    static int dp(Context c, float d) { return (int)(d*c.getResources().getDisplayMetrics().density+0.5f); }
    static GradientDrawable bg(Context c, int color, float r, int lineColor, int lineDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(c, r));
        if (lineDp > 0) g.setStroke(dp(c,lineDp), lineColor);
        return g;
    }
    static TextView label(Context c, String s, int sp, int color, boolean bold) {
        TextView t = new TextView(c); t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setGravity(Gravity.CENTER_VERTICAL); return t;
    }
    static LinearLayout col(Context c) { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l; }
    static LinearLayout row(Context c) { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    static LinearLayout.LayoutParams lp(Context c, int w, int h) {
        return new LinearLayout.LayoutParams(w<0?w:dp(c,w),h<0?h:dp(c,h));
    }
    static void vSpace(Context c, LinearLayout l, int h) { l.addView(new View(c),lp(c,1,h)); }
    static void padding(Context c, View v, int a, int b, int d, int e) {
        v.setPadding(dp(c,a),dp(c,b),dp(c,d),dp(c,e));
    }
    static EditText entry(Context c, String hint, int inputType) {
        EditText ed = new EditText(c);
        ed.setSingleLine(true); ed.setTextColor(TEXT); ed.setHintTextColor(MUTED);
        ed.setHint(hint); ed.setTextSize(15); ed.setInputType(inputType);
        ed.setBackground(bg(c, CARD, 13, Color.rgb(52, 72, 98), 1));
        padding(c, ed, 13, 0, 13, 0); return ed;
    }
    static TextView button(Context c, String text, int color) {
        TextView t = label(c, text, 15, TEXT, true); t.setGravity(Gravity.CENTER);
        t.setBackground(bg(c, color, 12, 0, 0)); return t;
    }
}
