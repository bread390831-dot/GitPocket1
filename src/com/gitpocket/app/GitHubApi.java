package com.gitpocket.app;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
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

    public static JSONObject createRelease(String token, String owner, String repo, String tag,
                                           String name, String body) throws Exception {
        JSONObject o = new JSONObject();
        o.put("tag_name", tag);
        o.put("name", name);
        o.put("body", body);
        o.put("draft", false);
        o.put("prerelease", false);
        return postJson(BASE + "/repos/" + owner + "/" + repo + "/releases", token, o);
    }

    public static JSONObject uploadAsset(String token, String uploadUrl, File file, String name) throws Exception {
        String base = uploadUrl;
        int q = base.indexOf("{?");
        if (q >= 0) base = base.substring(0, q);
        String url = base + "?name=" + URLEncoder.encode(name, "UTF-8");
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(20000);
            c.setReadTimeout(600000);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setFixedLengthStreamingMode(file.length());
            c.setRequestProperty("Accept", "application/vnd.github+json");
            c.setRequestProperty("Authorization", "Bearer " + token);
            c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
            c.setRequestProperty("User-Agent", "GitPocket-Android");
            c.setRequestProperty("Content-Type", "application/vnd.android.package-archive");

            FileInputStream fis = new FileInputStream(file);
            OutputStream os = c.getOutputStream();
            byte[] buf = new byte[8192];
            int n;
            try {
                while ((n = fis.read(buf)) > 0) os.write(buf, 0, n);
            } finally {
                fis.close();
                os.close();
            }

            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String resp = read(in);
            if (code < 200 || code >= 300) {
                String m = resp;
                try { m = new JSONObject(resp).optString("message", resp); } catch (Exception ignored) {}
                throw new Exception("上传 APK 失败（" + code + "）：" + m);
            }
            return new JSONObject(resp);
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static JSONObject postJson(String url, String token, JSONObject json) throws Exception {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(20000);
            c.setReadTimeout(30000);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            byte[] bytes = json.toString().getBytes(StandardCharsets.UTF_8);
            c.setFixedLengthStreamingMode(bytes.length);
            c.setRequestProperty("Accept", "application/vnd.github+json");
            c.setRequestProperty("Authorization", "Bearer " + token);
            c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
            c.setRequestProperty("User-Agent", "GitPocket-Android");
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            OutputStream os = c.getOutputStream();
            os.write(bytes);
            os.close();

            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String resp = read(in);
            if (code == 401) throw new Exception("令牌无效或已过期，请重新登录 GitHub。");
            if (code < 200 || code >= 300) {
                String m = resp;
                try { m = new JSONObject(resp).optString("message", resp); } catch (Exception ignored) {}
                if (code == 422) throw new Exception("GitHub 拒绝了请求（422）：" + m + "\n\n标签可能已存在，或仓库没有默认分支。");
                throw new Exception("GitHub 返回 " + code + "：" + m);
            }
            return new JSONObject(resp);
        } finally {
            if (c != null) c.disconnect();
        }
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
