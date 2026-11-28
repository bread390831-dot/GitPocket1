package com.gitpocket.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public final class Prefs {
    private static final String NAME = "gitpocket";

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static List<String[]> recents(Context c) {
        List<String[]> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(sp(c).getString("recents", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                list.add(new String[]{o.optString("path"), o.optString("name")});
            }
        } catch (Exception ignored) {}
        return list;
    }

    public static void addRecent(Context c, String path, String name) {
        List<String[]> old = recents(c);
        JSONArray arr = new JSONArray();
        try {
            JSONObject first = new JSONObject();
            first.put("path", path);
            first.put("name", name);
            first.put("ts", System.currentTimeMillis());
            arr.put(first);
            int n = 1;
            for (String[] r : old) {
                if (r[0] == null || r[0].equals(path)) continue;
                JSONObject o = new JSONObject();
                o.put("path", r[0]);
                o.put("name", r[1]);
                o.put("ts", 0);
                arr.put(o);
                if (++n >= 30) break;
            }
        } catch (Exception ignored) {}
        sp(c).edit().putString("recents", arr.toString()).apply();
    }

    public static void removeRecent(Context c, String path) {
        JSONArray arr = new JSONArray();
        try {
            for (String[] r : recents(c)) {
                if (r[0] != null && r[0].equals(path)) continue;
                JSONObject o = new JSONObject();
                o.put("path", r[0]);
                o.put("name", r[1]);
                arr.put(o);
            }
        } catch (Exception ignored) {}
        sp(c).edit().putString("recents", arr.toString()).apply();
    }

    public static String ghLogin(Context c) { return sp(c).getString("gh_login", ""); }
    public static String ghName(Context c) { return sp(c).getString("gh_name", ""); }
    public static String ghAvatar(Context c) { return sp(c).getString("gh_avatar", ""); }
    public static String ghToken(Context c) { return sp(c).getString("gh_token", ""); }

    public static void setGitHub(Context c, String login, String name, String avatar, String token) {
        sp(c).edit()
                .putString("gh_login", login == null ? "" : login)
                .putString("gh_name", name == null ? "" : name)
                .putString("gh_avatar", avatar == null ? "" : avatar)
                .putString("gh_token", token == null ? "" : token)
                .apply();
    }

    public static void clearGitHub(Context c) {
        sp(c).edit().remove("gh_login").remove("gh_name").remove("gh_avatar").remove("gh_token").apply();
    }

    public static long termuxOkAt(Context c) { return sp(c).getLong("termux_ok_at", 0); }
    public static void setTermuxOk(Context c) { sp(c).edit().putLong("termux_ok_at", System.currentTimeMillis()).apply(); }
    public static void clearTermuxOk(Context c) { sp(c).edit().remove("termux_ok_at").apply(); }

    public static boolean setupSeen(Context c) { return sp(c).getBoolean("setup_seen", false); }
    public static void setSetupSeen(Context c) { sp(c).edit().putBoolean("setup_seen", true).apply(); }
}
