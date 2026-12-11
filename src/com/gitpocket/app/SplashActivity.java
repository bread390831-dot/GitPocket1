package com.gitpocket.app;

import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 启动页：白底、黑色粗体标题、蓝色作者署名；随后进入引导页或首页。 */
public class SplashActivity extends android.app.Activity {
    private boolean routed;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Window w = getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.WHITE));
        w.setStatusBarColor(Color.WHITE);
        w.setNavigationBarColor(Color.WHITE);
        w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.WHITE);
        setContentView(root);

        LinearLayout center = Ui.col(this);
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.CENTER;
        root.addView(center, clp);

        GitMark mark = new GitMark(this);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(Ui.dp(this, 74), Ui.dp(this, 74));
        mlp.gravity = Gravity.CENTER_HORIZONTAL;
        center.addView(mark, mlp);

        TextView title = Ui.t(this, "GitPockets", 33, Ui.TEXT, true);
        title.setGravity(Gravity.CENTER);
        title.setLetterSpacing(-0.02f);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Ui.dp(this, 20);
        center.addView(title, tlp);

        TextView by = Ui.t(this, "by Umi的面包酱", 13.5f, 0xFF2F6FED, false);
        by.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(this, 7);
        center.addView(by, blp);

        TextView sub = Ui.t(this, "把 Git 握在手里", 12.5f, 0xFF8A9690, false);
        sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 26);
        center.addView(sub, slp);

        TextView ver = Ui.t(this, "v" + version(), 11, 0xFFB2BCB6, false);
        ver.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams vlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        vlp.bottomMargin = Ui.dp(this, 34);
        root.addView(ver, vlp);

        center.setAlpha(0f);
        center.setTranslationY(Ui.dp(this, 12));
        center.animate().alpha(1f).translationY(0).setDuration(480).start();

        root.setOnClickListener(v -> route());
        new Handler(Looper.getMainLooper()).postDelayed(this::route, 1400);
    }

    private void route() {
        if (routed || isFinishing()) return;
        routed = true;
        Intent i;
        if (!Prefs.onboarded(this) && (Prefs.setupSeen(this) || Prefs.termuxOkAt(this) > 0)) {
            Prefs.setOnboarded(this);
        }
        if (Prefs.onboarded(this)) {
            i = new Intent(this, MainActivity.class);
        } else {
            i = new Intent(this, GuideActivity.class);
        }
        startActivity(i);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }

    private String version() {
        try {
            String v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return v == null || v.isEmpty() ? "1.0.0" : v;
        } catch (Exception e) {
            return "1.0.0";
        }
    }

    /** 极简 Git 分支标记，全部用 Canvas 画，避免额外资源。 */
    static class GitMark extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF box = new RectF();
        private final Path path = new Path();

        GitMark(android.content.Context c) {
            super(c);
            bg.setColor(Color.WHITE);
            p.setColor(0xFF176B57);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            float pad = w * 0.08f;
            box.set(pad, pad, w - pad, h - pad);
            bg.setStyle(Paint.Style.FILL);
            canvas.drawRoundRect(box, w * 0.24f, w * 0.24f, bg);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(2f, w * 0.052f));
            p.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawRoundRect(box, w * 0.24f, w * 0.24f, p);

            float cx = w / 2f;
            float top = h * 0.30f, bottom = h * 0.70f;
            canvas.drawLine(cx, top, cx, bottom, p);
            canvas.drawLine(cx, h * 0.50f, w * 0.68f, h * 0.50f, p);
            canvas.drawLine(w * 0.68f, h * 0.50f, w * 0.68f, h * 0.38f, p);

            p.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx, top, w * 0.048f, p);
            canvas.drawCircle(cx, bottom, w * 0.048f, p);
            canvas.drawCircle(w * 0.68f, h * 0.38f, w * 0.048f, p);
        }
    }
}
