package com.gitpocket.app;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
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

/** 统一的界面工具：配色、卡片、按钮、顶部栏、弹层。 */
public final class Ui {
    public static final int BG = 0xFFF5F7F4;
    public static final int SURFACE = 0xFFFFFFFF;
    public static final int TEXT = 0xFF16211C;
    public static final int MUTED = 0xFF6D7B74;
    public static final int PRIMARY = 0xFF176B57;
    public static final int PRIMARY_DARK = 0xFF0C4A3A;
    public static final int PRIMARY_SOFT = 0xFFE6F2EC;
    public static final int ACCENT = 0xFFF05032;
    public static final int DANGER = 0xFFC0392B;
    public static final int WARN = 0xFFB45309;
    public static final int WARN_BG = 0xFFFEF0DA;
    public static final int BORDER = 0xFFE5EAE6;
    public static final int FIELD = 0xFFF0F3F0;
    public static final int SUCCESS = 0xFF15803D;
    public static final int DIFF_ADD = 0xFFE9F7EF;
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
        if (bold) v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        v.setLineSpacing(dp(c, 2), 1.05f);
        return v;
    }

    public static TextView title(Context c, String s) {
        return t(c, s, 19, TEXT, true);
    }

    public static TextView sub(Context c, String s) {
        return t(c, s, 13, MUTED, false);
    }

    public static TextView label(Context c, String s) {
        TextView v = t(c, s, 11, MUTED, true);
        v.setLetterSpacing(0.08f);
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
        GradientDrawable g = round(c, SURFACE, 18);
        g.setStroke(Math.max(1, dp(c, 0.8f)), BORDER);
        l.setBackground(g);
        l.setPadding(dp(c, 16), dp(c, 15), dp(c, 16), dp(c, 15));
        return l;
    }

    public static LinearLayout dashedCard(Context c) {
        LinearLayout l = col(c);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x66FFFFFF);
        g.setCornerRadius(dp(c, 18));
        g.setStroke(Math.max(1, dp(c, 1)), BORDER, dp(c, 5), dp(c, 4));
        l.setBackground(g);
        l.setPadding(dp(c, 16), dp(c, 20), dp(c, 16), dp(c, 20));
        return l;
    }

    public static GradientDrawable gradient(Context c, int[] colors, float radiusDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    public static LinearLayout hero(Context c) {
        LinearLayout l = col(c);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF1C7A64, 0xFF0C4637});
        g.setCornerRadius(dp(c, 22));
        l.setBackground(g);
        l.setPadding(dp(c, 18), dp(c, 16), dp(c, 18), dp(c, 16));
        return l;
    }

    public static TextView heroChip(Context c, String text) {
        TextView v = t(c, text, 11.5f, Color.WHITE, true);
        v.setPadding(dp(c, 11), dp(c, 5), dp(c, 11), dp(c, 5));
        v.setBackground(round(c, 0x33FFFFFF, 20));
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return v;
    }

    public static TextView heroBtn(Context c, String label, boolean solid) {
        TextView v = t(c, label, 13.5f, solid ? PRIMARY_DARK : Color.WHITE, true);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(c, 12), 0, dp(c, 12), 0);
        v.setMinHeight(dp(c, 42));
        GradientDrawable g = solid ? round(c, Color.WHITE, 13) : round(c, 0x2BFFFFFF, 13);
        if (!solid) g.setStroke(Math.max(1, dp(c, 1)), 0x55FFFFFF);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), g, null));
        v.setClickable(true);
        v.setFocusable(true);
        return v;
    }

    public static TextView btn(Context c, String label, boolean primary) {
        TextView v = t(c, label, 14.5f, primary ? Color.WHITE : PRIMARY, true);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(c, 14), 0, dp(c, 14), 0);
        v.setMinHeight(dp(c, 46));
        v.setBackground(primary ? ripple(c, PRIMARY, 14) : ripple(c, PRIMARY_SOFT, 14));
        v.setClickable(true);
        v.setFocusable(true);
        return v;
    }

    public static TextView outlineBtn(Context c, String label) {
        TextView v = t(c, label, 14, PRIMARY, true);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(c, 14), 0, dp(c, 14), 0);
        v.setMinHeight(dp(c, 46));
        GradientDrawable g = round(c, 0x00000000, 14);
        g.setStroke(Math.max(1, dp(c, 1)), BORDER);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x14000000), g, null));
        v.setClickable(true);
        return v;
    }

    public static TextView miniBtn(Context c, String label, int color) {
        TextView v = t(c, label, 12.5f, color, true);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(c, 10), dp(c, 6), dp(c, 10), dp(c, 6));
        v.setBackground(ripple(c, 0x00000000, 9));
        v.setClickable(true);
        v.setSingleLine(true);
        v.setEllipsize(TextUtils.TruncateAt.END);
        return v;
    }

    public static EditText input(Context c, String hint) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setTextSize(14.5f);
        e.setTextColor(TEXT);
        e.setHintTextColor(0xFFA0AAA4);
        e.setBackground(stroke(c, FIELD, BORDER, 12, 1));
        e.setPadding(dp(c, 12), dp(c, 11), dp(c, 12), dp(c, 11));
        e.setMinHeight(dp(c, 46));
        e.setSingleLine(true);
        return e;
    }

    public static EditText area(Context c, String hint) {
        EditText e = input(c, hint);
        e.setSingleLine(false);
        e.setGravity(Gravity.TOP | Gravity.START);
        e.setMinHeight(dp(c, 90));
        e.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        return e;
    }

    public static TextView pill(Context c, String s, int fg, int bg) {
        TextView v = t(c, s, 11, fg, true);
        v.setPadding(dp(c, 9), dp(c, 3), dp(c, 9), dp(c, 3));
        v.setBackground(round(c, bg, 20));
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return v;
    }

    public static TextView dot(Context c, int color, int sizeDp) {
        TextView v = new TextView(c);
        v.setBackground(round(c, color, sizeDp));
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return v;
    }

    public static LinearLayout topbar(Activity a, String title, boolean back, String action, Runnable onAction) {
        return topbar2(a, title, back, action, onAction, null, null);
    }

    /** 顶部栏，可放两个右侧操作。 */
    public static LinearLayout topbar2(Activity a, String title, boolean back,
                                       String action, Runnable onAction,
                                       String action2, Runnable onAction2) {
        LinearLayout bar = row(a);
        bar.setBackgroundColor(SURFACE);
        bar.setPadding(dp(a, back ? 10 : 16), 0, dp(a, 12), 0);
        bar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 56)));
        if (back) {
            TextView b = t(a, "\u2190", 19, TEXT, false);
            b.setGravity(Gravity.CENTER);
            b.setLayoutParams(new LinearLayout.LayoutParams(dp(a, 36), dp(a, 36)));
            b.setBackground(ripple(a, FIELD, 18));
            b.setOnClickListener(v -> a.finish());
            bar.addView(b);
        }
        TextView tv = title(a, title);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(a, back ? 10 : 0);
        bar.addView(tv, tlp);
        if (action != null) {
            TextView act = t(a, action, 12.5f, PRIMARY, true);
            act.setPadding(dp(a, 12), dp(a, 7), dp(a, 12), dp(a, 7));
            act.setBackground(ripple(a, PRIMARY_SOFT, 16));
            act.setOnClickListener(v -> {
                if (onAction != null) onAction.run();
            });
            bar.addView(act);
        }
        if (action2 != null) {
            TextView act2 = t(a, action2, 17, PRIMARY, true);
            act2.setGravity(Gravity.CENTER);
            act2.setLayoutParams(new LinearLayout.LayoutParams(dp(a, 38), dp(a, 38)));
            act2.setBackground(ripple(a, PRIMARY_SOFT, 19));
            act2.setOnClickListener(v -> {
                if (onAction2 != null) onAction2.run();
            });
            LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(dp(a, 38), dp(a, 38));
            l2.leftMargin = dp(a, 6);
            bar.addView(act2, l2);
        }
        LinearLayout wrap = col(a);
        wrap.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        wrap.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 56)));
        wrap.addView(divider(a));
        return wrap;
    }

    public static LinearLayout sectionHeader(Context c, String title, String action, Runnable onAction) {
        LinearLayout row = row(c);
        row.setPadding(0, dp(c, 18), 0, dp(c, 8));
        row.addView(label(c, title), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (action != null) {
            TextView a = miniBtn(c, action, PRIMARY);
            a.setOnClickListener(v -> {
                if (onAction != null) onAction.run();
            });
            row.addView(a);
        }
        return row;
    }

    public static LinearLayout segmentBar(Context c) {
        LinearLayout l = row(c);
        l.setBackground(round(c, FIELD, 14));
        l.setPadding(dp(c, 4), dp(c, 4), dp(c, 4), dp(c, 4));
        return l;
    }

    public static TextView segment(Context c, String label, boolean selected) {
        TextView v = t(c, label, 13, selected ? PRIMARY : MUTED, selected);
        v.setGravity(Gravity.CENTER);
        v.setPadding(0, dp(c, 7), 0, dp(c, 7));
        v.setBackground(selected ? round(c, SURFACE, 11) : round(c, 0x00000000, 11));
        if (selected) v.setElevation(dp(c, 1));
        return v;
    }

    public static View graphNode(Context c, boolean topLine, boolean bottomLine) {
        return new NodeView(c, topLine, bottomLine);
    }

    private static class NodeView extends View {
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final boolean top, bottom;

        NodeView(Context c, boolean top, boolean bottom) {
            super(c);
            this.top = top;
            this.bottom = bottom;
            line.setColor(0xFFDDE6E1);
            line.setStrokeWidth(Ui.dp(c, 1.4f));
            ring.setColor(SURFACE);
            dot.setColor(PRIMARY);
            setWillNotDraw(false);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            if (top) canvas.drawLine(cx, 0, cx, cy, line);
            if (bottom) canvas.drawLine(cx, cy, cx, getHeight(), line);
            canvas.drawCircle(cx, cy, Ui.dp(getContext(), 5.5f), ring);
            canvas.drawCircle(cx, cy, Ui.dp(getContext(), 3.6f), dot);
        }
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
        TextView v = t(c, letter == null || letter.isEmpty() ? "?" : letter.substring(0, 1).toUpperCase(),
                sizeDp * 0.42f, Color.WHITE, true);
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
        root.setBackground(roundTop(c, SURFACE, 22));
        root.setPadding(dp(c, 20), dp(c, 10), dp(c, 20), dp(c, 24));
        View handle = new View(c);
        handle.setBackground(round(c, 0xFFDCE3DE, 2));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(c, 36), dp(c, 4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(handle, hlp);

        LinearLayout titleRow = row(c);
        TextView tv = t(c, title, 17, TEXT, true);
        titleRow.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView close = t(c, "\u00D7", 20, MUTED, false);
        close.setGravity(Gravity.CENTER);
        close.setLayoutParams(new LinearLayout.LayoutParams(dp(c, 32), dp(c, 32)));
        close.setBackground(ripple(c, FIELD, 16));
        close.setOnClickListener(v -> d.dismiss());
        titleRow.addView(close);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(c, 10);
        root.addView(titleRow, tlp);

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
