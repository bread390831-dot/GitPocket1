package com.gitpocket.app;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.OpenableColumns;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Locale;

/** 新建 / 编辑一个 Release，可选上传 APK 附件。 */
public class ReleaseEditActivity extends android.app.Activity {
    private static final int REQ_APK = 300;

    private String repo, platform, owner, repoName;
    private long releaseId;
    private String token;

    private EditText tagInput, titleInput, notesInput;
    private TextView apkInfo, status;
    private File apkFile;
    private String apkName;
    private long apkSize;
    private boolean saving;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        repo = getIntent().getStringExtra("repo");
        platform = getIntent().getStringExtra("platform");
        owner = getIntent().getStringExtra("owner");
        repoName = getIntent().getStringExtra("repoName");
        releaseId = getIntent().getLongExtra("releaseId", 0);
        token = Prefs.tokenFor(this, platform);
        if (repo == null || owner == null || repoName == null || platform == null) { finish(); return; }

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topbar(this, releaseId > 0 ? "编辑 Release" : "新建 Release", true, "保存", this::save));
        ScrollView scroll = Ui.scroll(this);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 34));
        scroll.addView(content, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        LinearLayout head = Ui.card(this);
        LinearLayout hr = Ui.row(this);
        hr.addView(Ui.pill(this, platform.equals("gitee") ? "GITEE" : "GITHUB", Color.WHITE,
                platform.equals("gitee") ? 0xFFC71D23 : Ui.PRIMARY));
        TextView full = Ui.t(this, owner + "/" + repoName, 14, Ui.TEXT, true);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        flp.leftMargin = Ui.dp(this, 8);
        hr.addView(full, flp);
        head.addView(hr);
        content.addView(head);

        LinearLayout form = Ui.card(this);
        form.addView(Ui.label(this, "tag"));
        tagInput = Ui.input(this, "v" + version());
        form.addView(tagInput);
        TextView tl = Ui.label(this, "标题");
        tl.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 5));
        form.addView(tl);
        titleInput = Ui.input(this, "Git口袋 v" + version());
        form.addView(titleInput);
        TextView nl = Ui.label(this, "说明");
        nl.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 5));
        form.addView(nl);
        notesInput = Ui.area(this, "更新内容 / 安装说明");
        notesInput.setMinHeight(Ui.dp(this, 130));
        form.addView(notesInput);
        addTop(content, form, 12);

        LinearLayout apk = Ui.card(this);
        apk.addView(Ui.label(this, "APK 附件（可选）"));
        apkInfo = Ui.t(this, "尚未选择", 12.5f, Ui.MUTED, false);
        apkInfo.setPadding(0, Ui.dp(this, 6), 0, 0);
        apk.addView(apkInfo);
        TextView pick = Ui.btn(this, "选择 APK 文件", false);
        pick.setOnClickListener(v -> pickApk());
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        plp.topMargin = Ui.dp(this, 10);
        apk.addView(pick, plp);
        if ("gitee".equals(platform)) {
            TextView hint = Ui.sub(this, "Gitee 也支持上传附件；如果接口拒绝，Release 本身仍会保存。");
            hint.setPadding(0, Ui.dp(this, 6), 0, 0);
            apk.addView(hint);
        }
        addTop(content, apk, 12);

        status = Ui.t(this, "", 12.5f, Ui.DANGER, false);
        status.setPadding(Ui.dp(this, 2), Ui.dp(this, 12), Ui.dp(this, 2), 0);
        content.addView(status);

        TextView save = Ui.btn(this, releaseId > 0 ? "保存修改" : "创建 Release", true);
        save.setOnClickListener(v -> save());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 50));
        slp.topMargin = Ui.dp(this, 18);
        content.addView(save, slp);

        if (releaseId > 0) {
            tagInput.setText(getIntent().getStringExtra("tag"));
            titleInput.setText(getIntent().getStringExtra("name"));
            notesInput.setText(getIntent().getStringExtra("body"));
        } else {
            tagInput.setText("v" + version());
            titleInput.setText("Git口袋 v" + version());
            notesInput.setText("Git口袋 v" + version() + "\n\n"
                    + "- 首次启动引导与账号登录\n"
                    + "- 监控台 · 远程协作 · Release 管理 · .gitignore\n");
            autoDetectApk();
        }
        updateApkInfo();
    }

    private void addTop(LinearLayout parent, View v, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, top);
        parent.addView(v, lp);
    }

    private void autoDetectApk() {
        String v = version();
        File f = new File(Environment.getExternalStorageDirectory(),
                "Download/DSH-Go/GitPocket-v" + v + "/GitPocket-v" + v + ".apk");
        if (!f.exists()) f = new File(Environment.getExternalStorageDirectory(), "Download/GitPocket-v" + v + ".apk");
        if (!f.exists()) {
            File root = new File(Environment.getExternalStorageDirectory(), "Download/DSH-Go");
            File best = null;
            File[] dirs = root.listFiles();
            if (dirs != null) {
                for (File d : dirs) {
                    if (!d.isDirectory() || !d.getName().startsWith("GitPocket-v")) continue;
                    File[] fs = d.listFiles();
                    if (fs == null) continue;
                    for (File x : fs) {
                        if (x.isFile() && x.getName().endsWith(".apk")
                                && (best == null || x.lastModified() > best.lastModified())) best = x;
                    }
                }
            }
            f = best;
        }
        if (f != null && f.exists()) {
            apkFile = f;
            apkName = f.getName();
            apkSize = f.length();
        }
    }

    private void updateApkInfo() {
        if (apkInfo == null) return;
        if (apkFile == null) {
            apkInfo.setText("尚未选择");
            apkInfo.setTextColor(Ui.MUTED);
        } else {
            apkInfo.setText(apkName + " · " + sizeText(apkSize));
            apkInfo.setTextColor(Ui.TEXT);
        }
    }

    private void pickApk() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(i, REQ_APK);
        } catch (Exception e) {
            Ui.toast(this, "没有找到文件选择器");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_APK || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        String name = null;
        long size = 0;
        try {
            android.database.Cursor c = getContentResolver().query(uri, null, null, null, null);
            try {
                if (c != null && c.moveToFirst()) {
                    int ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    int si = c.getColumnIndex(OpenableColumns.SIZE);
                    if (ni >= 0) name = c.getString(ni);
                    if (si >= 0 && !c.isNull(si)) size = c.getLong(si);
                }
            } finally {
                if (c != null) c.close();
            }
        } catch (Exception ignored) {}
        if (name == null) name = "app-release.apk";
        if (!name.toLowerCase(Locale.US).endsWith(".apk")) {
            Ui.toast(this, "请选择 .apk 文件");
            return;
        }
        try {
            File dir = new File(getCacheDir(), "release");
            if (!dir.isDirectory() && !dir.mkdirs()) throw new Exception("无法创建缓存目录");
            String safe = name.replaceAll("[^A-Za-z0-9._-]", "_");
            File f = new File(dir, safe);
            InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) throw new Exception("无法读取文件");
            FileOutputStream out = new FileOutputStream(f);
            byte[] buf = new byte[8192];
            int n;
            long total = 0;
            try {
                while ((n = in.read(buf)) > 0) { out.write(buf, 0, n); total += n; }
            } finally {
                in.close();
                out.close();
            }
            apkFile = f;
            apkName = name;
            apkSize = total > 0 ? total : size;
            updateApkInfo();
        } catch (Exception e) {
            Ui.error(this, "读取 APK 失败", e.getMessage());
        }
    }

    private void save() {
        if (saving) return;
        String tag = tagInput.getText().toString().trim();
        String title = titleInput.getText().toString().trim();
        String notes = notesInput.getText().toString();
        if (tag.isEmpty()) { Ui.toast(this, "请填写 tag"); return; }
        if (title.isEmpty()) { Ui.toast(this, "请填写标题"); return; }
        if (token.isEmpty()) { Ui.toast(this, "请先登录账号"); return; }

        saving = true;
        status.setText("正在保存 Release…");
        status.setTextColor(Ui.MUTED);
        final String fTag = tag, fTitle = title, fNotes = notes;
        Bg.run(() -> {
            JSONObject rel;
            if (releaseId > 0) {
                rel = "gitee".equals(platform)
                        ? GiteeApi.updateRelease(token, owner, repoName, releaseId, fTag, fTitle, fNotes)
                        : GitHubApi.updateRelease(token, owner, repoName, releaseId, fTag, fTitle, fNotes);
            } else {
                rel = "gitee".equals(platform)
                        ? GiteeApi.createRelease(token, owner, repoName, fTag, fTitle, fNotes, null)
                        : GitHubApi.createRelease(token, owner, repoName, fTag, fTitle, fNotes);
            }
            String html = rel.optString("html_url");
            String uploadError = null;
            if (apkFile != null && apkFile.exists()) {
                long id = rel.optLong("id", releaseId);
                try {
                    if ("gitee".equals(platform)) {
                        GiteeApi.uploadAsset(token, owner, repoName, id, apkFile, apkName);
                    } else {
                        GitHubApi.uploadAsset(token, rel.optString("upload_url"), apkFile, apkName);
                    }
                } catch (Exception ue) {
                    uploadError = ue.getMessage();
                }
            }
            return new String[]{html, uploadError};
        }, (r, e) -> {
            saving = false;
            if (isFinishing()) return;
            if (e != null) {
                status.setText("保存失败");
                status.setTextColor(Ui.DANGER);
                Ui.error(this, "保存失败", Bg.msg(e));
                return;
            }
            if (r[1] != null && !r[1].isEmpty()) {
                status.setText("Release 已保存，但附件上传失败");
                status.setTextColor(Ui.WARN);
                Ui.error(this, "Release 已保存，但 APK 上传失败", r[1] + "\n\n" + r[0]);
                setResult(RESULT_OK);
                return;
            }
            setResult(RESULT_OK);
            showSuccess(r[0]);
        });
    }

    private void showSuccess(String url) {
        Ui.Sheet s = Ui.sheet(this, "保存成功");
        s.body.addView(Ui.sub(this, "Release 已更新。"));
        TextView link = Ui.t(this, url == null || url.isEmpty() ? "（没有返回页面地址）" : url,
                11.5f, Ui.TEXT, false);
        link.setTextIsSelectable(true);
        link.setBackground(Ui.round(this, Ui.FIELD, 10));
        link.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        s.body.addView(link);
        LinearLayout row = Ui.row(this);
        TextView copy = Ui.btn(this, "复制链接", false);
        copy.setOnClickListener(v -> Ui.copy(this, url == null ? "" : url));
        TextView done = Ui.btn(this, "完成", true);
        done.setOnClickListener(v -> {
            s.dismiss();
            finish();
        });
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f);
        lp1.rightMargin = Ui.dp(this, 8);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(this, 12);
        row.addView(copy, lp1);
        row.addView(done, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f));
        s.body.addView(row, rlp);
        s.show();
    }

    private String version() {
        try {
            String v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return v == null || v.isEmpty() ? "1.0.0" : v;
        } catch (Exception e) {
            return "1.0.0";
        }
    }

    private static String sizeText(long n) {
        if (n < 1024) return n + " B";
        if (n < 1024 * 1024) return String.format(Locale.US, "%.1f KB", n / 1024.0);
        return String.format(Locale.US, "%.1f MB", n / 1024.0 / 1024.0);
    }
}
