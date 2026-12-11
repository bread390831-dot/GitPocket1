package com.gitpocket.app;

import android.content.Context;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/** 所有 Git 操作都通过 Termux 里的 git 命令完成。 */
public final class GitService {

    private GitService() {}

    // ---------------- 数据模型 ----------------

    public static class GitError extends Exception {
        public boolean dubious;
        public GitError(String m) { super(m); }
        public GitError(String m, boolean dubious) { super(m); this.dubious = dubious; }
    }

    public static class FileItem {
        public String path;
        public String orig;
        public String label;
        public char x;
        public char y;
        public boolean untracked;
        public boolean conflicted;

        public boolean staged() {
            return !untracked && !conflicted && x != ' ' && x != '?';
        }

        public boolean unstaged() {
            return !untracked && !conflicted && y != ' ' && y != '?';
        }
    }

    public static class Status {
        public String branch = "";
        public String root = "";
        public String upstream = "";
        public boolean hasHead;
        public int ahead;
        public int behind;
        public int stagedCount;
        public int unstagedCount;
        public int untrackedCount;
        public int conflictCount;
        public List<FileItem> files = new ArrayList<>();
    }

    public static class BranchItem {
        public String name;
        public boolean current;
        public boolean remote;
        public String upstream = "";
    }

    public static class CommitItem {
        public String hash = "";
        public String shortHash = "";
        public String author = "";
        public String date = "";
        public String subject = "";
        public String refs = "";
    }

    public static class CommitDetail {
        public CommitItem commit;
        public String body = "";
        public String parents = "";
        public List<FileItem> files = new ArrayList<>();
    }

    public static class RemoteItem {
        public String name;
        public String url;
    }

    public static class DirListing {
        public String path;
        public String top = "";
        public List<BranchItem> dirs = new ArrayList<>();
    }

    public static class FileContent {
        public String text = "";
        public long size;
        public boolean binary;
        public boolean truncated;
        public boolean missing;
    }

    public static class SshInfo {
        public boolean installed;
        public String publicKey = "";
    }

    // ---------------- 底层执行 ----------------

    private static String run(Context c, String repo, String body, long timeout) throws GitError {
        String pre = "cd " + q(repo) + " 2>/dev/null || { echo __NODIR__; exit 0; }\n";
        TermuxClient.Result r;
        try {
            r = TermuxClient.get(c).execSync(pre + body, timeout);
        } catch (TermuxClient.TermuxException e) {
            throw new GitError(e.getMessage());
        }
        if (r.out.contains("__NODIR__")) throw new GitError("无法进入目录：" + repo);
        return r.out;
    }

    private static void runOk(Context c, String repo, String body, long timeout) throws GitError {
        requireOk(runResult(c, repo, body, timeout));
    }

    private static String q(String s) { return TermuxClient.q(s); }

    private static String quoteAll(List<String> paths) {
        StringBuilder sb = new StringBuilder();
        for (String p : paths) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(q(p));
        }
        return sb.toString();
    }

    private static void requireOk(TermuxClient.Result r) throws GitError {
        if (r.code != 0) throw new GitError(clean(r.out));
    }

    private static String clean(String out) {
        if (out == null) return "git 命令执行失败";
        String s = out.trim();
        if (s.isEmpty()) return "git 命令执行失败";
        s = s.replace("fatal: ", "").replace("error: ", "");
        if (s.length() > 4000) s = s.substring(s.length() - 4000);
        return s;
    }

    public static String runRaw(Context c, String body, long timeout) throws GitError {
        return runResultRaw(c, body, timeout).out;
    }

    private static TermuxClient.Result runResultRaw(Context c, String body, long timeout) throws GitError {
        try {
            return TermuxClient.get(c).execSync(body, timeout);
        } catch (TermuxClient.TermuxException e) {
            throw new GitError(e.getMessage());
        }
    }

    private static String section(String out, String name, String end) {
        String start = "@@" + name + "@@";
        int i = out.indexOf(start);
        if (i < 0) return "";
        i += start.length();
        while (i < out.length() && (out.charAt(i) == '\n' || out.charAt(i) == '\r')) i++;
        int j = out.indexOf("\n@@" + end + "@@", i);
        if (j < 0) j = out.length();
        return out.substring(i, j);
    }

    private static String firstLine(String s) {
        int i = s.indexOf('\n');
        return (i < 0 ? s : s.substring(0, i)).trim();
    }

    // ---------------- 仓库 ----------------

    /** 校验并返回仓库根目录；不是 Git 仓库则抛错。 */
    public static String repoRoot(Context c, String path) throws GitError {
        String body = "cd " + q(path) + " 2>/dev/null || { echo __NO__; exit 0; }\n"
                + "git rev-parse --show-toplevel 2>&1 || true\n";
        String out = runRaw(c, body, 20000);
        if (out.contains("__NO__")) throw new GitError("目录不存在或无法访问：" + path);
        if (isDubious(out)) throw new GitError(clean(out), true);
        String root = firstLine(out.replace("__NO__", ""));
        if (root.isEmpty()) throw new GitError("这个文件夹不是 Git 仓库。");
        if (root.contains("fatal:") || root.contains("error:")) throw new GitError(clean(root));
        return root;
    }

    public static boolean isDubious(String s) {
        return s != null && s.contains("dubious ownership");
    }

    /** 让 Termux 里的 git 信任这个目录（只写 safe.directory，不改仓库内容）。 */
    public static void trustRepo(Context c, String repo) throws GitError {
        String body = "d=$(cd " + q(repo) + " 2>/dev/null && pwd -P) || { echo '__NO__'; exit 0; }\n"
                + "git config --global --add safe.directory \"$d\" 2>&1 || { echo '__FAIL__'; exit 1; }\n"
                + "echo '@@TRUSTED@@'\n";
        String out = runRaw(c, body, 20000);
        if (!out.contains("@@TRUSTED@@")) throw new GitError(clean(out));
    }

    public static Status status(Context c, String repo) throws GitError {
        String body = "printf '@@T@@\\n'\n"
                + "git rev-parse --show-toplevel 2>&1 || true\n"
                + "printf '@@B@@\\n'\n"
                + "git symbolic-ref --short HEAD 2>/dev/null || git rev-parse --short HEAD 2>/dev/null || true\n"
                + "printf '@@H@@\\n'\n"
                + "git rev-parse --verify -q HEAD >/dev/null && echo 1 || echo 0\n"
                + "printf '@@U@@\\n'\n"
                + "git rev-parse --abbrev-ref --symbolic-full-name '@{u}' 2>/dev/null || true\n"
                + "printf '@@A@@\\n'\n"
                + "git rev-list --left-right --count '@{u}...HEAD' 2>/dev/null || true\n"
                + "printf '@@S@@\\n'\n"
                + "git status --porcelain=v1 -z --untracked-files=all 2>&1 || true\n"
                + "printf '\\n@@E@@\\n'\n";
        String out = run(c, repo, body, 30000);

        String top = section(out, "T", "B").trim();
        if (isDubious(top)) throw new GitError(clean(top), true);
        if (top.isEmpty()) throw new GitError("这个文件夹不是 Git 仓库。");
        if (top.contains("fatal:") || top.contains("error:")) throw new GitError(clean(top));
        if (out.contains("fatal:") || out.contains("error: ")) {
            throw new GitError(clean(out));
        }

        Status st = new Status();
        st.root = firstLine(top);
        st.branch = firstLine(section(out, "B", "H"));
        if (st.branch.startsWith("@@") || st.branch.contains("@@")) {
            throw new GitError("读取仓库状态失败，请刷新重试。");
        }
        st.hasHead = "1".equals(firstLine(section(out, "H", "U")));
        st.upstream = firstLine(section(out, "U", "A"));
        if (st.upstream.contains("fatal") || st.upstream.contains("error")) st.upstream = "";

        String ab = section(out, "A", "S").trim();
        if (!ab.isEmpty()) {
            String[] p = ab.split("\\s+");
            if (p.length >= 2) {
                try {
                    st.behind = Integer.parseInt(p[0]);
                    st.ahead = Integer.parseInt(p[1]);
                } catch (Exception ignored) {}
            }
        }

        String stxt = section(out, "S", "E");
        List<FileItem> files = parseStatus(stxt);
        st.files = files;
        for (FileItem f : files) {
            if (f.conflicted) st.conflictCount++;
            else if (f.untracked) st.untrackedCount++;
            else {
                if (f.staged()) st.stagedCount++;
                if (f.unstaged()) st.unstagedCount++;
            }
        }
        return st;
    }

    private static List<FileItem> parseStatus(String s) {
        List<FileItem> list = new ArrayList<>();
        if (s == null) return list;
        String[] toks = s.split("\u0000", -1);
        for (int i = 0; i < toks.length; i++) {
            String rec = toks[i];
            if (rec == null) continue;
            if (rec.startsWith("\n")) rec = rec.substring(1);
            if (rec.length() < 4) continue;
            char x = rec.charAt(0);
            char y = rec.charAt(1);
            if (x == '@' || y == '@') continue;
            String path = rec.substring(3);
            if (path.isEmpty() || path.startsWith("@@")) continue;
            FileItem f = new FileItem();
            f.x = x;
            f.y = y;
            f.path = path;
            String pair = "" + x + y;
            f.conflicted = pair.equals("UU") || pair.equals("AA") || pair.equals("DD")
                    || pair.equals("AU") || pair.equals("UA") || pair.equals("DU") || pair.equals("UD");
            f.untracked = x == '?' && y == '?';
            if (x == 'R' || x == 'C' || y == 'R' || y == 'C') {
                if (i + 1 < toks.length) {
                    f.orig = toks[++i];
                }
            }
            f.label = labelOf(f);
            list.add(f);
        }
        return list;
    }

    private static String labelOf(FileItem f) {
        if (f.conflicted) return "冲突";
        if (f.untracked) return "新文件";
        char ch = (f.x != ' ' && f.x != '?') ? f.x : f.y;
        switch (ch) {
            case 'A': return "新增";
            case 'M': return "修改";
            case 'D': return "删除";
            case 'R': return "重命名";
            case 'C': return "复制";
            case 'T': return "类型";
            default: return "更改";
        }
    }

    // ---------------- 暂存 / 提交 ----------------

    public static void stage(Context c, String repo, List<String> paths) throws GitError {
        runOk(c, repo, "git add -- " + quoteAll(paths) + " 2>&1\n", 30000);
    }

    public static void unstage(Context c, String repo, List<String> paths) throws GitError {
        String p = quoteAll(paths);
        String body = "if git rev-parse --verify -q HEAD >/dev/null 2>&1; then\n"
                + "  git restore --staged -- " + p + " 2>/dev/null || git reset -q HEAD -- " + p + "\n"
                + "else\n"
                + "  git read-tree --empty\n"
                + "fi\n";
        runOk(c, repo, body, 30000);
    }

    public static void discard(Context c, String repo, List<String> paths) throws GitError {
        String p = quoteAll(paths);
        runOk(c, repo, "git restore -- " + p + " 2>/dev/null || git checkout -- " + p + " 2>&1\n", 30000);
    }

    public static void cleanUntracked(Context c, String repo, List<String> paths) throws GitError {
        runOk(c, repo, "git clean -fd -- " + quoteAll(paths) + " 2>&1\n", 30000);
    }

    public static void commit(Context c, String repo, String message, boolean amend) throws GitError {
        String body;
        if (amend) {
            body = message.trim().isEmpty()
                    ? "git commit --amend --no-edit 2>&1\n"
                    : "git commit --amend -m " + q(message) + " 2>&1\n";
        } else {
            body = "git commit -m " + q(message) + " 2>&1\n";
        }
        runOk(c, repo, body, 30000);
    }

    // ---------------- 远程 ----------------

    public static void push(Context c, String repo) throws GitError {
        String body = "up=$(git rev-parse --abbrev-ref --symbolic-full-name '@{u}' 2>/dev/null)\n"
                + "if [ -z \"$up\" ]; then\n"
                + "  br=$(git symbolic-ref --short HEAD 2>/dev/null)\n"
                + "  if [ -z \"$br\" ]; then echo '__NOBR__'; exit 0; fi\n"
                + "  git push -u origin \"$br\" 2>&1\n"
                + "else\n"
                + "  git push 2>&1\n"
                + "fi\n";
        TermuxClient.Result r = runResult(c, repo, body, 600000);
        if (r.out.contains("__NOBR__")) throw new GitError("当前不在任何分支上，无法推送。");
        if (r.code != 0) {
            String m = clean(r.out);
            if (m.contains("could not read Username") || m.contains("Authentication failed")
                    || m.contains("terminal prompts disabled")) {
                m += "\n\n提示：请先在“GitHub 账号”里登录，或检查网络与仓库地址。";
            }
            throw new GitError(m);
        }
    }

    public static void pull(Context c, String repo) throws GitError {
        String body = "up=$(git rev-parse --abbrev-ref --symbolic-full-name '@{u}' 2>/dev/null)\n"
                + "if [ -z \"$up\" ]; then echo '__NOUP__'; exit 0; fi\n"
                + "git pull --no-edit 2>&1\n";
        TermuxClient.Result r = runResult(c, repo, body, 600000);
        if (r.out.contains("__NOUP__")) throw new GitError("当前分支没有上游分支，请先推送一次或手动设置远程。");
        if (r.code != 0) throw new GitError(clean(r.out));
    }

    public static void fetchAll(Context c, String repo) throws GitError {
        runOk(c, repo, "git fetch --all --prune 2>&1\n", 600000);
    }

    public static String originUrl(Context c, String repo) throws GitError {
        String body = "git config --get remote.origin.url 2>&1 || true\n";
        String out = run(c, repo, body, 20000);
        if (isDubious(out)) throw new GitError(clean(out), true);
        return firstLine(out);
    }

    public static List<RemoteItem> remotes(Context c, String repo) throws GitError {
        String out = run(c, repo, "printf '@@R@@\\n'; git remote -v 2>/dev/null || true; printf '@@E@@\\n'\n", 20000);
        String sec = section(out, "R", "E");
        List<RemoteItem> list = new ArrayList<>();
        for (String line : sec.split("\n")) {
            line = line.trim();
            if (line.isEmpty()) continue;
            String[] p = line.split("\\s+");
            if (p.length < 2) continue;
            String name = p[0];
            String url = p[1];
            boolean fetch = line.contains("(fetch)");
            RemoteItem existing = null;
            for (RemoteItem it : list) if (it.name.equals(name)) existing = it;
            if (existing == null) {
                RemoteItem it = new RemoteItem();
                it.name = name;
                it.url = url;
                list.add(it);
            } else if (fetch) {
                existing.url = url;
            }
        }
        return list;
    }

    public static void addRemote(Context c, String repo, String name, String url) throws GitError {
        runOk(c, repo, "git remote add " + q(name) + " " + q(url) + " 2>&1\n", 30000);
    }

    public static void setRemoteUrl(Context c, String repo, String name, String url) throws GitError {
        runOk(c, repo, "git remote set-url " + q(name) + " " + q(url) + " 2>&1\n", 30000);
    }

    public static void removeRemote(Context c, String repo, String name) throws GitError {
        runOk(c, repo, "git remote remove " + q(name) + " 2>&1\n", 30000);
    }

    // ---------------- 分支 ----------------

    public static List<BranchItem> branches(Context c, String repo) throws GitError {
        String body = "printf '@@L@@\\n'\n"
                + "git branch --format='%(refname:short)|%(HEAD)|%(upstream:short)' 2>/dev/null || true\n"
                + "printf '@@R@@\\n'\n"
                + "git branch -r --format='%(refname:short)' 2>/dev/null || true\n"
                + "printf '@@E@@\\n'\n";
        String out = run(c, repo, body, 30000);
        List<BranchItem> list = new ArrayList<>();
        for (String line : section(out, "L", "R").split("\n")) {
            line = line.trim();
            if (line.isEmpty()) continue;
            String[] p = line.split("\\|", -1);
            if (p.length < 2) continue;
            BranchItem b = new BranchItem();
            b.name = p[0];
            b.current = "*".equals(p[1].trim());
            b.upstream = p.length > 2 ? p[2] : "";
            list.add(b);
        }
        for (String line : section(out, "R", "E").split("\n")) {
            line = line.trim();
            if (line.isEmpty() || line.contains("HEAD ->") || line.endsWith("/HEAD")) continue;
            BranchItem b = new BranchItem();
            b.name = line;
            b.remote = true;
            list.add(b);
        }
        return list;
    }

    public static void switchBranch(Context c, String repo, String name) throws GitError {
        runOk(c, repo, "git switch " + q(name) + " 2>&1\n", 60000);
    }

    public static void createBranch(Context c, String repo, String name) throws GitError {
        runOk(c, repo, "git switch -c " + q(name) + " 2>&1\n", 60000);
    }

    public static void createTrackingBranch(Context c, String repo, String local, String remote) throws GitError {
        runOk(c, repo, "git switch -c " + q(local) + " --track " + q(remote) + " 2>&1\n", 60000);
    }

    public static void deleteBranch(Context c, String repo, String name, boolean force) throws GitError {
        runOk(c, repo, "git branch " + (force ? "-D " : "-d ") + q(name) + " 2>&1\n", 30000);
    }

    public static void merge(Context c, String repo, String name) throws GitError {
        runOk(c, repo, "git merge --no-edit " + q(name) + " 2>&1\n", 60000);
    }

    // ---------------- 历史 ----------------

    public static List<CommitItem> log(Context c, String repo, int limit) throws GitError {
        String body = "git log -n " + limit
                + " --date=format:'%Y-%m-%d %H:%M' --pretty=format:'%H%x1f%h%x1f%an%x1f%ad%x1f%s%x1f%D' 2>/dev/null || true\n";
        return parseLog(run(c, repo, body, 60000));
    }

    public static List<CommitItem> fileLog(Context c, String repo, String path, int limit) throws GitError {
        String body = "git log --follow -n " + limit
                + " --date=format:'%Y-%m-%d %H:%M' --pretty=format:'%H%x1f%h%x1f%an%x1f%ad%x1f%s%x1f%D' -- "
                + q(path) + " 2>/dev/null || true\n";
        return parseLog(run(c, repo, body, 60000));
    }

    private static List<CommitItem> parseLog(String out) {
        List<CommitItem> list = new ArrayList<>();
        for (String line : out.split("\n")) {
            if (line.trim().isEmpty()) continue;
            String[] p = line.split("\u001f", -1);
            if (p.length < 5) continue;
            CommitItem it = new CommitItem();
            it.hash = p[0];
            it.shortHash = p[1];
            it.author = p[2];
            it.date = p[3];
            it.subject = p[4];
            it.refs = p.length > 5 ? p[5] : "";
            list.add(it);
        }
        return list;
    }

    public static CommitDetail commitDetail(Context c, String repo, String hash) throws GitError {
        String body = "git show -s --date=format:'%Y-%m-%d %H:%M'"
                + " --format='%H%x1f%h%x1f%an%x1f%ae%x1f%ad%x1f%P%x1f%s%x1f%B' " + q(hash) + " 2>&1\n"
                + "printf '\\n@@F@@\\n'\n"
                + "git show --name-status --format='' -M " + q(hash) + " 2>&1\n";
        String out = run(c, repo, body, 60000);
        CommitDetail d = new CommitDetail();
        int fi = out.indexOf("\n@@F@@");
        String meta = fi >= 0 ? out.substring(0, fi) : out;
        String[] p = meta.split("\u001f", 8);
        CommitItem it = new CommitItem();
        if (p.length > 0) it.hash = p[0].trim();
        if (p.length > 1) it.shortHash = p[1].trim();
        if (p.length > 2) it.author = p[2].trim();
        if (p.length > 5) d.parents = p[5].trim();
        if (p.length > 6) it.subject = p[6].trim();
        if (p.length > 7) d.body = p[7].trim();
        if (p.length > 4) it.date = p[4].trim();
        it.refs = "";
        d.commit = it;

        if (fi >= 0) {
            String fsec = out.substring(fi + 6);
            for (String line : fsec.split("\n")) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("@@")) continue;
                String[] q = line.split("\t");
                if (q.length < 2) continue;
                FileItem f = new FileItem();
                String code = q[0];
                if (q.length >= 3 && (code.startsWith("R") || code.startsWith("C"))) {
                    f.orig = q[1];
                    f.path = q[2];
                } else {
                    f.path = q[1];
                }
                f.label = commitLabel(code);
                d.files.add(f);
            }
        }
        return d;
    }

    private static String commitLabel(String code) {
        if (code.isEmpty()) return "更改";
        switch (code.charAt(0)) {
            case 'A': return "新增";
            case 'M': return "修改";
            case 'D': return "删除";
            case 'R': return "重命名";
            case 'C': return "复制";
            case 'T': return "类型";
            default: return "更改";
        }
    }

    public static String diff(Context c, String repo, String path, boolean staged, String hash, boolean untracked) throws GitError {
        String body;
        if (hash != null && !hash.isEmpty()) {
            body = "git show --no-color --format= " + q(hash) + " -- " + q(path);
        } else if (untracked) {
            body = "git diff --no-color --no-index -- /dev/null " + q(path);
        } else {
            body = "git diff --no-color " + (staged ? "--cached " : "") + "-- " + q(path);
        }
        body += " 2>&1 | head -c 500000\n";
        return run(c, repo, body, 60000);
    }

    // ---------------- 克隆 / 新建 / 目录 ----------------

    public static void cloneRepo(Context c, String url, String dest) throws GitError {
        String body = "mkdir -p " + q(parentOf(dest)) + " 2>/dev/null || true\n"
                + "git clone --progress -- " + q(url) + " " + q(dest) + " 2>&1\n";
        TermuxClient.Result r;
        try {
            r = TermuxClient.get(c).execSync(body, 600000);
        } catch (TermuxClient.TermuxException e) {
            throw new GitError(e.getMessage());
        }
        if (r.code != 0) {
            String m = clean(r.out);
            if (m.contains("could not read Username") || m.contains("Authentication failed")) {
                m += "\n\n提示：私有仓库请先在“GitHub 账号”里登录。";
            }
            throw new GitError(m);
        }
    }

    public static void initRepo(Context c, String dir) throws GitError {
        String body = "mkdir -p " + q(dir) + " && git -C " + q(dir) + " init -b main 2>&1\n"
                + "rc=$?\n"
                + "if [ $rc -eq 0 ]; then\n"
                + "  d=$(cd " + q(dir) + " 2>/dev/null && pwd -P) 2>/dev/null\n"
                + "  if [ -n \"$d\" ]; then git config --global --add safe.directory \"$d\" 2>/dev/null || true; fi\n"
                + "fi\n"
                + "exit $rc\n";
        TermuxClient.Result r;
        try {
            r = TermuxClient.get(c).execSync(body, 30000);
        } catch (TermuxClient.TermuxException e) {
            throw new GitError(e.getMessage());
        }
        if (r.code != 0) throw new GitError(clean(r.out));
    }

    public static DirListing listDir(Context c, String path) throws GitError {
        String body = "cd " + q(path) + " 2>/dev/null || { echo '@@ERR@@'; exit 0; }\n"
                + "printf '@@P@@\\n'; pwd\n"
                + "printf '@@T@@\\n'; git rev-parse --show-toplevel 2>/dev/null || true\n"
                + "printf '@@D@@\\n'\n"
                + "for d in */; do\n"
                + "  [ -d \"$d\" ] || continue\n"
                + "  d=${d%/}\n"
                + "  if [ -d \"$d/.git\" ]; then printf 'R|%s\\n' \"$d\"; else printf 'D|%s\\n' \"$d\"; fi\n"
                + "done\n"
                + "printf '@@E@@\\n'\n";
        String out = runRaw(c, body, 30000);
        if (out.contains("@@ERR@@")) throw new GitError("无法进入目录：" + path);

        DirListing d = new DirListing();
        d.path = firstLine(section(out, "P", "T"));
        d.top = firstLine(section(out, "T", "D"));
        if (d.top.contains("fatal") || d.top.contains("error")) d.top = "";
        for (String line : section(out, "D", "E").split("\n")) {
            line = line.trim();
            if (line.length() < 3) continue;
            String[] p = line.split("\\|", 2);
            if (p.length < 2) continue;
            BranchItem b = new BranchItem();
            b.name = p[1];
            b.remote = "R".equals(p[0]);
            d.dirs.add(b);
        }
        return d;
    }

    private static String parentOf(String path) {
        int i = path.lastIndexOf('/');
        if (i <= 0) return "/";
        return path.substring(0, i);
    }

    // ---------------- 文件读写 / 冲突 ----------------

    /** 读取工作区文件（最多 600 KB），用于内置编辑器。 */
    public static FileContent readFile(Context c, String repo, String path) throws GitError {
        String body = "if [ ! -f " + q(path) + " ]; then echo '__NOFILE__'; exit 0; fi\n"
                + "wc -c < " + q(path) + "\n"
                + "head -c 400000 -- " + q(path) + "\n";
        String out = run(c, repo, body, 60000);
        FileContent fc = new FileContent();
        if (out.contains("__NOFILE__")) {
            fc.missing = true;
            return fc;
        }
        int nl = out.indexOf('\n');
        if (nl < 0) {
            fc.text = out;
            return fc;
        }
        try {
            fc.size = Long.parseLong(out.substring(0, nl).trim());
        } catch (Exception e) {
            fc.size = out.length();
        }
        fc.text = out.substring(nl + 1);
        fc.truncated = fc.size > 400000;
        int check = Math.min(fc.text.length(), 8000);
        fc.binary = fc.text.substring(0, check).indexOf('\u0000') >= 0;
        return fc;
    }

    /** 把 App 侧临时文件写回仓库；stage=true 时顺便 git add（用于冲突标记解决）。 */
    public static void saveFile(Context c, String repo, String path, String tmpPath, boolean stage) throws GitError {
        String body = "mkdir -p \"$(dirname " + q(path) + ")\" 2>/dev/null || true\n"
                + "cp -f -- " + q(tmpPath) + " " + q(path) + " 2>&1 || { echo '__COPY_FAIL__'; exit 1; }\n"
                + "rc=0\n";
        if (stage) {
            body += "git add -- " + q(path) + " 2>&1\nrc=$?\n";
        }
        body += "echo '@@SAVED@@'\nexit $rc\n";
        TermuxClient.Result r = runResult(c, repo, body, 60000);
        if (r.code != 0 || !r.out.contains("@@SAVED@@")) throw new GitError(clean(r.out));
    }

    /** 冲突时整文件采用我方/对方版本，并标记为已解决。 */
    public static void resolveWith(Context c, String repo, String path, boolean ours) throws GitError {
        String body = "rc=0\n"
                + "git checkout --" + (ours ? "ours" : "theirs") + " -- " + q(path) + " 2>&1\n"
                + "rc=$?\n"
                + "if [ $rc -eq 0 ]; then git add -- " + q(path) + " 2>&1; rc=$?; fi\n"
                + "exit $rc\n";
        runOk(c, repo, body, 60000);
    }

    // ---------------- Tag / 上游 / 忽略文件 ----------------

    public static List<String> tags(Context c, String repo) throws GitError {
        String out = run(c, repo, "git tag --sort=-creatordate 2>/dev/null | head -100\n", 30000);
        List<String> list = new ArrayList<>();
        for (String line : out.split("\n")) {
            line = line.trim();
            if (!line.isEmpty() && !line.startsWith("@@")) list.add(line);
        }
        return list;
    }

    /** 创建 tag；message 为空时创建轻量 tag。 */
    public static void createTag(Context c, String repo, String name, String message) throws GitError {
        String body = message == null || message.trim().isEmpty()
                ? "git tag " + q(name) + " 2>&1\n"
                : "git tag -a " + q(name) + " -m " + q(message.trim()) + " 2>&1\n";
        runOk(c, repo, body, 30000);
    }

    public static void pushTag(Context c, String repo, String name) throws GitError {
        runOk(c, repo, "git push origin refs/tags/" + q(name) + " 2>&1\n", 120000);
    }

    public static void deleteTag(Context c, String repo, String name, boolean remote) throws GitError {
        String body = "git tag -d " + q(name) + " 2>&1\n";
        if (remote) body += "git push origin :refs/tags/" + q(name) + " 2>&1\n";
        runOk(c, repo, body, 60000);
    }

    public static boolean hasRemote(Context c, String repo, String name) throws GitError {
        String out = run(c, repo, "git remote 2>/dev/null || true\n", 20000);
        for (String line : out.split("\n")) {
            if (line.trim().equals(name)) return true;
        }
        return false;
    }

    public static String remoteUrl(Context c, String repo, String name) throws GitError {
        String out = run(c, repo, "git remote get-url " + q(name) + " 2>/dev/null || true\n", 20000);
        return firstLine(out);
    }

    /** 从上游仓库同步当前分支（fetch + merge）。 */
    public static String syncUpstream(Context c, String repo) throws GitError {
        String body = "if ! git remote get-url upstream >/dev/null 2>&1; then echo '__NOUPSTREAM__'; exit 0; fi\n"
                + "git fetch upstream --prune 2>&1 || exit $?\n"
                + "br=$(git symbolic-ref --short HEAD 2>/dev/null)\n"
                + "if [ -z \"$br\" ]; then echo '__NOBR__'; exit 0; fi\n"
                + "if git rev-parse --verify -q \"upstream/$br\" >/dev/null 2>&1; then\n"
                + "  git merge --no-edit \"upstream/$br\" 2>&1\n"
                + "else\n"
                + "  def=$(git symbolic-ref --short refs/remotes/upstream/HEAD 2>/dev/null | sed 's#^upstream/##')\n"
                + "  if [ -z \"$def\" ]; then echo '__NOBRANCH__'; exit 0; fi\n"
                + "  git merge --no-edit \"upstream/$def\" 2>&1\n"
                + "fi\n";
        TermuxClient.Result r = runResult(c, repo, body, 300000);
        if (r.out.contains("__NOUPSTREAM__")) throw new GitError("还没有上游远程 upstream，请先添加上游地址。");
        if (r.out.contains("__NOBR__")) throw new GitError("当前不在任何分支上，无法同步。");
        if (r.out.contains("__NOBRANCH__")) throw new GitError("上游仓库没有同名分支，也没有默认分支。");
        if (r.code != 0) throw new GitError(clean(r.out));
        return r.out.trim();
    }

    // ---------------- SSH ----------------

    public static SshInfo sshInfo(Context c) throws GitError {
        String body = "printf '@@K@@\n'\n"
                + "if command -v ssh-keygen >/dev/null 2>&1; then echo 1; else echo 0; fi\n"
                + "printf '@@P@@\n'\n"
                + "for f in id_ed25519.pub id_rsa.pub id_ecdsa.pub; do\n"
                + "  if [ -f \"$HOME/.ssh/$f\" ]; then cat \"$HOME/.ssh/$f\"; break; fi\n"
                + "done\n"
                + "printf '@@E@@\n'\n";
        String out = runRaw(c, body, 20000);
        SshInfo si = new SshInfo();
        si.installed = "1".equals(firstLine(section(out, "K", "P")));
        si.publicKey = section(out, "P", "E").trim();
        return si;
    }

    /** 生成 ed25519 密钥（已有则不覆盖），返回公钥。 */
    public static String generateSshKey(Context c) throws GitError {
        String body = "mkdir -p \"$HOME/.ssh\" 2>/dev/null || true\n"
                + "chmod 700 \"$HOME/.ssh\" 2>/dev/null || true\n"
                + "if [ ! -f \"$HOME/.ssh/id_ed25519\" ]; then\n"
                + "  email=$(git config --global --get user.email 2>/dev/null)\n"
                + "  [ -n \"$email\" ] || email='gitpocket@localhost'\n"
                + "  ssh-keygen -t ed25519 -N '' -f \"$HOME/.ssh/id_ed25519\" -C \"$email\" >/dev/null 2>&1\n"
                + "  rc=$?\n"
                + "  [ $rc -eq 0 ] || { echo '__FAIL__'; exit $rc; }\n"
                + "fi\n"
                + "chmod 600 \"$HOME/.ssh/id_ed25519\" 2>/dev/null || true\n"
                + "if [ ! -f \"$HOME/.ssh/id_ed25519.pub\" ] && [ -f \"$HOME/.ssh/id_ed25519\" ]; then\n"
                + "  ssh-keygen -y -f \"$HOME/.ssh/id_ed25519\" > \"$HOME/.ssh/id_ed25519.pub\" 2>/dev/null || true\n"
                + "fi\n"
                + "cat \"$HOME/.ssh/id_ed25519.pub\" 2>/dev/null || true\n"
                + "echo '@@DONE@@'\n";
        TermuxClient.Result r = runResultRaw(c, body, 60000);
        if (r.code != 0 || !r.out.contains("@@DONE@@")) {
            throw new GitError(clean(r.out));
        }
        return r.out.replace("@@DONE@@", "").trim();
    }

    public static String testSsh(Context c) throws GitError {
        String body = "ssh -o StrictHostKeyChecking=accept-new -o ConnectTimeout=15 -o BatchMode=yes -T git@github.com 2>&1 || true\n";
        return runRaw(c, body, 45000).trim();
    }

    // ---------------- 身份 / 凭据 ----------------

    public static String[] identity(Context c) throws GitError {
        String body = "printf '@@N@@\\n'; git config --global --get user.name 2>/dev/null || true\n"
                + "printf '@@M@@\\n'; git config --global --get user.email 2>/dev/null || true\n"
                + "printf '@@E@@\\n'\n";
        String out = runRaw(c, body, 20000);
        return new String[]{firstLine(section(out, "N", "M")), firstLine(section(out, "M", "E"))};
    }

    public static void setIdentity(Context c, String name, String email) throws GitError {
        StringBuilder body = new StringBuilder();
        if (name != null && !name.trim().isEmpty()) {
            body.append("git config --global user.name ").append(q(name.trim())).append(" 2>&1\n");
        }
        if (email != null && !email.trim().isEmpty()) {
            body.append("git config --global user.email ").append(q(email.trim())).append(" 2>&1\n");
        }
        body.append("echo OK\n");
        String out = runRaw(c, body.toString(), 20000);
        if (!out.contains("OK")) throw new GitError(clean(out));
    }

    /** 把 GitHub 账号令牌写入 Termux 的 git 凭据文件。 */
    public static void saveGitHubCredential(Context c, String user, String token) throws GitError {
        String u = enc(user);
        String t = enc(token);
        String body = "git config --global credential.helper store 2>&1\n"
                + "f=\"$HOME/.git-credentials\"\n"
                + "touch \"$f\" 2>/dev/null || true\n"
                + "grep -v 'github.com' \"$f\" > \"$f.tmp\" 2>/dev/null || true\n"
                + "printf '%s\\n' " + q("https://" + u + ":" + t + "@github.com") + " >> \"$f.tmp\"\n"
                + "mv \"$f.tmp\" \"$f\"\n"
                + "chmod 600 \"$f\" 2>/dev/null || true\n"
                + "echo OK\n";
        String out = runRaw(c, body, 30000);
        if (!out.contains("OK")) throw new GitError(clean(out));
    }

    public static void clearGitHubCredential(Context c) throws GitError {
        String body = "f=\"$HOME/.git-credentials\"\n"
                + "if [ -f \"$f\" ]; then grep -v 'github.com' \"$f\" > \"$f.tmp\" 2>/dev/null; mv \"$f.tmp\" \"$f\"; fi\n"
                + "echo OK\n";
        String out = runRaw(c, body, 20000);
        if (!out.contains("OK")) throw new GitError(clean(out));
    }

    /** 把 Gitee 令牌写入 Termux 的 git 凭据文件。 */
    public static void saveGiteeCredential(Context c, String user, String token) throws GitError {
        String u = enc(user);
        String t = enc(token);
        String body = "git config --global credential.helper store 2>&1\n"
                + "f=\"$HOME/.git-credentials\"\n"
                + "touch \"$f\" 2>/dev/null || true\n"
                + "grep -v 'gitee.com' \"$f\" > \"$f.tmp\" 2>/dev/null || true\n"
                + "printf '%s\\n' " + q("https://" + u + ":" + t + "@gitee.com") + " >> \"$f.tmp\"\n"
                + "mv \"$f.tmp\" \"$f\"\n"
                + "chmod 600 \"$f\" 2>/dev/null || true\n"
                + "echo OK\n";
        String out = runRaw(c, body, 30000);
        if (!out.contains("OK")) throw new GitError(clean(out));
    }

    public static void clearGiteeCredential(Context c) throws GitError {
        String body = "f=\"$HOME/.git-credentials\"\n"
                + "if [ -f \"$f\" ]; then grep -v 'gitee.com' \"$f\" > \"$f.tmp\" 2>/dev/null; mv \"$f.tmp\" \"$f\"; fi\n"
                + "echo OK\n";
        String out = runRaw(c, body, 20000);
        if (!out.contains("OK")) throw new GitError(clean(out));
    }

    private static String enc(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            return s;
        }
    }

    private static TermuxClient.Result runResult(Context c, String repo, String body, long timeout) throws GitError {
        String pre = "cd " + q(repo) + " 2>/dev/null || { echo __NODIR__; exit 0; }\n";
        TermuxClient.Result r;
        try {
            r = TermuxClient.get(c).execSync(pre + body, timeout);
        } catch (TermuxClient.TermuxException e) {
            throw new GitError(e.getMessage());
        }
        if (r.out.contains("__NODIR__")) throw new GitError("无法进入目录：" + repo);
        return r;
    }
}
