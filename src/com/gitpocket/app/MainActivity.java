package com.gitpocket.app;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

public class MainActivity extends android.app.Activity {
    private static final int REQ_OPEN = 100;
    private static final int REQ_CLONE_DIR = 101;
    private static final int REQ_CREATE_DIR = 102;

    private LinearLayout heroBox, accountsBox, recentsBox;
    private Dialog busy;
    private EditText pendingField;

    private final TermuxClient tc() { return TermuxClient.get(this); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!Prefs.onboarded(this)) {
            if (Prefs.setupSeen(this) || Prefs.termuxOkAt(this) > 0) {
                Prefs.setOnboarded(this);
            } else {
                startActivity(new Intent(this, GuideActivity.class));
                finish();
                return;
            }
        }
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topbar2(this, "Git 口袋", false,
                "设置", () -> startActivity(new Intent(this, SettingsActivity.class)),
                "\u25CE", () -> startActivity(new Intent(this, MonitorActivity.class))));

        ScrollView scroll = Ui.scroll(this);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 30));
        scroll.addView(content, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        heroBox = Ui.col(this);
        content.addView(heroBox);
        content.addView(Ui.sectionHeader(this, "账号与仓库", "管理", () -> startActivity(new Intent(this, SettingsActivity.class))));
        accountsBox = Ui.col(this);
        content.addView(accountsBox);

        content.addView(Ui.sectionHeader(this, "最近仓库", "新建", this::showCreateSheet));
        recentsBox = Ui.col(this);
        content.addView(recentsBox);

        TextView footer = Ui.t(this, "v" + version() + " · 图形界面在这里，git 命令在 Termux 里", 11f, 0xFFA5AFA9, false);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, Ui.dp(this, 26), 0, 0);
        content.addView(footer);

        refresh();
    }

    private void refresh() {
        renderHero();
        renderAccounts();
        renderRecents();
    }

    private void renderHero() {
        heroBox.removeAllViews();
        boolean ready = tc().ready();
        LinearLayout hero = Ui.hero(this);
        hero.addView(Ui.heroChip(this, ready ? "\u25CF  Termux 已连接" : "\u25CF  设置未完成"));

        TextView title = Ui.t(this, "把 Git 握在手里", 23, Color.WHITE, true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Ui.dp(this, 12);
        hero.addView(title, tlp);

        TextView sub = Ui.t(this, ready ? "Termux 里执行 · 图形界面操作" : "先完成一次设置，之后全部点按",
                12.5f, 0xCCFFFFFF, false);
        sub.setPadding(0, Ui.dp(this, 4), 0, 0);
        hero.addView(sub);

        if (!ready) {
            TextView miss = Ui.t(this, missingShort(), 11, 0xA8FFFFFF, false);
            miss.setPadding(0, Ui.dp(this, 6), 0, 0);
            hero.addView(miss);
        }

        LinearLayout buttons = Ui.row(this);
        if (ready) {
            TextView open = Ui.heroBtn(this, "打开仓库", true);
            open.setOnClickListener(v -> startPicker("repo", REQ_OPEN));
            TextView clone = Ui.heroBtn(this, "克隆仓库", false);
            clone.setOnClickListener(v -> showCloneSheet());
            LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1f);
            lp1.rightMargin = Ui.dp(this, 8);
            buttons.addView(open, lp1);
            buttons.addView(clone, new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1f));
        } else {
            TextView setup = Ui.heroBtn(this, "连接 Termux", true);
            setup.setOnClickListener(v -> startActivity(new Intent(this, SetupActivity.class)));
            TextView termux = Ui.heroBtn(this, "打开 Termux", false);
            termux.setOnClickListener(v -> tc().openTermux());
            LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1f);
            lp1.rightMargin = Ui.dp(this, 8);
            buttons.addView(setup, lp1);
            buttons.addView(termux, new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1f));
        }
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(this, 16);
        hero.addView(buttons, blp);
        heroBox.addView(hero);
    }

    private void renderAccounts() {
        accountsBox.removeAllViews();
        accountsBox.addView(accountCard("github"));
        accountsBox.addView(accountCard("gitee"));

        LinearLayout cloud = Ui.card(this);
        cloud.setBackground(Ui.ripple(this, Ui.SURFACE, 18));
        cloud.setClickable(true);
        cloud.setOnClickListener(v -> startActivity(new Intent(this, CloudReposActivity.class)));
        LinearLayout cr = Ui.row(this);
        TextView cloudIcon = Ui.t(this, "\u2601", 20, Ui.PRIMARY, true);
        cloudIcon.setGravity(Gravity.CENTER);
        cloudIcon.setBackground(Ui.round(this, Ui.PRIMARY_SOFT, 12));
        cloudIcon.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 42), Ui.dp(this, 42)));
        cr.addView(cloudIcon);
        LinearLayout cloudTexts = Ui.col(this);
        cloudTexts.addView(Ui.t(this, "云端仓库", 15, Ui.TEXT, true));
        cloudTexts.addView(Ui.sub(this, "GitHub 与 Gitee 分开显示，一起浏览"));
        LinearLayout.LayoutParams ctlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        ctlp.leftMargin = Ui.dp(this, 12);
        cr.addView(cloudTexts, ctlp);
        cr.addView(Ui.t(this, "\u203A", 20, 0xFFB0B6BF, false));
        cloud.addView(cr);
        LinearLayout.LayoutParams cloudLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cloudLp.topMargin = Ui.dp(this, 10);
        accountsBox.addView(cloud, cloudLp);

        LinearLayout collab = Ui.card(this);
        collab.setBackground(Ui.ripple(this, Ui.SURFACE, 18));
        collab.setClickable(true);
        collab.setOnClickListener(v -> startActivity(new Intent(this, CollaborateActivity.class)));
        LinearLayout row = Ui.row(this);
        TextView icon = Ui.t(this, "\u2442", 20, Ui.PRIMARY, true);
        icon.setGravity(Gravity.CENTER);
        icon.setBackground(Ui.round(this, Ui.PRIMARY_SOFT, 12));
        icon.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 42), Ui.dp(this, 42)));
        row.addView(icon);
        LinearLayout texts = Ui.col(this);
        texts.addView(Ui.t(this, "协作与 Fork", 15, Ui.TEXT, true));
        texts.addView(Ui.sub(this, "查他人仓库 · 同步上游 · 管理合作者"));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 12);
        row.addView(texts, tlp);
        row.addView(Ui.t(this, "\u203A", 20, 0xFFB0B6BF, false));
        collab.addView(row);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 10);
        accountsBox.addView(collab, clp);
    }

    private LinearLayout accountCard(String platform) {
        boolean gitee = "gitee".equals(platform);
        boolean logged = !Prefs.tokenFor(this, platform).isEmpty();
        String login = gitee ? Prefs.giteeLogin(this) : Prefs.ghLogin(this);
        String name = gitee ? Prefs.giteeName(this) : Prefs.ghName(this);

        LinearLayout card = Ui.card(this);
        card.setClickable(true);
        card.setBackground(Ui.ripple(this, Ui.SURFACE, 18));
        card.setOnClickListener(v -> startActivity(new Intent(this,
                gitee ? GiteeActivity.class : GitHubActivity.class)));
        LinearLayout row = Ui.row(this);
        row.addView(Ui.avatar(this, logged ? login : (gitee ? "Gitee" : "G"), 42));

        LinearLayout texts = Ui.col(this);
        String title = logged ? (name == null || name.isEmpty() ? login : name) : "接入 " + (gitee ? "Gitee" : "GitHub") + " 账号";
        texts.addView(Ui.t(this, title, 15, Ui.TEXT, true));
        texts.addView(Ui.sub(this, logged ? "@" + login : (gitee ? "国内访问更稳定，支持私有仓库" : "登录后克隆私有仓库、推送代码")));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 12);
        row.addView(texts, tlp);

        TextView action = Ui.pill(this, logged ? "已连接" : "连接",
                logged ? Ui.SUCCESS : Ui.PRIMARY,
                logged ? 0xFFE9F7EF : Ui.PRIMARY_SOFT);
        row.addView(action);
        card.addView(row);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 10);
        card.setLayoutParams(clp);
        return card;
    }

    private String version() {
        try {
            String v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return v == null || v.isEmpty() ? "1.0.0" : v;
        } catch (Exception e) {
            return "1.0.0";
        }
    }

    private void renderRecents() {
        recentsBox.removeAllViews();
        List<String[]> recents = Prefs.recents(this);
        if (recents.isEmpty()) {
            LinearLayout empty = Ui.dashedCard(this);
            empty.addView(Ui.t(this, "还没有仓库", 15, Ui.TEXT, true));
            TextView d = Ui.sub(this, "从 Termux 打开已有仓库，或从 GitHub 克隆一个。");
            d.setPadding(0, Ui.dp(this, 5), 0, 0);
            empty.addView(d);
            recentsBox.addView(empty);
            return;
        }

        LinearLayout card = Ui.card(this);
        card.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        for (int i = 0; i < recents.size(); i++) {
            final String path = recents.get(i)[0];
            String name = recents.get(i)[1];
            if (name == null || name.isEmpty()) name = baseName(path);
            final String repoName = name;

            LinearLayout row = Ui.row(this);
            row.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
            row.setBackground(Ui.ripple(this, 0x00000000, 0));

            TextView icon = Ui.t(this, repoName.isEmpty() ? "G" : repoName.substring(0, 1).toUpperCase(),
                    16, Ui.PRIMARY, true);
            icon.setGravity(Gravity.CENTER);
            icon.setBackground(Ui.round(this, Ui.PRIMARY_SOFT, 12));
            icon.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
            row.addView(icon);

            LinearLayout texts = Ui.col(this);
            texts.addView(Ui.t(this, repoName, 15, Ui.TEXT, true));
            TextView p = Ui.t(this, prettyPath(path), 11.5f, Ui.MUTED, false);
            p.setSingleLine(true);
            p.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            p.setPadding(0, Ui.dp(this, 2), 0, 0);
            texts.addView(p);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tlp.leftMargin = Ui.dp(this, 11);
            row.addView(texts, tlp);
            row.addView(Ui.t(this, "\u203A", 20, 0xFFB0B6BF, false));

            row.setOnClickListener(v -> openRepo(path));
            row.setOnLongClickListener(v -> {
                new AlertDialog.Builder(this)
                        .setTitle(repoName)
                        .setItems(new String[]{"从最近列表移除"}, (dd, w) -> {
                            Prefs.removeRecent(this, path);
                            refresh();
                        })
                        .show();
                return true;
            });
            card.addView(row);
            if (i < recents.size() - 1) {
                View div = Ui.divider(this);
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 0.7f));
                dlp.leftMargin = Ui.dp(this, 63);
                card.addView(div, dlp);
            }
        }
        recentsBox.addView(card);
    }

    private String missingShort() {
        if (!tc().installed()) return "没有找到 Termux，请先安装";
        if (!tc().hasStorage()) return "还差：所有文件访问权限";
        if (!tc().hasRunPermission()) return "还差：运行 Termux 命令权限";
        return "还差：连通测试或 Termux 内部设置";
    }

    private void openRepo(String path) {
        if (!tc().ready()) {
            startActivity(new Intent(this, SetupActivity.class));
            return;
        }
        showBusy("正在检查仓库…");
        Bg.run(() -> GitService.repoRoot(MainActivity.this, path), (root, e) -> {
            dismissBusy();
            if (isFinishing()) return;
            if (e != null) {
                if (e instanceof GitService.GitError && ((GitService.GitError) e).dubious) {
                    askTrust(path);
                    return;
                }
                Ui.error(this, "打不开这个仓库", Bg.msg(e));
                return;
            }
            Prefs.addRecent(this, root, baseName(root));
            Intent i = new Intent(this, RepoActivity.class);
            i.putExtra("repo", root);
            startActivity(i);
            refresh();
        });
    }

    private void askTrust(final String path) {
        new AlertDialog.Builder(this)
                .setTitle("需要信任这个文件夹")
                .setMessage("这个仓库在共享存储里，Git 认为它属于其他应用，因此拒绝操作。\n\n"
                        + "信任只会在 Termux 的 git 配置里加一条 safe.directory，不会修改代码，也不会上传任何东西。")
                .setPositiveButton("信任并打开", (d, w) -> {
                    showBusy("正在信任目录…");
                    Bg.run(() -> {
                        GitService.trustRepo(MainActivity.this, path);
                        return null;
                    }, (v, err) -> {
                        dismissBusy();
                        if (isFinishing()) return;
                        if (err != null) {
                            Ui.error(this, "信任失败", Bg.msg(err));
                            return;
                        }
                        Ui.toast(this, "已信任，继续打开");
                        openRepo(path);
                    });
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void startPicker(String mode, int req) {
        if (!tc().ready()) {
            startActivity(new Intent(this, SetupActivity.class));
            return;
        }
        Intent i = new Intent(this, BrowserActivity.class);
        i.putExtra("path", TermuxClient.TERMUX_HOME);
        i.putExtra("mode", mode);
        startActivityForResult(i, req);
    }

    private void showCloneSheet() {
        if (!tc().ready()) {
            startActivity(new Intent(this, SetupActivity.class));
            return;
        }
        Ui.Sheet s = Ui.sheet(this, "克隆仓库");
        EditText url = Ui.input(this, "仓库地址（https 或 git@）");
        url.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        s.body.addView(url);
        TextView cloudPick = Ui.miniBtn(this, "从 GitHub / Gitee 账号选择…", Ui.PRIMARY);
        cloudPick.setOnClickListener(v -> {
            s.dismiss();
            startActivity(new Intent(this, CloudReposActivity.class));
        });
        s.body.addView(cloudPick);

        TextView l1 = Ui.label(this, "保存到");
        l1.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4));
        s.body.addView(l1);
        EditText dest = Ui.input(this, "父目录");
        dest.setText(TermuxClient.TERMUX_HOME);
        s.body.addView(dest);
        TextView choose = Ui.miniBtn(this, "选择目录…", Ui.PRIMARY);
        choose.setOnClickListener(v -> {
            pendingField = dest;
            Intent i = new Intent(this, BrowserActivity.class);
            i.putExtra("path", dest.getText().toString());
            i.putExtra("mode", "parent");
            startActivityForResult(i, REQ_CLONE_DIR);
        });
        s.body.addView(choose);

        TextView l2 = Ui.label(this, "文件夹名（留空自动取名）");
        l2.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        s.body.addView(l2);
        EditText name = Ui.input(this, "repo");
        s.body.addView(name);

        LinearLayout btns = Ui.row(this);
        TextView cancel = Ui.btn(this, "取消", false);
        TextView ok = Ui.btn(this, "克隆", true);
        cancel.setOnClickListener(v -> s.dismiss());
        ok.setOnClickListener(v -> {
            String u = url.getText().toString().trim();
            String parent = dest.getText().toString().trim();
            String n = name.getText().toString().trim();
            if (u.isEmpty()) { Ui.toast(this, "请填写仓库地址"); return; }
            if (parent.isEmpty()) { Ui.toast(this, "请选择保存位置"); return; }
            if (n.isEmpty()) n = baseName(u);
            if (n.isEmpty() || n.contains("/") || n.equals(".") || n.equals("..")) {
                Ui.toast(this, "文件夹名不合法");
                return;
            }
            String target = parent.endsWith("/") ? parent + n : parent + "/" + n;
            s.dismiss();
            doClone(u, target);
        });
        LinearLayout.LayoutParams lc = new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f);
        lc.rightMargin = Ui.dp(this, 8);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(this, 16);
        btns.addView(cancel, lc);
        btns.addView(ok, new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f));
        s.body.addView(btns, blp);
        s.show();
    }

    private void doClone(String url, String target) {
        showBusy("正在克隆…\n首次克隆或仓库较大时会久一点");
        Bg.run(() -> {
            GitService.cloneRepo(MainActivity.this, url, target);
            return target;
        }, (path, e) -> {
            dismissBusy();
            if (isFinishing()) return;
            if (e != null) {
                Ui.error(this, "克隆失败", Bg.msg(e));
                return;
            }
            Prefs.addRecent(this, path, baseName(path));
            Ui.toast(this, "克隆完成");
            Intent i = new Intent(this, RepoActivity.class);
            i.putExtra("repo", path);
            startActivity(i);
            refresh();
        });
    }

    private void showCreateSheet() {
        if (!tc().ready()) {
            startActivity(new Intent(this, SetupActivity.class));
            return;
        }
        Ui.Sheet s = Ui.sheet(this, "新建仓库");
        TextView l1 = Ui.label(this, "父目录");
        s.body.addView(l1);
        EditText dest = Ui.input(this, "父目录");
        dest.setText(TermuxClient.TERMUX_HOME);
        s.body.addView(dest);
        TextView choose = Ui.miniBtn(this, "选择目录…", Ui.PRIMARY);
        choose.setOnClickListener(v -> {
            pendingField = dest;
            Intent i = new Intent(this, BrowserActivity.class);
            i.putExtra("path", dest.getText().toString());
            i.putExtra("mode", "parent");
            startActivityForResult(i, REQ_CREATE_DIR);
        });
        s.body.addView(choose);

        TextView l2 = Ui.label(this, "仓库名");
        l2.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        s.body.addView(l2);
        EditText name = Ui.input(this, "my-project");
        s.body.addView(name);
        TextView tip = Ui.sub(this, "会在该目录执行 git init，默认分支 main。");
        tip.setPadding(0, Ui.dp(this, 8), 0, 0);
        s.body.addView(tip);

        LinearLayout btns = Ui.row(this);
        TextView cancel = Ui.btn(this, "取消", false);
        TextView ok = Ui.btn(this, "创建", true);
        cancel.setOnClickListener(v -> s.dismiss());
        ok.setOnClickListener(v -> {
            String parent = dest.getText().toString().trim();
            String n = name.getText().toString().trim();
            if (parent.isEmpty() || n.isEmpty()) { Ui.toast(this, "请填写父目录和仓库名"); return; }
            if (n.contains("/")) { Ui.toast(this, "仓库名不能包含 /"); return; }
            String dir = parent.endsWith("/") ? parent + n : parent + "/" + n;
            s.dismiss();
            showBusy("正在创建…");
            Bg.run(() -> {
                GitService.initRepo(MainActivity.this, dir);
                return dir;
            }, (path, e) -> {
                dismissBusy();
                if (isFinishing()) return;
                if (e != null) { Ui.error(this, "创建失败", Bg.msg(e)); return; }
                Prefs.addRecent(this, path, n);
                Intent i = new Intent(this, RepoActivity.class);
                i.putExtra("repo", path);
                startActivity(i);
                refresh();
            });
        });
        LinearLayout.LayoutParams lc = new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f);
        lc.rightMargin = Ui.dp(this, 8);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(this, 16);
        btns.addView(cancel, lc);
        btns.addView(ok, new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f));
        s.body.addView(btns, blp);
        s.show();
    }

    private void showBusy(String msg) {
        dismissBusy();
        LinearLayout box = Ui.row(this);
        box.setBackground(Ui.round(this, Ui.SURFACE, 16));
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16));
        ProgressBar pb = new ProgressBar(this);
        pb.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
        box.addView(pb, new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));
        TextView t = Ui.t(this, msg, 13.5f, Ui.TEXT, false);
        t.setPadding(Ui.dp(this, 12), 0, 0, 0);
        t.setMaxWidth(Ui.dp(this, 230));
        box.addView(t);
        busy = new Dialog(this);
        busy.requestWindowFeature(Window.FEATURE_NO_TITLE);
        busy.setContentView(box);
        busy.setCancelable(false);
        Window w = busy.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
            w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.35f);
        }
        busy.show();
    }

    private void dismissBusy() {
        if (busy != null && busy.isShowing()) busy.dismiss();
        busy = null;
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res == RESULT_OK && data != null) {
            String p = data.getStringExtra("path");
            if (p != null) {
                if (req == REQ_OPEN) openRepo(p);
                else if (pendingField != null) pendingField.setText(p);
            }
        }
        pendingField = null;
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private static String prettyPath(String path) {
        if (path == null) return "";
        return path.replace(TermuxClient.TERMUX_HOME, "~")
                .replace("/storage/emulated/0", "手机存储")
                .replace("/sdcard", "手机存储");
    }

    static String baseName(String path) {
        if (path == null) return "";
        String p = path.trim();
        while (p.endsWith("/") && p.length() > 1) p = p.substring(0, p.length() - 1);
        int i = p.lastIndexOf('/');
        return i >= 0 ? p.substring(i + 1) : p;
    }
}
