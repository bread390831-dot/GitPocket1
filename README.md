# Git口袋（GitPocket）

原生 Android 的 Git 图形客户端：界面在 App 内，真正的 `git` 命令通过 Termux 的 `RUN_COMMAND` 在 Termux 中执行。

## 功能

- 打开 / 克隆 / 新建仓库
- 暂存、提交、修改上次提交、推送、拉取
- 历史、提交详情、单文件历史、历史搜索
- 分支切换 / 新建 / 合并 / 删除
- 内置文本编辑器、冲突文件编辑 / 采用某一方
- GitHub Token 登录、仓库列表、一键克隆
- GitHub Release：创建 tag 并上传 APK 附件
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
