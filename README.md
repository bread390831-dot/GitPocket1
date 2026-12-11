# Git口袋（GitPocket）v1.1.0

原生 Android 的 Git 图形客户端：界面在 App 内，真正的 `git` 命令通过 Termux 的 `RUN_COMMAND` 在 Termux 中执行。

- 包名：`com.gitpocket.app`
- 最低系统：Android 7.0（API 24），建议 Android 11 及以上
- 版本：1.1.0（versionCode 11）

## v1.1 新增

- **云端仓库**：GitHub 与 Gitee 仓库分开展示在同一页，同时加载、分别克隆；首页新增入口，克隆弹层也可直接从账号选择
- **账号页快捷入口**：GitHub / Gitee 页面右上角可直接进入云端仓库

## v1.0 新增

- **首次启动引导**：白底启动页、使用须知、Termux / GitHub / git 三项环境检测、提交者身份、GitHub / Gitee 登录、欢迎页
- **Gitee 支持**：私人令牌登录、仓库列表、一键克隆、凭据写入 Termux
- **监控台**：首页右上角进入，直接执行 Termux 的 shell / git 命令并记录输入输出；支持白底、黑底绿字、米色外观
- **协作与 Fork**：查询 GitHub / Gitee 仓库、查看上游、添加 `upstream`、同步上游、管理合作者
- **Release 管理**：列表、新建、编辑、删除，单独新建并推送 tag，可选上传 APK
- **.gitignore**：内置常用模板；状态页长按文件可一键加入忽略
- **远程请求**：补充 GitHub / Gitee PATCH 请求支持（HttpRaw），用于编辑 Release

## 功能

- 打开 / 克隆 / 新建仓库
- 暂存、提交、修改上次提交、推送、拉取
- 历史、提交详情、单文件历史、历史搜索
- 分支切换 / 新建 / 合并 / 删除
- 内置文本编辑器、冲突文件编辑 / 采用某一方
- GitHub / Gitee Token 登录、仓库列表、一键克隆
- 云端仓库：两个平台的仓库分开展示、同时加载
- Release：查看 / 新建 / 编辑 / 删除，新建 tag，上传 APK
- 协作：Fork 上游同步、合作者管理
- 监控台：直接执行 shell / git 命令
- .gitignore 模板与编辑
- SSH 密钥检测 / 生成 / 测试
- 带行号的 diff、只看更改、超大 / 二进制提示

## 目录

- `src/`：Java 源码
- `res/`：图标、主题、字符串
- `AndroidManifest.xml`
- `build.sh`：不用 Gradle 的构建脚本（aapt2 + d8 + apksigner）

## 构建（可选）

需要 JDK 17+、Android SDK Platform 34、Build-Tools 34。

```sh
bash build.sh
```

首次构建会自动生成 `keystore/gitpocket.jks`（已被 `.gitignore` 忽略），产物在 `dist/`。
仓库里不包含签名密钥、APK 或任何账号凭据。

## 说明

这是一个个人项目源码仓库。App 需要安装 Termux，并完成一次性的存储 / 命令权限设置。
