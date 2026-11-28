package com.gitpocket.app;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Environment;
import android.provider.OpenableColumns;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Locale;

/** 把一个 APK 作为 GitHub Release 附件发布。 */
public class ReleaseActivity extends android.app.Activity {
    private static final int REQ_APK = 300;

    private String repo, token, owner, repoName;
    private String originError;
    private boolean originLoading, originLoaded;
    private String lastToken;

    private LinearLayout content;
    private EditText tagInput, titleInput, notesInput;
    private TextView repoLine, apkInfo;
    private File apkFile;
    private String apkName;
    private long apkSize;
    private Dialog busy;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        repo = getIntent().getStringExtra("repo");
        if (repo == null) { finish(); return; }

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topbar(this, "发布 Release", true, null, null));
        ScrollView scroll = Ui.scroll(this);
        content = Ui.col(this);
        content.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 30));
        scroll.addView(content, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        lastToken = Prefs.ghToken(this);
        autoDetectApk();
        render();
    }

    private void render() {
        content.removeAllViews();
        token = Prefs.ghToken(this);

        LinearLayout hero = Ui.hero(this);
        TextView kicker = Ui.t(this, "GITHUB RELEASE", 10, 0xCCFFFFFF, true);
        kicker.setLetterSpacing(0.22f);
        hero.addView(kicker);
        TextView h = Ui.t(this, "把 APK 发布到仓库", 21, Color.WHITE, true);
        h.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 2));
        hero.addView(h);
        TextView hs = Ui.t(this, "创建 tag + Release，并上传 APK 附件", 12, 0xD9FFFFFF, false);
        hero.addView(hs);
        content.addView(hero);

        if (token.isEmpty()) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.t(this, "先登录 GitHub", 15, Ui.TEXT, true));
            TextView d = Ui.sub(this, "发布 Release 需要 GitHub 账号。登录后回到这个页面即可。");
            d.setPadding(0, Ui.dp(this, 6), 0, 0);
            card.addView(d);
            TextView go = Ui.btn(this, "去登录", true);
            go.setOnClickListener(v -> startActivity(new Intent(this, GitHubActivity.class)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 46));
            lp.topMargin = Ui.dp(this, 12);
            card.addView(go, lp);
            addTop(card, 14);
            return;
        }

        if (!originLoaded && !originLoading) loadOrigin();

        if (originLoading) {
            LinearLayout card = Ui.card(this);
            card.setGravity(Gravity.CENTER);
            ProgressBar pb = new ProgressBar(this);
            pb.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
            card.addView(pb, new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));
            TextView t = Ui.sub(this, "正在读取仓库的远程地址…");
            t.setPadding(0, Ui.dp(this, 8), 0, 0);
            card.addView(t);
            addTop(card, 14);
            return;
        }

        if (owner == null || repoName == null) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.t(this, "没有可用的 GitHub 远程", 15, Ui.TEXT, true));
            TextView d = Ui.sub(this, originError == null ? "请先在“远程”里添加 origin。" : originError);
            d.setPadding(0, Ui.dp(this, 6), 0, 0);
            card.addView(d);
            TextView retry = Ui.btn(this, "重新检测", false);
            retry.setOnClickListener(v -> {
                originLoaded = false;
                originError = null;
                owner = null;
                repoName = null;
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
            lp.topMargin = Ui.dp(this, 10);
            card.addView(retry, lp);
            addTop(card, 14);
            return;
        }

        LinearLayout form = Ui.card(this);
        form.addView(Ui.label(this, "标签（tag）"));
        tagInput = Ui.input(this, "v0.3.0");
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = Ui.dp(this, 6);
        form.addView(tagInput, ilp);

        TextView l2 = Ui.label(this, "标题");
        l2.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 6));
        form.addView(l2);
        titleInput = Ui.input(this, "Git口袋 v0.3.0");
        form.addView(titleInput);

        TextView l3 = Ui.label(this, "说明");
        l3.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 6));
        form.addView(l3);
        notesInput = Ui.area(this, "更新内容 / 安装说明");
        notesInput.setMinHeight(Ui.dp(this, 110));
        form.addView(notesInput);

        TextView hint = Ui.sub(this, "先确保代码已推送。tag 会创建在默认分支的最新提交上。");
        hint.setPadding(0, Ui.dp(this, 10), 0, 0);
        form.addView(hint);
        addTop(form, 14);

        if (apkFile == null) autoPickApk();

        LinearLayout apkCard = Ui.card(this);
        apkCard.addView(Ui.label(this, "APK 附件"));
        apkInfo = Ui.t(this, apkFile == null ? "尚未选择" : apkName + " · " + sizeText(apkSize),
                12.5f, apkFile == null ? Ui.MUTED : Ui.TEXT, false);
        apkInfo.setPadding(0, Ui.dp(this, 6), 0, 0);
        apkCard.addView(apkInfo);
        TextView pick = Ui.btn(this, "选择 APK 文件", false);
        pick.setOnClickListener(v -> pickApk());
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        plp.topMargin = Ui.dp(this, 10);
        apkCard.addView(pick, plp);
        addTop(apkCard, 12);

        TextView create = Ui.btn(this, "创建 Release 并上传 APK", true);
        create.setOnClickListener(v -> doRelease());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 50));
        clp.topMargin = Ui.dp(this, 16);
        content.addView(create, clp);

        TextView foot = Ui.t(this, "仓库：" + owner + "/" + repoName, 11, 0xFFA0A6AF, false);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, Ui.dp(this, 14), 0, 0);
        content.addView(foot);

        String version = "0.3.0";
        try {
            String vn = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            if (vn != null && !vn.isEmpty()) version = vn;
        } catch (Exception ignored) {}
        tagInput.setText("v" + version);
        titleInput.setText("Git口袋 v" + version);
        notesInput.setText("Git口袋 v" + version + "\n\n"
                + "- 修复共享存储仓库的授权问题\n"
                + "- 新增 Release 发布与 APK 上传\n"
                + "- 界面优化\n");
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
            originLoaded = true;
            if (isFinishing()) return;
            if (e != null) {
                if (e instanceof GitService.GitError && ((GitService.GitError) e).dubious) {
                    originError = "这个仓库需要先在仓库页授权信任，然后再回来。";
                } else {
                    originError = Bg.msg(e);
                }
                owner = null;
                repoName = null;
                render();
                return;
            }
            String[] p = parseGitHub(url);
            if (p == null) {
                owner = null;
                repoName = null;
                if (url == null || url.trim().isEmpty()) {
                    originError = "还没有设置 origin。请到“远程”页添加 GitHub 地址。";
                } else {
                    originError = "origin 不是 GitHub 地址：\n" + url;
                }
                render();
                return;
            }
            owner = p[0];
            repoName = p[1];
            render();
        });
    }

    private static String[] parseGitHub(String url) {
        if (url == null) return null;
        String u = url.trim();
        String path = null;
        if (u.startsWith("git@")) {
            int c = u.indexOf(':');
            if (c > 4 && u.substring(4, c).equalsIgnoreCase("github.com")) {
                path = u.substring(c + 1);
            }
        } else {
            try {
                java.net.URI uri = new java.net.URI(u);
                String host = uri.getHost();
                if (host != null && host.equalsIgnoreCase("github.com")) path = uri.getPath();
            } catch (Exception ignored) {}
        }
        if (path == null) return null;
        path = path.replaceAll("^/+", "");
        if (path.endsWith(".git")) path = path.substring(0, path.length() - 4);
        String[] parts = path.split("/");
        if (parts.length < 2 || parts[0].isEmpty() || parts[1].isEmpty()) return null;
        return new String[]{parts[0], parts[1]};
    }

    private void autoDetectApk() {
        String version = "0.3.0";
        try {
            String vn = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            if (vn != null && !vn.isEmpty()) version = vn;
        } catch (Exception ignored) {}
        File dir = new File(Environment.getExternalStorageDirectory(),
                "Download/DSH-Go/GitPocket-v" + version);
        File f = new File(dir, "GitPocket-v" + version + ".apk");
        if (!f.exists()) {
            f = new File(Environment.getExternalStorageDirectory(), "Download/GitPocket-v" + version + ".apk");
        }
        if (f.exists()) {
            apkFile = f;
            apkName = f.getName();
            apkSize = f.length();
        }
    }

    private void autoPickApk() {
        try {
            File best = null;
            File root = new File(Environment.getExternalStorageDirectory(), "Download/DSH-Go");
            File[] dirs = root.listFiles();
            if (dirs != null) {
                for (File d : dirs) {
                    if (!d.isDirectory() || !d.getName().startsWith("GitPocket-v")) continue;
                    File[] fs = d.listFiles();
                    if (fs == null) continue;
                    for (File f : fs) {
                        if (f.isFile() && f.getName().endsWith(".apk")
                                && (best == null || f.lastModified() > best.lastModified())) {
                            best = f;
                        }
                    }
                }
            }
            File dl = new File(Environment.getExternalStorageDirectory(), "Download");
            File[] roots = dl.listFiles();
            if (roots != null) {
                for (File f : roots) {
                    if (f.isFile() && f.getName().startsWith("GitPocket-") && f.getName().endsWith(".apk")
                            && (best == null || f.lastModified() > best.lastModified())) {
                        best = f;
                    }
                }
            }
            if (best != null) {
                apkFile = best;
                apkName = best.getName();
                apkSize = best.length();
            }
        } catch (Exception ignored) {}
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
            if (apkInfo != null) {
                apkInfo.setText(apkName + " · " + sizeText(apkSize));
                apkInfo.setTextColor(Ui.TEXT);
            }
        } catch (Exception e) {
            Ui.error(this, "读取 APK 失败", e.getMessage());
        }
    }

    private void doRelease() {
        if (token == null || token.isEmpty()) {
            Ui.toast(this, "请先登录 GitHub");
            return;
        }
        String tag = tagInput.getText().toString().trim();
        String title = titleInput.getText().toString().trim();
        String notes = notesInput.getText().toString();
        if (tag.isEmpty()) { Ui.toast(this, "请填写标签"); return; }
        if (title.isEmpty()) { Ui.toast(this, "请填写标题"); return; }
        if (apkFile == null || !apkFile.exists()) { Ui.toast(this, "请先选择 APK 文件"); return; }

        setBusy("正在创建 Release…");
        final String fOwner = owner, fRepo = repoName;
        Bg.run(() -> {
            JSONObject rel = GitHubApi.createRelease(token, fOwner, fRepo, tag, title, notes);
            String html = rel.optString("html_url");
            try {
                JSONObject asset = GitHubApi.uploadAsset(token, rel.optString("upload_url"), apkFile, apkName);
                return new String[]{html, asset.optString("browser_download_url")};
            } catch (Exception ue) {
                throw new Exception("Release 已创建，但 APK 上传失败：" + ue.getMessage() + "\n" + html);
            }
        }, (r, e) -> {
            dismissBusy();
            if (isFinishing()) return;
            if (e != null) {
                Ui.error(this, "发布失败", Bg.msg(e));
                return;
            }
            showSuccess(r[0], r[1]);
        });
    }

    private void showSuccess(String releaseUrl, String apkUrl) {
        Ui.Sheet s = Ui.sheet(this, "发布成功");
        TextView d = Ui.sub(this, "Release 已创建，APK 已上传。");
        s.body.addView(d);

        TextView l1 = Ui.label(this, "APK 下载地址");
        l1.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4));
        s.body.addView(l1);
        TextView a = Ui.t(this, apkUrl == null || apkUrl.isEmpty() ? releaseUrl : apkUrl, 11, Ui.TEXT, false);
        a.setTextIsSelectable(true);
        a.setBackground(Ui.round(this, Ui.FIELD, 10));
        a.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        s.body.addView(a);

        LinearLayout row = Ui.row(this);
        TextView copy = Ui.btn(this, "复制 APK 链接", false);
        copy.setOnClickListener(v -> Ui.copy(this, apkUrl == null || apkUrl.isEmpty() ? releaseUrl : apkUrl));
        TextView open = Ui.btn(this, "打开 Release", true);
        open.setOnClickListener(v -> openUrl(releaseUrl));
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f);
        lp1.rightMargin = Ui.dp(this, 8);
        row.addView(copy, lp1);
        row.addView(open, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(this, 14);
        s.body.addView(row, rlp);
        s.show();
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Ui.copy(this, url);
            Ui.toast(this, "已复制链接");
        }
    }

    private void setBusy(String text) {
        dismissBusy();
        LinearLayout box = Ui.row(this);
        box.setBackground(Ui.round(this, Ui.SURFACE, 18));
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16));
        ProgressBar pb = new ProgressBar(this);
        pb.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
        box.addView(pb, new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));
        TextView t = Ui.t(this, text + "\n上传大文件可能需要一会儿", 13, Ui.TEXT, false);
        t.setPadding(Ui.dp(this, 12), 0, 0, 0);
        t.setMaxWidth(Ui.dp(this, 220));
        box.addView(t);
        busy = new Dialog(this);
        busy.requestWindowFeature(Window.FEATURE_NO_TITLE);
        busy.setContentView(box);
        busy.setCancelable(false);
        Window w = busy.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
            w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.35f);
        }
        busy.show();
    }

    private void dismissBusy() {
        if (busy != null && busy.isShowing()) busy.dismiss();
        busy = null;
    }

    @Override
    protected void onResume() {
        super.onResume();
        String t = Prefs.ghToken(this);
        if (!t.equals(lastToken)) {
            lastToken = t;
            originLoaded = false;
            owner = null;
            repoName = null;
            render();
        }
    }

    private static String sizeText(long n) {
        if (n < 1024) return n + " B";
        if (n < 1024 * 1024) return String.format(Locale.US, "%.1f KB", n / 1024.0);
        return String.format(Locale.US, "%.1f MB", n / 1024.0 / 1024.0);
    }
}
