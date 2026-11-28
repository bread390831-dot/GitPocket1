package com.gitpocket.app;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Environment;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 通过 Termux 的 RUN_COMMAND 服务执行 shell 脚本。
 * 脚本与结果通过 /sdcard/Download/GitPocket 交换。
 */
public final class TermuxClient {
    public static final String TERMUX_PKG = "com.termux";
    public static final String TERMUX_HOME = "/data/data/com.termux/files/home";
    public static final String TERMUX_BIN = "/data/data/com.termux/files/usr/bin";
    public static final String RUN_PERMISSION = "com.termux.permission.RUN_COMMAND";
    private static final int MAX_OUT = 4 * 1024 * 1024;

    private static TermuxClient instance;

    private final Context app;
    private final AtomicInteger seq = new AtomicInteger();

    private TermuxClient(Context c) {
        app = c.getApplicationContext();
    }

    public static synchronized TermuxClient get(Context c) {
        if (instance == null) instance = new TermuxClient(c);
        return instance;
    }

    public static class TermuxException extends Exception {
        public TermuxException(String m) { super(m); }
    }

    public static class Result {
        public final int code;
        public final String out;
        public Result(int code, String out) {
            this.code = code;
            this.out = out;
        }
    }

    public File ipcDir() {
        return new File(Environment.getExternalStorageDirectory(), "Download/GitPocket");
    }

    public File outDir() { return new File(ipcDir(), "out"); }

    public boolean installed() {
        try {
            app.getPackageManager().getPackageInfo(TERMUX_PKG, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public boolean hasRunPermission() {
        return app.checkSelfPermission(RUN_PERMISSION) == PackageManager.PERMISSION_GRANTED;
    }

    public boolean hasStorage() {
        if (Build.VERSION.SDK_INT >= 30) {
            return Environment.isExternalStorageManager();
        }
        return app.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    public boolean ready() {
        return installed() && hasRunPermission() && hasStorage();
    }

    private void cleanupOld() {
        long now = System.currentTimeMillis();
        File[] files = outDir().listFiles();
        if (files == null) return;
        for (File f : files) {
            if (now - f.lastModified() > 2 * 3600 * 1000L) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        }
    }

    public Result execSync(String body, long timeoutMs) throws TermuxException {
        if (!installed()) throw new TermuxException("没有找到 Termux，请先安装 Termux。");
        if (!hasRunPermission()) throw new TermuxException("还没有授予“运行 Termux 命令”权限，请到设置向导里授权。");
        if (!hasStorage()) throw new TermuxException("还没有授予“所有文件访问”权限，请在设置向导里开启。");
        cleanupOld();

        String id = System.currentTimeMillis() + "_" + seq.incrementAndGet();
        File out = new File(outDir(), id + ".out");
        File rc = new File(outDir(), id + ".rc");

        String content = "export PATH=" + TERMUX_BIN + ":$PATH\n"
                + "export HOME=" + TERMUX_HOME + "\n"
                + "export GIT_TERMINAL_PROMPT=0\n"
                + "export LANG=C.UTF-8\n"
                + "export LC_ALL=C.UTF-8\n"
                + "export GIT_PAGER=cat PAGER=cat\n"
                + "cd " + TERMUX_HOME + " 2>/dev/null || true\n"
                + "umask 022\n"
                + "mkdir -p " + q(outDir().getAbsolutePath()) + " 2>/dev/null || true\n"
                + "(\n" + body + "\n) > " + q(out.getAbsolutePath()) + " 2>&1\n"
                + "code=$?\n"
                + "echo \"$code\" > " + q(rc.getAbsolutePath()) + "\n";

        try {
            Intent i = new Intent();
            i.setClassName(TERMUX_PKG, "com.termux.app.RunCommandService");
            i.setAction("com.termux.RUN_COMMAND");
            i.putExtra("com.termux.RUN_COMMAND_PATH", TERMUX_BIN + "/bash");
            i.putExtra("com.termux.RUN_COMMAND_ARGUMENTS", new String[]{"-c", content});
            i.putExtra("com.termux.RUN_COMMAND_WORKDIR", TERMUX_HOME);
            i.putExtra("com.termux.RUN_COMMAND_BACKGROUND", true);
            app.startService(i);
        } catch (Exception e) {
            throw new TermuxException("无法唤起 Termux：" + e.getMessage());
        }

        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (rc.exists()) break;
            try {
                Thread.sleep(120);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }

        boolean done = rc.exists();
        String outText = readText(out, MAX_OUT);
        int code = done ? parseInt(readText(rc, 64).trim(), -1) : -999;

        //noinspection ResultOfMethodCallIgnored
        out.delete();
        //noinspection ResultOfMethodCallIgnored
        rc.delete();

        if (!done) {
            throw new TermuxException("Termux 没有响应（超时）。请检查：\n"
                    + "1. Termux 已安装，并且能正常打开（首次执行要等 Termux 服务启动，约 2–5 秒）；\n"
                    + "2. ~/.termux/termux.properties 里已加入 allow-external-apps=true，并执行过 termux-reload-settings；\n"
                    + "3. 已执行 termux-setup-storage 并允许存储权限；\n"
                    + "4. 把 Termux 的电池优化设为“不限制”。\n\n"
                    + (outText.isEmpty() ? "" : "Termux 返回：" + outText));
        }
        return new Result(code, outText);
    }

    public void openTermux() {
        Intent i = app.getPackageManager().getLaunchIntentForPackage(TERMUX_PKG);
        if (i != null) {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            app.startActivity(i);
        }
    }

    /** 在 Termux 里打开一个位于指定目录的交互式会话。 */
    public void openTermuxAt(String path) {
        try {
            Intent i = new Intent();
            i.setClassName(TERMUX_PKG, "com.termux.app.RunCommandService");
            i.setAction("com.termux.RUN_COMMAND");
            i.putExtra("com.termux.RUN_COMMAND_PATH", TERMUX_BIN + "/bash");
            i.putExtra("com.termux.RUN_COMMAND_ARGUMENTS", new String[]{"-c",
                    "cd " + q(path) + " 2>/dev/null; exec bash"});
            i.putExtra("com.termux.RUN_COMMAND_WORKDIR", TERMUX_HOME);
            i.putExtra("com.termux.RUN_COMMAND_BACKGROUND", false);
            app.startService(i);
        } catch (Exception e) {
            Ui.toast(app, "无法打开 Termux：" + e.getMessage());
        }
    }

    public boolean test() {
        try {
            Result r = execSync("echo GITPOCKET_OK; command -v git >/dev/null && echo GIT_OK || echo GIT_MISSING", 30000);
            return r.code == 0 && r.out.contains("GITPOCKET_OK");
        } catch (Exception e) {
            return false;
        }
    }

    public static String q(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }

    private static String readText(File f, int max) {
        if (!f.exists()) return "";
        InputStream in = null;
        try {
            in = new FileInputStream(f);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            int total = 0;
            while ((n = in.read(buf)) > 0) {
                if (total + n > max) {
                    bos.write(buf, 0, Math.max(0, max - total));
                    break;
                }
                bos.write(buf, 0, n);
                total += n;
            }
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        } finally {
            if (in != null) try { in.close(); } catch (IOException ignored) {}
        }
    }

    private static int parseInt(String s, int def) {
        try { return Integer.parseInt(s); } catch (Exception e) { return def; }
    }
}
