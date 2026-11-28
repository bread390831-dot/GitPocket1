package com.gitpocket.app;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 单线程后台执行 git 操作，结果回主线程。 */
public final class Bg {
    public interface Task<T> { T run() throws Exception; }
    public interface Callback<T> { void done(T value, Throwable error); }

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Bg() {}

    public static <T> void run(Task<T> task, Callback<T> cb) {
        EXEC.execute(() -> {
            try {
                T v = task.run();
                MAIN.post(() -> cb.done(v, null));
            } catch (Throwable e) {
                MAIN.post(() -> cb.done(null, e));
            }
        });
    }

    public static String msg(Throwable e) {
        if (e == null) return "未知错误";
        String m = e.getMessage();
        if (m == null || m.trim().isEmpty()) m = e.getClass().getSimpleName();
        return m.trim();
    }
}
