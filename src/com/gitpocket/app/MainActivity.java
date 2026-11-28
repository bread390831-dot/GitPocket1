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

    private LinearLayout bannerBox, ghBox, recentsBox;
    private Dialog busy;
    private EditText pendingField;

    private final TermuxClient tc() { return TermuxClient.get(this); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topbar(this, "Git 口袋", false, "设置", () ->
                startActivity(new Intent(this, SettingsActivity.class))));

        ScrollView scroll = Ui.scroll(this);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 30));
        scroll.addView(content, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        bannerBox = Ui.col(this);
        content.addView(bannerBox);
        ghBox = Ui.col(this);
        content.addView(ghBox);

        // 主操作
        LinearLayout actions = Ui.row(this);
        TextView open = Ui.btn(this, "打开仓库", true);
        TextView clone = Ui.btn(this, "克隆仓库", false);
        open.setOnClickListener(v -> startPicker("repo", REQ_OPEN));
        clone.setOnClickListener(v -> showCloneSheet());
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1f);
        lp1.rightMargin = Ui.dp(this, 8);
        actions.addView(open, lp1);
        actions.addView(clone, new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1f));
        addTop(content, actions, 14);

        LinearLayout head = Ui.row(this);
        head.addView(Ui.label(this, "最近仓库"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView ni = Ui.miniBtn(this, "新建仓库", Ui.PRIMARY);
        ni.setOnClickListener(v -> showCreateSheet());
        head.addView(ni);
        addTop(content, head, 22);

        recentsBox = Ui.col(this);
        addTop(content, recentsBox, 8);

        TextView footer = Ui.t(this, "v0.2.0 · 图形界面在这里，git 命令在 Termux 里", 11.5f, 0xFFA0A6AF, false);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, Ui.dp(this, 26), 0, 0);
        content.addView(footer);

        refresh();

        if (!Prefs.setupSeen(this) && !tc().ready()) {
            Prefs.setSetupSeen(this);
            startActivity(new Intent(this, SetupActivity.class));
        }
    }

    private void addTop(LinearLayout parent, View v, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, topDp);
        parent.addView(v, lp);
    }

    private void refresh() {
        // Termux 状态
        bannerBox.removeAllViews();
        if (!tc().ready()) {
            LinearLayout card = Ui.card(this);
            card.setBackground(Ui.round(this, 0xFFFFF6E8, 16));
            LinearLayout row = Ui.row(this);
            TextView ic = Ui.t(this, "!", 16, Ui.WARN, true);
            ic.setGravity(Gravity.CENTER);
            ic.setBackground(Ui.round(this, 0xFFFFE7C2, 16));
            ic.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 32), Ui.dp(this, 32)));
            row.addView(ic);
            LinearLayout text = Ui.col(this);
            TextView t1 = Ui.t(this, "Termux 还没有连接", 15, Ui.TEXT, true);
            text.addView(t1);
            TextView t2 = Ui.sub(this, missingText());
            t2.setPadding(0, Ui.dp(this, 3), 0, 0);
            text.addView(t2);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tlp.leftMargin = Ui.dp(this, 12);
            row.addView(text, tlp);
            card.addView(row);
            TextView go = Ui.btn(this, "去连接", true);
            go.setOnClickListener(v -> startActivity(new Intent(this, SetupActivity.class)));
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 42));
            glp.topMargin = Ui.dp(this, 12);
            card.addView(go, glp);
            bannerBox.addView(card);
        }

        // GitHub 卡片
        ghBox.removeAllViews();
        boolean gh = !Prefs.ghToken(this).isEmpty();
        LinearLayout ghCard = Ui.card(this);
        ghCard.setClickable(true);
        ghCard.setOnClickListener(v -> startActivity(new Intent(this, GitHubActivity.class)));
        LinearLayout gr = Ui.row(this);
        String label = gh ? (Prefs.ghName(this).isEmpty() ? Prefs.ghLogin(this) : Prefs.ghName(this)) : "G";
        gr.addView(Ui.avatar(this, label, 42));
        LinearLayout gt = Ui.col(this);
        gt.addView(Ui.t(this, gh ? (Prefs.ghLogin(this).isEmpty() ? "GitHub 已连接" : "@" + Prefs.ghLogin(this)) : "接入 GitHub 账号", 15, Ui.TEXT, true));
        gt.addView(Ui.sub(this, gh ? "已保存登录，可直接克隆和推送" : "登录后可直接克隆仓库、推送代码"));
        LinearLayout.LayoutParams gtlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        gtlp.leftMargin = Ui.dp(this, 12);
        gr.addView(gt, gtlp);
        TextView act = Ui.miniBtn(this, gh ? "管理" : "连接", Ui.PRIMARY);
        act.setOnClickListener(v -> startActivity(new Intent(this, GitHubActivity.class)));
        gr.addView(act);
        ghCard.addView(gr);
        addTop(ghBox, ghCard, 12);

        // 最近仓库
        recentsBox.removeAllViews();
        List<String[]> recents = Prefs.recents(this);
        if (recents.isEmpty()) {
            LinearLayout empty = Ui.card(this);
            empty.addView(Ui.t(this, "还没有仓库", 15, Ui.TEXT, true));
            TextView d = Ui.sub(this, "从 Termux 主目录打开已有仓库，或直接从 GitHub 克隆一个。");
            d.setPadding(0, Ui.dp(this, 6), 0, 0);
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
            row.setPadding(Ui.dp(this, 14), Ui.dp(this, 11), Ui.dp(this, 12), Ui.dp(this, 11));
            row.setBackground(Ui.ripple(this, 0x00000000, 0));
            TextView icon = Ui.t(this, name.isEmpty() ? "G" : name.substring(0, 1).toUpperCase(), 16, Ui.PRIMARY, true);
            icon.setGravity(Gravity.CENTER);
            icon.setBackground(Ui.round(this, Ui.PRIMARY_SOFT, 11));
            icon.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));
            row.addView(icon);
            LinearLayout texts = Ui.col(this);
            texts.addView(Ui.t(this, name, 15, Ui.TEXT, true));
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

    private String missingText() {
        StringBuilder sb = new StringBuilder();
        if (!tc().installed()) sb.append("未安装 Termux；");
        if (!tc().hasRunPermission()) sb.append("缺少命令权限；");
        if (!tc().hasStorage()) sb.append("缺少文件访问权限；");
        if (sb.length() == 0) sb.append("设置未完成；");
        sb.append("点此完成一次性设置");
        return sb.toString();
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
        LinearLayout.LayoutParams lo = new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(this, 16);
        btns.addView(cancel, lc);
        btns.addView(ok, lo);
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
            w.setLayout(android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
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
