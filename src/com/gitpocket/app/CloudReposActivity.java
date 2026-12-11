package com.gitpocket.app;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 云端仓库：GitHub 与 Gitee 分开展示，同时加载，可分别克隆。 */
public class CloudReposActivity extends android.app.Activity {
    private static final int REQ_DIR = 400;

    private static class CloudRepo {
        String platform;
        String name = "";
        String fullName = "";
        String desc = "";
        String language = "";
        String updated = "";
        boolean priv;

        String cloneUrl() {
            return "https://" + ("gitee".equals(platform) ? "gitee.com" : "github.com") + "/" + fullName + ".git";
        }

        String webUrl() {
            return "https://" + ("gitee".equals(platform) ? "gitee.com" : "github.com") + "/" + fullName;
        }
    }

    private LinearLayout content;
    private List<CloudRepo> ghRepos = new ArrayList<>();
    private List<CloudRepo> gtRepos = new ArrayList<>();
    private boolean ghLoading, gtLoading;
    private boolean ghLoaded, gtLoaded;
    private String ghError, gtError;
    private String lastGhToken = "", lastGtToken = "";
    private EditText pendingField;
    private Dialog busy;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        lastGhToken = Prefs.ghToken(this);
        lastGtToken = Prefs.giteeToken(this);

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topbar(this, "云端仓库", true, "刷新", this::loadAll));

        ScrollView scroll = Ui.scroll(this);
        content = Ui.col(this);
        content.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 34));
        scroll.addView(content, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        render();
        loadAll();
    }

    private void render() {
        content.removeAllViews();

        LinearLayout hero = Ui.hero(this);
        hero.addView(Ui.heroChip(this, "\u25CF  CLOUD REPOS"));
        TextView ht = Ui.t(this, "GitHub 与 Gitee 仓库", 21, Color.WHITE, true);
        ht.setPadding(0, Ui.dp(this, 10), 0, 0);
        hero.addView(ht);
        TextView hs = Ui.t(this, "两个账号分开显示，互不混合；点仓库即可克隆。", 12, 0xCCFFFFFF, false);
        hs.setPadding(0, Ui.dp(this, 4), 0, 0);
        hero.addView(hs);
        content.addView(hero);

        renderPlatform("github");
        renderPlatform("gitee");

        TextView footer = Ui.t(this, "列表来自对应账号的令牌权限；私有仓库需要 projects / repo 权限。",
                11, 0xFFA0AAA4, false);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, Ui.dp(this, 16), 0, 0);
        content.addView(footer);
    }

    private void renderPlatform(String platform) {
        boolean gitee = "gitee".equals(platform);
        String label = gitee ? "Gitee" : "GitHub";
        String token = gitee ? Prefs.giteeToken(this) : Prefs.ghToken(this);
        String login = gitee ? Prefs.giteeLogin(this) : Prefs.ghLogin(this);
        boolean logged = token != null && !token.isEmpty();
        boolean loading = gitee ? gtLoading : ghLoading;
        boolean loaded = gitee ? gtLoaded : ghLoaded;
        String error = gitee ? gtError : ghError;
        List<CloudRepo> repos = gitee ? gtRepos : ghRepos;

        LinearLayout head = Ui.row(this);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Ui.dp(this, 22);
        head.setPadding(0, 0, 0, Ui.dp(this, 7));
        head.addView(Ui.pill(this, gitee ? "GITEE" : "GITHUB", Color.WHITE,
                gitee ? 0xFFC71D23 : Ui.PRIMARY));
        TextView name = Ui.t(this, label + " 仓库", 16, Ui.TEXT, true);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nlp.leftMargin = Ui.dp(this, 8);
        head.addView(name, nlp);
        TextView manage = Ui.miniBtn(this, logged ? "管理" : "登录", Ui.PRIMARY);
        manage.setOnClickListener(v -> openAccount(platform));
        head.addView(manage);
        content.addView(head, hlp);

        TextView account = Ui.t(this, logged ? "@" + login : "还没有登录 " + label,
                11.5f, logged ? Ui.SUCCESS : Ui.MUTED, false);
        account.setPadding(0, 0, 0, Ui.dp(this, 8));
        content.addView(account);

        if (!logged) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.t(this, "未登录 " + label, 14.5f, Ui.TEXT, true));
            card.addView(Ui.sub(this, "登录后在这里单独显示 " + label + " 的仓库，不影响另一个账号。"));
            TextView go = Ui.btn(this, "去登录 " + label, false);
            go.setOnClickListener(v -> openAccount(platform));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
            lp.topMargin = Ui.dp(this, 10);
            card.addView(go, lp);
            content.addView(card);
            return;
        }

        if (loading && repos.isEmpty()) {
            LinearLayout card = Ui.card(this);
            card.setGravity(Gravity.CENTER);
            ProgressBar pb = new ProgressBar(this);
            pb.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
            card.addView(pb, new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));
            TextView t = Ui.sub(this, "正在读取 " + label + " 仓库…");
            t.setPadding(0, Ui.dp(this, 8), 0, 0);
            card.addView(t);
            content.addView(card);
            return;
        }

        if (error != null) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.t(this, "读取 " + label + " 仓库失败", 14.5f, Ui.DANGER, true));
            TextView d = Ui.sub(this, error);
            d.setPadding(0, Ui.dp(this, 6), 0, 0);
            card.addView(d);
            TextView retry = Ui.btn(this, "重新读取", false);
            retry.setOnClickListener(v -> loadPlatform(platform));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 42));
            lp.topMargin = Ui.dp(this, 10);
            card.addView(retry, lp);
            content.addView(card);
            return;
        }

        if (loaded && repos.isEmpty()) {
            LinearLayout card = Ui.dashedCard(this);
            card.addView(Ui.t(this, "没有可显示的 " + label + " 仓库", 14.5f, Ui.TEXT, true));
            TextView d = Ui.sub(this, gitee
                    ? "如果仓库是私有的，请确认令牌勾选了 projects 权限；也可以先去 Gitee 新建一个空仓库。"
                    : "可以去 GitHub 新建一个仓库，或检查令牌是否有 repo 权限。");
            d.setPadding(0, Ui.dp(this, 5), 0, 0);
            card.addView(d);
            TextView create = Ui.miniBtn(this, "打开 " + label + " 新建仓库", Ui.PRIMARY);
            create.setOnClickListener(v -> openUrl(gitee
                    ? "https://gitee.com/projects/new"
                    : "https://github.com/new"));
            card.addView(create);
            content.addView(card);
            return;
        }

        LinearLayout list = Ui.card(this);
        list.setPadding(0, 0, 0, 0);
        for (int i = 0; i < repos.size(); i++) {
            final CloudRepo r = repos.get(i);
            LinearLayout row = Ui.row(this);
            row.setPadding(Ui.dp(this, 13), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
            row.setBackground(Ui.ripple(this, 0x00000000, 0));

            TextView icon = Ui.t(this, r.name.isEmpty() ? "?" : r.name.substring(0, 1).toUpperCase(),
                    15, gitee ? 0xFFC71D23 : Ui.PRIMARY, true);
            icon.setGravity(Gravity.CENTER);
            icon.setBackground(Ui.round(this, gitee ? 0xFFFDE8E8 : Ui.PRIMARY_SOFT, 11));
            icon.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));
            row.addView(icon);

            LinearLayout texts = Ui.col(this);
            LinearLayout nr = Ui.row(this);
            nr.addView(Ui.t(this, r.name, 14.5f, Ui.TEXT, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (r.priv) nr.addView(Ui.pill(this, "私有", 0xFFB45309, Ui.WARN_BG));
            texts.addView(nr);
            if (r.desc != null && !r.desc.trim().isEmpty()) {
                TextView dd = Ui.t(this, r.desc.trim(), 11.5f, Ui.MUTED, false);
                dd.setMaxLines(1);
                dd.setEllipsize(TextUtils.TruncateAt.END);
                dd.setPadding(0, Ui.dp(this, 2), 0, 0);
                texts.addView(dd);
            }
            String meta = r.language == null || r.language.isEmpty() ? "" : r.language;
            if (r.updated != null && !r.updated.isEmpty()) meta = meta.isEmpty() ? r.updated : meta + "  ·  " + r.updated;
            if (!meta.isEmpty()) {
                TextView mm = Ui.t(this, meta, 10.5f, 0xFF9AA1AB, false);
                mm.setPadding(0, Ui.dp(this, 2), 0, 0);
                texts.addView(mm);
            }
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tlp.leftMargin = Ui.dp(this, 10);
            row.addView(texts, tlp);
            row.addView(Ui.t(this, "\u203A", 20, 0xFFB0B6BF, false));

            row.setOnClickListener(v -> cloneSheet(r));
            list.addView(row);
            if (i < repos.size() - 1) list.addView(Ui.divider(this));
        }
        content.addView(list);
    }

    private void loadAll() {
        loadPlatform("github");
        loadPlatform("gitee");
    }

    private void loadPlatform(String platform) {
        boolean gitee = "gitee".equals(platform);
        if (gitee ? gtLoading : ghLoading) return;
        String token = gitee ? Prefs.giteeToken(this) : Prefs.ghToken(this);
        if (token == null || token.isEmpty()) {
            if (gitee) {
                gtLoading = false;
                gtLoaded = false;
                gtError = null;
                gtRepos = new ArrayList<>();
            } else {
                ghLoading = false;
                ghLoaded = false;
                ghError = null;
                ghRepos = new ArrayList<>();
            }
            render();
            return;
        }
        if (gitee) {
            gtLoading = true;
            gtError = null;
        } else {
            ghLoading = true;
            ghError = null;
        }
        render();
        final String captured = token;
        Bg.run(() -> gitee ? GiteeApi.repos(captured) : GitHubApi.repos(captured), (arr, e) -> {
            if (isFinishing()) return;
            List<CloudRepo> list = new ArrayList<>();
            String err = e == null ? null : Bg.msg(e);
            if (err == null && arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    CloudRepo r = new CloudRepo();
                    r.platform = platform;
                    r.name = o.optString("name", "");
                    r.fullName = o.optString("full_name", "");
                    r.desc = o.optString("description", "");
                    r.priv = o.optBoolean("private");
                    r.language = o.optString("language", "");
                    String up = o.optString("updated_at", "");
                    r.updated = up.length() >= 10 ? "更新于 " + up.substring(0, 10) : "";
                    if (!r.fullName.isEmpty()) list.add(r);
                }
            }
            if (gitee) {
                gtLoading = false;
                gtLoaded = true;
                gtError = err;
                gtRepos = list;
            } else {
                ghLoading = false;
                ghLoaded = true;
                ghError = err;
                ghRepos = list;
            }
            render();
        });
    }

    private void cloneSheet(final CloudRepo r) {
        final Ui.Sheet s = Ui.sheet(this, "克隆 " + r.name);
        TextView desc = Ui.sub(this, ("gitee".equals(r.platform) ? "Gitee" : "GitHub") + " · " + r.fullName);
        s.body.addView(desc);
        s.body.addView(Ui.label(this, "保存到"));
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
        TextView url = Ui.t(this, r.cloneUrl(), 11, Ui.MUTED, false);
        url.setPadding(0, Ui.dp(this, 8), 0, 0);
        s.body.addView(url);

        LinearLayout row = Ui.row(this);
        TextView web = Ui.btn(this, "打开网页", false);
        web.setOnClickListener(v -> openUrl(r.webUrl()));
        TextView ok = Ui.btn(this, "克隆", true);
        ok.setOnClickListener(v -> {
            String parent = dest.getText().toString().trim();
            if (parent.isEmpty()) { Ui.toast(this, "请选择保存位置"); return; }
            String target = parent.endsWith("/") ? parent + r.name : parent + "/" + r.name;
            s.dismiss();
            doClone(r, target);
        });
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f);
        wlp.rightMargin = Ui.dp(this, 8);
        row.addView(web, wlp);
        row.addView(ok, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(this, 12);
        s.body.addView(row, rlp);
        s.show();
    }

    private void doClone(final CloudRepo r, final String target) {
        setBusy("正在克隆 " + r.name + "…");
        Bg.run(() -> {
            GitService.cloneRepo(this, r.cloneUrl(), target);
            return null;
        }, (v, e) -> {
            clearBusy();
            if (isFinishing()) return;
            if (e != null) {
                Ui.error(this, "克隆失败", Bg.msg(e));
                return;
            }
            Prefs.addRecent(this, target, r.name);
            Ui.toast(this, "克隆完成");
            Intent i = new Intent(this, RepoActivity.class);
            i.putExtra("repo", target);
            startActivity(i);
            finish();
        });
    }

    private void openAccount(String platform) {
        startActivity(new Intent(this, "gitee".equals(platform) ? GiteeActivity.class : GitHubActivity.class));
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Ui.copy(this, url);
            Ui.toast(this, "已复制链接");
        }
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

    @Override
    protected void onResume() {
        super.onResume();
        String gh = Prefs.ghToken(this);
        String gt = Prefs.giteeToken(this);
        if (!gh.equals(lastGhToken) || !gt.equals(lastGtToken)) {
            lastGhToken = gh;
            lastGtToken = gt;
            loadAll();
        }
    }
}
