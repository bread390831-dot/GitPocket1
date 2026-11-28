package com.gitpocket.app;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 单个文件的提交历史（git log --follow）。 */
public class FileHistoryActivity extends android.app.Activity {
    private String repo, path;
    private List<GitService.CommitItem> items = new ArrayList<>();
    private HistoryAdapter adapter;
    private TextView empty;
    private LinearLayout loading;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        repo = getIntent().getStringExtra("repo");
        path = getIntent().getStringExtra("path");
        if (repo == null || path == null) { finish(); return; }

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topbar(this, "文件历史", true, "刷新", this::load));

        String name = path == null ? "" : path;
        int slash = name.lastIndexOf('/');
        if (slash >= 0) name = name.substring(slash + 1);
        TextView sub = Ui.t(this, path == null ? "" : path, 11.5f, Ui.MUTED, false);
        sub.setSingleLine(true);
        sub.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        sub.setBackgroundColor(Ui.SURFACE);
        sub.setPadding(Ui.dp(this, 14), Ui.dp(this, 5), Ui.dp(this, 14), Ui.dp(this, 7));
        root.addView(sub, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(Ui.divider(this));

        FrameLayout frame = new FrameLayout(this);
        root.addView(frame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 0));
        frame.addView(page, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout card = Ui.card(this);
        card.setPadding(0, 0, 0, 0);
        page.addView(card, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        ListView lv = new ListView(this);
        lv.setDivider(new ColorDrawable(Ui.BORDER));
        lv.setDividerHeight(1);
        lv.setSelector(new ColorDrawable(Color.TRANSPARENT));
        lv.setBackgroundColor(Ui.SURFACE);
        adapter = new HistoryAdapter();
        lv.setAdapter(adapter);
        lv.setOnItemClickListener((parent, view, pos, id) -> {
            GitService.CommitItem it = items.get(pos);
            Intent i = new Intent(this, DiffActivity.class);
            i.putExtra("repo", repo);
            i.putExtra("path", path);
            i.putExtra("hash", it.hash);
            startActivity(i);
        });
        lv.setOnItemLongClickListener((parent, view, pos, id) -> {
            GitService.CommitItem it = items.get(pos);
            Intent i = new Intent(this, CommitActivity.class);
            i.putExtra("repo", repo);
            i.putExtra("hash", it.hash);
            startActivity(i);
            return true;
        });
        card.addView(lv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        empty = Ui.sub(this, "正在读取…");
        empty.setGravity(Gravity.CENTER);
        frame.addView(empty, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        loading = Ui.col(this);
        loading.setGravity(Gravity.CENTER);
        loading.setBackgroundColor(0xF2F4F5F7);
        ProgressBar pb = new ProgressBar(this);
        pb.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
        loading.addView(pb, new LinearLayout.LayoutParams(Ui.dp(this, 28), Ui.dp(this, 28)));
        loading.setVisibility(View.GONE);
        frame.addView(loading, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        load();
    }

    private void load() {
        loading.setVisibility(View.VISIBLE);
        empty.setVisibility(View.GONE);
        Bg.run(() -> GitService.fileLog(this, repo, path, 60), (list, e) -> {
            loading.setVisibility(View.GONE);
            if (isFinishing()) return;
            if (e != null) {
                empty.setText("读取失败");
                empty.setVisibility(View.VISIBLE);
                Ui.error(this, "读取失败", Bg.msg(e));
                return;
            }
            items = list;
            adapter.notifyDataSetChanged();
            if (list.isEmpty()) {
                empty.setText("这个文件还没有提交记录");
                empty.setVisibility(View.VISIBLE);
            } else {
                empty.setVisibility(View.GONE);
            }
        });
    }

    private class HistoryAdapter extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int i, View convert, ViewGroup parent) {
            GitService.CommitItem it = items.get(i);
            LinearLayout row = Ui.col(FileHistoryActivity.this);
            row.setPadding(Ui.dp(FileHistoryActivity.this, 14), Ui.dp(FileHistoryActivity.this, 11),
                    Ui.dp(FileHistoryActivity.this, 14), Ui.dp(FileHistoryActivity.this, 11));
            row.setBackground(Ui.ripple(FileHistoryActivity.this, 0x00000000, 0));
            TextView s = Ui.t(FileHistoryActivity.this, it.subject, 14.5f, Ui.TEXT, true);
            s.setMaxLines(2);
            s.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(s);
            TextView meta = Ui.sub(FileHistoryActivity.this, it.author + "  ·  " + it.date + "  ·  " + it.shortHash);
            meta.setPadding(0, Ui.dp(FileHistoryActivity.this, 4), 0, 0);
            row.addView(meta);
            return row;
        }
    }
}
