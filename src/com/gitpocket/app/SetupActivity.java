package com.gitpocket.app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 一次性设置：存储权限、Termux RUN_COMMAND 权限、Termux 内部设置。 */
public class SetupActivity extends android.app.Activity {
    private static final int REQ_RUN = 11;
    private static final int REQ_STORAGE = 12;

    private TextView storagePill, runPill, testPill, testOut, termuxState;
    private TextView storageBtn, runBtn, testBtn;
    private final TermuxClient tc() { return TermuxClient.get(this); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topbar(this, "连接 Termux", true, null, null));

        ScrollView scroll = Ui.scroll(this);
        LinearLayout c = Ui.col(this);
        c.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 40));
        scroll.addView(c, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        LinearLayout hero = Ui.hero(this);
        hero.addView(Ui.heroChip(this, "\u25CF  一次性设置"));
        TextView ht = Ui.t(this, "连接 Termux", 22, android.graphics.Color.WHITE, true);
        ht.setPadding(0, Ui.dp(this, 10), 0, 0);
        hero.addView(ht);
        TextView hs = Ui.t(this, "真正的 git 仍然在 Termux 里执行，App 只负责图形界面。",
                12, 0xCCFFFFFF, false);
        hs.setPadding(0, Ui.dp(this, 4), 0, 0);
        hero.addView(hs);
        c.addView(hero);

        // 1. 存储
        LinearLayout s1 = step("1", "允许访问手机存储", "用于和 Termux 交换命令与结果（/sdcard/Download/GitPocket）。");
        storagePill = Ui.pill(this, "", Ui.TEXT, Ui.FIELD);
        s1.addView(storagePill);
        storageBtn = Ui.btn(this, "去开启", false);
        storageBtn.setOnClickListener(v -> requestStorage());
        s1.addView(storageBtn, btnLp());
        c.addView(s1);

        // 2. RUN_COMMAND
        LinearLayout s2 = step("2", "允许 Git口袋 运行 Termux 命令", "系统会弹出一次授权框；如果没有弹窗，请检查 Termux 是否已安装。");
        runPill = Ui.pill(this, "", Ui.TEXT, Ui.FIELD);
        s2.addView(runPill);
        runBtn = Ui.btn(this, "授权", false);
        runBtn.setOnClickListener(v -> {
            if (!tc().installed()) {
                Ui.toast(this, "没有找到 Termux，请先安装");
                return;
            }
            requestPermissions(new String[]{TermuxClient.RUN_PERMISSION}, REQ_RUN);
        });
        s2.addView(runBtn, btnLp());
        c.addView(s2);

        // 3. Termux 内部
        LinearLayout s3 = step("3", "在 Termux 里执行一次设置", "打开 Termux，把下面的命令整段粘贴执行。它只做三件事：装 git、允许外部命令、允许写存储。");
        String cmd = "pkg install git -y\n"
                + "termux-setup-storage\n"
                + "mkdir -p ~/.termux\n"
                + "echo \"allow-external-apps=true\" >> ~/.termux/termux.properties\n"
                + "termux-reload-settings";
        TextView code = Ui.t(this, cmd, 12, 0xFFE8F1EE, false);
        code.setTypeface(android.graphics.Typeface.MONOSPACE);
        code.setTextIsSelectable(true);
        code.setBackground(Ui.round(this, 0xFF17211D, 12));
        code.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 4);
        s3.addView(code, clp);

        LinearLayout btns = Ui.row(this);
        TextView copy = Ui.btn(this, "复制命令", false);
        copy.setOnClickListener(v -> Ui.copy(this, cmd));
        TextView open = Ui.btn(this, "打开 Termux", true);
        open.setOnClickListener(v -> tc().openTermux());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f);
        blp.rightMargin = Ui.dp(this, 8);
        btns.addView(copy, blp);
        btns.addView(open, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f));
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp2.topMargin = Ui.dp(this, 10);
        s3.addView(btns, blp2);

        termuxState = Ui.sub(this, "Termux：检测中…");
        termuxState.setPadding(0, Ui.dp(this, 6), 0, 0);
        s3.addView(termuxState);
        c.addView(s3);

        // 4. 测试
        LinearLayout s4 = step("4", "测试连接", "会通过 Termux 执行 echo 和 git --version。");
        testPill = Ui.pill(this, "未测试", Ui.MUTED, Ui.FIELD);
        s4.addView(testPill);
        testBtn = Ui.btn(this, "测试连接", true);
        testBtn.setOnClickListener(v -> runTest());
        s4.addView(testBtn, btnLp());
        testOut = Ui.t(this, "", 12, Ui.MUTED, false);
        testOut.setTypeface(android.graphics.Typeface.MONOSPACE);
        testOut.setPadding(0, Ui.dp(this, 8), 0, 0);
        testOut.setVisibility(View.GONE);
        s4.addView(testOut);
        c.addView(s4);

        LinearLayout help = Ui.card(this);
        help.addView(Ui.t(this, "连不上？", 14, Ui.TEXT, true));
        TextView h = Ui.sub(this, "• Termux 必须是 F-Droid 或 GitHub 版本（Play 版已停止更新）\n"
                + "• 检查 ~/.termux/termux.properties 中 allow-external-apps=true\n"
                + "• 设置 → 应用 → Termux → 电池 → 不限制\n"
                + "• 部分系统（ColorOS / MIUI）需要允许 Termux 自启动");
        h.setPadding(0, Ui.dp(this, 6), 0, 0);
        help.addView(h);
        c.addView(help);

        TextView done = Ui.btn(this, "完成", true);
        done.setOnClickListener(v -> {
            Prefs.setSetupSeen(this);
            finish();
        });
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 48));
        dlp.topMargin = Ui.dp(this, 16);
        c.addView(done, dlp);

        refresh();
    }

    private LinearLayout step(String num, String title, String desc) {
        LinearLayout card = Ui.card(this);
        LinearLayout head = Ui.row(this);
        TextView n = Ui.t(this, num, 13, Ui.PRIMARY, true);
        n.setGravity(Gravity.CENTER);
        n.setBackground(Ui.round(this, Ui.PRIMARY_SOFT, 14));
        n.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 28), Ui.dp(this, 28)));
        head.addView(n);
        TextView tt = Ui.t(this, title, 15, Ui.TEXT, true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 10);
        head.addView(tt, tlp);
        card.addView(head);
        TextView d = Ui.sub(this, desc);
        d.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 10));
        card.addView(d);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 10);
        card.setLayoutParams(lp);
        return card;
    }

    private LinearLayout.LayoutParams btnLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        lp.topMargin = Ui.dp(this, 10);
        return lp;
    }

    private void refresh() {
        boolean storage = tc().hasStorage();
        setPill(storagePill, storage, "已开启", "未开启");
        storageBtn.setVisibility(storage ? View.GONE : View.VISIBLE);

        boolean run = tc().hasRunPermission();
        setPill(runPill, run, "已授权", "未授权");
        runBtn.setVisibility(run ? View.GONE : View.VISIBLE);

        if (tc().installed()) {
            termuxState.setText("Termux 已安装。若第 3 步已执行完，可以直接测试。");
            termuxState.setTextColor(Ui.MUTED);
        } else {
            termuxState.setText("没有检测到 Termux，请先安装 Termux（F-Droid 或 GitHub 版本）。");
            termuxState.setTextColor(Ui.DANGER);
        }

        if (storage && run && tc().installed()) {
            testBtn.setEnabled(true);
            testBtn.setAlpha(1f);
        } else {
            testBtn.setEnabled(false);
            testBtn.setAlpha(0.45f);
        }
    }

    private void setPill(TextView v, boolean ok, String okText, String badText) {
        v.setText(ok ? okText : badText);
        v.setTextColor(ok ? 0xFF15803D : Ui.DANGER);
        v.setBackground(Ui.round(this, ok ? 0xFFE7F6EC : 0xFFFDECEA, 20));
    }

    private void requestStorage() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Exception e) {
                try {
                    startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                } catch (Exception e2) {
                    Ui.toast(this, "无法打开设置页面");
                }
            }
        } else {
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_STORAGE);
        }
    }

    private void runTest() {
        testBtn.setEnabled(false);
        testBtn.setText("测试中…");
        testPill.setText("测试中");
        testPill.setTextColor(Ui.MUTED);
        testPill.setBackground(Ui.round(this, Ui.FIELD, 20));
        testOut.setVisibility(View.GONE);

        Bg.run(() -> tc().execSync(
                        "echo GITPOCKET_OK; command -v git >/dev/null && echo GIT_OK || echo GIT_MISSING; git --version 2>&1 | head -1",
                        30000),
                (r, e) -> {
                    if (isFinishing()) return;
                    testBtn.setEnabled(true);
                    testBtn.setText("重新测试");
                    if (e != null) {
                        setPill(testPill, false, "", "连接失败");
                        testOut.setVisibility(View.VISIBLE);
                        testOut.setText(Bg.msg(e));
                        testOut.setTextColor(Ui.DANGER);
                        Prefs.clearTermuxOk(SetupActivity.this);
                        return;
                    }
                    boolean ok = r.out.contains("GITPOCKET_OK");
                    if (!ok) {
                        setPill(testPill, false, "", "连接失败");
                    } else if (!r.out.contains("GIT_OK")) {
                        setPill(testPill, false, "", "缺少 git");
                        testOut.setVisibility(View.VISIBLE);
                        testOut.setTextColor(Ui.WARN);
                        testOut.setText("Termux 已连通，但还没有安装 git。\n请在 Termux 里执行：pkg install git -y");
                        return;
                    } else {
                        setPill(testPill, true, "连接成功", "");
                        Prefs.setTermuxOk(SetupActivity.this);
                    }
                    String out = r.out.trim();
                    if (!out.isEmpty()) {
                        testOut.setVisibility(View.VISIBLE);
                        testOut.setText(out);
                        testOut.setTextColor(ok ? Ui.MUTED : Ui.DANGER);
                    }
                });
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }
}
