package com.gitpocket.app;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class GitHubApi {
    private static final String BASE = "https://api.github.com";

    private GitHubApi() {}

    public static JSONObject user(String token) throws Exception {
        return new JSONObject(get(BASE + "/user", token));
    }

    public static JSONArray repos(String token) throws Exception {
        return new JSONArray(get(BASE + "/user/repos?per_page=50&sort=updated&affiliation=owner,collaborator,organization_member", token));
    }

    private static String get(String url, String token) throws Exception {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(20000);
            c.setRequestProperty("Accept", "application/vnd.github+json");
            c.setRequestProperty("Authorization", "Bearer " + token);
            c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
            c.setRequestProperty("User-Agent", "GitPocket-Android");
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String body = read(in);
            if (code == 401) throw new Exception("令牌无效或已过期，请重新创建一个。");
            if (code == 403) {
                String m = body;
                try { m = new JSONObject(body).optString("message", body); } catch (Exception ignored) {}
                throw new Exception("GitHub 拒绝了请求：" + m);
            }
            if (code < 200 || code >= 300) {
                String m = body;
                try { m = new JSONObject(body).optString("message", body); } catch (Exception ignored) {}
                throw new Exception("GitHub 返回 " + code + "：" + m);
            }
            return body;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static String read(InputStream in) throws Exception {
        if (in == null) return "";
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        in.close();
        return new String(bos.toByteArray(), StandardCharsets.UTF_8);
    }
}
