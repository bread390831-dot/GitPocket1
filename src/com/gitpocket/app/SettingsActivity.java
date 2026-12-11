package com.gitpocket.app;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class SettingsActivity extends android.app.Activity {
    private LinearLayout termuxBox, ghBox, giteeBox, sshBox;
    private GitService.SshInfo sshInfo;
    private boolean sshLoading, sshGenerating;
    private String sshError;
    private EditText nameInput, emailInput;
    private boolean identityLoaded;

    private final TermuxClient tc() { return TermuxClient.get(this); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topbar(this, "设置", true, null, null));

        ScrollView scroll = Ui.scroll(this);
        LinearLayout c = Ui.col(this);
        c.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 32));
        scroll.addView(c, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        c.addView(section("Termux 连接"));
        termuxBox = Ui.col(this);
        c.addView(termuxBox);
        renderTermux();

        c.addView(section("Git 身份"));
        LinearLayout id = Ui.card(this);
        id.addView(Ui.sub(this, "写入 Termux 的全局 git 配置（user.name / user.email）。"));
        nameInput = Ui.input(this, "你的名字");
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = Ui.dp(this, 10);
        id.addView(nameInput, nlp);
        emailInput = Ui.input(this, "邮箱");
        emailInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.topMargin = Ui.dp(this, 8);
        id.addView(emailInput, elp);
        TextView save = Ui.btn(this, "保存身份", true);
        save.setOnClickListener(v -> saveIdentity());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        slp.topMargin = Ui.dp(this, 10);
        id.addView(save, slp);
        c.addView(id);

        c.addView(section("GitHub"));
        ghBox = Ui.col(this);
        c.addView(ghBox);

        c.addView(section("Gitee"));
        giteeBox = Ui.col(this);
        c.addView(giteeBox);

        c.addView(section("SSH 密钥"));
        sshBox = Ui.col(this);
        c.addView(sshBox);

        c.addView(section("存储与权限"));
        LinearLayout st = Ui.card(this);
        Ui.kv(st, this, "交换目录", tc().ipcDir().getAbsolutePath());
        TextView copy = Ui.miniBtn(this, "复制路径", Ui.PRIMARY);
        copy.setOnClickListener(v -> Ui.copy(this, tc().ipcDir().getAbsolutePath()));
        st.addView(copy);
        TextView open = Ui.miniBtn(this, "打开连接向导", Ui.PRIMARY);
        open.setOnClickListener(v -> startActivity(new Intent(this, SetupActivity.class)));
        st.addView(open);
        c.addView(st);

        c.addView(section("关于"));
        LinearLayout about = Ui.card(this);
        Ui.kv(about, this, "版本", "Git口袋 " + version());
        Ui.kv(about, this, "执行方式", "Termux 中的 git");
        TextView guide = Ui.miniBtn(this, "重新查看首次引导", Ui.PRIMARY);
        guide.setOnClickListener(v -> startActivity(new Intent(this, GuideActivity.class)));
        about.addView(guide);
        TextView clear = Ui.miniBtn(this, "清空最近仓库记录", Ui.DANGER);
        clear.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setMessage("只清空列表，不删除任何仓库文件。")
                .setPositiveButton("清空", (d, w) -> {
                    for (String[] r : Prefs.recents(this)) Prefs.removeRecent(this, r[0]);
                    Ui.toast(this, "已清空");
                })
                .setNegativeButton("取消", null)
                .show());
        about.addView(clear);
        c.addView(about);

        loadIdentity();
        loadSsh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderTermux();
        renderGitHub();
        renderGitee();
        if (sshInfo == null && !sshLoading) loadSsh();
        else renderSsh();
    }

    private View section(String s) {
        TextView v = Ui.label(this, s);
        v.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 7));
        return v;
    }

    private void renderTermux() {
        termuxBox.removeAllViews();
        LinearLayout c = Ui.card(this);
        statusRow(c, "Termux 已安装", tc().installed());
        statusRow(c, "运行命令权限", tc().hasRunPermission());
        statusRow(c, "文件访问权限", tc().hasStorage());
        TextView tested = Ui.sub(this, Prefs.termuxOkAt(this) > 0
                ? "上次连通测试：" + android.text.format.DateFormat.format("MM-dd HH:mm", Prefs.termuxOkAt(this))
                : "还没有成功执行过命令");
        tested.setPadding(0, Ui.dp(this, 6), 0, 0);
        c.addView(tested);

        LinearLayout row = Ui.row(this);
        TextView setup = Ui.btn(this, "连接向导", false);
        setup.setOnClickListener(v -> startActivity(new Intent(this, SetupActivity.class)));
        TextView test = Ui.btn(this, "测试连接", true);
        test.setOnClickListener(v -> testConnection());
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1f);
        lp1.rightMargin = Ui.dp(this, 8);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(this, 12);
        row.addView(setup, lp1);
        row.addView(test, new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1f));
        c.addView(row, rlp);
        termuxBox.addView(c);
    }

    private void statusRow(LinearLayout parent, String label, boolean ok) {
        LinearLayout r = Ui.row(this);
        r.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        r.addView(Ui.dot(this, ok ? 0xFF15803D : Ui.DANGER, 8));
        TextView t = Ui.t(this, label, 13, ok ? Ui.TEXT : Ui.DANGER, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = Ui.dp(this, 8);
        r.addView(t, lp);
        r.addView(Ui.t(this, ok ? "正常" : "未完成", 11.5f, ok ? 0xFF15803D : Ui.DANGER, false));
        parent.addView(r);
    }

    private void renderGitHub() {
        ghBox.removeAllViews();
        LinearLayout c = Ui.card(this);
        boolean ok = !Prefs.ghToken(this).isEmpty();
        c.addView(Ui.t(this, ok ? "@" + Prefs.ghLogin(this) : "未登录", 14.5f, Ui.TEXT, true));
        c.addView(Ui.sub(this, ok ? "推送、拉取会使用已保存的凭据。" : "登录后可以直接克隆私有仓库。"));
        TextView manage = Ui.miniBtn(this, ok ? "管理账号" : "去登录", Ui.PRIMARY);
        manage.setOnClickListener(v -> startActivity(new Intent(this, GitHubActivity.class)));
        c.addView(manage);
        ghBox.addView(c);
    }

    private void renderGitee() {
        if (giteeBox == null) return;
        giteeBox.removeAllViews();
        LinearLayout c = Ui.card(this);
        boolean ok = !Prefs.giteeToken(this).isEmpty();
        c.addView(Ui.t(this, ok ? "@" + Prefs.giteeLogin(this) : "未登录", 14.5f, Ui.TEXT, true));
        c.addView(Ui.sub(this, ok ? "推送、拉取会使用已保存的凭据。" : "Gitee 在国内访问更稳定，支持私有仓库。"));
        TextView manage = Ui.miniBtn(this, ok ? "管理账号" : "去登录", Ui.PRIMARY);
        manage.setOnClickListener(v -> startActivity(new Intent(this, GiteeActivity.class)));
        c.addView(manage);
        giteeBox.addView(c);
    }

    private String version() {
        try {
            String v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return v == null || v.isEmpty() ? "1.0.0" : v;
        } catch (Exception e) {
            return "1.0.0";
        }
    }

    private void loadIdentity() {
        if (!tc().ready()) {
            identityLoaded = true;
            return;
        }
        Bg.run(() -> GitService.identity(this), (ids, e) -> {
            identityLoaded = true;
            if (isFinishing() || e != null || ids == null) return;
            nameInput.setText(ids[0]);
            emailInput.setText(ids[1]);
        });
    }

    private void saveIdentity() {
        String n = nameInput.getText().toString().trim();
        String e = emailInput.getText().toString().trim();
        if (n.isEmpty() && e.isEmpty()) { Ui.toast(this, "至少填一项"); return; }
        Bg.run(() -> {
            GitService.setIdentity(this, n, e);
            return null;
        }, (v, err) -> {
            if (isFinishing()) return;
            if (err != null) { Ui.error(this, "保存失败", Bg.msg(err)); return; }
            Ui.toast(this, "身份已保存");
            Ui.dismissKeyboard(this);
        });
    }

    private void loadSsh() {
        if (sshLoading) return;
        if (!tc().ready()) {
            sshInfo = null;
            sshError = null;
            renderSsh();
            return;
        }
        sshLoading = true;
        sshError = null;
        renderSsh();
        Bg.run(() -> GitService.sshInfo(this), (info, e) -> {
            sshLoading = false;
            if (isFinishing()) return;
            if (e != null) {
                sshError = Bg.msg(e);
                sshInfo = null;
            } else {
                sshInfo = info;
            }
            renderSsh();
        });
    }

    private void renderSsh() {
        if (sshBox == null) return;
        sshBox.removeAllViews();
        LinearLayout c = Ui.card(this);
        if (!tc().ready()) {
            c.addView(Ui.t(this, "Termux 未连接", 14.5f, Ui.TEXT, true));
            TextView d = Ui.sub(this, "连接 Termux 后才能检测或生成 SSH 密钥。");
            d.setPadding(0, Ui.dp(this, 6), 0, 0);
            c.addView(d);
            TextView go = Ui.btn(this, "去连接", true);
            go.setOnClickListener(v -> startActivity(new Intent(this, SetupActivity.class)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 42));
            lp.topMargin = Ui.dp(this, 10);
            c.addView(go, lp);
            sshBox.addView(c);
            return;
        }
        if (sshLoading) {
            c.addView(Ui.sub(this, "正在检测 SSH…"));
            sshBox.addView(c);
            return;
        }
        if (sshError != null) {
            c.addView(Ui.t(this, "检测失败", 14.5f, Ui.DANGER, true));
            TextView d = Ui.sub(this, sshError);
            d.setPadding(0, Ui.dp(this, 6), 0, 0);
            c.addView(d);
            TextView retry = Ui.miniBtn(this, "重新检测", Ui.PRIMARY);
            retry.setOnClickListener(v -> loadSsh());
            c.addView(retry);
            sshBox.addView(c);
            return;
        }
        if (sshInfo == null) {
            c.addView(Ui.sub(this, "正在检测 SSH…"));
            sshBox.addView(c);
            return;
        }

        statusRow(c, "ssh-keygen 可用", sshInfo.installed);
        boolean hasKey = sshInfo.publicKey != null && !sshInfo.publicKey.isEmpty();
        statusRow(c, "已有 SSH 密钥", hasKey);

        if (!sshInfo.installed) {
            TextView d = Ui.sub(this, "Termux 里没有 openssh。先在 Termux 执行：\npkg install openssh -y");
            d.setPadding(0, Ui.dp(this, 6), 0, 0);
            c.addView(d);
            LinearLayout row = Ui.row(this);
            TextView copy = Ui.btn(this, "复制命令", false);
            copy.setOnClickListener(v -> Ui.copy(this, "pkg install openssh -y"));
            TextView open = Ui.btn(this, "打开 Termux", true);
            open.setOnClickListener(v -> tc().openTermux());
            LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1f);
            lp1.rightMargin = Ui.dp(this, 8);
            row.addView(copy, lp1);
            row.addView(open, new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1f));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = Ui.dp(this, 10);
            c.addView(row, rlp);
        } else if (!hasKey) {
            TextView d = Ui.sub(this, "生成后把公钥添加到 GitHub，之后用 git@github.com 地址就能免密码推送。");
            d.setPadding(0, Ui.dp(this, 6), 0, 0);
            c.addView(d);
            TextView gen = Ui.btn(this, "生成 ED25519 密钥", true);
            gen.setOnClickListener(v -> generateSsh());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 42));
            lp.topMargin = Ui.dp(this, 10);
            c.addView(gen, lp);
        } else {
            TextView key = Ui.t(this, sshInfo.publicKey, 10.5f, Ui.TEXT, false);
            key.setTypeface(android.graphics.Typeface.MONOSPACE);
            key.setBackground(Ui.round(this, Ui.FIELD, 10));
            key.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
            key.setTextIsSelectable(true);
            LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            klp.topMargin = Ui.dp(this, 8);
            c.addView(key, klp);

            LinearLayout row = Ui.row(this);
            TextView copy = Ui.btn(this, "复制公钥", false);
            copy.setOnClickListener(v -> Ui.copy(this, sshInfo.publicKey));
            TextView test = Ui.btn(this, "测试 SSH", false);
            test.setOnClickListener(v -> testSsh());
            LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1f);
            lp1.rightMargin = Ui.dp(this, 8);
            row.addView(copy, lp1);
            row.addView(test, new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1f));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = Ui.dp(this, 10);
            c.addView(row, rlp);

            TextView github = Ui.btn(this, "打开 GitHub 添加公钥", false);
            github.setOnClickListener(v -> openGitHubKeys());
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 42));
            glp.topMargin = Ui.dp(this, 8);
            c.addView(github, glp);
        }
        TextView again = Ui.miniBtn(this, "重新检测", Ui.MUTED);
        again.setOnClickListener(v -> loadSsh());
        c.addView(again);
        sshBox.addView(c);
    }

    private void generateSsh() {
        if (sshGenerating) return;
        if (sshInfo != null && !sshInfo.installed) {
            Ui.toast(this, "请先在 Termux 执行 pkg install openssh -y");
            return;
        }
        sshGenerating = true;
        Ui.toast(this, "正在生成…");
        Bg.run(() -> GitService.generateSshKey(this), (pub, e) -> {
            sshGenerating = false;
            if (isFinishing()) return;
            if (e != null) {
                Ui.error(this, "生成失败", Bg.msg(e));
                return;
            }
            Ui.copy(this, pub);
            showSshSheet(pub);
            loadSsh();
        });
    }

    private void showSshSheet(final String pub) {
        Ui.Sheet s = Ui.sheet(this, "SSH 公钥");
        TextView key = Ui.t(this, pub, 10.5f, Ui.TEXT, false);
        key.setTypeface(android.graphics.Typeface.MONOSPACE);
        key.setBackground(Ui.round(this, Ui.FIELD, 10));
        key.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        key.setTextIsSelectable(true);
        s.body.addView(key);
        LinearLayout row = Ui.row(this);
        TextView copy = Ui.btn(this, "复制公钥", false);
        copy.setOnClickListener(v -> Ui.copy(this, pub));
        TextView open = Ui.btn(this, "添加到 GitHub", true);
        open.setOnClickListener(v -> openGitHubKeys());
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f);
        lp1.rightMargin = Ui.dp(this, 8);
        row.addView(copy, lp1);
        row.addView(open, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(this, 12);
        s.body.addView(row, rlp);
        s.show();
    }

    private void testSsh() {
        Ui.toast(this, "正在连接 GitHub…");
        Bg.run(() -> GitService.testSsh(this), (out, e) -> {
            if (isFinishing()) return;
            if (e != null) {
                Ui.error(this, "测试失败", Bg.msg(e));
                return;
            }
            boolean ok = out != null && (out.contains("successfully authenticated") || out.contains("Hi "));
            String msg = out == null ? "" : out;
            if (!ok && msg.contains("Permission denied")) {
                msg += "\n\n提示：先把上面的公钥添加到 GitHub（Settings → SSH and GPG keys），再测试。";
            }
            Ui.alert(this, ok ? "SSH 连接成功" : "SSH 还没有连通", msg);
        });
    }

    private void openGitHubKeys() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/settings/keys")));
        } catch (Exception e) {
            Ui.copy(this, "https://github.com/settings/keys");
            Ui.toast(this, "已复制链接，请在浏览器打开");
        }
    }

    private void testConnection() {
        Ui.toast(this, "正在测试…");
        Bg.run(() -> tc().execSync("echo GITPOCKET_OK; git --version 2>&1 | head -1", 30000), (r, e) -> {
            if (isFinishing()) return;
            if (e != null) {
                Ui.error(this, "连接失败", Bg.msg(e));
                return;
            }
            boolean ok = r.out.contains("GITPOCKET_OK");
            if (ok) Prefs.setTermuxOk(this);
            Ui.alert(this, ok ? "连接成功" : "连接失败", r.out.trim());
        });
    }
}
