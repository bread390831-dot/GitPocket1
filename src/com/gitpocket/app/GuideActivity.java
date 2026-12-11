package com.gitpocket.app;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 首次启动引导：使用须知 → 环境检测 → 提交者身份 → 登录 → 欢迎。 */
public class GuideActivity extends android.app.Activity {
    private static final int TOTAL = 5;

    private int step;
    private boolean termsChecked;
    private LinearLayout bodyBox, envBox, accountBox;
    private TextView stepLabel;
    private final View[] stepBars = new View[TOTAL];

    private int stTermux = -1, stGithub = -1, stGit = -1;
    private String termuxDetail = "", githubDetail = "", gitDetail = "";
    private TextView gitStatus;

    private EditText nameInput, emailInput;
    private TextView identityStatus;
    private boolean identitySaving;

    private final TermuxClient tc() { return TermuxClient.get(this); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Ui.BG);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);

        LinearLayout top = Ui.row(this);
        top.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 14), 0);
        top.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 56)));
        TextView back = Ui.t(this, "\u2190", 19, Ui.TEXT, false);
        back.setGravity(Gravity.CENTER);
        back.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
        back.setBackground(Ui.ripple(this, Ui.FIELD, 18));
        back.setOnClickListener(v -> goBack());
        top.addView(back);
        stepLabel = Ui.t(this, "", 12, Ui.MUTED, false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        slp.leftMargin = Ui.dp(this, 10);
        top.addView(stepLabel, slp);
        root.addView(top);

        LinearLayout bars = Ui.row(this);
        bars.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 6));
        for (int i = 0; i < TOTAL; i++) {
            View v = new View(this);
            v.setBackground(Ui.round(this, i == 0 ? Ui.PRIMARY : Ui.BORDER, 4));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 4), 1f);
            if (i > 0) lp.leftMargin = Ui.dp(this, 5);
            bars.addView(v, lp);
            stepBars[i] = v;
        }
        root.addView(bars);

        ScrollView scroll = Ui.scroll(this);
        bodyBox = Ui.col(this);
        bodyBox.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 34));
        scroll.addView(bodyBox, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        render();
    }

    private void render() {
        bodyBox.removeAllViews();
        String[] labels = {"使用须知", "初始配置", "提交身份", "账号登录", "完成"};
        stepLabel.setText(labels[Math.min(step, 4)] + "  ·  " + (Math.min(step, 4) + 1) + "/" + TOTAL);
        for (int i = 0; i < TOTAL; i++) {
            stepBars[i].setBackground(Ui.round(this, i <= step ? Ui.PRIMARY : Ui.BORDER, 4));
        }
        if (step == 0) renderTerms();
        else if (step == 1) renderEnv();
        else if (step == 2) renderIdentity();
        else if (step == 3) renderAccount();
        else renderWelcome();
    }

    // ---------------- 1. 使用须知 ----------------

    private void renderTerms() {
        bodyBox.addView(logoRow("第一次使用", "Git口袋 v" + version()));

        LinearLayout head = Ui.card(this);
        head.addView(Ui.t(this, "使用须知", 20, Ui.TEXT, true));
        TextView sub = Ui.sub(this, "请先读完下面三条，再开始使用。");
        sub.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 14));
        head.addView(sub);

        addTerm(head, "①", "本软件在 GitHub / Gitee 上完全开源免费。如有收费，请立即举报到开发者处。");
        addTerm(head, "②", "使用本软件无需熟知 git 指令，但必须了解 git 的基本知识；新手建议先在 B 站学习 git 入门。");
        addTerm(head, "③", "本软件提供 GitHub、Gitee 两种云端存储与登录方式。GitHub 有墙，使用时需要科学上网。");
        bodyBox.addView(head);

        LinearLayout agree = Ui.card(this);
        agree.setBackground(Ui.ripple(this, Ui.SURFACE, 18));
        CheckBox cb = new CheckBox(this);
        cb.setText("我已阅读并同意《使用须知》");
        cb.setTextSize(14);
        cb.setTextColor(Ui.TEXT);
        cb.setChecked(termsChecked);
        cb.setPadding(0, 0, 0, 0);
        agree.addView(cb);
        agree.setOnClickListener(v -> cb.setChecked(!cb.isChecked()));

        final TextView hint = Ui.t(this, "", 12, Ui.DANGER, false);
        hint.setPadding(0, Ui.dp(this, 6), 0, 0);
        hint.setVisibility(View.GONE);
        LinearLayout.LayoutParams aglp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aglp.topMargin = Ui.dp(this, 12);
        bodyBox.addView(agree, aglp);
        bodyBox.addView(hint);

        LinearLayout btns = Ui.row(this);
        TextView exit = Ui.outlineBtn(this, "返回");
        exit.setOnClickListener(v -> finish());
        final TextView next = Ui.btn(this, "下一步", true);
        next.setAlpha(termsChecked ? 1f : 0.5f);
        if (termsChecked) {
            next.setBackground(Ui.ripple(this, Ui.PRIMARY, 14));
            next.setTextColor(Color.WHITE);
        }
        next.setOnClickListener(v -> {
            if (!termsChecked) {
                hint.setText("请先勾选“我已阅读并同意《使用须知》”");
                hint.setVisibility(View.VISIBLE);
                hint.setAlpha(0.25f);
                hint.animate().alpha(1f).setDuration(260).start();
                cb.setTranslationX(Ui.dp(this, -4));
                cb.animate().translationX(0).setDuration(220).start();
                return;
            }
            step = 1;
            render();
        });
        cb.setOnCheckedChangeListener((buttonView, checked) -> {
            termsChecked = checked;
            next.setAlpha(checked ? 1f : 0.5f);
            next.setBackground(checked ? Ui.ripple(this, Ui.PRIMARY, 14) : Ui.round(this, Ui.FIELD, 14));
            next.setTextColor(checked ? Color.WHITE : Ui.MUTED);
            if (checked) hint.setVisibility(View.GONE);
        });
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f);
        lp1.rightMargin = Ui.dp(this, 8);
        btns.addView(exit, lp1);
        btns.addView(next, new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(this, 18);
        bodyBox.addView(btns, blp);

        TextView foot = Ui.t(this, "继续即表示你理解：真正的 git 命令在 Termux 中执行。", 11, 0xFFA0AAA4, false);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, Ui.dp(this, 14), 0, 0);
        bodyBox.addView(foot);
    }

    private void addTerm(LinearLayout parent, String num, String text) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.TOP);
        TextView n = Ui.t(this, num, 13, Ui.PRIMARY, true);
        n.setGravity(Gravity.CENTER);
        n.setBackground(Ui.round(this, Ui.PRIMARY_SOFT, 13));
        n.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));
        row.addView(n);
        TextView t = Ui.t(this, text, 13.5f, Ui.TEXT, false);
        t.setLineSpacing(Ui.dp(this, 3), 1.12f);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 10);
        row.addView(t, tlp);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = Ui.dp(this, 14);
        parent.addView(row, rlp);
    }

    // ---------------- 2. 环境检测 ----------------

    private void renderEnv() {
        bodyBox.addView(logoRow("初始配置", "先确认运行环境"));

        LinearLayout intro = Ui.card(this);
        TextView title = Ui.t(this, "正在检测初始配置…", 20, Ui.TEXT, true);
        intro.addView(title);
        TextView sub = Ui.sub(this, "检测项共三项。通过一项就变绿并打勾；未通过会变红，右侧可以重新检测。");
        sub.setPadding(0, Ui.dp(this, 6), 0, 0);
        intro.addView(sub);
        bodyBox.addView(intro);

        envBox = Ui.col(this);
        bodyBox.addView(envBox);
        renderEnvRows();

        LinearLayout setup = Ui.card(this);
        setup.addView(Ui.t(this, "连接 Termux（权限与内部设置）", 14.5f, Ui.TEXT, true));
        TextView ss = Ui.sub(this, "沿用原有的连接向导：允许所有文件访问、授予运行 Termux 命令权限，并在 Termux 里执行一次设置。");
        ss.setPadding(0, Ui.dp(this, 5), 0, 0);
        setup.addView(ss);
        boolean storage = tc().hasStorage();
        boolean run = tc().hasRunPermission();
        TextView perms = Ui.t(this, "存储权限 " + (storage ? "✓" : "✗") + "   ·   运行命令权限 " + (run ? "✓" : "✗"),
                12, storage && run ? Ui.SUCCESS : Ui.DANGER, true);
        perms.setPadding(0, Ui.dp(this, 7), 0, 0);
        setup.addView(perms);
        TextView openSetup = Ui.btn(this, "打开连接向导", false);
        openSetup.setOnClickListener(v -> startActivity(new Intent(this, SetupActivity.class)));
        LinearLayout.LayoutParams oslp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        oslp.topMargin = Ui.dp(this, 10);
        setup.addView(openSetup, oslp);
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stlp.topMargin = Ui.dp(this, 4);
        bodyBox.addView(setup, stlp);

        LinearLayout btns = Ui.row(this);
        TextView prev = Ui.outlineBtn(this, "上一步");
        prev.setOnClickListener(v -> {
            step = 0;
            render();
        });
        TextView next = Ui.btn(this, "我已配置好了，继续", true);
        next.setOnClickListener(v -> continueFromEnv());
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f);
        lp1.rightMargin = Ui.dp(this, 8);
        btns.addView(prev, lp1);
        btns.addView(next, new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(this, 16);
        bodyBox.addView(btns, blp);

        TextView tip = Ui.t(this, "提示：三项没有全部通过也可以继续；稍后可在“设置 → 连接 Termux”里补齐。", 11.5f, Ui.MUTED, false);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(0, Ui.dp(this, 10), 0, 0);
        bodyBox.addView(tip);

        startEnvChecks();
    }

    private void renderEnvRows() {
        if (envBox == null) return;
        envBox.removeAllViews();
        envBox.addView(envRow("Termux", "检测系统内是否安装 Termux", stTermux, termuxDetail,
                this::startEnvChecks, this::installTermux));
        envBox.addView(envRow("GitHub 应用", "检测系统内是否安装 GitHub 手机应用", stGithub, githubDetail,
                this::startEnvChecks, this::installGitHubApp));
        envBox.addView(envRow("git 环境", "检测 Termux 中是否安装 git", stGit, gitDetail,
                this::startEnvChecks, this::showGitGuide));
    }

    private LinearLayout envRow(String name, String desc, int state, String detail, Runnable retry, Runnable action) {
        LinearLayout card = Ui.card(this);
        LinearLayout top = Ui.row(this);

        TextView icon = Ui.t(this, state == 1 ? "…" : state == 2 ? "✓" : state == 3 ? "!" : "·",
                15, state == 2 ? Ui.SUCCESS : state == 3 ? Ui.DANGER : Ui.MUTED, true);
        icon.setGravity(Gravity.CENTER);
        icon.setBackground(Ui.round(this, state == 2 ? 0xFFE7F6EC : state == 3 ? 0xFFFDECEA : Ui.FIELD, 15));
        icon.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 30), Ui.dp(this, 30)));
        top.addView(icon);

        LinearLayout texts = Ui.col(this);
        texts.addView(Ui.t(this, name, 15, Ui.TEXT, true));
        String line = state == 1 ? "检测中…" : state == 2 ? "已就绪" : state == 3 ? (detail == null || detail.isEmpty() ? "未检测到" : detail) : desc;
        TextView d = Ui.t(this, line, 12, state == 3 ? Ui.DANGER : Ui.MUTED, false);
        d.setPadding(0, Ui.dp(this, 2), 0, 0);
        texts.addView(d);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 10);
        top.addView(texts, tlp);

        if (state == 3) {
            TextView retryBtn = Ui.miniBtn(this, "重新检测", Ui.PRIMARY);
            retryBtn.setOnClickListener(v -> retry.run());
            top.addView(retryBtn);
        }
        card.addView(top);

        if (state == 3) {
            TextView go = Ui.miniBtn(this, state == 3 && name.equals("git 环境") ? "查看安装步骤" : "去安装", Ui.PRIMARY);
            go.setPadding(Ui.dp(this, 2), Ui.dp(this, 8), Ui.dp(this, 2), 0);
            go.setOnClickListener(v -> action.run());
            card.addView(go);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 10);
        card.setLayoutParams(lp);
        return card;
    }

    private void startEnvChecks() {
        stTermux = 1;
        stGithub = 1;
        stGit = 1;
        termuxDetail = "";
        gitDetail = "";
        if (envBox != null) renderEnvRows();

        final boolean installed = tc().installed();
        stTermux = installed ? 2 : 3;
        if (!installed) termuxDetail = "未检测到 Termux";

        boolean github = false;
        try {
            getPackageManager().getPackageInfo("com.github.android", 0);
            github = true;
        } catch (Exception ignored) {}
        stGithub = github ? 2 : 3;
        githubDetail = github ? "" : "未检测到 GitHub 应用（可选）";

        if (!installed) {
            stGit = 3;
            gitDetail = "需要先安装 Termux";
            if (envBox != null) renderEnvRows();
            return;
        }
        if (!tc().hasRunPermission()) {
            stGit = 3;
            gitDetail = "还没有“运行 Termux 命令”权限";
            if (envBox != null) renderEnvRows();
            return;
        }
        if (!tc().hasStorage()) {
            stGit = 3;
            gitDetail = "还没有“所有文件访问”权限";
            if (envBox != null) renderEnvRows();
            return;
        }
        Bg.run(() -> tc().execSync("command -v git >/dev/null 2>&1 && git --version 2>&1 | head -1 || echo __NOGIT__", 30000),
                (r, e) -> {
                    if (isFinishing()) return;
                    if (e != null) {
                        stGit = 3;
                        gitDetail = "检测失败，请点重新检测";
                    } else if (r.out.contains("__NOGIT__")) {
                        stGit = 3;
                        gitDetail = "Termux 中没有安装 git";
                    } else {
                        stGit = 2;
                        gitDetail = "";
                    }
                    if (step == 1) renderEnvRows();
                });
        if (envBox != null) renderEnvRows();
    }

    private void continueFromEnv() {
        int failed = (stTermux == 3 ? 1 : 0) + (stGit == 3 ? 1 : 0);
        if (failed == 0) {
            step = 2;
            render();
            return;
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle("还有 " + failed + " 项没有通过")
                .setMessage("可以先继续，稍后在“设置 → 连接 Termux”里补齐。要现在继续吗？")
                .setPositiveButton("仍然继续", (d, w) -> {
                    step = 2;
                    render();
                })
                .setNegativeButton("留在本页", null)
                .show();
    }

    private void installTermux() {
        openUrl("https://f-droid.org/packages/com.termux/");
    }

    private void installGitHubApp() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.github.android")));
        } catch (Exception e) {
            openUrl("https://github.com/mobile");
        }
    }

    private void showGitGuide() {
        Ui.Sheet s = Ui.sheet(this, "在 Termux 中安装 git");
        s.body.addView(Ui.sub(this, "这个操作只能由你在 Termux 里完成，App 不会代劳。复制下面两行，打开 Termux 粘贴执行："));
        String cmd = "pkg upgrade -y\npkg install git -y";
        TextView code = Ui.t(this, cmd, 12.5f, 0xFFE8F1EE, false);
        code.setTypeface(android.graphics.Typeface.MONOSPACE);
        code.setTextIsSelectable(true);
        code.setBackground(Ui.round(this, 0xFF17211D, 12));
        code.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 8);
        s.body.addView(code, clp);

        LinearLayout row = Ui.row(this);
        TextView copy = Ui.btn(this, "复制命令", false);
        copy.setOnClickListener(v -> Ui.copy(this, cmd));
        TextView open = Ui.btn(this, "打开 Termux", true);
        open.setOnClickListener(v -> {
            tc().openTermux();
            s.dismiss();
        });
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f);
        lp1.rightMargin = Ui.dp(this, 8);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(this, 12);
        row.addView(copy, lp1);
        row.addView(open, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f));
        s.body.addView(row, rlp);
        s.body.addView(Ui.sub(this, "装好后回到这里点“重新检测”。"));
        s.show();
    }

    // ---------------- 3. 提交者身份 ----------------

    private void renderIdentity() {
        bodyBox.addView(logoRow("提交身份", "一次就好"));

        LinearLayout card = Ui.card(this);
        card.addView(Ui.t(this, "设置提交者姓名与邮箱", 20, Ui.TEXT, true));
        TextView sub = Ui.sub(this, "git 的每次提交都会记录这两个信息，写入 Termux 的全局配置。");
        sub.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 12));
        card.addView(sub);

        card.addView(Ui.label(this, "姓名"));
        nameInput = Ui.input(this, "例如 Umi");
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = Ui.dp(this, 5);
        card.addView(nameInput, nlp);

        TextView el = Ui.label(this, "邮箱");
        el.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 5));
        card.addView(el);
        emailInput = Ui.input(this, "you@example.com");
        emailInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        card.addView(emailInput);

        identityStatus = Ui.t(this, "", 12.5f, Ui.SUCCESS, true);
        identityStatus.setPadding(0, Ui.dp(this, 10), 0, 0);
        identityStatus.setVisibility(View.GONE);
        card.addView(identityStatus);
        bodyBox.addView(card);

        LinearLayout btns = Ui.row(this);
        TextView prev = Ui.outlineBtn(this, "上一步");
        prev.setOnClickListener(v -> {
            step = 1;
            render();
        });
        TextView ok = Ui.btn(this, "配置并继续", true);
        ok.setOnClickListener(v -> saveIdentity());
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f);
        lp1.rightMargin = Ui.dp(this, 8);
        btns.addView(prev, lp1);
        btns.addView(ok, new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(this, 18);
        bodyBox.addView(btns, blp);

        TextView skip = Ui.miniBtn(this, "先跳过，稍后在设置里填写", Ui.MUTED);
        skip.setGravity(Gravity.CENTER);
        skip.setOnClickListener(v -> {
            step = 3;
            render();
        });
        LinearLayout.LayoutParams sklp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sklp.topMargin = Ui.dp(this, 8);
        bodyBox.addView(skip, sklp);

        if (tc().ready()) {
            Bg.run(() -> GitService.identity(this), (ids, e) -> {
                if (isFinishing() || e != null || nameInput == null) return;
                if (nameInput.getText().toString().isEmpty()) nameInput.setText(ids[0]);
                if (emailInput.getText().toString().isEmpty()) emailInput.setText(ids[1]);
            });
        }
    }

    private void saveIdentity() {
        if (identitySaving) return;
        final String name = nameInput.getText().toString().trim();
        final String email = emailInput.getText().toString().trim();
        if (name.isEmpty()) {
            Ui.toast(this, "请填写姓名");
            nameInput.requestFocus();
            return;
        }
        if (email.isEmpty() || !email.contains("@")) {
            Ui.toast(this, "请填写有效邮箱");
            emailInput.requestFocus();
            return;
        }
        Ui.dismissKeyboard(this);
        identitySaving = true;
        identityStatus.setVisibility(View.VISIBLE);
        identityStatus.setTextColor(Ui.MUTED);
        identityStatus.setText("正在写入 Termux…");
        Bg.run(() -> {
            GitService.setIdentity(this, name, email);
            return null;
        }, (v, e) -> {
            identitySaving = false;
            if (isFinishing() || step != 2) return;
            if (e != null) {
                identityStatus.setTextColor(Ui.DANGER);
                identityStatus.setText("配置失败：" + Bg.msg(e));
                return;
            }
            identityStatus.setTextColor(Ui.SUCCESS);
            identityStatus.setText("Hi，" + name + " 配置成功");
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (isFinishing()) return;
                step = 3;
                render();
            }, 850);
        });
    }

    // ---------------- 4. 账号登录 ----------------

    private void renderAccount() {
        bodyBox.addView(logoRow("账号登录", "可选，但推荐"));

        LinearLayout intro = Ui.card(this);
        intro.addView(Ui.t(this, "登录 GitHub / Gitee 账号", 20, Ui.TEXT, true));
        TextView sub = Ui.sub(this, "登录后可以克隆私有仓库、推送代码、管理 Release。也可以先跳过。");
        sub.setPadding(0, Ui.dp(this, 6), 0, 0);
        intro.addView(sub);
        bodyBox.addView(intro);

        accountBox = Ui.col(this);
        bodyBox.addView(accountBox);
        renderAccounts();

        LinearLayout btns = Ui.row(this);
        TextView prev = Ui.outlineBtn(this, "上一步");
        prev.setOnClickListener(v -> {
            step = 2;
            render();
        });
        TextView next = Ui.btn(this, "完成", true);
        next.setOnClickListener(v -> {
            step = 4;
            render();
        });
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f);
        lp1.rightMargin = Ui.dp(this, 8);
        btns.addView(prev, lp1);
        btns.addView(next, new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(this, 18);
        bodyBox.addView(btns, blp);

        TextView skip = Ui.miniBtn(this, "跳过，先进入", Ui.MUTED);
        skip.setGravity(Gravity.CENTER);
        skip.setOnClickListener(v -> {
            step = 4;
            render();
        });
        LinearLayout.LayoutParams sklp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sklp.topMargin = Ui.dp(this, 8);
        bodyBox.addView(skip, sklp);

        TextView tip = Ui.t(this, "登录页面需要令牌，只保存在本机。登录完成后按返回键回到这里。", 11.5f, Ui.MUTED, false);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(0, Ui.dp(this, 12), 0, 0);
        bodyBox.addView(tip);
    }

    private void renderAccounts() {
        if (accountBox == null) return;
        accountBox.removeAllViews();
        accountBox.addView(accountCard("GitHub", "github", "https://github.com/settings/tokens/new?scopes=repo,read:user&description=GitPocket", Ui.ACCENT));
        accountBox.addView(accountCard("Gitee", "gitee", "https://gitee.com/profile/personal_access_tokens", 0xFFC71D23));
    }

    private LinearLayout accountCard(String label, String platform, String tokenUrl, int color) {
        boolean logged = !Prefs.tokenFor(this, platform).isEmpty();
        String login = platform.equals("gitee") ? Prefs.giteeLogin(this) : Prefs.ghLogin(this);
        LinearLayout card = Ui.card(this);
        LinearLayout row = Ui.row(this);
        TextView badge = Ui.t(this, platform.equals("gitee") ? "Gitee" : "GitHub", 13, Color.WHITE, true);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(Ui.round(this, color, 10));
        badge.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 54), Ui.dp(this, 34)));
        row.addView(badge);

        LinearLayout texts = Ui.col(this);
        texts.addView(Ui.t(this, logged ? "已登录 @" + login : "登录 " + label + " 账号", 14.5f, Ui.TEXT, true));
        texts.addView(Ui.sub(this, logged ? "令牌已保存，凭据会写入 Termux" : "使用个人访问令牌登录"));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 10);
        row.addView(texts, tlp);

        TextView action = Ui.miniBtn(this, logged ? "管理" : "登录", Ui.PRIMARY);
        row.addView(action);
        card.addView(row);
        card.setBackground(Ui.ripple(this, Ui.SURFACE, 18));
        card.setClickable(true);
        card.setOnClickListener(v -> {
            Intent i = new Intent(this, platform.equals("gitee") ? GiteeActivity.class : GitHubActivity.class);
            startActivity(i);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 10);
        card.setLayoutParams(lp);
        return card;
    }

    // ---------------- 5. 欢迎 ----------------

    private void renderWelcome() {
        LinearLayout card = Ui.card(this);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(Ui.dp(this, 20), Ui.dp(this, 36), Ui.dp(this, 20), Ui.dp(this, 34));

        SplashActivity.GitMark mark = new SplashActivity.GitMark(this);
        card.addView(mark, new LinearLayout.LayoutParams(Ui.dp(this, 60), Ui.dp(this, 60)));

        final TextView title = Ui.t(this, "Git口袋", 38, Ui.PRIMARY, true);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, Ui.dp(this, 18), 0, 0);
        card.addView(title);
        title.post(() -> {
            Shader shader = new LinearGradient(0, 0, Math.max(1, title.getWidth()), title.getHeight(),
                    new int[]{0xFF176B57, 0xFF2F6FED, 0xFF8A4FFF, 0xFFF05032},
                    null, Shader.TileMode.CLAMP);
            title.getPaint().setShader(shader);
            title.invalidate();
        });

        TextView done = Ui.t(this, "您已完成所有配置", 17, Ui.SUCCESS, true);
        done.setGravity(Gravity.CENTER);
        done.setPadding(0, Ui.dp(this, 12), 0, 0);
        card.addView(done);

        TextView sub = Ui.sub(this, "接下来打开一个仓库，或从 GitHub / Gitee 克隆一个。");
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 26));
        card.addView(sub);

        TextView enter = Ui.btn(this, "进入", true);
        enter.setOnClickListener(v -> {
            Prefs.setOnboarded(this);
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            finish();
        });
        card.addView(enter, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52)));
        bodyBox.addView(card);

        TextView ver = Ui.t(this, "v" + version(), 11, 0xFFA0AAA4, false);
        ver.setGravity(Gravity.CENTER);
        ver.setPadding(0, Ui.dp(this, 18), 0, 0);
        bodyBox.addView(ver);

        TextView review = Ui.miniBtn(this, "再看看环境检测", Ui.MUTED);
        review.setGravity(Gravity.CENTER);
        review.setOnClickListener(v -> {
            step = 1;
            render();
        });
        bodyBox.addView(review);
    }

    // ---------------- 公共 ----------------

    private LinearLayout logoRow(String kicker, String trailing) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 14));
        LinearLayout texts = Ui.col(this);
        texts.addView(Ui.t(this, kicker, 20, Ui.TEXT, true));
        texts.addView(Ui.sub(this, trailing));
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private void goBack() {
        if (step > 0) {
            step--;
            render();
        } else {
            finish();
        }
    }

    @Override
    public void onBackPressed() {
        goBack();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (step == 1) render();
        else if (step == 3) renderAccounts();
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Ui.copy(this, url);
            Ui.toast(this, "已复制链接");
        }
    }

    private String version() {
        try {
            String v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return v == null || v.isEmpty() ? "1.0.0" : v;
        } catch (Exception e) {
            return "1.0.0";
        }
    }
}
