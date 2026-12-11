package com.gitpocket.app;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RepoActivity extends android.app.Activity {
    private String repo;
    private int tab = 0;
    private GitService.Status status;
    private boolean statusLoading;
    private boolean statusPending;
    private boolean resumedOnce;

    private FrameLayout contentFrame;
    private LinearLayout tabBar;
    private final TextView[] tabLabels = new TextView[4];
    private ProgressBar loadingBar;
    private LinearLayout busyOverlay;
    private TextView busyText;

    private View statusView, historyView, branchesView, remotesView;
    private LinearLayout branchBox, changesBox;
    private TextView changesHeader, unstageAllBtn;
    private EditText msgInput;
    private CheckBox amendBox;

    private boolean historyLoaded, branchesLoaded, remotesLoaded;
    private List<GitService.CommitItem> historyAll = new ArrayList<>();
    private List<GitService.CommitItem> history = new ArrayList<>();
    private HistoryAdapter historyAdapter;
    private TextView historyEmpty, historyCount;
    private EditText historySearch;

    private final TermuxClient tc() { return TermuxClient.get(this); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        repo = getIntent().getStringExtra("repo");
        if (repo == null) { finish(); return; }

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topbar(this, nameOf(repo), true, "更多", this::showMenu));

        LinearLayout tabWrap = Ui.row(this);
        tabWrap.setBackgroundColor(Ui.BG);
        tabWrap.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 8));
        tabBar = Ui.segmentBar(this);
        buildTabs();
        tabWrap.addView(tabBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
        root.addView(tabWrap, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        loadingBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        loadingBar.setIndeterminate(true);
        loadingBar.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
        loadingBar.setVisibility(View.GONE);
        root.addView(loadingBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 2)));

        FrameLayout body = new FrameLayout(this);
        root.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        contentFrame = new FrameLayout(this);
        body.addView(contentFrame, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        busyOverlay = Ui.col(this);
        busyOverlay.setBackgroundColor(0x33000000);
        busyOverlay.setGravity(Gravity.CENTER);
        LinearLayout box = Ui.card(this);
        box.setGravity(Gravity.CENTER);
        ProgressBar pb = new ProgressBar(this);
        pb.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
        box.addView(pb, new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));
        busyText = Ui.sub(this, "处理中…");
        busyText.setPadding(0, Ui.dp(this, 8), 0, 0);
        box.addView(busyText);
        busyOverlay.addView(box);
        busyOverlay.setVisibility(View.GONE);
        busyOverlay.setOnClickListener(v -> {});
        body.addView(busyOverlay, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(root);
        switchTab(0);
    }

    // ---------------- 基础 UI ----------------

    private TextView tx(String s, float sp, int color, boolean bold) { return Ui.t(this, s, sp, color, bold); }
    private TextView sub(String s) { return Ui.sub(this, s); }
    private TextView label(String s) { return Ui.label(this, s); }
    private LinearLayout card() { return Ui.card(this); }

    private void buildTabs() {
        String[] names = {"状态", "历史", "分支", "远程"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView tv = Ui.segment(this, names[i], i == 0);
            tv.setOnClickListener(v -> switchTab(idx));
            tabLabels[i] = tv;
            tabBar.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        updateTabs();
    }

    private void updateTabs() {
        for (int i = 0; i < 4; i++) {
            boolean sel = i == tab;
            tabLabels[i].setTextColor(sel ? Ui.PRIMARY : Ui.MUTED);
            tabLabels[i].setTypeface(android.graphics.Typeface.create(
                    sel ? "sans-serif-medium" : "sans-serif", android.graphics.Typeface.NORMAL));
            tabLabels[i].setBackground(sel
                    ? Ui.round(this, Ui.SURFACE, 11)
                    : Ui.round(this, 0x00000000, 11));
            tabLabels[i].setElevation(sel ? Ui.dp(this, 1) : 0);
        }
    }

    private void switchTab(int i) {
        tab = i;
        updateTabs();
        contentFrame.removeAllViews();
        if (i == 0) {
            if (statusView == null) statusView = buildStatusView();
            contentFrame.addView(statusView);
            if (status == null) loadStatus(false);
        } else if (i == 1) {
            if (historyView == null) historyView = buildHistoryView();
            contentFrame.addView(historyView);
            if (!historyLoaded) loadHistory(false);
        } else if (i == 2) {
            if (branchesView == null) branchesView = buildBranchesView();
            contentFrame.addView(branchesView);
            if (!branchesLoaded) loadBranches();
        } else {
            if (remotesView == null) remotesView = buildRemotesView();
            contentFrame.addView(remotesView);
            if (!remotesLoaded) loadRemotes();
        }
    }

    private void setBusy(String text) {
        busyText.setText(text);
        busyOverlay.setVisibility(View.VISIBLE);
    }

    private void clearBusy() { busyOverlay.setVisibility(View.GONE); }

    private void showMenu() {
        String[] items = {"刷新", "Release 管理", "协作与 Fork", ".gitignore 忽略文件",
                "在 Termux 中打开", "打开监控台", "复制仓库路径", "从最近列表移除"};
        new AlertDialog.Builder(this)
                .setTitle(nameOf(repo))
                .setItems(items, (d, w) -> {
                    if (w == 0) {
                        status = null;
                        historyLoaded = false;
                        branchesLoaded = false;
                        remotesLoaded = false;
                        if (tab == 0) loadStatus(true);
                        else if (tab == 1) loadHistory(true);
                        else if (tab == 2) loadBranches();
                        else loadRemotes();
                    } else if (w == 1) {
                        Intent i = new Intent(this, ReleaseActivity.class);
                        i.putExtra("repo", repo);
                        startActivity(i);
                    } else if (w == 2) {
                        Intent i = new Intent(this, CollaborateActivity.class);
                        i.putExtra("repo", repo);
                        startActivity(i);
                    } else if (w == 3) {
                        Intent i = new Intent(this, GitignoreActivity.class);
                        i.putExtra("repo", repo);
                        startActivity(i);
                    } else if (w == 4) {
                        tc().openTermuxAt(repo);
                    } else if (w == 5) {
                        Intent i = new Intent(this, MonitorActivity.class);
                        i.putExtra("repo", repo);
                        startActivity(i);
                    } else if (w == 6) {
                        Ui.copy(this, repo);
                    } else {
                        new AlertDialog.Builder(this)
                                .setMessage("从“最近仓库”里移除？不会删除本地文件。")
                                .setPositiveButton("移除", (dd, ww) -> {
                                    Prefs.removeRecent(this, repo);
                                    finish();
                                })
                                .setNegativeButton("取消", null)
                                .show();
                    }
                })
                .show();
    }

    // ---------------- 状态页 ----------------

    private View buildStatusView() {
        ScrollView scroll = Ui.scroll(this);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 30));
        scroll.addView(content, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        branchBox = Ui.col(this);
        content.addView(branchBox);

        LinearLayout commitCard = card();
        commitCard.addView(label("提交信息"));
        msgInput = Ui.area(this, "这次改了什么？");
        msgInput.setBackground(Ui.round(this, Ui.FIELD, 11));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 84));
        mlp.topMargin = Ui.dp(this, 8);
        commitCard.addView(msgInput, mlp);

        LinearLayout row1 = Ui.row(this);
        amendBox = new CheckBox(this);
        amendBox.setText("修改上次提交");
        amendBox.setTextSize(12.5f);
        amendBox.setTextColor(Ui.MUTED);
        amendBox.setPadding(0, 0, 0, 0);
        row1.addView(amendBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView pushAfter = Ui.miniBtn(this, "提交并推送", Ui.PRIMARY);
        pushAfter.setOnClickListener(v -> commit(true));
        row1.addView(pushAfter);
        commitCard.addView(row1);

        LinearLayout row2 = Ui.row(this);
        TextView stageAll = Ui.btn(this, "全部暂存", false);
        TextView commitBtn = Ui.btn(this, "提交", true);
        stageAll.setOnClickListener(v -> stageAll());
        commitBtn.setOnClickListener(v -> commit(false));
        LinearLayout.LayoutParams s1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f);
        s1.rightMargin = Ui.dp(this, 8);
        row2.addView(stageAll, s1);
        row2.addView(commitBtn, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f));
        LinearLayout.LayoutParams r2lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        r2lp.topMargin = Ui.dp(this, 10);
        commitCard.addView(row2, r2lp);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 12);
        content.addView(commitCard, clp);

        LinearLayout headRow = Ui.row(this);
        changesHeader = label("更改");
        headRow.addView(changesHeader, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        unstageAllBtn = Ui.miniBtn(this, "全部取消暂存", Ui.MUTED);
        unstageAllBtn.setOnClickListener(v -> unstageAll());
        headRow.addView(unstageAllBtn);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Ui.dp(this, 20);
        content.addView(headRow, hlp);
        changesBox = Ui.col(this);
        content.addView(changesBox);

        return scroll;
    }

    private void loadStatus(boolean quiet) {
        if (statusLoading) { statusPending = true; return; }
        statusLoading = true;
        if (!quiet) loadingBar.setVisibility(View.VISIBLE);
        Bg.run(() -> GitService.status(RepoActivity.this, repo), (s, e) -> {
            statusLoading = false;
            loadingBar.setVisibility(View.GONE);
            if (isFinishing()) return;
            if (e != null) {
                statusPending = false;
                if (status == null) showStatusError(e);
                else Ui.error(this, "刷新失败", Bg.msg(e));
                return;
            }
            status = s;
            renderBranch();
            renderChanges();
            if (!s.hasHead) {
                amendBox.setEnabled(false);
                amendBox.setText("还没有提交可修改");
            } else {
                amendBox.setEnabled(true);
                amendBox.setText("修改上次提交");
            }
            if (statusPending) {
                statusPending = false;
                loadStatus(true);
            }
        });
    }

    private void showStatusError(Throwable err) {
        branchBox.removeAllViews();
        LinearLayout c = card();
        if (isDubious(err)) {
            c.addView(tx("这个文件夹需要授权", 15, Ui.WARN, true));
            TextView m = sub("Git 认为这个仓库属于其他应用，拒绝读写。\n\n"
                    + "点下面按钮授权一次：只会在 Termux 的 git 配置里加一条 safe.directory，不改代码，也不上传任何东西。");
            m.setPadding(0, Ui.dp(this, 6), 0, 0);
            c.addView(m);
            TextView trust = Ui.btn(this, "信任并继续", true);
            trust.setOnClickListener(v -> trustAndReload());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
            lp.topMargin = Ui.dp(this, 12);
            c.addView(trust, lp);
        } else {
            c.addView(tx("读取仓库失败", 15, Ui.DANGER, true));
            TextView m = sub(Bg.msg(err));
            m.setPadding(0, Ui.dp(this, 6), 0, 0);
            c.addView(m);
            TextView retry = Ui.btn(this, "重试", true);
            retry.setOnClickListener(v -> { status = null; loadStatus(false); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 42));
            lp.topMargin = Ui.dp(this, 12);
            c.addView(retry, lp);
        }
        branchBox.addView(c);
    }

    private boolean isDubious(Throwable e) {
        return e instanceof GitService.GitError && ((GitService.GitError) e).dubious;
    }

    private void trustAndReload() {
        setBusy("正在授权…");
        Bg.run(() -> {
            GitService.trustRepo(this, repo);
            return null;
        }, (v, e) -> {
            clearBusy();
            if (isFinishing()) return;
            if (e != null) { Ui.error(this, "授权失败", Bg.msg(e)); return; }
            Ui.toast(this, "已授权，重新读取");
            status = null;
            historyLoaded = false;
            branchesLoaded = false;
            remotesLoaded = false;
            if (tab == 0) loadStatus(true);
            else switchTab(tab);
        });
    }

    private void showTrustDialog() {
        new AlertDialog.Builder(this)
                .setTitle("需要信任这个仓库")
                .setMessage("这个仓库在共享存储里，Git 需要你授权一次。\n\n只改本机 git 配置，不改代码。")
                .setPositiveButton("信任并继续", (d, w) -> trustAndReload())
                .setNegativeButton("取消", null)
                .show();
    }

    private void renderBranch() {
        branchBox.removeAllViews();
        if (status == null) return;
        LinearLayout c = Ui.hero(this);
        c.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16));

        LinearLayout row = Ui.row(this);
        String branchName = status.branch.isEmpty() ? "(分离 HEAD)" : status.branch;
        TextView b = Ui.t(this, branchName, 22, 0xFFFFFFFF, true);
        b.setSingleLine(true);
        b.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(b, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (status.ahead > 0) {
            row.addView(Ui.pill(this, "\u2191 " + status.ahead, 0xFFFFFFFF, 0x33FFFFFF));
        }
        if (status.behind > 0) {
            TextView behind = Ui.pill(this, "\u2193 " + status.behind, 0xFFFFFFFF, 0x40FFFFFF);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.leftMargin = Ui.dp(this, 6);
            row.addView(behind, blp);
        }
        c.addView(row);

        String subText;
        if (!status.hasHead) subText = "还没有提交，写点东西然后提交吧";
        else if (status.upstream.isEmpty()) subText = "没有设置上游分支，首次推送会自动设置";
        else if (status.ahead == 0 && status.behind == 0) subText = "跟踪 " + status.upstream + " · 已同步";
        else subText = "跟踪 " + status.upstream;
        TextView st = Ui.t(this, subText, 12.5f, 0xCCFFFFFF, false);
        st.setPadding(0, Ui.dp(this, 5), 0, 0);
        c.addView(st);

        LinearLayout actions = Ui.row(this);
        TextView pull = Ui.heroBtn(this, "拉取", false);
        TextView push = Ui.heroBtn(this, "推送", status.ahead > 0);
        TextView fetch = Ui.heroBtn(this, "获取", false);
        pull.setOnClickListener(v -> doPull());
        push.setOnClickListener(v -> doPush());
        fetch.setOnClickListener(v -> doFetch());
        LinearLayout.LayoutParams a1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1f);
        a1.rightMargin = Ui.dp(this, 6);
        LinearLayout.LayoutParams a2 = new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1f);
        a2.rightMargin = Ui.dp(this, 6);
        actions.addView(pull, a1);
        actions.addView(push, a2);
        actions.addView(fetch, new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1f));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = Ui.dp(this, 14);
        c.addView(actions, alp);
        branchBox.addView(c);
    }

    private void renderChanges() {
        changesBox.removeAllViews();
        if (status == null) return;
        changesHeader.setText("更改 · " + status.files.size());
        unstageAllBtn.setVisibility(status.stagedCount > 0 ? View.VISIBLE : View.GONE);
        if (status.files.isEmpty()) {
            LinearLayout c = card();
            LinearLayout r = Ui.row(this);
            TextView icon = tx("\u2713", 18, Ui.SUCCESS, true);
            icon.setGravity(Gravity.CENTER);
            icon.setBackground(Ui.round(this, 0xFFE9F7EF, 18));
            icon.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
            r.addView(icon);
            LinearLayout texts = Ui.col(this);
            texts.addView(tx("工作区干净", 14.5f, Ui.TEXT, true));
            texts.addView(sub("没有未提交的更改。"));
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tlp.leftMargin = Ui.dp(this, 10);
            r.addView(texts, tlp);
            c.addView(r);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 10);
            changesBox.addView(c, lp);
            return;
        }
        List<GitService.FileItem> conflict = new ArrayList<>();
        List<GitService.FileItem> staged = new ArrayList<>();
        List<GitService.FileItem> unstaged = new ArrayList<>();
        List<GitService.FileItem> untracked = new ArrayList<>();
        for (GitService.FileItem f : status.files) {
            if (f.conflicted) conflict.add(f);
            else if (f.untracked) untracked.add(f);
            else {
                if (f.staged()) staged.add(f);
                if (f.unstaged()) unstaged.add(f);
            }
        }
        if (!conflict.isEmpty()) {
            LinearLayout warn = Ui.card(this);
            warn.setBackground(Ui.round(this, 0xFFFFF4E5, 16));
            warn.addView(tx("有 " + conflict.size() + " 个冲突文件", 14.5f, Ui.WARN, true));
            TextView ws = sub("点文件看差异；长按可以选择“编辑解决冲突”，或整文件采用我的/对方版本。");
            ws.setPadding(0, Ui.dp(this, 5), 0, 0);
            warn.addView(ws);
            LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            wlp.topMargin = Ui.dp(this, 10);
            changesBox.addView(warn, wlp);
        }
        addGroup("冲突", conflict, 3);
        addGroup("已暂存", staged, 0);
        addGroup("未暂存", unstaged, 1);
        addGroup("未跟踪", untracked, 2);
    }

    private void addGroup(String title, List<GitService.FileItem> files, int mode) {
        if (files.isEmpty()) return;
        LinearLayout head = Ui.row(this);
        head.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 6));
        head.addView(label(title));
        TextView count = Ui.pill(this, String.valueOf(files.size()), Ui.MUTED, Ui.FIELD);
        LinearLayout.LayoutParams cntLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cntLp.leftMargin = Ui.dp(this, 6);
        head.addView(count, cntLp);
        changesBox.addView(head);

        LinearLayout c = card();
        c.setPadding(0, 0, 0, 0);
        for (int i = 0; i < files.size(); i++) {
            final GitService.FileItem f = files.get(i);
            final int m = mode;
            LinearLayout row = Ui.row(this);
            row.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
            row.setBackground(Ui.ripple(this, 0x00000000, 0));

            char code = mode == 0 ? f.x : mode == 1 ? f.y : mode == 2 ? '?' : '!';
            TextView badge = tx(String.valueOf(code), 11, badgeColor(code), true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(Ui.round(this, badgeBg(code), 8));
            badge.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));
            row.addView(badge);

            LinearLayout texts = Ui.col(this);
            TextView p = tx(f.path, 13.5f, Ui.TEXT, false);
            p.setSingleLine(true);
            p.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            texts.addView(p);
            if (f.orig != null) {
                TextView o = sub("← " + f.orig);
                o.setSingleLine(true);
                o.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                texts.addView(o);
            }
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tlp.leftMargin = Ui.dp(this, 10);
            row.addView(texts, tlp);

            String action = mode == 0 ? "取消" : (mode == 3 ? "标记解决" : "暂存");
            TextView act = Ui.t(this, action, 11.5f, mode == 0 ? Ui.MUTED : Ui.PRIMARY, true);
            act.setPadding(Ui.dp(this, 10), Ui.dp(this, 5), Ui.dp(this, 10), Ui.dp(this, 5));
            act.setBackground(Ui.round(this, mode == 0 ? Ui.FIELD : Ui.PRIMARY_SOFT, 10));
            act.setOnClickListener(v -> {
                if (m == 0) unstage(f); else stage(f);
            });
            row.addView(act);

            row.setOnClickListener(v -> openDiff(f, m == 0));
            row.setOnLongClickListener(v -> {
                showFileMenu(f, m);
                return true;
            });
            c.addView(row);
            if (i < files.size() - 1) {
                View div = Ui.divider(this);
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 0.7f));
                dlp.leftMargin = Ui.dp(this, 48);
                c.addView(div, dlp);
            }
        }
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 2);
        changesBox.addView(c, clp);
    }

    private int badgeColor(char c) {
        switch (c) {
            case 'A': return 0xFF15803D;
            case 'M': return 0xFFB45309;
            case 'D': return Ui.DANGER;
            case 'R': return 0xFF1D4ED8;
            case '?': return Ui.MUTED;
            default: return Ui.DANGER;
        }
    }

    private int badgeBg(char c) {
        switch (c) {
            case 'A': return 0xFFE7F6EC;
            case 'M': return 0xFFFFF4E5;
            case 'D': return 0xFFFDECEA;
            case 'R': return 0xFFE8EEFF;
            case '?': return Ui.FIELD;
            default: return 0xFFFDECEA;
        }
    }

    private void showFileMenu(GitService.FileItem f, int mode) {
        List<String> items = new ArrayList<>();
        boolean conflicted = mode == 3;
        if (canEdit(f)) items.add(conflicted ? "编辑解决冲突" : "编辑文件");
        items.add("查看差异");
        if (!conflicted && !f.untracked) items.add("文件历史");
        if (mode == 1) items.add("丢弃工作区更改");
        if (mode == 2) items.add("删除这个未跟踪文件");
        if (conflicted) {
            items.add("使用我的版本");
            items.add("使用对方版本");
            items.add("标记为已解决");
        }
        if (!conflicted) items.add("加入 .gitignore");
        items.add("复制路径");
        new AlertDialog.Builder(this)
                .setTitle(f.path)
                .setItems(items.toArray(new String[0]), (d, w) -> {
                    String s = items.get(w);
                    if (s.equals("查看差异")) openDiff(f, mode == 0);
                    else if (s.equals("编辑解决冲突")) openEditor(f, true);
                    else if (s.equals("编辑文件")) openEditor(f, false);
                    else if (s.equals("文件历史")) openFileHistory(f);
                    else if (s.equals("使用我的版本")) confirmResolve(f, true);
                    else if (s.equals("使用对方版本")) confirmResolve(f, false);
                    else if (s.equals("标记为已解决")) stage(f);
                    else if (s.equals("加入 .gitignore")) {
                        Intent i = new Intent(this, GitignoreActivity.class);
                        i.putExtra("repo", repo);
                        i.putExtra("addPath", f.path);
                        startActivity(i);
                    }
                    else if (s.equals("复制路径")) Ui.copy(this, f.path);
                    else if (s.equals("丢弃工作区更改")) confirmDiscard(f);
                    else if (s.equals("删除这个未跟踪文件")) confirmDelete(f);
                })
                .show();
    }

    private boolean canEdit(GitService.FileItem f) {
        if (f.conflicted || f.untracked) return true;
        return f.x != 'D' && f.y != 'D';
    }

    private void openEditor(GitService.FileItem f, boolean stageAfter) {
        Intent i = new Intent(this, EditActivity.class);
        i.putExtra("repo", repo);
        i.putExtra("path", f.path);
        i.putExtra("stageAfter", stageAfter);
        startActivity(i);
    }

    private void openFileHistory(GitService.FileItem f) {
        Intent i = new Intent(this, FileHistoryActivity.class);
        i.putExtra("repo", repo);
        i.putExtra("path", f.path);
        startActivity(i);
    }

    private void confirmResolve(GitService.FileItem f, boolean ours) {
        new AlertDialog.Builder(this)
                .setTitle(ours ? "使用我的版本？" : "使用对方版本？")
                .setMessage("会整文件采用该版本并标记为已解决：\n" + f.path)
                .setPositiveButton("使用", (d, w) -> doAction("正在处理…", () -> {
                    GitService.resolveWith(this, repo, f.path, ours);
                    return null;
                }, "已解决"))
                .setNegativeButton("取消", null)
                .show();
    }

    private void confirmDiscard(GitService.FileItem f) {
        new AlertDialog.Builder(this)
                .setTitle("丢弃更改？")
                .setMessage(f.path + "\n\n未暂存的内容会被还原，无法撤销。")
                .setPositiveButton("丢弃", (d, w) -> doAction("正在还原…", () -> {
                    GitService.discard(this, repo, paths(f));
                    return null;
                }, "已还原"))
                .setNegativeButton("取消", null)
                .show();
    }

    private void confirmDelete(GitService.FileItem f) {
        new AlertDialog.Builder(this)
                .setTitle("删除未跟踪文件？")
                .setMessage(f.path + "\n\n文件会从磁盘删除，无法撤销。")
                .setPositiveButton("删除", (d, w) -> doAction("正在删除…", () -> {
                    GitService.cleanUntracked(this, repo, Collections.singletonList(f.path));
                    return null;
                }, "已删除"))
                .setNegativeButton("取消", null)
                .show();
    }

    private void openDiff(GitService.FileItem f, boolean staged) {
        Intent i = new Intent(this, DiffActivity.class);
        i.putExtra("repo", repo);
        i.putExtra("path", f.path);
        i.putExtra("staged", staged);
        i.putExtra("untracked", f.untracked);
        startActivity(i);
    }

    private void stage(GitService.FileItem f) {
        doAction("正在暂存…", () -> {
            GitService.stage(this, repo, paths(f));
            return null;
        }, "已暂存");
    }

    private void unstage(GitService.FileItem f) {
        doAction("正在取消暂存…", () -> {
            GitService.unstage(this, repo, paths(f));
            return null;
        }, "已取消暂存");
    }

    private List<String> paths(GitService.FileItem f) {
        List<String> l = new ArrayList<>();
        l.add(f.path);
        if (f.orig != null) l.add(f.orig);
        return l;
    }

    private void unstageAll() {
        if (status == null) { Ui.toast(this, "正在读取仓库，请稍候"); return; }
        List<String> ps = new ArrayList<>();
        for (GitService.FileItem f : status.files) {
            if (f.staged()) ps.addAll(paths(f));
        }
        if (ps.isEmpty()) { Ui.toast(this, "没有已暂存的更改"); return; }
        doAction("正在取消暂存…", () -> {
            GitService.unstage(this, repo, ps);
            return null;
        }, "已全部取消暂存");
    }

    private void stageAll() {
        if (status == null) { Ui.toast(this, "正在读取仓库，请稍候"); return; }
        if (status.files.isEmpty()) { Ui.toast(this, "没有可以暂存的更改"); return; }
        List<String> ps = new ArrayList<>();
        for (GitService.FileItem f : status.files) {
            if (f.conflicted) continue;
            ps.add(f.path);
        }
        if (ps.isEmpty()) { Ui.toast(this, "冲突文件需要手动标记"); return; }
        doAction("正在暂存…", () -> {
            GitService.stage(this, repo, ps);
            return null;
        }, "已全部暂存");
    }

    private void commit(final boolean push) {
        if (status == null) { Ui.toast(this, "正在读取仓库，请稍候"); return; }
        final String msg = msgInput.getText().toString().trim();
        final boolean amend = amendBox.isChecked();
        if (msg.isEmpty() && !amend) {
            msgInput.requestFocus();
            Ui.toast(this, "请填写提交信息");
            return;
        }
        setBusy(push ? "正在提交并推送…" : "正在提交…");
        Bg.run(() -> {
            GitService.commit(this, repo, msg, amend);
            if (push) {
                try {
                    GitService.push(this, repo);
                } catch (GitService.GitError pe) {
                    return pe.getMessage();
                }
            }
            return null;
        }, (pushError, e) -> {
            clearBusy();
            if (isFinishing()) return;
            if (e != null) {
                if (isDubious(e)) { showTrustDialog(); return; }
                String m = Bg.msg(e);
                if (m.contains("Please tell me who you are") || m.contains("empty ident name") || m.contains("user.email")) {
                    m += "\n\n提示：到“设置 → Git 身份”填写名字和邮箱后再提交。";
                }
                Ui.error(this, "提交失败", m);
                return;
            }
            msgInput.setText("");
            amendBox.setChecked(false);
            historyLoaded = false;
            branchesLoaded = false;
            remotesLoaded = false;
            status = null;
            loadStatus(true);
            if (pushError != null) {
                Ui.error(this, "已提交，但推送失败", pushError);
            } else {
                Ui.toast(this, push ? "已提交并推送" : "提交完成");
            }
        });
    }

    private void doPull() {
        doAction("正在拉取…", () -> {
            GitService.pull(this, repo);
            return null;
        }, "拉取完成");
    }

    private void doPush() {
        doAction("正在推送…", () -> {
            GitService.push(this, repo);
            return null;
        }, "推送完成");
    }

    private void doFetch() {
        doAction("正在获取…", () -> {
            GitService.fetchAll(this, repo);
            return null;
        }, "获取完成");
    }

    private void doAction(String busyText, Bg.Task<Void> task, String okMsg) {
        setBusy(busyText);
        Bg.run(task, (v, e) -> {
            clearBusy();
            if (isFinishing()) return;
            if (e != null) {
                if (isDubious(e)) showTrustDialog();
                else Ui.error(this, "操作失败", Bg.msg(e));
                return;
            }
            Ui.toast(this, okMsg);
            historyLoaded = false;
            branchesLoaded = false;
            remotesLoaded = false;
            status = null;
            loadStatus(true);
        });
    }

    // ---------------- 历史 ----------------

    private View buildHistoryView() {
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), 0);
        LinearLayout head = Ui.row(this);
        head.addView(label("提交历史"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        historyCount = tx("", 11, Ui.MUTED, false);
        head.addView(historyCount);
        TextView refresh = Ui.miniBtn(this, "刷新", Ui.PRIMARY);
        refresh.setOnClickListener(v -> loadHistory(true));
        head.addView(refresh);
        page.addView(head);

        LinearLayout searchRow = Ui.row(this);
        historySearch = Ui.input(this, "搜索提交信息 / 作者 / 哈希");
        historySearch.setTextSize(13);
        historySearch.setSingleLine(true);
        searchRow.addView(historySearch, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView clear = Ui.miniBtn(this, "清除", Ui.MUTED);
        clear.setOnClickListener(v -> {
            historySearch.setText("");
            historySearch.clearFocus();
            Ui.dismissKeyboard(RepoActivity.this);
        });
        searchRow.addView(clear);
        LinearLayout.LayoutParams srp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        srp.topMargin = Ui.dp(this, 6);
        page.addView(searchRow, srp);
        historySearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { applyHistoryFilter(); }
        });

        FrameLayout wrap = new FrameLayout(this);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        wlp.topMargin = Ui.dp(this, 8);
        page.addView(wrap, wlp);
        LinearLayout c = card();
        c.setPadding(0, 0, 0, 0);
        wrap.addView(c, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ListView lv = new ListView(this);
        lv.setDivider(null);
        lv.setDividerHeight(0);
        lv.setSelector(new ColorDrawable(Color.TRANSPARENT));
        lv.setBackgroundColor(Ui.SURFACE);
        historyAdapter = new HistoryAdapter();
        lv.setAdapter(historyAdapter);
        lv.setOnItemClickListener((parent, view, pos, id) -> {
            GitService.CommitItem it = history.get(pos);
            Intent i = new Intent(this, CommitActivity.class);
            i.putExtra("repo", repo);
            i.putExtra("hash", it.hash);
            startActivity(i);
        });
        c.addView(lv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        historyEmpty = sub("正在读取…");
        historyEmpty.setGravity(Gravity.CENTER);
        wrap.addView(historyEmpty, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return page;
    }

    private void loadHistory(boolean force) {
        if (!force && historyLoaded) return;
        Bg.run(() -> GitService.log(this, repo, 200), (list, e) -> {
            if (isFinishing()) return;
            if (e != null) {
                historyEmpty.setText("读取失败");
                historyEmpty.setVisibility(View.VISIBLE);
                Ui.error(this, "读取历史失败", Bg.msg(e));
                return;
            }
            historyAll = list;
            historyLoaded = true;
            applyHistoryFilter();
        });
    }

    private void applyHistoryFilter() {
        if (historyAdapter == null) return;
        String q = historySearch == null ? "" : historySearch.getText().toString().trim().toLowerCase();
        List<GitService.CommitItem> filtered = new ArrayList<>();
        for (GitService.CommitItem it : historyAll) {
            if (q.isEmpty()
                    || safe(it.subject).contains(q)
                    || safe(it.author).contains(q)
                    || safe(it.hash).contains(q)
                    || safe(it.shortHash).contains(q)
                    || safe(it.refs).contains(q)) {
                filtered.add(it);
            }
        }
        history = filtered;
        historyAdapter.notifyDataSetChanged();
        if (historyCount != null) {
            historyCount.setText(historyAll.isEmpty() ? ""
                    : (q.isEmpty() ? historyAll.size() + " 条" : filtered.size() + " / " + historyAll.size()));
        }
        if (historyEmpty != null) {
            historyEmpty.setText(historyAll.isEmpty() ? "还没有提交" : "没有匹配的提交");
            historyEmpty.setVisibility(historyLoaded && filtered.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }

    private static String safe(String s) {
        return s == null ? "" : s.toLowerCase();
    }

    private class HistoryAdapter extends BaseAdapter {
        @Override public int getCount() { return history.size(); }
        @Override public Object getItem(int i) { return history.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int i, View convert, ViewGroup parent) {
            GitService.CommitItem it = history.get(i);
            LinearLayout line = Ui.row(RepoActivity.this);
            line.setBackground(Ui.ripple(RepoActivity.this, 0x00000000, 0));
            View node = Ui.graphNode(RepoActivity.this, i > 0, i < getCount() - 1);
            line.addView(node, new LinearLayout.LayoutParams(Ui.dp(RepoActivity.this, 26), Ui.dp(RepoActivity.this, 88)));
            LinearLayout row = Ui.col(RepoActivity.this);
            row.setPadding(Ui.dp(RepoActivity.this, 2), Ui.dp(RepoActivity.this, 10),
                    Ui.dp(RepoActivity.this, 14), Ui.dp(RepoActivity.this, 10));
            TextView s = tx(it.subject, 14.5f, Ui.TEXT, true);
            s.setMaxLines(2);
            s.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(s);
            if (it.refs != null && !it.refs.isEmpty()) {
                String refs = it.refs.replace(", ", "  ·  ");
                TextView r = tx(refs, 11, Ui.PRIMARY, false);
                r.setSingleLine(true);
                r.setEllipsize(TextUtils.TruncateAt.END);
                r.setPadding(0, Ui.dp(RepoActivity.this, 3), 0, 0);
                row.addView(r);
            }
            TextView meta = sub(it.author + "  ·  " + it.date + "  ·  " + it.shortHash);
            meta.setPadding(0, Ui.dp(RepoActivity.this, 4), 0, 0);
            row.addView(meta);
            line.addView(row, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            return line;
        }
    }

    // ---------------- 分支 ----------------

    private View buildBranchesView() {
        ScrollView scroll = Ui.scroll(this);
        LinearLayout c = Ui.col(this);
        c.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 30));
        scroll.addView(c, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout head = Ui.row(this);
        head.addView(label("分支"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView add = Ui.miniBtn(this, "新建分支", Ui.PRIMARY);
        add.setOnClickListener(v -> newBranchDialog());
        head.addView(add);
        c.addView(head);
        branchesBox = Ui.col(this);
        c.addView(branchesBox);
        return scroll;
    }

    private LinearLayout branchesBox;

    private void loadBranches() {
        Bg.run(() -> GitService.branches(this, repo), (list, e) -> {
            if (isFinishing()) return;
            if (e != null) { Ui.error(this, "读取分支失败", Bg.msg(e)); return; }
            branchesLoaded = true;
            renderBranches(list);
        });
    }

    private void renderBranches(List<GitService.BranchItem> list) {
        branchesBox.removeAllViews();
        List<GitService.BranchItem> locals = new ArrayList<>();
        List<GitService.BranchItem> remotes = new ArrayList<>();
        for (GitService.BranchItem b : list) {
            if (b.remote) remotes.add(b); else locals.add(b);
        }
        branchesBox.addView(sectionTitle("本地"));
        LinearLayout c1 = card();
        c1.setPadding(0, 0, 0, 0);
        for (int i = 0; i < locals.size(); i++) {
            final GitService.BranchItem b = locals.get(i);
            LinearLayout row = Ui.row(this);
            row.setPadding(Ui.dp(this, 14), Ui.dp(this, 11), Ui.dp(this, 12), Ui.dp(this, 11));
            row.setBackground(Ui.ripple(this, 0x00000000, 0));
            LinearLayout texts = Ui.col(this);
            texts.addView(tx(b.name, 14.5f, Ui.TEXT, b.current));
            if (b.upstream != null && !b.upstream.isEmpty()) texts.addView(sub("跟踪 " + b.upstream));
            row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (b.current) row.addView(Ui.pill(this, "当前", 0xFF15803D, 0xFFE7F6EC));
            row.setOnClickListener(v -> branchMenu(b));
            c1.addView(row);
            if (i < locals.size() - 1) c1.addView(dividerInset(14));
        }
        branchesBox.addView(c1);

        if (!remotes.isEmpty()) {
            branchesBox.addView(sectionTitle("远程"));
            LinearLayout c2 = card();
            c2.setPadding(0, 0, 0, 0);
            for (int i = 0; i < remotes.size(); i++) {
                final GitService.BranchItem b = remotes.get(i);
                LinearLayout row = Ui.row(this);
                row.setPadding(Ui.dp(this, 14), Ui.dp(this, 11), Ui.dp(this, 12), Ui.dp(this, 11));
                row.setBackground(Ui.ripple(this, 0x00000000, 0));
                row.addView(tx(b.name, 14, Ui.MUTED, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.setOnClickListener(v -> remoteBranchMenu(b));
                c2.addView(row);
                if (i < remotes.size() - 1) c2.addView(dividerInset(14));
            }
            branchesBox.addView(c2);
        }
    }

    private View sectionTitle(String s) {
        TextView v = label(s);
        v.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 6));
        return v;
    }

    private View dividerInset(int left) {
        View div = Ui.divider(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 0.7f));
        lp.leftMargin = Ui.dp(this, left);
        div.setLayoutParams(lp);
        return div;
    }

    private void branchMenu(GitService.BranchItem b) {
        List<String> items = new ArrayList<>();
        if (!b.current) items.add("切换到此分支");
        if (!b.current) items.add("合并到当前分支");
        items.add("复制分支名");
        if (!b.current) items.add("删除分支");
        new AlertDialog.Builder(this)
                .setTitle(b.name)
                .setItems(items.toArray(new String[0]), (d, w) -> {
                    String s = items.get(w);
                    if (s.equals("切换到此分支")) {
                        doBranchesAction("正在切换…", () -> { GitService.switchBranch(this, repo, b.name); return null; }, "已切换");
                    } else if (s.equals("合并到当前分支")) {
                        doBranchesAction("正在合并…", () -> { GitService.merge(this, repo, b.name); return null; }, "合并完成");
                    } else if (s.equals("复制分支名")) {
                        Ui.copy(this, b.name);
                    } else if (s.equals("删除分支")) {
                        new AlertDialog.Builder(this)
                                .setMessage("删除分支 " + b.name + "？")
                                .setPositiveButton("删除", (dd, ww) -> doBranchesAction("正在删除…", () -> {
                                    GitService.deleteBranch(this, repo, b.name, false);
                                    return null;
                                }, "已删除"))
                                .setNegativeButton("取消", null)
                                .show();
                    }
                })
                .show();
    }

    private void remoteBranchMenu(GitService.BranchItem b) {
        String shortName = b.name;
        int i = shortName.indexOf('/');
        if (i >= 0) shortName = shortName.substring(i + 1);
        final String local = shortName;
        new AlertDialog.Builder(this)
                .setTitle(b.name)
                .setItems(new String[]{"创建本地分支并切换", "复制分支名"}, (d, w) -> {
                    if (w == 0) {
                        doBranchesAction("正在创建…", () -> {
                            GitService.createTrackingBranch(this, repo, local, b.name);
                            return null;
                        }, "已切换到 " + local);
                    } else {
                        Ui.copy(this, b.name);
                    }
                })
                .show();
    }

    private void newBranchDialog() {
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        EditText e = Ui.input(this, "分支名");
        box.addView(e);
        new AlertDialog.Builder(this)
                .setTitle("从当前分支新建")
                .setView(box)
                .setPositiveButton("创建", (d, w) -> {
                    String name = e.getText().toString().trim();
                    if (name.isEmpty()) { Ui.toast(this, "请填写分支名"); return; }
                    doBranchesAction("正在创建…", () -> {
                        GitService.createBranch(this, repo, name);
                        return null;
                    }, "已创建");
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void doBranchesAction(String busyText, Bg.Task<Void> task, String okMsg) {
        setBusy(busyText);
        Bg.run(task, (v, e) -> {
            clearBusy();
            if (isFinishing()) return;
            if (e != null) {
                if (isDubious(e)) showTrustDialog();
                else Ui.error(this, "操作失败", Bg.msg(e));
                return;
            }
            Ui.toast(this, okMsg);
            status = null;
            historyLoaded = false;
            branchesLoaded = false;
            if (tab == 2) loadBranches();
            else if (tab == 0) loadStatus(true);
        });
    }

    // ---------------- 远程 ----------------

    private View buildRemotesView() {
        ScrollView scroll = Ui.scroll(this);
        LinearLayout c = Ui.col(this);
        c.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 30));
        scroll.addView(c, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout head = Ui.row(this);
        head.addView(label("远程仓库"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView add = Ui.miniBtn(this, "添加远程", Ui.PRIMARY);
        add.setOnClickListener(v -> remoteDialog(null));
        head.addView(add);
        c.addView(head);

        remotesBox = Ui.col(this);
        c.addView(remotesBox);

        LinearLayout ghCard = Ui.card(this);
        ghCard.setClickable(true);
        ghCard.setOnClickListener(v -> startActivity(new Intent(this, GitHubActivity.class)));
        LinearLayout gr = Ui.row(this);
        gr.addView(Ui.t(this, "GitHub", 15, Ui.TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        gr.addView(Ui.miniBtn(this, "账号与克隆", Ui.PRIMARY));
        ghCard.addView(gr);
        TextView gs = sub(Prefs.ghToken(this).isEmpty()
                ? "还没有登录。登录后私有仓库的推送/拉取会自动使用保存的凭据。"
                : "已登录 @" + Prefs.ghLogin(this));
        gs.setPadding(0, Ui.dp(this, 6), 0, 0);
        ghCard.addView(gs);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        glp.topMargin = Ui.dp(this, 18);
        c.addView(ghCard, glp);

        LinearLayout giteeCard = Ui.card(this);
        giteeCard.setClickable(true);
        giteeCard.setOnClickListener(v -> startActivity(new Intent(this, GiteeActivity.class)));
        LinearLayout gtr = Ui.row(this);
        gtr.addView(Ui.t(this, "Gitee", 15, Ui.TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        gtr.addView(Ui.miniBtn(this, "账号与克隆", Ui.PRIMARY));
        giteeCard.addView(gtr);
        TextView gts = sub(Prefs.giteeToken(this).isEmpty()
                ? "还没有登录。Gitee 在国内访问更稳定，支持私有仓库。"
                : "已登录 @" + Prefs.giteeLogin(this));
        gts.setPadding(0, Ui.dp(this, 6), 0, 0);
        giteeCard.addView(gts);
        LinearLayout.LayoutParams gtlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gtlp.topMargin = Ui.dp(this, 10);
        c.addView(giteeCard, gtlp);

        LinearLayout collabCard = Ui.card(this);
        collabCard.setClickable(true);
        collabCard.setOnClickListener(v -> {
            Intent i = new Intent(this, CollaborateActivity.class);
            i.putExtra("repo", repo);
            startActivity(i);
        });
        collabCard.addView(tx("协作与 Fork", 14.5f, Ui.TEXT, true));
        TextView cs = sub("查看上游、同步 Fork、添加合作者");
        cs.setPadding(0, Ui.dp(this, 5), 0, 0);
        collabCard.addView(cs);
        LinearLayout.LayoutParams cclp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cclp.topMargin = Ui.dp(this, 10);
        c.addView(collabCard, cclp);

        TextView fetch = Ui.btn(this, "获取全部远程更新", false);
        fetch.setOnClickListener(v -> doNotifyFetch());
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        flp.topMargin = Ui.dp(this, 12);
        c.addView(fetch, flp);
        return scroll;
    }

    private LinearLayout remotesBox;

    private void loadRemotes() {
        Bg.run(() -> GitService.remotes(this, repo), (list, e) -> {
            if (isFinishing()) return;
            if (e != null) { Ui.error(this, "读取远程失败", Bg.msg(e)); return; }
            remotesLoaded = true;
            renderRemotes(list);
        });
    }

    private void renderRemotes(List<GitService.RemoteItem> list) {
        remotesBox.removeAllViews();
        if (list.isEmpty()) {
            LinearLayout c = card();
            c.addView(tx("还没有远程仓库", 14.5f, Ui.TEXT, true));
            c.addView(sub("克隆的仓库会自动带 origin；也可以手动添加。"));
            remotesBox.addView(c);
            return;
        }
        LinearLayout c = card();
        c.setPadding(0, 0, 0, 0);
        for (int i = 0; i < list.size(); i++) {
            final GitService.RemoteItem r = list.get(i);
            LinearLayout row = Ui.col(this);
            row.setPadding(Ui.dp(this, 14), Ui.dp(this, 11), Ui.dp(this, 12), Ui.dp(this, 11));
            row.setBackground(Ui.ripple(this, 0x00000000, 0));
            row.addView(tx(r.name, 14.5f, Ui.TEXT, true));
            TextView u = sub(r.url);
            u.setSingleLine(true);
            u.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            u.setPadding(0, Ui.dp(this, 2), 0, 0);
            row.addView(u);
            row.setOnClickListener(v -> remoteDialog(r));
            c.addView(row);
            if (i < list.size() - 1) c.addView(dividerInset(14));
        }
        remotesBox.addView(c);
    }

    private void remoteDialog(GitService.RemoteItem existing) {
        Ui.Sheet s = Ui.sheet(this, existing == null ? "添加远程" : existing.name);
        EditText name = Ui.input(this, "名称，例如 origin");
        name.setText(existing == null ? "origin" : existing.name);
        if (existing != null) name.setEnabled(false);
        EditText url = Ui.input(this, "https://github.com/user/repo.git");
        if (existing != null) url.setText(existing.url);
        s.body.addView(Ui.label(this, "名称"));
        s.body.addView(name);
        TextView l = Ui.label(this, "地址");
        l.setPadding(0, Ui.dp(this, 10), 0, 0);
        s.body.addView(l);
        s.body.addView(url);

        LinearLayout btns = Ui.row(this);
        TextView cancel = Ui.btn(this, "取消", false);
        TextView ok = Ui.btn(this, existing == null ? "添加" : "保存", true);
        cancel.setOnClickListener(v -> s.dismiss());
        ok.setOnClickListener(v -> {
            String n = name.getText().toString().trim();
            String u = url.getText().toString().trim();
            if (n.isEmpty() || u.isEmpty()) { Ui.toast(this, "请填写名称和地址"); return; }
            s.dismiss();
            setBusy("正在保存…");
            Bg.run(() -> {
                if (existing == null) GitService.addRemote(this, repo, n, u);
                else GitService.setRemoteUrl(this, repo, n, u);
                return null;
            }, (v2, e) -> {
                clearBusy();
                if (e != null) { Ui.error(this, "保存失败", Bg.msg(e)); return; }
                remotesLoaded = false;
                loadRemotes();
                Ui.toast(this, "已保存");
            });
        });
        LinearLayout.LayoutParams lc = new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f);
        lc.rightMargin = Ui.dp(this, 8);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(this, 14);
        btns.addView(cancel, lc);
        btns.addView(ok, new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f));
        s.body.addView(btns, blp);

        if (existing != null) {
            TextView del = Ui.miniBtn(this, "删除这个远程", Ui.DANGER);
            del.setOnClickListener(v -> {
                s.dismiss();
                new AlertDialog.Builder(this)
                        .setMessage("删除远程 " + existing.name + "？")
                        .setPositiveButton("删除", (d, w) -> {
                            setBusy("正在删除…");
                            Bg.run(() -> {
                                GitService.removeRemote(this, repo, existing.name);
                                return null;
                            }, (v2, e) -> {
                                clearBusy();
                                if (e != null) { Ui.error(this, "删除失败", Bg.msg(e)); return; }
                                remotesLoaded = false;
                                loadRemotes();
                            });
                        })
                        .setNegativeButton("取消", null)
                        .show();
            });
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.topMargin = Ui.dp(this, 12);
            s.body.addView(del, llp);
        }
        s.show();
    }

    private void doNotifyFetch() {
        if (tab != 0) { tab = 0; switchTab(0); }
        doFetch();
    }

    // ---------------- 生命周期 ----------------

    @Override
    protected void onResume() {
        super.onResume();
        if (resumedOnce && tab == 0 && !statusLoading) {
            loadStatus(true);
        } else if (resumedOnce && tab == 3 && remotesView != null) {
            remotesView = null;
            switchTab(3);
        }
        resumedOnce = true;
    }

    private static String nameOf(String path) {
        if (path == null) return "仓库";
        String p = path.trim();
        while (p.endsWith("/") && p.length() > 1) p = p.substring(0, p.length() - 1);
        int i = p.lastIndexOf('/');
        return i >= 0 ? p.substring(i + 1) : p;
    }
}
