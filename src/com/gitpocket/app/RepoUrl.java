package com.gitpocket.app;

import java.net.URI;

/** 解析 GitHub / Gitee 仓库地址，供远程、Release、协作页面共用。 */
public final class RepoUrl {
    public String platform = "";
    public String host = "";
    public String owner = "";
    public String repo = "";

    private RepoUrl() {}

    public boolean valid() {
        return !platform.isEmpty() && !owner.isEmpty() && !repo.isEmpty();
    }

    public String fullName() {
        return owner + "/" + repo;
    }

    public String https() {
        return "https://" + host + "/" + owner + "/" + repo + ".git";
    }

    public String web() {
        return "https://" + host + "/" + owner + "/" + repo;
    }

    /** 支持 https、ssh、git@、以及 github.com/owner/repo 这类不带协议的写法。 */
    public static RepoUrl parse(String raw) {
        RepoUrl r = new RepoUrl();
        if (raw == null) return r;
        String s = raw.trim();
        if (s.isEmpty()) return r;
        if (s.startsWith("git@")) {
            int c = s.indexOf(':');
            if (c < 4) return r;
            String host = s.substring(4, c);
            String path = s.substring(c + 1);
            return fromParts(r, host, path);
        }
        if (!s.contains("://")) {
            if (s.startsWith("//")) s = "https:" + s;
            else s = "https://" + s;
        }
        try {
            URI u = new URI(s);
            String host = u.getHost();
            if (host == null) return r;
            return fromParts(r, host, u.getPath());
        } catch (Exception e) {
            return r;
        }
    }

    /** 用户输入 owner/repo 时默认按 GitHub 解析。 */
    public static RepoUrl parseLoose(String raw) {
        RepoUrl r = parse(raw);
        if (r.valid()) return r;
        if (raw == null) return r;
        String s = raw.trim();
        if (s.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")) {
            return fromParts(r, "github.com", "/" + s);
        }
        return r;
    }

    private static RepoUrl fromParts(RepoUrl r, String host, String path) {
        if (host == null) return r;
        host = host.toLowerCase();
        String platform = "";
        if (host.equals("github.com") || host.equals("www.github.com")) platform = "github";
        else if (host.equals("gitee.com") || host.equals("www.gitee.com")) platform = "gitee";
        if (platform.isEmpty()) return r;
        if (path == null) return r;
        path = path.replaceAll("^/+", "");
        if (path.endsWith(".git")) path = path.substring(0, path.length() - 4);
        if (path.endsWith("/")) path = path.substring(0, path.length() - 1);
        String[] p = path.split("/");
        if (p.length < 2 || p[0].isEmpty() || p[1].isEmpty()) return r;
        r.platform = platform;
        r.host = platform.equals("gitee") ? "gitee.com" : "github.com";
        r.owner = p[0];
        r.repo = p[1];
        return r;
    }
}
