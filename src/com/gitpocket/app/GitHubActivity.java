package com.gitpocket.app;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

public class GitHubActivity extends android.app.Activity {
    private static final int REQ_DIR = 200;
    private static final String TOKEN_URL = "https://github.com/settings/tokens/new?scopes=repo,read:user&description=GitPocket";

    private LinearLayout content;
    private Dialog busy;
    private EditText pendingField;
    private EditText tokenInput;
    private boolean loadingRepos;
    private List<Repo> repos = new ArrayList<>();
    private final LruCache<String, Bitmap> avatars = new LruCache<>(20);

    private static class Repo {
        String name, fullName, desc, updated, language;
        boolean priv;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topbar(this, "GitHub", true, "云端", () ->
                startActivity(new Intent(this, CloudReposActivity.class))));

        FrameLayout frame = new FrameLayout(this);
        root.addView(frame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        ScrollView scroll = Ui.scroll(this);
        content = Ui.col(this);
        content.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 30));
        scroll.addView(content, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        frame.addView(scroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        render();

        if (!Prefs.ghToken(this).isEmpty()) {
            loadRepos();
        }
    }

    private boolean logged() { return !Prefs.ghToken(this).isEmpty(); }

    private void render() {
        content.removeAllViews();
        if (!logged()) renderLogin();
        else renderAccount();
    }

    private void renderLogin() {
        LinearLayout hero = Ui.hero(this);
        hero.addView(Ui.heroChip(this, "\u25CF  GITHUB"));
        TextView ht = Ui.t(this, "连接 GitHub", 22, android.graphics.Color.WHITE, true);
        ht.setPadding(0, Ui.dp(this, 10), 0, 0);
        hero.addView(ht);
        TextView hs = Ui.t(this, "用个人访问令牌登录，克隆私有仓库、推送代码", 12, 0xCCFFFFFF, false);
        hs.setPadding(0, Ui.dp(this, 4), 0, 0);
        hero.addView(hs);
        content.addView(hero);

        LinearLayout step1 = Ui.card(this);
        step1.addView(Ui.t(this, "1. 创建令牌", 14.5f, Ui.TEXT, true));
        TextView s1 = Ui.sub(this, "在 GitHub 网页里创建，勾选 repo 和 read:user。创建后复制以 ghp_ 或 github_pat_ 开头的字符串。");
        s1.setPadding(0, Ui.dp(this, 6), 0, 0);
        step1.addView(s1);
        TextView open = Ui.btn(this, "打开令牌创建页", false);
        open.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(TOKEN_URL)));
            } catch (Exception e) {
                Ui.copy(this, TOKEN_URL);
                Ui.toast(this, "已复制链接，请在浏览器打开");
            }
        });
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 42));
        olp.topMargin = Ui.dp(this, 10);
        step1.addView(open, olp);
        LinearLayout.LayoutParams s1lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        s1lp.topMargin = Ui.dp(this, 12);
        content.addView(step1, s1lp);

        LinearLayout step2 = Ui.card(this);
        step2.addView(Ui.t(this, "2. 粘贴令牌", 14.5f, Ui.TEXT, true));
        tokenInput = Ui.input(this, "ghp_…");
        tokenInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Ui.dp(this, 8);
        step2.addView(tokenInput, tlp);
        TextView login = Ui.btn(this, "登录并保存", true);
        login.setOnClickListener(v -> doLogin());
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        llp.topMargin = Ui.dp(this, 10);
        step2.addView(login, llp);
        LinearLayout.LayoutParams s2lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        s2lp.topMargin = Ui.dp(this, 12);
        content.addView(step2, s2lp);

        LinearLayout note = Ui.card(this);
        note.setBackground(Ui.round(this, 0xFFFFF6E8, 16));
        note.addView(Ui.t(this, "关于安全", 13.5f, Ui.WARN, true));
        TextView n = Ui.sub(this, "令牌会写入应用私有目录，同时写入 Termux 的 ~/.git-credentials（git 标准做法，明文保存）。请勿在共用手机上登录。退出登录会删除 Termux 里保存的 GitHub 凭据。");
        n.setPadding(0, Ui.dp(this, 5), 0, 0);
        note.addView(n);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = Ui.dp(this, 12);
        content.addView(note, nlp);
    }

    private void renderAccount() {
        String login = Prefs.ghLogin(this);
        String name = Prefs.ghName(this);
        String token = Prefs.ghToken(this);

        LinearLayout acc = Ui.card(this);
        LinearLayout row = Ui.row(this);
        FrameLayout av = new FrameLayout(this);
        TextView initial = Ui.avatar(this, login, 44);
        av.addView(initial);
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable bg = Ui.round(this, Ui.PRIMARY, 22);
        iv.setBackground(bg);
        iv.setClipToOutline(true);
        av.addView(iv, new FrameLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        loadAvatar(Prefs.ghAvatar(this), iv, initial);
        row.addView(av);
        LinearLayout texts = Ui.col(this);
        texts.addView(Ui.t(this, name.isEmpty() ? login : name, 16, Ui.TEXT, true));
        texts.addView(Ui.sub(this, "@" + login));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 12);
        row.addView(texts, tlp);
        TextView out = Ui.miniBtn(this, "退出", Ui.DANGER);
        out.setOnClickListener(v -> confirmLogout());
        row.addView(out);
        acc.addView(row);

        TextView sync = Ui.miniBtn(this, "把凭据同步到 Termux", Ui.PRIMARY);
        sync.setOnClickListener(v -> syncCredential());
        acc.addView(sync);
        TextView hint = Ui.sub(this, TermuxClient.get(this).ready()
                ? "推送和拉取会自动使用已保存的凭据。"
                : "Termux 还没连接，凭据尚未写入。连接后点上方按钮同步。");
        hint.setPadding(0, Ui.dp(this, 6), 0, 0);
        acc.addView(hint);
        content.addView(acc);

        LinearLayout head = Ui.row(this);
        head.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 7));
        head.addView(Ui.label(this, "你的仓库"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView refresh = Ui.miniBtn(this, "刷新", Ui.PRIMARY);
        refresh.setOnClickListener(v -> loadRepos());
        head.addView(refresh);
        content.addView(head);

        if (loadingRepos && repos.isEmpty()) {
            LinearLayout c = Ui.card(this);
            c.setGravity(Gravity.CENTER);
            ProgressBar pb = new ProgressBar(this);
            pb.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
            c.addView(pb, new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));
            content.addView(c);
            return;
        }
        if (repos.isEmpty()) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.sub(this, "没有拉到仓库。请点“刷新”，或检查令牌是否有 repo 权限。"));
            content.addView(c);
            return;
        }
        LinearLayout list = Ui.card(this);
        list.setPadding(0, 0, 0, 0);
        for (int i = 0; i < repos.size(); i++) {
            final Repo r = repos.get(i);
            LinearLayout item = Ui.col(this);
            item.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
            item.setBackground(Ui.ripple(this, 0x00000000, 0));
            LinearLayout nr = Ui.row(this);
            nr.addView(Ui.t(this, r.name, 14.5f, Ui.TEXT, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (r.priv) nr.addView(Ui.pill(this, "私有", 0xFFB45309, Ui.WARN_BG));
            item.addView(nr);
            if (r.desc != null && !r.desc.trim().isEmpty()) {
                TextView dd = Ui.t(this, r.desc.trim(), 12, Ui.MUTED, false);
                dd.setMaxLines(2);
                dd.setEllipsize(TextUtils.TruncateAt.END);
                dd.setPadding(0, Ui.dp(this, 3), 0, 0);
                item.addView(dd);
            }
            String meta = r.updated;
            if (r.language != null && !r.language.isEmpty()) meta = r.language + "  ·  " + meta;
            TextView mm = Ui.t(this, meta, 11, 0xFF9AA1AB, false);
            mm.setPadding(0, Ui.dp(this, 3), 0, 0);
            item.addView(mm);
            item.setOnClickListener(v -> cloneSheet(r));
            list.addView(item);
            if (i < repos.size() - 1) {
                View div = Ui.divider(this);
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 0.7f));
                dlp.leftMargin = Ui.dp(this, 14);
                list.addView(div, dlp);
            }
        }
        content.addView(list);
    }

    private void doLogin() {
        final String token = tokenInput == null ? "" : tokenInput.getText().toString().trim();
        if (token.isEmpty()) { Ui.toast(this, "请先粘贴令牌"); return; }
        setBusy("正在验证令牌…");
        Bg.run(() -> {
            JSONObject u = GitHubApi.user(token);
            String login = u.optString("login");
            String name = u.optString("name", "");
            String avatar = u.optString("avatar_url", "");
            Prefs.setGitHub(this, login, name, avatar, token);
            String warn = null;
            try {
                GitService.saveGitHubCredential(this, login, token);
            } catch (Exception e) {
                warn = Bg.msg(e);
            }
            try {
                if (TermuxClient.get(this).ready()) {
                    String[] ids = GitService.identity(this);
                    if (ids[0].isEmpty() || ids[1].isEmpty()) {
                        String nm = ids[0].isEmpty() ? (name.isEmpty() ? login : name) : ids[0];
                        String em = ids[1];
                        if (em.isEmpty()) {
                            long id = u.optLong("id", 0);
                            em = (id > 0 ? id + "+" : "") + login + "@users.noreply.github.com";
                        }
                        GitService.setIdentity(this, nm, em);
                    }
                }
            } catch (Exception ignored) {}
            return new String[]{login, name, avatar, warn};
        }, (r, e) -> {
            clearBusy();
            if (isFinishing()) return;
            if (e != null) { Ui.error(this, "登录失败", Bg.msg(e)); return; }
            Ui.toast(this, "已登录 @" + r[0]);
            if (r[3] != null && !r[3].isEmpty()) {
                Ui.alert(this, "已登录，但凭据未写入 Termux", r[3] + "\n\n连接 Termux 后可点“把凭据同步到 Termux”。");
            }
            render();
            loadRepos();
        });
    }

    private void syncCredential() {
        String login = Prefs.ghLogin(this);
        String token = Prefs.ghToken(this);
        if (token.isEmpty()) return;
        setBusy("正在写入 Termux…");
        Bg.run(() -> {
            GitService.saveGitHubCredential(this, login, token);
            return null;
        }, (v, e) -> {
            clearBusy();
            if (e != null) { Ui.error(this, "写入失败", Bg.msg(e)); return; }
            Ui.toast(this, "已写入 Termux 凭据");
            renderAccount();
        });
    }

    private void confirmLogout() {
        new AlertDialog.Builder(this)
                .setTitle("退出 GitHub？")
                .setMessage("会清除应用里保存的令牌，并删除 Termux 中 github.com 的凭据。")
                .setPositiveButton("退出", (d, w) -> doLogout())
                .setNegativeButton("取消", null)
                .show();
    }

    private void doLogout() {
        Prefs.clearGitHub(this);
        repos.clear();
        Bg.run(() -> {
            GitService.clearGitHubCredential(this);
            return null;
        }, (v, e) -> {});
        render();
        Ui.toast(this, "已退出");
    }

    private void loadRepos() {
        if (!logged() || loadingRepos) return;
        loadingRepos = true;
        render();
        String token = Prefs.ghToken(this);
        Bg.run(() -> GitHubApi.repos(token), (arr, e) -> {
            loadingRepos = false;
            if (isFinishing()) return;
            if (e != null) {
                render();
                Ui.error(this, "读取仓库失败", Bg.msg(e));
                return;
            }
            List<Repo> list = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Repo r = new Repo();
                r.name = o.optString("name");
                r.fullName = o.optString("full_name");
                r.desc = o.optString("description", "");
                r.priv = o.optBoolean("private");
                r.language = o.optString("language", "");
                String up = o.optString("updated_at", "");
                r.updated = up.length() >= 10 ? "更新于 " + up.substring(0, 10) : "";
                list.add(r);
            }
            repos = list;
            render();
        });
    }

    private void cloneSheet(final Repo r) {
        Ui.Sheet s = Ui.sheet(this, "克隆 " + r.name);
        TextView l = Ui.label(this, "保存到");
        s.body.addView(l);
        final EditText dest = Ui.input(this, "父目录");
        dest.setText(TermuxClient.TERMUX_HOME);
        s.body.addView(dest);
        TextView choose = Ui.miniBtn(this, "选择目录…", Ui.PRIMARY);
        choose.setOnClickListener(v -> {
            pendingField = dest;
            Intent i = new Intent(this, BrowserActivity.class);
            i.putExtra("path", dest.getText().toString());
            i.putExtra("mode", "parent");
            startActivityForResult(i, REQ_DIR);
        });
        s.body.addView(choose);

        TextView tip = Ui.sub(this, "地址：https://github.com/" + r.fullName + ".git");
        tip.setPadding(0, Ui.dp(this, 10), 0, 0);
        s.body.addView(tip);

        LinearLayout btns = Ui.row(this);
        TextView cancel = Ui.btn(this, "取消", false);
        TextView ok = Ui.btn(this, "克隆", true);
        cancel.setOnClickListener(v -> s.dismiss());
        ok.setOnClickListener(v -> {
            String parent = dest.getText().toString().trim();
            if (parent.isEmpty()) { Ui.toast(this, "请选择保存位置"); return; }
            String target = parent.endsWith("/") ? parent + r.name : parent + "/" + r.name;
            s.dismiss();
            doClone(r, target);
        });
        LinearLayout.LayoutParams lc = new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f);
        lc.rightMargin = Ui.dp(this, 8);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(this, 14);
        btns.addView(cancel, lc);
        btns.addView(ok, new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f));
        s.body.addView(btns, blp);
        s.show();
    }

    private void doClone(final Repo r, final String target) {
        setBusy("正在克隆 " + r.name + "…");
        Bg.run(() -> {
            GitService.cloneRepo(this, "https://github.com/" + r.fullName + ".git", target);
            return null;
        }, (v, e) -> {
            clearBusy();
            if (isFinishing()) return;
            if (e != null) { Ui.error(this, "克隆失败", Bg.msg(e)); return; }
            Prefs.addRecent(this, target, r.name);
            Ui.toast(this, "克隆完成");
            Intent i = new Intent(this, RepoActivity.class);
            i.putExtra("repo", target);
            startActivity(i);
            finish();
        });
    }

    private void loadAvatar(final String url, final ImageView iv, final TextView fallback) {
        if (url == null || url.isEmpty()) return;
        Bitmap cached = avatars.get(url);
        if (cached != null) {
            iv.setImageBitmap(cached);
            fallback.setVisibility(View.GONE);
            return;
        }
        Bg.run(() -> {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(10000);
                c.setReadTimeout(15000);
                c.setRequestProperty("User-Agent", "GitPocket-Android");
                return BitmapFactory.decodeStream(c.getInputStream());
            } finally {
                if (c != null) c.disconnect();
            }
        }, (bmp, e) -> {
            if (bmp != null && !isFinishing()) {
                avatars.put(url, bmp);
                iv.setImageBitmap(bmp);
                fallback.setVisibility(View.GONE);
            }
        });
    }

    private void setBusy(String text) {
        clearBusy();
        LinearLayout box = Ui.row(this);
        box.setBackground(Ui.round(this, Ui.SURFACE, 16));
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 15), Ui.dp(this, 18), Ui.dp(this, 15));
        ProgressBar pb = new ProgressBar(this);
        pb.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
        box.addView(pb, new LinearLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24)));
        TextView t = Ui.t(this, text, 13.5f, Ui.TEXT, false);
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

    private void clearBusy() {
        if (busy != null && busy.isShowing()) busy.dismiss();
        busy = null;
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res == RESULT_OK && data != null && pendingField != null) {
            String p = data.getStringExtra("path");
            if (p != null) pendingField.setText(p);
        }
        pendingField = null;
    }
}
