package com.gitpocket.app;

import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/** 编辑仓库的 .gitignore，支持常见模板与从文件菜单直接加入路径。 */
public class GitignoreActivity extends android.app.Activity {
    private String repo, addPath;
    private String original = "";
    private boolean loading = true, saving;
    private EditText editor;
    private TextView status;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        repo = getIntent().getStringExtra("repo");
        addPath = getIntent().getStringExtra("addPath");
        if (repo == null) { finish(); return; }

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.SURFACE);
        root.addView(Ui.topbar(this, ".gitignore", true, "保存", this::save));

        LinearLayout info = Ui.col(this);
        info.setBackgroundColor(0xFFF7F9F8);
        info.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        status = Ui.t(this, "正在读取…", 11.5f, Ui.MUTED, false);
        info.addView(status);
        root.addView(info);

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = Ui.row(this);
        chips.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        String[] names = {"Android", "Java", "Node", "Python", "Flutter", "IDE", "macOS", "Windows", "日志", "APK"};
        for (String name : names) {
            TextView chip = Ui.t(this, "+ " + name, 11.5f, Ui.PRIMARY, true);
            chip.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
            chip.setBackground(Ui.stroke(this, Ui.SURFACE, Ui.BORDER, 9, 0.8f));
            chip.setOnClickListener(v -> appendTemplate(name));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(this, 6);
            chips.addView(chip, lp);
        }
        hs.addView(chips);
        root.addView(hs, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(Ui.divider(this));

        editor = new EditText(this);
        editor.setTypeface(android.graphics.Typeface.MONOSPACE);
        editor.setTextSize(13f);
        editor.setTextColor(Ui.TEXT);
        editor.setBackgroundColor(Ui.SURFACE);
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        editor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        editor.setHorizontallyScrolling(false);
        editor.setHint("# 每行一个忽略规则，例如 build/ 或 *.log");
        editor.setHintTextColor(0xFFA0AAA4);
        root.addView(editor, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bottom = Ui.row(this);
        bottom.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        bottom.setBackgroundColor(0xFFF7F9F8);
        TextView clear = Ui.miniBtn(this, "清空", Ui.DANGER);
        clear.setOnClickListener(v -> {
            if (editor.getText().length() == 0) return;
            new android.app.AlertDialog.Builder(this)
                    .setMessage("清空编辑框里的全部内容？保存后才会写入文件。")
                    .setPositiveButton("清空", (d, w) -> editor.setText(""))
                    .setNegativeButton("取消", null)
                    .show();
        });
        bottom.addView(clear);
        bottom.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView save = Ui.btn(this, "保存 .gitignore", true);
        save.setOnClickListener(v -> save());
        bottom.addView(save, new LinearLayout.LayoutParams(Ui.dp(this, 150), Ui.dp(this, 40)));
        root.addView(bottom);

        setContentView(root);
        load();
    }

    private void load() {
        loading = true;
        Bg.run(() -> GitService.readFile(this, repo, ".gitignore"), (fc, e) -> {
            loading = false;
            if (isFinishing()) return;
            if (e != null) {
                status.setText("读取失败：" + Bg.msg(e));
                status.setTextColor(Ui.DANGER);
                return;
            }
            if (fc != null && !fc.missing) {
                original = fc.binary ? "" : fc.text;
            }
            String text = original;
            if (addPath != null && !addPath.trim().isEmpty()) {
                String p = addPath.trim();
                if (!text.contains(p)) text = text + (text.endsWith("\n") || text.isEmpty() ? "" : "\n") + p + "\n";
            }
            editor.setText(text);
            editor.setSelection(0);
            status.setText("仓库：" + repo + "\n.gitignore " + (fc != null && !fc.missing ? "已存在，可直接修改" : "还不存在，保存后创建"));
            status.setTextColor(Ui.MUTED);
        });
    }

    private void appendTemplate(String name) {
        String tpl = template(name);
        if (tpl == null || tpl.isEmpty()) return;
        String cur = editor.getText().toString();
        String add = tpl;
        if (!cur.isEmpty() && !cur.endsWith("\n")) add = "\n" + add;
        if (!cur.isEmpty()) add = "\n# ---- " + name + " ----\n" + add;
        editor.setText(cur + add);
        editor.setSelection(editor.getText().length());
        Ui.toast(this, "已加入 " + name + " 模板");
    }

    private void save() {
        if (loading || saving) return;
        final String text = editor.getText().toString();
        saving = true;
        status.setText("正在保存…");
        status.setTextColor(Ui.MUTED);
        final File tmp;
        try {
            File dir = new File(TermuxClient.get(this).ipcDir(), "tmp");
            if (!dir.isDirectory() && !dir.mkdirs()) throw new Exception("无法创建临时目录");
            tmp = new File(dir, "gitignore-" + System.currentTimeMillis() + ".txt");
            FileOutputStream fos = new FileOutputStream(tmp);
            fos.write(text.getBytes(StandardCharsets.UTF_8));
            fos.close();
        } catch (Exception e) {
            saving = false;
            Ui.error(this, "保存失败", "无法写入临时文件：" + e.getMessage());
            return;
        }
        Bg.run(() -> {
            GitService.saveFile(this, repo, ".gitignore", tmp.getAbsolutePath(), false);
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            return null;
        }, (v, e) -> {
            saving = false;
            if (isFinishing()) return;
            if (e != null) {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
                status.setText("保存失败");
                status.setTextColor(Ui.DANGER);
                Ui.error(this, "保存失败", Bg.msg(e));
                return;
            }
            original = text;
            Ui.toast(this, "已保存 .gitignore");
            setResult(RESULT_OK);
            finish();
        });
    }

    private static String template(String name) {
        switch (name) {
            case "Android":
                return "build/\n.gradle/\nlocal.properties\n*.apk\n*.aab\n*.ap_\n*.dex\ncaptures/\n.externalNativeBuild/\n.cxx/\n";
            case "Java":
                return "*.class\ntarget/\n*.jar\n*.war\n*.ear\n";
            case "Node":
                return "node_modules/\nnpm-debug.log*\nyarn-debug.log*\nyarn-error.log*\n.env\n.env.local\ndist/\ncoverage/\n";
            case "Python":
                return "__pycache__/\n*.py[cod]\n*.egg-info/\n.venv/\nvenv/\n.pytest_cache/\n";
            case "Flutter":
                return ".dart_tool/\n.packages\nbuild/\n.flutter-plugins\n.flutter-plugins-dependencies\n*.iml\n";
            case "IDE":
                return ".idea/\n*.iml\n.vscode/\n*.swp\n*~\n";
            case "macOS":
                return ".DS_Store\n.AppleDouble\n.LSOverride\n";
            case "Windows":
                return "Thumbs.db\nehthumbs.db\nDesktop.ini\n$RECYCLE.BIN/\n";
            case "日志":
                return "*.log\nlogs/\n*.tmp\n";
            case "APK":
                return "*.apk\n*.aab\n*.idsig\nrelease/\n";
            default:
                return "";
        }
    }

    @Override
    public void onBackPressed() {
        String now = editor == null ? "" : editor.getText().toString();
        if (!now.equals(original)) {
            new android.app.AlertDialog.Builder(this)
                    .setTitle("放弃修改？")
                    .setMessage(".gitignore 还有未保存的内容。")
                    .setPositiveButton("放弃", (d, w) -> finish())
                    .setNegativeButton("继续编辑", null)
                    .setNeutralButton("保存", (d, w) -> save())
                    .show();
        } else {
            super.onBackPressed();
        }
    }
}
