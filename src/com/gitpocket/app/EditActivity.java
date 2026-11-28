package com.gitpocket.app;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/** 内置文本编辑器；保存时通过 Termux 把临时文件复制回仓库。 */
public class EditActivity extends android.app.Activity {
    private String repo, path;
    private boolean stageAfter;
    private String original = "";
    private boolean readOnly, modified, loading;
    private EditText editor;
    private TextView info;
    private LinearLayout overlay;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        repo = getIntent().getStringExtra("repo");
        path = getIntent().getStringExtra("path");
        stageAfter = getIntent().getBooleanExtra("stageAfter", false);
        if (repo == null || path == null) { finish(); return; }
        String name = path == null ? "文件" : path;
        int slash = name.lastIndexOf('/');
        if (slash >= 0) name = name.substring(slash + 1);

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.SURFACE);
        root.addView(Ui.topbar(this, "编辑 · " + name, true, "保存", this::save));

        info = Ui.t(this, "正在读取…", 11.5f, Ui.MUTED, false);
        info.setBackgroundColor(0xFFF5F6F8);
        info.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6));
        root.addView(info, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout frame = new FrameLayout(this);
        root.addView(frame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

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
        editor.setEnabled(false);
        frame.addView(editor, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        overlay = Ui.col(this);
        overlay.setGravity(Gravity.CENTER);
        overlay.setBackgroundColor(0xF2FFFFFF);
        ProgressBar pb = new ProgressBar(this);
        pb.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
        overlay.addView(pb, new LinearLayout.LayoutParams(Ui.dp(this, 30), Ui.dp(this, 30)));
        TextView lt = Ui.sub(this, "处理中…");
        lt.setPadding(0, Ui.dp(this, 8), 0, 0);
        overlay.addView(lt);
        frame.addView(overlay, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        editor.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                modified = !s.toString().equals(original);
            }
        });

        load();
    }

    private void load() {
        loading = true;
        Bg.run(() -> GitService.readFile(this, repo, path), (fc, e) -> {
            loading = false;
            overlay.setVisibility(View.GONE);
            if (isFinishing()) return;
            if (e != null) {
                fail("读取失败", Bg.msg(e));
                return;
            }
            if (fc == null || fc.missing) {
                fail("文件不存在", "这个文件可能已被删除，或路径不在工作区。");
                return;
            }
            readOnly = fc.binary || fc.truncated;
            original = fc.text;
            modified = false;
            String size = formatSize(fc.size);
            if (fc.binary) {
                original = "";
                editor.setText("（二进制文件，不能在这里编辑）");
                editor.setEnabled(false);
                info.setText("二进制文件 · " + size + " · 不能在这里编辑");
                info.setTextColor(Ui.WARN);
                return;
            }
            editor.setText(fc.text);
            editor.setSelection(0);
            editor.setEnabled(!readOnly);
            if (fc.truncated) {
                info.setText("文件较大（" + size + "），只读打开；请到 Termux 编辑");
                info.setTextColor(Ui.WARN);
            } else {
                info.setText("UTF-8 · " + size + (stageAfter ? " · 保存后会自动标记冲突已解决" : ""));
                info.setTextColor(Ui.MUTED);
            }
        });
    }

    private void fail(String title, String msg) {
        readOnly = true;
        editor.setEnabled(false);
        info.setText("无法编辑");
        info.setTextColor(Ui.DANGER);
        Ui.error(this, title, msg);
    }

    private void save() {
        if (loading) return;
        if (readOnly) {
            Ui.toast(this, "这个文件不能在这里保存，请到 Termux 编辑");
            return;
        }
        String text = editor.getText().toString();
        if (text.equals(original)) {
            Ui.toast(this, "没有修改");
            return;
        }
        setBusy(true);
        final File tmp;
        try {
            File dir = new File(TermuxClient.get(this).ipcDir(), "tmp");
            if (!dir.isDirectory() && !dir.mkdirs()) throw new Exception("无法创建临时目录");
            tmp = new File(dir, "edit-" + System.currentTimeMillis() + ".txt");
            FileOutputStream fos = new FileOutputStream(tmp);
            fos.write(text.getBytes(StandardCharsets.UTF_8));
            fos.close();
        } catch (Exception e) {
            setBusy(false);
            Ui.error(this, "保存失败", "无法写入临时文件：" + e.getMessage());
            return;
        }
        Bg.run(() -> {
            GitService.saveFile(this, repo, path, tmp.getAbsolutePath(), stageAfter);
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            return null;
        }, (v, e) -> {
            setBusy(false);
            if (isFinishing()) return;
            if (e != null) {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
                Ui.error(this, "保存失败", Bg.msg(e));
                return;
            }
            original = text;
            modified = false;
            Ui.toast(this, stageAfter ? "已保存并标记解决" : "已保存");
            setResult(RESULT_OK);
            finish();
        });
    }

    private void setBusy(boolean busy) {
        loading = busy;
        overlay.setVisibility(busy ? View.VISIBLE : View.GONE);
        editor.setEnabled(!busy && !readOnly);
    }

    @Override
    public void onBackPressed() {
        if (modified) {
            new AlertDialog.Builder(this)
                    .setTitle("放弃修改？")
                    .setMessage("还有未保存的内容。")
                    .setPositiveButton("放弃", (d, w) -> finish())
                    .setNegativeButton("继续编辑", null)
                    .setNeutralButton("保存", (d, w) -> save())
                    .show();
        } else {
            super.onBackPressed();
        }
    }

    private static String formatSize(long n) {
        if (n < 1024) return n + " B";
        if (n < 1024 * 1024) return String.format(java.util.Locale.US, "%.1f KB", n / 1024.0);
        return String.format(java.util.Locale.US, "%.1f MB", n / 1024.0 / 1024.0);
    }
}
