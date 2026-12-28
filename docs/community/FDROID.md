# 上架 F-Droid 和 IzzyOnDroid

Pencil & Tile 使用 GPL-3.0-or-later，没有广告、追踪或 Google Play Services，且其发布构建
不依赖私有签名密钥，因此适合两个开源应用商店。商店文案、图标和截图已经
位于 `fastlane/metadata/android/`（每次发布由 `tools/store_metadata.py` 重建）。

两者都需要一个 GitHub Release 作为指向，所以在 1.1.0 打标签之后提交。现在每次发布都会把一个签名的
APK（`pencil-and-tile-vX.Y.Z.apk`）附加到 https://github.com/unexpear/pencil-and-tile/releases。

## 1. IzzyOnDroid（最快，通常几天）

IzzyOnDroid 收录开发者自己签名、来自 GitHub Release 的 APK，所以在那里安装的应用可以更新到
之后的 GitHub 发行版。其收录政策和申请表链接自 https://apt.izzysoft.de/fdroid/。
申请需要在他们的问题跟踪器上注册一个免费账号。请提供：

- 应用：Pencil & Tile，`com.simplegamegen.puzzles`
- 源码：https://github.com/unexpear/pencil-and-tile（GPL-3.0-or-later）
- APK：最新的 GitHub 发行版
- 描述和截图：仓库中的 fastlane 元数据

## 2. F-Droid（主仓库，通常几周）

F-Droid 会自行从源码构建应用并用它自己的密钥签名。在
https://gitlab.com/fdroid/rfp/-/issues 提交一个 "Request For Packaging"
issue（免费 GitLab 账号），或向
https://gitlab.com/fdroid/fdroiddata 发送合并请求，添加 `metadata/com.simplegamegen.puzzles.yml`：

```yaml
Categories:
  - Games
License: GPL-3.0-or-later
AuthorName: unexpear
SourceCode: https://github.com/unexpear/pencil-and-tile
IssueTracker: https://github.com/unexpear/pencil-and-tile/issues
Changelog: https://github.com/unexpear/pencil-and-tile/releases

AutoName: Pencil & Tile

RepoType: git
Repo: https://github.com/unexpear/pencil-and-tile.git

Builds:
  - versionName: 1.1.0
    versionCode: 2
    commit: v1.1.0
    subdir: app
    gradle:
      - yes

AutoUpdateMode: Version
UpdateCheckMode: Tags
CurrentVersion: 1.1.0
CurrentVersionCode: 2
```

F-Droid 审核者可能会问到的事情，以及回答：

- **ONNX Runtime**（`com.microsoft.onnxruntime:onnxruntime-android`，MIT）来自 Maven Central，带
  预编译的原生库。如果他们希望从源码构建或移除它，"词义"可以回退到仅靠
  单词检查（它们已经决定了大多数答案；模型只是平局裁决）。
- **句子模型**（`all-MiniLM-L6-v2`，Apache 2.0）作为数据文件随应用资产发布。其
  来源是 Hugging Face 上的 sentence-transformers 项目。
- **词表**（`*.txt.gz`、类别）是生成的数据；构建它们的脚本位于
  `tools/words/` 和 `tools/meaning/`。
- **英文词库**（`assets/lexicon/lexicon.db`）在 Gradle 构建期间由
  `:sudoku-engine:buildLexiconDb` 从 Open English WordNet 2025、公有领域 ENABLE 词表以及
  Tatoeba CC0 英文句子构建。除非这些文件已缓存或另行传入，该任务需要联网。
  它与经审校的"词义"题库分开。见 `tools/lexicon/DESIGN.md`。
- **反特性：** 无（无广告、无追踪、无非自由网络服务或非自由素材）。

## 上架之后

- 把徽章加到 README 和商店文案的完整描述中（"Also on F-Droid"）。
- F-Droid 构建用 F-Droid 的密钥签名，所以玩家不能在不卸载的情况下在 Play、GitHub 和
  F-Droid 版本之间切换（存档保留在制作它们的手机上）。
