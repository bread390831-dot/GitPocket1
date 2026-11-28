package com.gitpocket.app;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

public class CommitActivity extends android.app.Activity {
    private String repo, hash;
    private LinearLayout content;
    private LinearLayout loading;
    private GitService.CommitDetail detail;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        repo = getIntent().getStringExtra("repo");
        hash = getIntent().getStringExtra("hash");

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topbar(this, "提交详情", true, "复制哈希", () -> {
            if (hash != null) Ui.copy(this, hash);
        }));

        FrameLayout frame = new FrameLayout(this);
        root.addView(frame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        ScrollView scroll = Ui.scroll(this);
        content = Ui.col(this);
        content.setPadding(Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 30));
        scroll.addView(content, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        frame.addView(scroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        loading = Ui.col(this);
        loading.setGravity(Gravity.CENTER);
        loading.setBackgroundColor(0xF2F4F5F7);
        ProgressBar pb = new ProgressBar(this);
        pb.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
        loading.addView(pb, new LinearLayout.LayoutParams(Ui.dp(this, 30), Ui.dp(this, 30)));
        TextView lt = Ui.sub(this, "正在读取提交…");
        lt.setPadding(0, Ui.dp(this, 8), 0, 0);
        loading.addView(lt);
        frame.addView(loading, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        load();
    }

    private void load() {
        Bg.run(() -> GitService.commitDetail(this, repo, hash), (d, e) -> {
            loading.setVisibility(View.GONE);
            if (isFinishing()) return;
            if (e != null) {
                Ui.error(this, "读取失败", Bg.msg(e));
                return;
            }
            detail = d;
            render();
        });
    }

    private void render() {
        content.removeAllViews();
        if (detail == null || detail.commit == null) return;
        GitService.CommitItem c = detail.commit;

        content.addView(Ui.t(this, c.subject, 19, Ui.TEXT, true));
        String meta = c.author + "  ·  " + c.date;
        TextView m = Ui.sub(this, meta);
        m.setPadding(0, Ui.dp(this, 6), 0, 0);
        content.addView(m);

        LinearLayout card = Ui.card(this);
        Ui.kv(card, this, "提交", c.hash);
        Ui.kv(card, this, "作者", c.author);
        if (detail.parents != null && !detail.parents.isEmpty()) {
            String ps = detail.parents.trim();
            if (ps.contains(" ")) {
                Ui.kv(card, this, "类型", "合并提交");
            } else {
                Ui.kv(card, this, "父提交", ps.length() > 8 ? ps.substring(0, 8) : ps);
            }
        }
        if (detail.files != null) {
            Ui.kv(card, this, "文件", detail.files.size() + " 个");
        }
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 14);
        content.addView(card, clp);

        String body = detail.body == null ? "" : detail.body.trim();
        if (body.startsWith(c.subject)) body = body.substring(c.subject.length()).trim();
        if (!body.isEmpty()) {
            LinearLayout bc = Ui.card(this);
            bc.addView(Ui.label(this, "说明"));
            TextView bt = Ui.t(this, body, 13.5f, Ui.TEXT, false);
            bt.setTextIsSelectable(true);
            bt.setPadding(0, Ui.dp(this, 6), 0, 0);
            bc.addView(bt);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.topMargin = Ui.dp(this, 12);
            content.addView(bc, blp);
        }

        TextView head = Ui.label(this, "更改的文件 · " + (detail.files == null ? 0 : detail.files.size()));
        head.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 7));
        content.addView(head);

        if (detail.files == null || detail.files.isEmpty()) {
            LinearLayout ec = Ui.card(this);
            ec.addView(Ui.sub(this, "没有文件变更"));
            content.addView(ec);
            return;
        }
        LinearLayout files = Ui.card(this);
        files.setPadding(0, 0, 0, 0);
        for (int i = 0; i < detail.files.size(); i++) {
            GitService.FileItem f = detail.files.get(i);
            LinearLayout row = Ui.row(this);
            row.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
            row.setBackground(Ui.ripple(this, 0x00000000, 0));
            char code = codeOf(f.label);
            TextView badge = Ui.t(this, String.valueOf(code), 11, 0xFF15803D, true);
            badge.setGravity(Gravity.CENTER);
            int bg = 0xFFE7F6EC;
            if (code == 'D') { bg = 0xFFFDECEA; badge.setTextColor(Ui.DANGER); }
            else if (code == 'M') { bg = 0xFFFFF4E5; badge.setTextColor(0xFFB45309); }
            else if (code == 'R') { bg = 0xFFE8EEFF; badge.setTextColor(0xFF1D4ED8); }
            badge.setBackground(Ui.round(this, bg, 8));
            badge.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));
            row.addView(badge);
            LinearLayout texts = Ui.col(this);
            TextView p = Ui.t(this, f.path, 13, Ui.TEXT, false);
            p.setSingleLine(true);
            p.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            texts.addView(p);
            if (f.orig != null) texts.addView(Ui.sub(this, "← " + f.orig));
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tlp.leftMargin = Ui.dp(this, 10);
            row.addView(texts, tlp);
            row.addView(Ui.t(this, "\u203A", 19, 0xFFB0B6BF, false));
            final GitService.FileItem ff = f;
            row.setOnClickListener(v -> {
                Intent intent = new Intent(this, DiffActivity.class);
                intent.putExtra("repo", repo);
                intent.putExtra("path", ff.path);
                intent.putExtra("hash", detail.commit.hash);
                startActivity(intent);
            });
            files.addView(row);
            if (i < detail.files.size() - 1) {
                View div = Ui.divider(this);
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 0.7f));
                dlp.leftMargin = Ui.dp(this, 48);
                files.addView(div, dlp);
            }
        }
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = Ui.dp(this, 2);
        content.addView(files, flp);
    }

    private char codeOf(String label) {
        if (label == null) return 'M';
        if (label.equals("新增")) return 'A';
        if (label.equals("删除")) return 'D';
        if (label.equals("重命名")) return 'R';
        if (label.equals("复制")) return 'C';
        return 'M';
    }
}
