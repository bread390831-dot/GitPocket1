package com.gitpocket.app;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** 统一的界面工具：颜色、圆角卡片、按钮、顶部栏、底部弹层。 */
public final class Ui {
    public static final int BG = 0xFFF4F5F7;
    public static final int SURFACE = 0xFFFFFFFF;
    public static final int TEXT = 0xFF171A20;
    public static final int MUTED = 0xFF6B7280;
    public static final int PRIMARY = 0xFF1F6F5C;
    public static final int PRIMARY_DARK = 0xFF14503F;
    public static final int PRIMARY_SOFT = 0xFFE8F1EE;
    public static final int ACCENT = 0xFFF05032;
    public static final int DANGER = 0xFFC0392B;
    public static final int WARN = 0xFFB45309;
    public static final int WARN_BG = 0xFFFEF3C7;
    public static final int BORDER = 0xFFE6E8EC;
    public static final int FIELD = 0xFFF1F3F5;
    public static final int DIFF_ADD = 0xFFE7F6EC;
    public static final int DIFF_DEL = 0xFFFDECEA;
    public static final int DIFF_HUNK = 0xFFEEF2FF;

    private Ui() {}

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static TextView t(Context c, String s, float sp, int color, boolean bold) {
        TextView v = new TextView(c);
        v.setText(s == null ? "" : s);
        v.setTextSize(sp);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setLineSpacing(dp(c, 2), 1f);
        return v;
    }

    public static TextView title(Context c, String s) {
        return t(c, s, 19, TEXT, true);
    }

    public static TextView sub(Context c, String s) {
        return t(c, s, 13, MUTED, false);
    }

    public static TextView label(Context c, String s) {
        TextView v = t(c, s, 12, MUTED, true);
        v.setLetterSpacing(0.04f);
        return v;
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static View space(Context c, int h) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, h)));
        return v;
    }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(BORDER);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 0.7f))));
        return v;
    }

    public static GradientDrawable round(Context c, int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    public static GradientDrawable roundTop(Context c, int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        float r = dp(c, radiusDp);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        return g;
    }

    public static GradientDrawable stroke(Context c, int color, int strokeColor, float radiusDp, float widthDp) {
        GradientDrawable g = round(c, color, radiusDp);
        g.setStroke(Math.max(1, dp(c, widthDp)), strokeColor);
        return g;
    }

    public static RippleDrawable ripple(Context c, int color, float radiusDp) {
        return new RippleDrawable(ColorStateList.valueOf(0x1F000000), round(c, color, radiusDp), null);
    }

    public static LinearLayout card(Context c) {
        LinearLayout l = col(c);
        l.setBackground(round(c, SURFACE, 16));
        l.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14));
        l.setElevation(dp(c, 0.5f));
        return l;
    }

    public static TextView btn(Context c, String label, boolean primary) {
        TextView v = t(c, label, 15, primary ? Color.WHITE : PRIMARY, true);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(c, 14), 0, dp(c, 14), 0);
        v.setMinHeight(dp(c, 44));
        v.setBackground(primary ? ripple(c, PRIMARY, 12) : ripple(c, PRIMARY_SOFT, 12));
        v.setClickable(true);
        v.setFocusable(true);
        return v;
    }

    public static TextView miniBtn(Context c, String label, int color) {
        TextView v = t(c, label, 12.5f, color, true);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(c, 10), dp(c, 6), dp(c, 10), dp(c, 6));
        v.setBackground(round(c, 0x00000000, 8));
        v.setClickable(true);
        v.setSingleLine(true);
        v.setEllipsize(TextUtils.TruncateAt.END);
        return v;
    }

    public static EditText input(Context c, String hint) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setTextSize(15);
        e.setTextColor(TEXT);
        e.setHintTextColor(0xFF9AA1AB);
        e.setBackground(round(c, FIELD, 11));
        e.setPadding(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 10));
        e.setMinHeight(dp(c, 46));
        e.setSingleLine(true);
        return e;
    }

    public static EditText area(Context c, String hint) {
        EditText e = input(c, hint);
        e.setSingleLine(false);
        e.setGravity(Gravity.TOP | Gravity.START);
        e.setMinHeight(dp(c, 84));
        e.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        return e;
    }

    public static TextView pill(Context c, String s, int fg, int bg) {
        TextView v = t(c, s, 11, fg, true);
        v.setPadding(dp(c, 9), dp(c, 3), dp(c, 9), dp(c, 3));
        v.setBackground(round(c, bg, 20));
        return v;
    }

    public static TextView dot(Context c, int color, int sizeDp) {
        TextView v = new TextView(c);
        v.setBackground(round(c, color, sizeDp));
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return v;
    }

    public static LinearLayout topbar(Activity a, String title, boolean back, String action, Runnable onAction) {
        LinearLayout bar = row(a);
        bar.setBackgroundColor(SURFACE);
        bar.setPadding(dp(a, back ? 6 : 16), 0, dp(a, 8), 0);
        bar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 56)));
        if (back) {
            TextView b = t(a, "\u2190", 21, TEXT, false);
            b.setGravity(Gravity.CENTER);
            b.setLayoutParams(new LinearLayout.LayoutParams(dp(a, 44), dp(a, 44)));
            b.setBackground(ripple(a, 0x00000000, 22));
            b.setOnClickListener(v -> a.finish());
            bar.addView(b);
        }
        TextView tv = title(a, title);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(a, back ? 4 : 0);
        bar.addView(tv, tlp);
        if (action != null) {
            TextView act = t(a, action, 14, PRIMARY, true);
            act.setPadding(dp(a, 10), dp(a, 8), dp(a, 4), dp(a, 8));
            act.setBackground(ripple(a, 0x00000000, 10));
            act.setOnClickListener(v -> {
                if (onAction != null) onAction.run();
            });
            bar.addView(act);
        }
        LinearLayout wrap = col(a);
        wrap.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        wrap.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 56)));
        wrap.addView(divider(a));
        return wrap;
    }

    public static ScrollView scroll(Activity a) {
        ScrollView s = new ScrollView(a);
        s.setFillViewport(true);
        s.setClipToPadding(false);
        return s;
    }

    public static void margin(View v, int l, int t, int r, int b) {
        if (v.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            lp.setMargins(dp(v.getContext(), l), dp(v.getContext(), t), dp(v.getContext(), r), dp(v.getContext(), b));
            v.setLayoutParams(lp);
        }
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lpw(float weight) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
    }

    public static void toast(Context c, String s) {
        Toast.makeText(c, s, Toast.LENGTH_SHORT).show();
    }

    public static void copy(Context c, String s) {
        ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Git口袋", s));
        toast(c, "已复制");
    }

    public static void alert(Context c, String title, String msg) {
        new android.app.AlertDialog.Builder(c)
                .setTitle(title)
                .setMessage(msg)
                .setPositiveButton("好", null)
                .show();
    }

    public static void error(Context c, String title, String msg) {
        new android.app.AlertDialog.Builder(c)
                .setTitle(title)
                .setMessage(msg)
                .setPositiveButton("好", null)
                .show();
    }

    public static TextView avatar(Context c, String letter, int sizeDp) {
        TextView v = t(c, letter == null || letter.isEmpty() ? "?" : letter.substring(0, 1).toUpperCase(), sizeDp * 0.42f, Color.WHITE, true);
        v.setGravity(Gravity.CENTER);
        v.setBackground(round(c, PRIMARY, sizeDp));
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return v;
    }

    public static class Sheet {
        public final Dialog dialog;
        public final LinearLayout body;
        public final TextView titleView;
        private Sheet(Dialog d, LinearLayout body, TextView titleView) {
            this.dialog = d;
            this.body = body;
            this.titleView = titleView;
        }
        public void show() { dialog.show(); }
        public void dismiss() { dialog.dismiss(); }
    }

    public static Sheet sheet(Context c, String title) {
        Dialog d = new Dialog(c);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = col(c);
        root.setBackground(roundTop(c, SURFACE, 20));
        root.setPadding(dp(c, 20), dp(c, 10), dp(c, 20), dp(c, 24));
        View handle = new View(c);
        handle.setBackground(round(c, 0xFFDDE1E6, 2));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(c, 36), dp(c, 4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(handle, hlp);
        TextView tv = t(c, title, 17, TEXT, true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(c, 14);
        root.addView(tv, tlp);
        LinearLayout body = col(c);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(c, 10);
        root.addView(body, blp);
        d.setContentView(root);
        d.setOnShowListener(x -> {
            Window ww = d.getWindow();
            if (ww != null) {
                ww.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            }
        });
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.45f);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        d.setCanceledOnTouchOutside(true);
        return new Sheet(d, body, tv);
    }

    public static LinearLayout sheetItem(Context c, String title, String detail, Runnable onClick) {
        LinearLayout rowv = row(c);
        rowv.setPadding(dp(c, 2), dp(c, 12), dp(c, 2), dp(c, 12));
        rowv.setBackground(ripple(c, 0x00000000, 10));
        rowv.setClickable(true);
        LinearLayout text = col(c);
        text.addView(t(c, title, 15, TEXT, false));
        if (detail != null) {
            TextView d = t(c, detail, 12, MUTED, false);
            d.setPadding(0, dp(c, 3), 0, 0);
            text.addView(d);
        }
        rowv.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView arrow = t(c, "\u203A", 20, 0xFFB0B6BF, false);
        rowv.addView(arrow);
        rowv.setOnClickListener(v -> onClick.run());
        return rowv;
    }

    public static void kv(LinearLayout parent, Context c, String k, String v) {
        LinearLayout r = row(c);
        r.setPadding(0, dp(c, 5), 0, dp(c, 5));
        TextView kk = t(c, k, 12.5f, MUTED, false);
        kk.setMinWidth(dp(c, 72));
        r.addView(kk);
        TextView vv = t(c, v, 13, TEXT, false);
        vv.setTextIsSelectable(true);
        r.addView(vv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        parent.addView(r);
    }

    public static void dismissKeyboard(Activity a) {
        View v = a.getCurrentFocus();
        if (v != null) {
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
        }
    }
}
