package com.gitpocket.app;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/** Release 管理：列出、创建、编辑、删除 GitHub / Gitee Release，并支持新建 tag。 */
public class ReleaseActivity extends android.app.Activity {
    private String repo;
    private RepoUrl origin;
    private String loadError;
    private boolean originLoading;
    private JSONArray releases;
    private boolean releasesLoading;
    private String releasesError;

    private LinearLayout content;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        repo = getIntent().getStringExtra("repo");
        if (repo == null) { finish(); return; }

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topbar(this, "Release 管理", true, null, null));
        ScrollView scroll = Ui.scroll(this);
        content = Ui.col(this);
        content.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 34));
        scroll.addView(content, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        render();
        loadOrigin();
    }

    private void render() {
        content.removeAllViews();
        LinearLayout hero = Ui.hero(this);
        hero.addView(Ui.heroChip(this, "\u25CF  RELEASE"));
        TextView ht = Ui.t(this, "版本与标签", 21, Color.WHITE, true);
        ht.setPadding(0, Ui.dp(this, 10), 0, 0);
        hero.addView(ht);
        TextView hs = Ui.t(this, "新建 Release、修改说明、删除旧版本，也可以只创建一个 tag。", 12, 0xCCFFFFFF, false);
        hs.setPadding(0, Ui.dp(this, 4), 0, 0);
        hero.addView(hs);
        content.addView(hero);

        if (originLoading) {
            LinearLayout c = Ui.card(this);
            c.setGravity(Gravity.CENTER);
            ProgressBar pb = new ProgressBar(this);
            pb.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
            c.addView(pb, new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));
            TextView t = Ui.sub(this, "正在读取仓库的远程地址…");
            t.setPadding(0, Ui.dp(this, 8), 0, 0);
            c.addView(t);
            addTop(c, 14);
            return;
        }

        if (origin == null || !origin.valid()) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.t(this, "没有可用的 GitHub / Gitee 远程", 15, Ui.TEXT, true));
            TextView d = Ui.sub(this, loadError == null ? "请先在“远程”里添加 origin。" : loadError);
            d.setPadding(0, Ui.dp(this, 6), 0, 0);
            c.addView(d);
            TextView retry = Ui.btn(this, "重新检测", false);
            retry.setOnClickListener(v -> {
                origin = null;
                loadError = null;
                originLoading = false;
                render();
                loadOrigin();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
            lp.topMargin = Ui.dp(this, 10);
            c.addView(retry, lp);
            addTop(c, 14);
            return;
        }

        String token = Prefs.tokenFor(this, origin.platform);
        LinearLayout repoCard = Ui.card(this);
        LinearLayout head = Ui.row(this);
        head.addView(Ui.pill(this, origin.platform.equals("gitee") ? "GITEE" : "GITHUB",
                0xFFFFFFFF, origin.platform.equals("gitee") ? 0xFFC71D23 : Ui.PRIMARY));
        TextView name = Ui.t(this, origin.fullName(), 15, Ui.TEXT, true);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nlp.leftMargin = Ui.dp(this, 8);
        head.addView(name, nlp);
        repoCard.addView(head);
        repoCard.addView(Ui.sub(this, "仓库：" + repo));
        addTop(repoCard, 12);

        if (token.isEmpty()) {
            LinearLayout login = Ui.card(this);
            login.addView(Ui.t(this, "先登录 " + (origin.platform.equals("gitee") ? "Gitee" : "GitHub"), 15, Ui.TEXT, true));
            TextView d = Ui.sub(this, "管理 Release 需要账号令牌。登录后回到这里即可。");
            d.setPadding(0, Ui.dp(this, 6), 0, 0);
            login.addView(d);
            TextView go = Ui.btn(this, "去登录", true);
            go.setOnClickListener(v -> startActivity(new Intent(this,
                    origin.platform.equals("gitee") ? GiteeActivity.class : GitHubActivity.class)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
            lp.topMargin = Ui.dp(this, 10);
            login.addView(go, lp);
            TextView tagOnly = Ui.miniBtn(this, "只新建 tag（不需要登录）", Ui.PRIMARY);
            tagOnly.setPadding(0, Ui.dp(this, 10), 0, 0);
            tagOnly.setOnClickListener(v -> showTagSheet());
            login.addView(tagOnly);
            addTop(login, 12);
            return;
        }

        if (!releasesLoading && releases == null) loadReleases();

        LinearLayout actions = Ui.row(this);
        TextView create = Ui.btn(this, "新建 Release", true);
        create.setOnClickListener(v -> openEditor(null));
        TextView tag = Ui.btn(this, "新建 tag", false);
        tag.setOnClickListener(v -> showTagSheet());
        actions.addView(create, new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f);
        tlp.leftMargin = Ui.dp(this, 8);
        actions.addView(tag, tlp);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = Ui.dp(this, 14);
        content.addView(actions, alp);

        LinearLayout headRow = Ui.row(this);
        headRow.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 6));
        headRow.addView(Ui.label(this, "已有 Release"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView refresh = Ui.miniBtn(this, "刷新", Ui.PRIMARY);
        refresh.setOnClickListener(v -> loadReleases());
        headRow.addView(refresh);
        content.addView(headRow);

        if (releasesLoading) {
            LinearLayout c = Ui.card(this);
            c.setGravity(Gravity.CENTER);
            ProgressBar pb = new ProgressBar(this);
            pb.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
            c.addView(pb, new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));
            content.addView(c);
            return;
        }
        if (releasesError != null) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.t(this, "读取 Release 失败", 15, Ui.DANGER, true));
            TextView d = Ui.sub(this, releasesError);
            d.setPadding(0, Ui.dp(this, 6), 0, 0);
            c.addView(d);
            TextView retry = Ui.btn(this, "重试", true);
            retry.setOnClickListener(v -> loadReleases());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 42));
            lp.topMargin = Ui.dp(this, 10);
            c.addView(retry, lp);
            content.addView(c);
            return;
        }
        if (releases == null || releases.length() == 0) {
            LinearLayout c = Ui.dashedCard(this);
            c.addView(Ui.t(this, "还没有 Release", 15, Ui.TEXT, true));
            c.addView(Ui.sub(this, "点上面的“新建 Release”，或先创建一个 tag。"));
            content.addView(c);
            return;
        }

        LinearLayout list = Ui.card(this);
        list.setPadding(0, 0, 0, 0);
        for (int i = 0; i < releases.length(); i++) {
            final JSONObject r = releases.optJSONObject(i);
            if (r == null) continue;
            LinearLayout row = Ui.col(this);
            row.setPadding(Ui.dp(this, 14), Ui.dp(this, 11), Ui.dp(this, 14), Ui.dp(this, 11));
            row.setBackground(Ui.ripple(this, 0x00000000, 0));
            LinearLayout line1 = Ui.row(this);
            TextView tagView = Ui.t(this, r.optString("tag_name"), 14.5f, Ui.TEXT, true);
            line1.addView(tagView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (r.optBoolean("prerelease")) line1.addView(Ui.pill(this, "预发布", 0xFFB45309, Ui.WARN_BG));
            if (r.optBoolean("draft")) line1.addView(Ui.pill(this, "草稿", Ui.MUTED, Ui.FIELD));
            row.addView(line1);
            TextView title = Ui.t(this, r.optString("name", ""), 12.5f, Ui.MUTED, false);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            title.setPadding(0, Ui.dp(this, 3), 0, 0);
            row.addView(title);
            String date = r.optString("published_at", r.optString("created_at", ""));
            if (date.length() >= 10) date = date.substring(0, 10);
            TextView meta = Ui.t(this, date, 11, 0xFF9AA1AB, false);
            meta.setPadding(0, Ui.dp(this, 3), 0, 0);
            row.addView(meta);
            row.setOnClickListener(v -> showRelease(r));
            list.addView(row);
            if (i < releases.length() - 1) list.addView(Ui.divider(this));
        }
        content.addView(list);
    }

    private void addTop(View v, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, topDp);
        content.addView(v, lp);
    }

    private void loadOrigin() {
        originLoading = true;
        render();
        Bg.run(() -> GitService.originUrl(this, repo), (url, e) -> {
            originLoading = false;
            if (isFinishing()) return;
            if (e != null) {
                loadError = Bg.msg(e);
                origin = null;
                render();
                return;
            }
            origin = RepoUrl.parse(url);
            if (!origin.valid()) {
                loadError = url == null || url.trim().isEmpty() ? "还没有设置 origin。" : "origin 不是 GitHub / Gitee 地址：\n" + url;
                origin = null;
            }
            render();
        });
    }

    private void loadReleases() {
        if (origin == null || !origin.valid() || releasesLoading) return;
        final String token = Prefs.tokenFor(this, origin.platform);
        if (token.isEmpty()) return;
        releasesLoading = true;
        releasesError = null;
        render();
        Bg.run(() -> "gitee".equals(origin.platform)
                        ? GiteeApi.releases(token, origin.owner, origin.repo)
                        : GitHubApi.releases(token, origin.owner, origin.repo),
                (arr, e) -> {
                    releasesLoading = false;
                    if (isFinishing()) return;
                    if (e != null) {
                        releasesError = Bg.msg(e);
                        releases = null;
                    } else {
                        releases = arr;
                    }
                    render();
                });
    }

    private void showRelease(final JSONObject r) {
        final long id = r.optLong("id");
        final String url = r.optString("html_url");
        Ui.Sheet s = Ui.sheet(this, r.optString("tag_name"));
        TextView name = Ui.t(this, r.optString("name", ""), 14, Ui.TEXT, true);
        s.body.addView(name);
        if (!r.optString("body", "").isEmpty()) {
            TextView body = Ui.t(this, r.optString("body"), 12, Ui.MUTED, false);
            body.setPadding(0, Ui.dp(this, 6), 0, 0);
            body.setMaxLines(6);
            body.setEllipsize(TextUtils.TruncateAt.END);
            s.body.addView(body);
        }
        s.body.addView(Ui.sheetItem(this, "编辑 Release", "修改标题、说明或 tag", () -> {
            s.dismiss();
            openEditor(r);
        }));
        s.body.addView(Ui.sheetItem(this, "上传 APK 附件", "重新上传安装包（可选）", () -> {
            s.dismiss();
            openEditor(r);
        }));
        if (!url.isEmpty()) {
            s.body.addView(Ui.sheetItem(this, "在浏览器打开", url, () -> {
                s.dismiss();
                openBrowser(url);
            }));
        }
        s.body.addView(Ui.sheetItem(this, "删除这个 Release", "不会删除远程 tag", () -> {
            s.dismiss();
            confirmDelete(r, id);
        }));
        s.show();
    }

    private void confirmDelete(JSONObject r, long id) {
        new android.app.AlertDialog.Builder(this)
                .setTitle("删除 Release？")
                .setMessage(r.optString("tag_name") + "\n\n会删除远程 Release，但不会自动删除对应的 git tag。")
                .setPositiveButton("删除", (d, w) -> {
                    final String token = Prefs.tokenFor(this, origin.platform);
                    Bg.run(() -> {
                        if ("gitee".equals(origin.platform))
                            GiteeApi.deleteRelease(token, origin.owner, origin.repo, id);
                        else
                            GitHubApi.deleteRelease(token, origin.owner, origin.repo, id);
                        return null;
                    }, (v, e) -> {
                        if (isFinishing()) return;
                        if (e != null) { Ui.error(this, "删除失败", Bg.msg(e)); return; }
                        Ui.toast(this, "已删除 Release");
                        loadReleases();
                    });
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void openEditor(JSONObject r) {
        Intent i = new Intent(this, ReleaseEditActivity.class);
        i.putExtra("repo", repo);
        i.putExtra("platform", origin.platform);
        i.putExtra("owner", origin.owner);
        i.putExtra("repoName", origin.repo);
        if (r != null) {
            i.putExtra("releaseId", r.optLong("id"));
            i.putExtra("tag", r.optString("tag_name"));
            i.putExtra("name", r.optString("name"));
            i.putExtra("body", r.optString("body"));
        }
        startActivity(i);
    }

    private void showTagSheet() {
        final Ui.Sheet s = Ui.sheet(this, "新建 tag");
        s.body.addView(Ui.sub(this, "会在本地创建 tag；勾选推送后会同步到 origin。"));
        s.body.addView(Ui.label(this, "tag 名称"));
        final EditText name = Ui.input(this, "v" + version());
        name.setText("v" + version());
        s.body.addView(name);
        s.body.addView(Ui.label(this, "说明（可选）"));
        final EditText msg = Ui.input(this, "例如 1.0.0 正式版");
        s.body.addView(msg);
        final CheckBox push = new CheckBox(this);
        push.setText("同时推送到 origin");
        push.setChecked(true);
        push.setTextSize(12.5f);
        push.setTextColor(Ui.MUTED);
        s.body.addView(push);
        TextView ok = Ui.btn(this, "创建 tag", true);
        ok.setOnClickListener(v -> {
            final String tagName = name.getText().toString().trim();
            if (tagName.isEmpty()) { Ui.toast(this, "请填写 tag 名称"); return; }
            s.dismiss();
            Bg.run(() -> {
                GitService.createTag(this, repo, tagName, msg.getText().toString());
                if (push.isChecked()) GitService.pushTag(this, repo, tagName);
                return null;
            }, (v2, e) -> {
                if (isFinishing()) return;
                if (e != null) { Ui.error(this, "创建 tag 失败", Bg.msg(e)); return; }
                Ui.alert(this, "tag 已创建", "标签：" + tagName + (push.isChecked() ? "\n已推送到 origin。" : "\n还没有推送。"));
            });
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 46));
        lp.topMargin = Ui.dp(this, 12);
        s.body.addView(ok, lp);
        s.show();
    }

    private void openBrowser(String url) {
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

    @Override
    protected void onResume() {
        super.onResume();
        if (origin != null && Prefs.tokenFor(this, origin.platform).length() > 0) {
            loadReleases();
        } else if (origin != null) {
            render();
        }
    }
}
