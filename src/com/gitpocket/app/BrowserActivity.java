package com.gitpocket.app;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 通过 Termux 列目录，用来选择仓库或父目录。 */
public class BrowserActivity extends android.app.Activity {
    private String mode = "repo";
    private String currentDir;
    private GitService.DirListing listing;
    private TextView pathView;
    private LinearLayout banner;
    private ListView listView;
    private TextView emptyView;
    private LinearLayout loading;
    private DirAdapter adapter;

    private final TermuxClient tc() { return TermuxClient.get(this); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        mode = getIntent().getStringExtra("mode");
        if (mode == null) mode = "repo";
        String start = getIntent().getStringExtra("path");
        if (start == null || start.trim().isEmpty()) start = TermuxClient.TERMUX_HOME;
        currentDir = start;

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topbar(this, "parent".equals(mode) ? "选择文件夹" : "打开仓库", true, "选择",
                this::selectCurrent));

        FrameLayout frame = new FrameLayout(this);
        root.addView(frame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), 0);
        frame.addView(page, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout pathCard = Ui.card(this);
        pathCard.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        LinearLayout pr = Ui.row(this);
        pr.addView(Ui.label(this, "位置"));
        pathView = Ui.t(this, "", 12.5f, Ui.TEXT, false);
        pathView.setSingleLine(true);
        pathView.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        plp.leftMargin = Ui.dp(this, 10);
        pr.addView(pathView, plp);
        TextView edit = Ui.miniBtn(this, "输入路径", Ui.PRIMARY);
        edit.setOnClickListener(v -> showPathDialog());
        pr.addView(edit);
        pathCard.addView(pr);
        page.addView(pathCard);

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = Ui.row(this);
        chips.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 2));
        addChip(chips, "主目录", TermuxClient.TERMUX_HOME);
        addChip(chips, "手机存储", "/sdcard");
        addChip(chips, "下载", "/sdcard/Download");
        addChip(chips, "上一级", null);
        hs.addView(chips);
        page.addView(hs);

        banner = Ui.col(this);
        page.addView(banner);

        FrameLayout listWrap = new FrameLayout(this);
        LinearLayout.LayoutParams lwp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        lwp.topMargin = Ui.dp(this, 8);
        page.addView(listWrap, lwp);

        LinearLayout listCard = Ui.card(this);
        listCard.setPadding(0, 0, 0, 0);
        listWrap.addView(listCard, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        listView = new ListView(this);
        listView.setDivider(new ColorDrawable(Ui.BORDER));
        listView.setDividerHeight(1);
        listView.setSelector(new ColorDrawable(Color.TRANSPARENT));
        listView.setBackgroundColor(Ui.SURFACE);
        adapter = new DirAdapter();
        listView.setAdapter(adapter);
        listCard.addView(listView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        emptyView = Ui.sub(this, "这个文件夹里没有子文件夹");
        emptyView.setGravity(Gravity.CENTER);
        emptyView.setVisibility(View.GONE);
        listWrap.addView(emptyView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        loading = Ui.col(this);
        loading.setBackgroundColor(0xE6F4F5F7);
        loading.setGravity(Gravity.CENTER);
        ProgressBar pb = new ProgressBar(this);
        pb.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
        loading.addView(pb, new LinearLayout.LayoutParams(Ui.dp(this, 30), Ui.dp(this, 30)));
        TextView lt = Ui.sub(this, "正在读取…");
        lt.setPadding(0, Ui.dp(this, 8), 0, 0);
        loading.addView(lt);
        loading.setVisibility(View.GONE);
        frame.addView(loading, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        load(start);
    }

    private void addChip(LinearLayout parent, String label, String path) {
        TextView v = Ui.pill(this, label, Ui.PRIMARY, Ui.PRIMARY_SOFT);
        v.setPadding(Ui.dp(this, 14), Ui.dp(this, 7), Ui.dp(this, 14), Ui.dp(this, 7));
        v.setOnClickListener(x -> {
            if (path == null) {
                String up = parentOf(currentDir);
                if (up == null) Ui.toast(this, "已经到最外层了");
                else load(up);
            } else {
                load(path);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Ui.dp(this, 8);
        parent.addView(v, lp);
    }

    private void load(String path) {
        if (!tc().ready()) {
            Ui.toast(this, "请先在设置里连接 Termux");
            finish();
            return;
        }
        loading.setVisibility(View.VISIBLE);
        listView.setVisibility(View.INVISIBLE);
        emptyView.setVisibility(View.GONE);
        Bg.run(() -> GitService.listDir(BrowserActivity.this, path), (d, e) -> {
            loading.setVisibility(View.GONE);
            if (isFinishing()) return;
            if (e != null) {
                Ui.error(this, "读取失败", Bg.msg(e));
                listView.setVisibility(View.VISIBLE);
                return;
            }
            listing = d;
            currentDir = d.path;
            pathView.setText(pretty(d.path));
            adapter.notifyDataSetChanged();
            listView.setVisibility(View.VISIBLE);
            emptyView.setVisibility(d.dirs.isEmpty() ? View.VISIBLE : View.GONE);
            updateBanner();
        });
    }

    private void updateBanner() {
        banner.removeAllViews();
        if (listing == null || listing.top.isEmpty()) return;
        LinearLayout card = Ui.card(this);
        card.setBackground(Ui.round(this, 0xFFE7F6EC, 14));
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        LinearLayout row = Ui.row(this);
        TextView t = Ui.t(this, "这是 Git 仓库", 13.5f, 0xFF15803D, true);
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView sel = Ui.miniBtn(this, "选择", 0xFF15803D);
        sel.setOnClickListener(v -> returnRepo(listing.top));
        row.addView(sel);
        card.addView(row);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 10);
        banner.addView(card, lp);
    }

    private void selectCurrent() {
        if ("parent".equals(mode)) {
            returnPath(currentDir);
            return;
        }
        if (listing != null && !listing.top.isEmpty()) {
            returnRepo(listing.top);
        } else {
            Ui.toast(this, "这里不是 Git 仓库，请进入仓库文件夹");
        }
    }

    private void returnRepo(String path) {
        loading.setVisibility(View.VISIBLE);
        Bg.run(() -> GitService.repoRoot(BrowserActivity.this, path), (root, e) -> {
            loading.setVisibility(View.GONE);
            if (isFinishing()) return;
            if (e != null) {
                if (e instanceof GitService.GitError && ((GitService.GitError) e).dubious) {
                    returnPath(path);
                    return;
                }
                Ui.error(this, "不是 Git 仓库", Bg.msg(e));
                return;
            }
            returnPath(root);
        });
    }

    private void returnPath(String path) {
        Intent data = new Intent();
        data.putExtra("path", path);
        setResult(RESULT_OK, data);
        finish();
    }

    private void showPathDialog() {
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        EditText e = Ui.input(this, "/data/data/com.termux/files/home");
        e.setText(currentDir);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        box.addView(e);
        new AlertDialog.Builder(this)
                .setTitle("输入路径")
                .setView(box)
                .setPositiveButton("打开", (d, w) -> load(e.getText().toString().trim()))
                .setNegativeButton("取消", null)
                .show();
    }

    private class DirAdapter extends BaseAdapter {
        private final List<GitService.BranchItem> items = new ArrayList<>();

        @Override
        public int getCount() { return listing == null ? 0 : listing.dirs.size(); }

        @Override
        public Object getItem(int i) { return listing.dirs.get(i); }

        @Override
        public long getItemId(int i) { return i; }

        @Override
        public View getView(int i, View convert, ViewGroup parent) {
            GitService.BranchItem d = listing.dirs.get(i);
            LinearLayout row = Ui.row(BrowserActivity.this);
            row.setPadding(Ui.dp(BrowserActivity.this, 14), Ui.dp(BrowserActivity.this, 11),
                    Ui.dp(BrowserActivity.this, 12), Ui.dp(BrowserActivity.this, 11));
            row.setBackground(Ui.ripple(BrowserActivity.this, 0x00000000, 0));

            TextView icon = Ui.t(BrowserActivity.this, d.name.isEmpty() ? "?" : d.name.substring(0, 1).toUpperCase(),
                    15, d.remote ? Ui.PRIMARY : Ui.MUTED, true);
            icon.setGravity(Gravity.CENTER);
            icon.setBackground(Ui.round(BrowserActivity.this, d.remote ? Ui.PRIMARY_SOFT : Ui.FIELD, 10));
            icon.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(BrowserActivity.this, 36), Ui.dp(BrowserActivity.this, 36)));
            row.addView(icon);

            LinearLayout texts = Ui.col(BrowserActivity.this);
            texts.addView(Ui.t(BrowserActivity.this, d.name, 14.5f, Ui.TEXT, false));
            if (d.remote) {
                TextView b = Ui.pill(BrowserActivity.this, "Git 仓库", 0xFF15803D, 0xFFE7F6EC);
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                blp.topMargin = Ui.dp(BrowserActivity.this, 3);
                texts.addView(b, blp);
            }
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tlp.leftMargin = Ui.dp(BrowserActivity.this, 11);
            row.addView(texts, tlp);
            row.addView(Ui.t(BrowserActivity.this, "\u203A", 19, 0xFFB0B6BF, false));

            row.setOnClickListener(v -> {
                String child = (currentDir.endsWith("/") ? currentDir : currentDir + "/") + d.name;
                if ("repo".equals(mode) && d.remote) {
                    returnRepo(child);
                } else {
                    load(child);
                }
            });
            return row;
        }
    }

    private static String parentOf(String p) {
        if (p == null) return null;
        String s = p;
        while (s.length() > 1 && s.endsWith("/")) s = s.substring(0, s.length() - 1);
        int i = s.lastIndexOf('/');
        if (i <= 0) return null;
        return s.substring(0, i);
    }

    private static String pretty(String p) {
        if (p == null) return "";
        return p.replace(TermuxClient.TERMUX_HOME, "~")
                .replace("/storage/emulated/0", "手机存储")
                .replace("/sdcard", "手机存储");
    }
}
