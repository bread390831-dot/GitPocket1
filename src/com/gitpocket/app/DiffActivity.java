package com.gitpocket.app;

import android.content.Intent;
import android.os.Bundle;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DiffActivity extends android.app.Activity {
    private static final int REQ_EDIT = 1;
    private static final Pattern HUNK = Pattern.compile("^@@ -(\\d+)(?:,\\d+)? \\+(\\d+)(?:,\\d+)? @@");

    private String repo, path, hash;
    private boolean staged, untracked;
    private String diffText = "";
    private boolean changesOnly;

    private TextView diffView, statsView, toggleView, editView, historyView;
    private LinearLayout errorBox, loading;

    private static class DLine {
        String text;
        int num;
        int bg;
        int fg;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        repo = getIntent().getStringExtra("repo");
        path = getIntent().getStringExtra("path");
        hash = getIntent().getStringExtra("hash");
        staged = getIntent().getBooleanExtra("staged", false);
        untracked = getIntent().getBooleanExtra("untracked", false);
        String title = path == null ? "差异" : path;
        int slash = title.lastIndexOf('/');
        if (slash >= 0) title = title.substring(slash + 1);

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.SURFACE);
        root.addView(Ui.topbar(this, title, true, "复制", () -> {
            if (!diffText.isEmpty()) Ui.copy(this, diffText);
        }));

        LinearLayout bar = Ui.row(this);
        bar.setBackgroundColor(Ui.SURFACE);
        bar.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 8), 0);
        statsView = Ui.t(this, "正在读取…", 11.5f, Ui.MUTED, false);
        statsView.setSingleLine(true);
        statsView.setEllipsize(TextUtils.TruncateAt.END);
        bar.addView(statsView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        toggleView = Ui.miniBtn(this, "只看更改", Ui.PRIMARY);
        toggleView.setOnClickListener(v -> {
            changesOnly = !changesOnly;
            toggleView.setText(changesOnly ? "显示全部" : "只看更改");
            render();
        });
        bar.addView(toggleView);

        if (path != null) {
            historyView = Ui.miniBtn(this, "历史", Ui.PRIMARY);
            historyView.setOnClickListener(v -> {
                Intent i = new Intent(this, FileHistoryActivity.class);
                i.putExtra("repo", repo);
                i.putExtra("path", path);
                startActivity(i);
            });
            bar.addView(historyView);
        }
        if (path != null && hash == null && !staged) {
            editView = Ui.miniBtn(this, "编辑", Ui.PRIMARY);
            editView.setOnClickListener(v -> {
                Intent i = new Intent(this, EditActivity.class);
                i.putExtra("repo", repo);
                i.putExtra("path", path);
                startActivityForResult(i, REQ_EDIT);
            });
            bar.addView(editView);
        }
        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
        root.addView(Ui.divider(this));

        FrameLayout frame = new FrameLayout(this);
        root.addView(frame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        diffView = new TextView(this);
        diffView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f);
        diffView.setTypeface(android.graphics.Typeface.MONOSPACE);
        diffView.setTextColor(Ui.TEXT);
        diffView.setHorizontallyScrolling(true);
        diffView.setTextIsSelectable(true);
        diffView.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 30));
        diffView.setLineSpacing(Ui.dp(this, 1), 1f);

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setBackgroundColor(Ui.SURFACE);
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(false);
        sv.addView(diffView, new ScrollView.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        hsv.addView(sv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        frame.addView(hsv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        errorBox = Ui.col(this);
        errorBox.setPadding(Ui.dp(this, 20), Ui.dp(this, 24), Ui.dp(this, 20), 0);
        errorBox.setVisibility(View.GONE);
        frame.addView(errorBox, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        loading = Ui.col(this);
        loading.setGravity(Gravity.CENTER);
        loading.setBackgroundColor(0xF2FFFFFF);
        ProgressBar pb = new ProgressBar(this);
        pb.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
        loading.addView(pb, new LinearLayout.LayoutParams(Ui.dp(this, 30), Ui.dp(this, 30)));
        TextView lt = Ui.sub(this, "正在读取差异…");
        lt.setPadding(0, Ui.dp(this, 8), 0, 0);
        loading.addView(lt);
        frame.addView(loading, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        load();
    }

    private void load() {
        loading.setVisibility(View.VISIBLE);
        errorBox.setVisibility(View.GONE);
        diffView.setVisibility(View.VISIBLE);
        Bg.run(() -> GitService.diff(DiffActivity.this, repo, path, staged, hash, untracked), (text, e) -> {
            loading.setVisibility(View.GONE);
            if (isFinishing()) return;
            if (e != null) {
                showError(Bg.msg(e));
                return;
            }
            diffText = text == null ? "" : text;
            render();
        });
    }

    private void showError(String msg) {
        diffView.setVisibility(View.GONE);
        errorBox.removeAllViews();
        errorBox.setVisibility(View.VISIBLE);
        LinearLayout c = Ui.card(this);
        c.addView(Ui.t(this, "读取失败", 15, Ui.DANGER, true));
        TextView m = Ui.sub(this, msg);
        m.setPadding(0, Ui.dp(this, 6), 0, 0);
        c.addView(m);
        TextView retry = Ui.btn(this, "重试", true);
        retry.setOnClickListener(v -> load());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 42));
        lp.topMargin = Ui.dp(this, 12);
        c.addView(retry, lp);
        errorBox.addView(c);
        statsView.setText("读取失败");
    }

    private void render() {
        String text = diffText;
        if (text == null) text = "";
        if (text.trim().isEmpty()) {
            statsView.setText("没有差异");
            diffView.setText("没有可显示的差异\n\n内容没有变化，或者文件已被删除。");
            diffView.setTextColor(Ui.MUTED);
            return;
        }
        if (text.contains("Binary files") || text.contains("GIT binary patch")) {
            statsView.setText("二进制文件");
            diffView.setTextColor(Ui.MUTED);
            diffView.setText("二进制文件，无法显示文本差异。\n\n可以在 Termux 中用 git diff --stat 查看统计。");
            return;
        }
        diffView.setTextColor(Ui.TEXT);

        String[] raw = text.split("\n", -1);
        List<DLine> lines = parse(raw);
        int add = 0, del = 0;
        int maxNo = 0;
        for (DLine d : lines) {
            if (d.bg == Ui.DIFF_ADD) add++;
            else if (d.bg == Ui.DIFF_DEL) del++;
            if (d.num > maxNo) maxNo = d.num;
        }
        int width = Math.max(3, String.valueOf(Math.max(1, maxNo)).length());
        boolean truncated = raw.length >= 4000 || text.length() >= 498000;

        StringBuilder stat = new StringBuilder();
        stat.append("+").append(add).append("  −").append(del).append("  ·  ").append(raw.length).append(" 行");
        if (changesOnly) stat.append("  ·  只看更改");
        if (truncated) stat.append("  ·  已截断");
        statsView.setText(stat.toString());

        SpannableStringBuilder sb = new SpannableStringBuilder();
        int shown = 0;
        for (DLine d : lines) {
            if (changesOnly && d.text.startsWith(" ")) continue;
            String gutter = String.format(Locale.US, "%" + width + "s ", d.num == 0 ? "" : String.valueOf(d.num));
            int start = sb.length();
            sb.append(gutter).append(d.text).append('\n');
            int end = sb.length();
            if (d.bg != 0) sb.setSpan(new BackgroundColorSpan(d.bg), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (d.fg != Ui.TEXT) sb.setSpan(new ForegroundColorSpan(d.fg), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new ForegroundColorSpan(Ui.MUTED), start, start + gutter.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            shown++;
        }
        if (truncated) {
            sb.append("\n… 差异较大，只显示前面一部分。完整内容请在 Termux 中查看。\n");
        }
        diffView.setText(sb);
        if (shown == 0) {
            diffView.setText("没有可显示的更改");
            diffView.setTextColor(Ui.MUTED);
        }
    }

    private List<DLine> parse(String[] raw) {
        List<DLine> out = new ArrayList<>();
        int oldNo = 0, newNo = 0;
        boolean inHunk = false;
        for (String line : raw) {
            if (line.endsWith("\r")) line = line.substring(0, line.length() - 1);
            DLine d = new DLine();
            d.text = line;
            d.fg = Ui.TEXT;
            Matcher m = HUNK.matcher(line);
            if (m.find()) {
                oldNo = parseInt(m.group(1));
                newNo = parseInt(m.group(2));
                inHunk = true;
                d.bg = Ui.DIFF_HUNK;
                d.fg = 0xFF3730A3;
                out.add(d);
                continue;
            }
            if (inHunk) {
                if (line.startsWith("+")) {
                    d.num = newNo++;
                    d.bg = Ui.DIFF_ADD;
                    d.fg = 0xFF14532D;
                } else if (line.startsWith("-")) {
                    d.num = oldNo++;
                    d.bg = Ui.DIFF_DEL;
                    d.fg = 0xFF7F1D1D;
                } else if (line.startsWith(" ")) {
                    d.num = newNo;
                    oldNo++;
                    newNo++;
                } else if (line.startsWith("\\")) {
                    d.fg = Ui.MUTED;
                } else {
                    d.fg = Ui.MUTED;
                    inHunk = false;
                }
            } else {
                d.fg = Ui.MUTED;
            }
            out.add(d);
        }
        return out;
    }

    private static int parseInt(String s) {
        try { return Integer.parseInt(s); } catch (Exception e) { return 0; }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_EDIT && res == RESULT_OK) load();
    }
}
