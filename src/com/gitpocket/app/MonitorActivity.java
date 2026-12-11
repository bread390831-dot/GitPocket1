package com.gitpocket.app;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 监控台：在 App 里直接执行 Termux 的 shell / git 命令，并记录输入输出。 */
public class MonitorActivity extends android.app.Activity {
    private String cwd;
    private String output = "";
    private boolean running;

    private LinearLayout root;
    private TextView topTitle, topSub, outputView, promptView, runBtn;
    private EditText input;
    private ScrollView scroll;
    private int theme;

    private final TermuxClient tc() { return TermuxClient.get(this); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String repo = getIntent().getStringExtra("repo");
        cwd = repo == null || repo.trim().isEmpty() ? TermuxClient.TERMUX_HOME : repo.trim();
        theme = Prefs.consoleTheme(this);
        applySystemBars();

        root = Ui.col(this);
        root.setBackgroundColor(bg());
        setContentView(root);

        buildTop();
        buildOutput();
        buildQuick();
        buildInput();

        String saved = getIntent().getStringExtra("restoreOutput");
        output = saved != null && !saved.isEmpty() ? saved : "GitPocket Monitor 1.0\n"
                + "Termux 真实命令台 · 每一行输入和输出都会记录\n"
                + "工作目录：" + pretty(cwd) + "\n\n";
        refreshOutput();
        if (!tc().ready()) {
            append("! Termux 还没有连接好，请先完成设置。\n");
        }
    }

    private void buildTop() {
        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 12), 0);
        bar.setBackgroundColor(bg());
        bar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 58)));
        TextView back = Ui.t(this, "\u2190", 19, text(), false);
        back.setGravity(Gravity.CENTER);
        back.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
        back.setBackground(Ui.ripple(this, theme == 1 ? 0xFF21262D : Ui.FIELD, 18));
        back.setOnClickListener(v -> finish());
        bar.addView(back);

        LinearLayout texts = Ui.col(this);
        topTitle = Ui.t(this, "监控台", 17, text(), true);
        topSub = Ui.t(this, pretty(cwd), 10.5f, muted(), false);
        topSub.setSingleLine(true);
        topSub.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        texts.addView(topTitle);
        texts.addView(topSub);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 10);
        bar.addView(texts, tlp);

        TextView look = Ui.miniBtn(this, "外观", text());
        look.setOnClickListener(v -> showThemeSheet());
        bar.addView(look);
        root.addView(bar);

        View div = new View(this);
        div.setBackgroundColor(border());
        root.addView(div, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 0.8f))));
    }

    private void buildOutput() {
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        outputView = new TextView(this);
        outputView.setTypeface(Typeface.MONOSPACE);
        outputView.setTextSize(Prefs.consoleTextSize(this));
        outputView.setTextColor(text());
        outputView.setTextIsSelectable(true);
        outputView.setPadding(Ui.dp(this, 13), Ui.dp(this, 12), Ui.dp(this, 13), Ui.dp(this, 14));
        outputView.setLineSpacing(Ui.dp(this, 2), 1.08f);
        scroll.addView(outputView, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private void buildQuick() {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = Ui.row(this);
        row.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        String[][] cmds = {
                {"status", "git status"},
                {"log", "git log --oneline -8"},
                {"diff", "git diff --stat"},
                {"branch", "git branch"},
                {"remote", "git remote -v"},
                {"pwd", "pwd"},
                {"clear", "__CLEAR__"}
        };
        for (String[] c : cmds) {
            TextView chip = Ui.t(this, c[0], 11.5f, theme == 1 ? 0xFF3FB950 : Ui.PRIMARY, true);
            chip.setPadding(Ui.dp(this, 11), Ui.dp(this, 6), Ui.dp(this, 11), Ui.dp(this, 6));
            chip.setBackground(Ui.stroke(this, theme == 1 ? 0xFF161B22 : Ui.SURFACE, border(), 9, 0.8f));
            chip.setOnClickListener(v -> {
                if (c[1].equals("__CLEAR__")) {
                    output = "";
                    refreshOutput();
                } else {
                    run(c[1]);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(this, 6);
            row.addView(chip, lp);
        }
        hs.addView(row);
        root.addView(hs, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void buildInput() {
        View div = new View(this);
        div.setBackgroundColor(border());
        root.addView(div, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 0.8f))));

        LinearLayout row = Ui.row(this);
        row.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        row.setBackgroundColor(bg());

        promptView = Ui.t(this, prompt(), 13, theme == 1 ? 0xFF3FB950 : Ui.PRIMARY, true);
        promptView.setTypeface(Typeface.MONOSPACE);
        row.addView(promptView);

        input = new EditText(this);
        input.setHint("输入 shell / git 命令");
        input.setTextSize(13.5f);
        input.setTypeface(Typeface.MONOSPACE);
        input.setTextColor(text());
        input.setHintTextColor(muted());
        input.setBackground(Ui.stroke(this, theme == 1 ? 0xFF161B22 : Ui.SURFACE, border(), 10, 0.9f));
        input.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
        input.setSingleLine(true);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                send();
                return true;
            }
            return false;
        });
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        ilp.leftMargin = Ui.dp(this, 6);
        row.addView(input, ilp);

        runBtn = Ui.miniBtn(this, "运行", theme == 1 ? 0xFF3FB950 : Ui.PRIMARY);
        runBtn.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        runBtn.setBackground(Ui.stroke(this, theme == 1 ? 0xFF161B22 : Ui.SURFACE, border(), 10, 0.9f));
        runBtn.setOnClickListener(v -> send());
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.leftMargin = Ui.dp(this, 6);
        row.addView(runBtn, rlp);

        root.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void send() {
        String cmd = input.getText().toString().trim();
        input.setText("");
        run(cmd);
    }

    private void run(final String cmd) {
        if (cmd == null || cmd.trim().isEmpty() || running) return;
        running = true;
        runBtn.setAlpha(0.5f);
        runBtn.setText("运行中");
        append(prompt() + cmd + "\n");
        Bg.run(() -> tc().execSync("cd " + TermuxClient.q(cwd) + " 2>/dev/null || true\n" + cmd, 120000),
                (r, e) -> {
                    running = false;
                    if (isFinishing()) return;
                    runBtn.setAlpha(1f);
                    runBtn.setText("运行");
                    if (e != null) {
                        append(Bg.msg(e) + "\n\n");
                        return;
                    }
                    String out = r.out;
                    if (out == null) out = "";
                    append(out.isEmpty() ? "（没有输出）\n" : out);
                    if (!out.endsWith("\n")) append("\n");
                    append("\n");
                });
    }

    private void append(String s) {
        if (s == null) return;
        output += s;
        if (output.length() > 150000) output = output.substring(output.length() - 120000);
        refreshOutput();
    }

    private void refreshOutput() {
        if (outputView == null) return;
        outputView.setText(output);
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    private String prompt() {
        String p = pretty(cwd);
        if (p.equals("~")) return "$ ";
        int i = p.lastIndexOf('/');
        String tail = i >= 0 ? p.substring(i + 1) : p;
        return tail + " $ ";
    }

    private String pretty(String path) {
        if (path == null) return "~";
        String p = path;
        if (p.equals(TermuxClient.TERMUX_HOME)) return "~";
        if (p.startsWith(TermuxClient.TERMUX_HOME + "/")) p = "~" + p.substring(TermuxClient.TERMUX_HOME.length());
        return p.replace("/storage/emulated/0", "手机存储");
    }

    private int bg() {
        return theme == 1 ? 0xFF0D1117 : theme == 2 ? 0xFFF6F1E7 : 0xFFFFFFFF;
    }

    private int text() {
        return theme == 1 ? 0xFFC9D1D9 : theme == 2 ? 0xFF2B2118 : 0xFF111111;
    }

    private int muted() {
        return theme == 1 ? 0xFF8B949E : theme == 2 ? 0xFF7A6A58 : 0xFF6D7B74;
    }

    private int border() {
        return theme == 1 ? 0xFF30363D : theme == 2 ? 0xFFE2D6C3 : 0xFFE5EAE6;
    }

    private void showThemeSheet() {
        Ui.Sheet s = Ui.sheet(this, "监控台外观");
        String[] names = {"白底黑字（默认）", "黑底绿字", "米色护眼"};
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            s.body.addView(Ui.sheetItem(this, names[i], i == theme ? "当前使用" : null, () -> {
                Prefs.setConsoleTheme(this, idx);
                s.dismiss();
                Intent i2 = getIntent();
                i2.putExtra("restoreOutput", output);
                recreate();
            }));
        }
        s.body.addView(Ui.label(this, "字号"));
        LinearLayout row = Ui.row(this);
        String[] sizes = {"小", "标准", "大"};
        int[] values = {12, 13, 16};
        for (int i = 0; i < sizes.length; i++) {
            final int v = values[i];
            TextView b = Ui.miniBtn(this, sizes[i], Ui.PRIMARY);
            b.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
            b.setOnClickListener(v2 -> {
                Prefs.setConsoleTextSize(this, v);
                if (outputView != null) outputView.setTextSize(v);
                s.dismiss();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1f);
            lp.rightMargin = Ui.dp(this, 6);
            row.addView(b, lp);
        }
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(this, 8);
        s.body.addView(row, rlp);
        s.show();
    }

    private void applySystemBars() {
        try {
            getWindow().setStatusBarColor(bg());
            getWindow().getDecorView().setSystemUiVisibility(theme == 1
                    ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        } catch (Exception ignored) {}
    }

    private void applyTheme() {
        applySystemBars();
        root.setBackgroundColor(bg());
        topTitle.setTextColor(text());
        topSub.setTextColor(muted());
        outputView.setTextColor(text());
        promptView.setTextColor(theme == 1 ? 0xFF3FB950 : Ui.PRIMARY);
        input.setTextColor(text());
        input.setHintTextColor(muted());
        input.setBackground(Ui.stroke(this, theme == 1 ? 0xFF161B22 : Ui.SURFACE, border(), 10, 0.9f));
        runBtn.setTextColor(theme == 1 ? 0xFF3FB950 : Ui.PRIMARY);
        refreshOutput();
    }
}
