package com.gitpocket.app;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 协作与 Fork：查询任意仓库、添加/同步上游、管理合作者。 */
public class CollaborateActivity extends android.app.Activity {
    private String repo;
    private RepoUrl origin;
    private String originError;
    private boolean originLoading;
    private JSONObject repoInfo;
    private String infoError;
    private boolean infoLoading;
    private boolean hasUpstream;

    private RepoUrl query;
    private JSONObject queryInfo;
    private String queryError;
    private boolean queryLoading;

    private LinearLayout content, queryBox;
    private EditText pendingField;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        repo = getIntent().getStringExtra("repo");

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topbar(this, "协作与 Fork", true, null, null));
        ScrollView scroll = Ui.scroll(this);
        content = Ui.col(this);
        content.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 34));
        scroll.addView(content, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        render();
        if (repo != null) loadOrigin();
    }

    private void render() {
        content.removeAllViews();
        LinearLayout hero = Ui.hero(this);
        hero.addView(Ui.heroChip(this, "\u25CF  远程协作"));
        TextView ht = Ui.t(this, "Fork 也能像自己的仓库一样用", 21, 0xFFFFFFFF, true);
        ht.setPadding(0, Ui.dp(this, 10), 0, 0);
        hero.addView(ht);
        TextView hs = Ui.t(this, "查询他人 Fork、添加上游、同步更新，并管理合作者。", 12, 0xCCFFFFFF, false);
        hs.setPadding(0, Ui.dp(this, 4), 0, 0);
        hero.addView(hs);
        content.addView(hero);

        if (repo != null) renderRepoCard();

        LinearLayout queryCard = Ui.card(this);
        queryCard.addView(Ui.t(this, "通过仓库地址查询", 16, Ui.TEXT, true));
        TextView qs = Ui.sub(this, "粘贴 GitHub / Gitee 地址，或 owner/repo（默认 GitHub）。Fork 仓库会显示上游关系。");
        qs.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 8));
        queryCard.addView(qs);
        final EditText url = Ui.input(this, "https://github.com/user/repo");
        url.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        queryCard.addView(url);
        TextView qbtn = Ui.btn(this, "查询仓库", true);
        qbtn.setOnClickListener(v -> {
            RepoUrl u = RepoUrl.parseLoose(url.getText().toString());
            if (!u.valid()) {
                Ui.toast(this, "地址格式不对，试试完整仓库链接");
                return;
            }
            query = u;
            queryInfo = null;
            queryError = null;
            queryLoading = true;
            renderQueryResult();
            loadQueryInfo();
        });
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        qlp.topMargin = Ui.dp(this, 10);
        queryCard.addView(qbtn, qlp);
        content.addView(queryCard);

        queryBox = Ui.col(this);
        content.addView(queryBox);
        renderQueryResult();
    }

    private void renderRepoCard() {
        if (originLoading) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.sub(this, "正在读取 origin…"));
            content.addView(c);
            return;
        }
        if (origin == null || !origin.valid()) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.t(this, "没有可用的远程仓库", 15, Ui.WARN, true));
            TextView d = Ui.sub(this, originError != null ? originError : "这个仓库还没有 origin，请到“远程”页添加 GitHub 或 Gitee 地址。");
            d.setPadding(0, Ui.dp(this, 6), 0, 0);
            c.addView(d);
            content.addView(c);
            return;
        }

        JSONObject info = repoInfo;
        String name = info != null ? info.optString("full_name", origin.fullName()) : origin.fullName();
        boolean fork = info != null && info.optBoolean("fork");
        JSONObject parent = info == null ? null : info.optJSONObject("parent");
        if (parent == null && info != null) parent = info.optJSONObject("source");
        final JSONObject fParent = parent;

        LinearLayout card = Ui.card(this);
        LinearLayout head = Ui.row(this);
        TextView badge = Ui.pill(this, origin.platform.equals("gitee") ? "GITEE" : "GITHUB", 0xFFFFFFFF,
                origin.platform.equals("gitee") ? 0xFFC71D23 : Ui.PRIMARY);
        head.addView(badge);
        TextView title = Ui.t(this, name, 15.5f, Ui.TEXT, true);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 8);
        head.addView(title, tlp);
        card.addView(head);

        if (infoLoading) {
            TextView l = Ui.sub(this, "正在读取仓库信息…");
            l.setPadding(0, Ui.dp(this, 8), 0, 0);
            card.addView(l);
        } else if (infoError != null && info == null) {
            TextView e = Ui.t(this, infoError, 12, Ui.WARN, false);
            e.setPadding(0, Ui.dp(this, 8), 0, 0);
            card.addView(e);
        }

        if (fork) {
            TextView f = Ui.t(this, "这是一个 Fork", 12.5f, Ui.WARN, true);
            f.setPadding(0, Ui.dp(this, 8), 0, 0);
            card.addView(f);
            if (parent != null) {
                TextView p = Ui.sub(this, "上游：" + parent.optString("full_name")
                        + (parent.optBoolean("private") ? "（私有）" : ""));
                p.setPadding(0, Ui.dp(this, 4), 0, 0);
                card.addView(p);
            }
        }

        TextView path = Ui.sub(this, "\n本地：" + repo);
        card.addView(path);
        if (hasUpstream) {
            TextView up = Ui.t(this, "已添加上游远程 upstream", 11.5f, Ui.SUCCESS, true);
            up.setPadding(0, Ui.dp(this, 4), 0, 0);
            card.addView(up);
        }

        LinearLayout row1 = Ui.row(this);
        TextView web = Ui.miniBtn(this, "打开网页", Ui.PRIMARY);
        web.setOnClickListener(v -> openBrowser(origin.web()));
        row1.addView(web);
        if (parent != null && parent.optString("full_name").length() > 0) {
            TextView pweb = Ui.miniBtn(this, "打开上游", Ui.PRIMARY);
            pweb.setOnClickListener(v -> openBrowser(fParent.optString("html_url",
                    "https://" + origin.host + "/" + fParent.optString("full_name"))));
            row1.addView(pweb);
        }
        card.addView(row1);

        LinearLayout row2 = Ui.row(this);
        if (fork) {
            TextView up = Ui.btn(this, hasUpstream ? "同步上游" : "添加上游", false);
            up.setOnClickListener(v -> {
                if (hasUpstream) syncUpstream();
                else addUpstream(fParent);
            });
            row2.addView(up, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f));
        }
        TextView collab = Ui.btn(this, "管理合作者", true);
        collab.setOnClickListener(v -> showCollabSheet());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f);
        if (fork) clp.leftMargin = Ui.dp(this, 8);
        row2.addView(collab, clp);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(this, 12);
        card.addView(row2, rlp);

        if (Prefs.tokenFor(this, origin.platform).isEmpty()) {
            TextView login = Ui.miniBtn(this, "登录 " + (origin.platform.equals("gitee") ? "Gitee" : "GitHub") + " 才能管理合作者", Ui.WARN);
            login.setOnClickListener(v -> openAccount(origin.platform));
            login.setPadding(0, Ui.dp(this, 8), 0, 0);
            card.addView(login);
        }
        content.addView(card);
    }

    private void loadOrigin() {
        originLoading = true;
        render();
        Bg.run(() -> GitService.originUrl(this, repo), (url, e) -> {
            originLoading = false;
            if (isFinishing()) return;
            if (e != null) {
                originError = Bg.msg(e);
                render();
                return;
            }
            origin = RepoUrl.parse(url);
            if (!origin.valid()) {
                originError = url == null || url.isEmpty() ? "还没有设置 origin。" : "origin 不是 GitHub / Gitee 地址：" + url;
                render();
                return;
            }
            try {
                hasUpstream = GitService.hasRemote(this, repo, "upstream");
            } catch (Exception ignored) {}
            render();
            loadInfo();
        });
    }

    private void loadInfo() {
        if (origin == null || !origin.valid()) return;
        final String token = Prefs.tokenFor(this, origin.platform);
        if (token.isEmpty()) return;
        infoLoading = true;
        render();
        Bg.run(() -> "gitee".equals(origin.platform)
                        ? GiteeApi.repo(token, origin.owner, origin.repo)
                        : GitHubApi.repo(token, origin.owner, origin.repo),
                (o, e) -> {
                    infoLoading = false;
                    if (isFinishing()) return;
                    if (e != null) {
                        infoError = Bg.msg(e);
                        repoInfo = null;
                    } else {
                        repoInfo = o;
                        infoError = null;
                    }
                    render();
                });
    }

    private void addUpstream(JSONObject parent) {
        if (origin == null) return;
        String full = parent == null ? "" : parent.optString("full_name", "");
        String url;
        if (parent != null && parent.optString("clone_url").length() > 0) {
            url = parent.optString("clone_url");
        } else if (!full.isEmpty()) {
            url = "https://" + origin.host + "/" + full + ".git";
        } else {
            Ui.toast(this, "没有找到上游仓库信息，无法自动添加");
            return;
        }
        Bg.run(() -> {
            GitService.addRemote(this, repo, "upstream", url);
            return null;
        }, (v, e) -> {
            if (isFinishing()) return;
            if (e != null) { Ui.error(this, "添加上游失败", Bg.msg(e)); return; }
            hasUpstream = true;
            Ui.toast(this, "已添加 upstream");
            render();
        });
    }

    private void syncUpstream() {
        Bg.run(() -> GitService.syncUpstream(this, repo), (out, e) -> {
            if (isFinishing()) return;
            if (e != null) {
                Ui.error(this, "同步失败", Bg.msg(e) + "\n\n如果有冲突，请到“状态”页解决后再提交。");
                return;
            }
            Ui.alert(this, "同步完成", out == null || out.trim().isEmpty() ? "上游已合并到当前分支。" : out.trim());
        });
    }

    private void loadQueryInfo() {
        if (query == null) return;
        final String token = Prefs.tokenFor(this, query.platform);
        if (token.isEmpty()) {
            queryLoading = false;
            queryInfo = null;
            queryError = "未登录 " + (query.platform.equals("gitee") ? "Gitee" : "GitHub") + "，只显示基础信息。";
            renderQueryResult();
            return;
        }
        Bg.run(() -> "gitee".equals(query.platform)
                        ? GiteeApi.repo(token, query.owner, query.repo)
                        : GitHubApi.repo(token, query.owner, query.repo),
                (o, e) -> {
                    queryLoading = false;
                    if (isFinishing()) return;
                    if (e != null) {
                        queryError = Bg.msg(e);
                        queryInfo = null;
                    } else {
                        queryInfo = o;
                        queryError = null;
                    }
                    renderQueryResult();
                });
    }

    private void renderQueryResult() {
        if (queryBox == null) return;
        queryBox.removeAllViews();
        if (query == null) return;
        LinearLayout card = Ui.card(this);
        if (queryLoading) {
            card.addView(Ui.sub(this, "正在查询 " + query.fullName() + "…"));
            queryBox.addView(card);
            return;
        }
        LinearLayout head = Ui.row(this);
        head.addView(Ui.pill(this, query.platform.equals("gitee") ? "GITEE" : "GITHUB", 0xFFFFFFFF,
                query.platform.equals("gitee") ? 0xFFC71D23 : Ui.PRIMARY));
        TextView t = Ui.t(this, query.fullName(), 15, Ui.TEXT, true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 8);
        head.addView(t, tlp);
        card.addView(head);

        if (queryInfo != null) {
            boolean fork = queryInfo.optBoolean("fork");
            JSONObject parent = queryInfo.optJSONObject("parent");
            if (parent == null) parent = queryInfo.optJSONObject("source");
            TextView d = Ui.sub(this, (fork ? "Fork" : "仓库")
                    + (queryInfo.optBoolean("private") ? " · 私有" : "")
                    + (parent != null ? " · 上游 " + parent.optString("full_name") : ""));
            d.setPadding(0, Ui.dp(this, 6), 0, 0);
            card.addView(d);
        } else if (queryError != null) {
            TextView e = Ui.t(this, queryError, 11.5f, Ui.WARN, false);
            e.setPadding(0, Ui.dp(this, 6), 0, 0);
            card.addView(e);
        }

        LinearLayout btns = Ui.row(this);
        TextView open = Ui.btn(this, "在浏览器打开", false);
        open.setOnClickListener(v -> openBrowser(query.web()));
        TextView clone = Ui.btn(this, "克隆到手机", true);
        clone.setOnClickListener(v -> cloneSheet(query));
        btns.addView(open, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f);
        clp.leftMargin = Ui.dp(this, 8);
        btns.addView(clone, clp);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(this, 10);
        card.addView(btns, blp);
        queryBox.addView(card);
    }

    private void cloneSheet(final RepoUrl u) {
        final Ui.Sheet s = Ui.sheet(this, "克隆 " + u.repo);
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
            startActivityForResult(i, 300);
        });
        s.body.addView(choose);
        TextView tip = Ui.sub(this, "地址：" + u.https());
        tip.setPadding(0, Ui.dp(this, 8), 0, 0);
        s.body.addView(tip);
        LinearLayout btns = Ui.row(this);
        TextView cancel = Ui.btn(this, "取消", false);
        TextView ok = Ui.btn(this, "克隆", true);
        cancel.setOnClickListener(v -> s.dismiss());
        ok.setOnClickListener(v -> {
            String parent = dest.getText().toString().trim();
            if (parent.isEmpty()) { Ui.toast(this, "请选择保存位置"); return; }
            String target = parent.endsWith("/") ? parent + u.repo : parent + "/" + u.repo;
            s.dismiss();
            Bg.run(() -> {
                GitService.cloneRepo(this, u.https(), target);
                return target;
            }, (path, e) -> {
                if (isFinishing()) return;
                if (e != null) { Ui.error(this, "克隆失败", Bg.msg(e)); return; }
                Prefs.addRecent(this, path, u.repo);
                Ui.toast(this, "克隆完成");
                Intent i = new Intent(this, RepoActivity.class);
                i.putExtra("repo", path);
                startActivity(i);
                finish();
            });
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

    // ---------------- 合作者 ----------------

    private void showCollabSheet() {
        if (origin == null) return;
        final String token = Prefs.tokenFor(this, origin.platform);
        if (token.isEmpty()) {
            openAccount(origin.platform);
            return;
        }
        final Ui.Sheet s = Ui.sheet(this, "合作者 · " + origin.fullName());
        final EditText user = Ui.input(this, "输入用户名，例如 octocat");
        s.body.addView(user);
        TextView add = Ui.btn(this, "添加合作者", true);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        alp.topMargin = Ui.dp(this, 8);
        s.body.addView(add, alp);

        final LinearLayout list = Ui.col(this);
        ScrollView sv = new ScrollView(this);
        sv.addView(list);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 300));
        slp.topMargin = Ui.dp(this, 10);
        s.body.addView(sv, slp);

        final TextView status = Ui.t(this, "正在读取…", 11.5f, Ui.MUTED, false);
        s.body.addView(status);

        final Runnable[] reload = new Runnable[1];
        reload[0] = () -> {
            status.setText("正在读取…");
            status.setTextColor(Ui.MUTED);
            list.removeAllViews();
            Bg.run(() -> "gitee".equals(origin.platform)
                            ? GiteeApi.collaborators(token, origin.owner, origin.repo)
                            : GitHubApi.collaborators(token, origin.owner, origin.repo),
                    (arr, e) -> {
                        if (isFinishing()) return;
                        if (e != null) {
                            status.setText(Bg.msg(e));
                            status.setTextColor(Ui.DANGER);
                            return;
                        }
                        status.setText(arr.length() == 0 ? "还没有合作者" : "共 " + arr.length() + " 位合作者");
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject o = arr.optJSONObject(i);
                            if (o == null) continue;
                            final String name = o.optString("login");
                            LinearLayout row = Ui.row(this);
                            row.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));
                            row.addView(Ui.avatar(this, name, 28));
                            TextView n = Ui.t(this, name, 13.5f, Ui.TEXT, false);
                            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                            nlp.leftMargin = Ui.dp(this, 8);
                            row.addView(n, nlp);
                            TextView rm = Ui.miniBtn(this, "移除", Ui.DANGER);
                            rm.setOnClickListener(v -> new android.app.AlertDialog.Builder(this)
                                    .setMessage("移除合作者 " + name + "？")
                                    .setPositiveButton("移除", (d, w) -> Bg.run(() -> {
                                        if ("gitee".equals(origin.platform))
                                            GiteeApi.removeCollaborator(token, origin.owner, origin.repo, name);
                                        else
                                            GitHubApi.removeCollaborator(token, origin.owner, origin.repo, name);
                                        return null;
                                    }, (v2, e2) -> {
                                        if (e2 != null) Ui.error(this, "移除失败", Bg.msg(e2));
                                        else { Ui.toast(this, "已移除"); reload[0].run(); }
                                    }))
                                    .setNegativeButton("取消", null)
                                    .show());
                            row.addView(rm);
                            list.addView(row);
                            if (i < arr.length() - 1) list.addView(Ui.divider(this));
                        }
                    });
        };

        add.setOnClickListener(v -> {
            final String name = user.getText().toString().trim();
            if (name.isEmpty()) { Ui.toast(this, "请输入用户名"); return; }
            status.setText("正在添加…");
            status.setTextColor(Ui.MUTED);
            Bg.run(() -> {
                if ("gitee".equals(origin.platform))
                    GiteeApi.addCollaborator(token, origin.owner, origin.repo, name);
                else
                    GitHubApi.addCollaborator(token, origin.owner, origin.repo, name);
                return null;
            }, (v2, e) -> {
                if (isFinishing()) return;
                if (e != null) {
                    status.setText(Bg.msg(e));
                    status.setTextColor(Ui.DANGER);
                } else {
                    user.setText("");
                    Ui.toast(this, "已添加（对方需要接受邀请）");
                    reload[0].run();
                }
            });
        });

        s.show();
        reload[0].run();
    }

    private void openAccount(String platform) {
        startActivity(new Intent(this, platform.equals("gitee") ? GiteeActivity.class : GitHubActivity.class));
    }

    private void openBrowser(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Ui.copy(this, url);
            Ui.toast(this, "已复制链接");
        }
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
