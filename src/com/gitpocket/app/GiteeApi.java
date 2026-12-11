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
import java.util.Map;

/** Gitee OpenAPI v5 的少量封装：账号、仓库、Release、合作者。 */
public final class GiteeApi {
    private static final String BASE = "https://gitee.com/api/v5";

    private GiteeApi() {}

    public static JSONObject user(String token) throws Exception {
        return new JSONObject(get(withToken(BASE + "/user", token), token));
    }

    public static JSONArray repos(String token) throws Exception {
        return new JSONArray(get(withToken(BASE + "/user/repos?per_page=100&sort=updated&direction=desc"
                + "&visibility=all&affiliation=owner,collaborator,organization_member", token), token));
    }

    public static JSONObject repo(String token, String owner, String repo) throws Exception {
        return new JSONObject(get(withToken(BASE + "/repos/" + owner + "/" + repo, token), token));
    }

    public static JSONArray releases(String token, String owner, String repo) throws Exception {
        return new JSONArray(get(withToken(BASE + "/repos/" + owner + "/" + repo
                + "/releases?per_page=30", token), token));
    }

    public static JSONObject createRelease(String token, String owner, String repo, String tag,
                                           String name, String body, String target) throws Exception {
        JSONObject o = new JSONObject();
        o.put("tag_name", tag);
        o.put("name", name);
        o.put("body", body);
        o.put("prerelease", false);
        if (target != null && !target.trim().isEmpty()) o.put("target_commitish", target.trim());
        return requestJson("POST", withToken(BASE + "/repos/" + owner + "/" + repo + "/releases", token), token, o);
    }

    public static JSONObject updateRelease(String token, String owner, String repo, long id,
                                           String tag, String name, String body) throws Exception {
        JSONObject o = new JSONObject();
        o.put("tag_name", tag);
        o.put("name", name);
        o.put("body", body);
        return requestJson("PATCH", withToken(BASE + "/repos/" + owner + "/" + repo + "/releases/" + id, token), token, o);
    }

    public static void deleteRelease(String token, String owner, String repo, long id) throws Exception {
        requestJson("DELETE", withToken(BASE + "/repos/" + owner + "/" + repo + "/releases/" + id, token), token, null);
    }

    public static JSONArray collaborators(String token, String owner, String repo) throws Exception {
        return new JSONArray(get(withToken(BASE + "/repos/" + owner + "/" + repo
                + "/collaborators?per_page=100", token), token));
    }

    public static void addCollaborator(String token, String owner, String repo, String user) throws Exception {
        requestJson("PUT", withToken(BASE + "/repos/" + owner + "/" + repo + "/collaborators/"
                + URLEncoder.encode(user, "UTF-8"), token), token, null);
    }

    public static void removeCollaborator(String token, String owner, String repo, String user) throws Exception {
        requestJson("DELETE", withToken(BASE + "/repos/" + owner + "/" + repo + "/collaborators/"
                + URLEncoder.encode(user, "UTF-8"), token), token, null);
    }

    /** Gitee 的 Release 附件：multipart 上传，失败时由调用方提示。 */
    public static JSONObject uploadAsset(String token, String owner, String repo, long releaseId,
                                         File file, String name) throws Exception {
        String boundary = "----GitPocket" + System.currentTimeMillis();
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(withToken(BASE + "/repos/" + owner + "/" + repo
                    + "/releases/" + releaseId + "/attach_files", token)).openConnection();
            c.setConnectTimeout(20000);
            c.setReadTimeout(600000);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("User-Agent", "GitPocket-Android");
            c.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);

            OutputStream os = c.getOutputStream();
            String head = "--" + boundary + "\r\n"
                    + "Content-Disposition: form-data; name=\"file\"; filename=\"" + name + "\"\r\n"
                    + "Content-Type: application/vnd.android.package-archive\r\n\r\n";
            os.write(head.getBytes(StandardCharsets.UTF_8));
            FileInputStream fis = new FileInputStream(file);
            byte[] buf = new byte[8192];
            int n;
            try {
                while ((n = fis.read(buf)) > 0) os.write(buf, 0, n);
            } finally {
                fis.close();
            }
            os.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
            os.close();

            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String resp = read(in);
            if (code < 200 || code >= 300) {
                throw new Exception("Gitee 附件上传失败（" + code + "）：" + message(resp));
            }
            return new JSONObject(resp);
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static JSONObject requestJson(String method, String url, String token, JSONObject json) throws Exception {
        if ("PATCH".equals(method)) {
            byte[] bytes = json == null ? null : json.toString().getBytes(StandardCharsets.UTF_8);
            Map<String, String> headers = HttpRaw.headers(
                    "Accept", "application/json",
                    "User-Agent", "GitPocket-Android",
                    "Content-Type", "application/json;charset=UTF-8");
            HttpRaw.Response r = HttpRaw.request("PATCH", url, headers, bytes);
            return handleResponse(r.code, r.body);
        }
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(20000);
            c.setReadTimeout(30000);
            c.setRequestMethod(method);
            c.setDoOutput(json != null);
            c.setRequestProperty("Accept", "application/json");
            c.setRequestProperty("User-Agent", "GitPocket-Android");
            if (json != null) {
                byte[] bytes = json.toString().getBytes(StandardCharsets.UTF_8);
                c.setFixedLengthStreamingMode(bytes.length);
                c.setRequestProperty("Content-Type", "application/json;charset=UTF-8");
                OutputStream os = c.getOutputStream();
                os.write(bytes);
                os.close();
            }
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String resp = read(in);
            return handleResponse(code, resp);
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static JSONObject handleResponse(int code, String resp) throws Exception {
        if (code == 401) throw new Exception("Gitee 令牌无效或已过期，请重新登录。");
        if (code == 403) throw new Exception("没有权限：只有仓库所有者或管理员可以执行这个操作。");
        if (code < 200 || code >= 300) {
            throw new Exception("Gitee 返回 " + code + "：" + message(resp));
        }
        return resp == null || resp.trim().isEmpty() ? new JSONObject() : new JSONObject(resp);
    }

    private static String get(String url, String token) throws Exception {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(25000);
            c.setRequestProperty("Accept", "application/json");
            c.setRequestProperty("User-Agent", "GitPocket-Android");
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String body = read(in);
            if (code == 401) throw new Exception("Gitee 令牌无效或已过期，请重新创建一个。");
            if (code == 403) throw new Exception("没有权限：令牌权限不足，或你不是这个仓库的成员。");
            if (code < 200 || code >= 300) {
                throw new Exception("Gitee 返回 " + code + "：" + message(body));
            }
            return body;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static String withToken(String url, String token) {
        try {
            return url + (url.contains("?") ? "&" : "?") + "access_token=" + URLEncoder.encode(token, "UTF-8");
        } catch (Exception e) {
            return url + (url.contains("?") ? "&" : "?") + "access_token=" + token;
        }
    }

    private static String message(String body) {
        try {
            JSONObject o = new JSONObject(body);
            String m = o.optString("message", "");
            if (m.isEmpty()) m = o.optString("error", "");
            if (!m.isEmpty()) return m;
        } catch (Exception ignored) {}
        return body == null ? "" : body.trim();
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
