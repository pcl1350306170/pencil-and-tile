# Google Play 发布准备

依据 2026 年 9 月 23 日的官方文档核对。这是发布
准备指南，并非 Google 已批准本应用的确认。

## 构建配置

- 编译与目标 SDK：36。Google Play 目前要求新上架的
  手机/平板应用自 2026 年 8 月 31 日起以 API 36 为目标进行更新。
- Android Gradle Plugin 8.10.1 和 Gradle 8.11.1，配合 JDK 17。这是受支持的
  API 36 工具链；无关的库版本保持固定，而不是仅为了
  消除"有新版可用"的提示而升级。
- 应用名 **Pencil & Tile**；application ID **`com.simplegamegen.puzzles`**（由所有者于
  2026-09-25 选定；首次上传后永远不能更改）。代码命名空间保持
  `com.simplegamegen.sudoku`，Play 不会看到它。
- 版本代码 4，版本名 1.1.2。每次上传都要增加版本代码。
- 没有触达设备之外的权限：合并后的发布清单不请求 INTERNET 或
  其他危险权限。
- 原生库（用于"词义"的 ONNX Runtime）：64 位库按 16 KB 页对齐，符合 Play
  对目标 Android 15+ 应用的要求。每次升级 ONNX Runtime 时都要重新检查。
- arm64 手机上的预期下载大小：约 35–40 MB（23 MB 的句子模型加约 7 MB 的
  压缩运行时）；Play 应用包只下发手机自身处理器对应的库。
- 包含自适应启动图标、主题化单色图标、显式备份规则、
  Android 16 窗口边距、可滚动界面和无障碍格子标签。

## 构建与签名

在仓库根目录运行 Gradle wrapper：

```powershell
./gradlew :sudoku-engine:test :app:testDebugUnitTest :app:testReleaseUnitTest :app:lintDebug :app:lintRelease :app:assembleDebug :app:bundleRelease
```

发布包位于 `app/build/outputs/bundle/release/app-release.aab`。
没有上传凭据时它是未签名的，不得提交给 Play。

使用 Android Studio 的 **Generate Signed Bundle / APK** 流程创建或选择
你自己的上传密钥库。把密钥库及其备份保存在
仓库之外。构建会可选地读取以下四个环境变量：

| 变量 | 值 |
| --- | --- |
| `PENCILTILE_KEYSTORE_PATH` | 上传密钥库的绝对路径 |
| `PENCILTILE_KEYSTORE_PASSWORD` | 密钥库密码 |
| `PENCILTILE_KEY_ALIAS` | 上传密钥别名 |
| `PENCILTILE_KEY_PASSWORD` | 上传密钥密码 |

在本地环境或 CI 密钥存储中设置全部四项，然后运行
`:app:bundleRelease`。只配置一部分会失败，而不会悄悄产出
未签名的产物。本地上传签名已配置，四个 GitHub
签名密钥已于 2026 年 9 月 26 日验证。
注册 Play App Signing 并妥善保管上传密钥。绝不要用调试
密钥做 Play 发布。发布版精简（shrinking）当前已禁用；启用它
应同时进行安装版回归测试。

## 数据与隐私

当前应用在设备上保存谜题、走法、笔记、用时、提示次数以及
聚合的游玩/胜场/最佳用时统计。没有账号、
广告 SDK、分析 SDK、结算集成或应用服务器。Android 可能
按设备设置把游戏数据和统计备份到用户的备份服务提供方，
并迁移到新设备。清除应用的存储会移除其当前本地数据；
系统备份通过 Android 设置控制。

发布前，请在可访问的公开 URL 发布隐私政策，并使其
在应用内和 Play 商店页面中可访问。写明你实际的开发者身份、
联系方式、保留/删除信息和 Android 备份行为。
在启用云备份的情况下，不要复用"所有数据仅保存在设备上"的说法。
根据最终发布的应用和 Google 的定义填写 Play Console 的
数据安全表单。若新增广告、分析、购买、
云存档或其他 SDK，请重新评估披露内容。

填字游戏和找词游戏还会把完整盘面、所选难度、
已填字母、已找到单词和提示次数保存在应用受备份的 DataStore 目录中。
它们的英文词表和填字线索随应用内置；这些模式
不发出网络请求，也不引入外部谜题内容许可。

猜词游戏和麻将连连看分别保存精确的游戏、猜测/走法和提示
次数。共享的 DataStore 还保留生成序列和
有界的近期谜题指纹（猜词游戏为近期答案）。这些文件
包含在 Android 备份中。新增模式不引入任何 SDK 或权限。

纸牌接龙、扫雷、西洋跳棋、黑白棋和多米诺骨牌还会在同一受备份目录中保存
设置、初始布局和走法历史。
电脑对手在本地运行。这些新增内容不引入网络请求、
账号、广告或外部内容服务。

## 商店页面、隐私与表单

- en-US、zh-CN、ja-JP、es-ES 和 de-DE 的商店文案：`docs/store/listing.md`
  （`python docs/store/check_listing.py` 检查 Play 的长度限制）。
- 隐私政策：`PRIVACY.md`，发布于 https://github.com/unexpear/pencil-and-tile/blob/main/PRIVACY.md
  （商店页面和应用内 设置 → 关于 均有链接）。
- **数据安全表单：** "你的应用是否收集或共享任何所要求的用户数据类型？" → **否**。
  应用没有联网权限、SDK、账号、广告或分析；输入的"词义"答案在
  设备上判定。Android 备份由平台处理，开发者不收集。
- **内容分级（IARC 问卷）：** 控制台于 2026 年 9 月 26 日显示已完成 ESRB Teen / PEGI 12 分级。问卷的确切答案未核实；当内容变化影响这些答案时请重新评估。词语大作战包含奇幻
  战斗和一个血液/墨水飞溅设置，所以早先"无暴力"的笼统答案已不再
  准确。请描述实际可用的内容，包括可选设置；不要假定
  会得到 Everyone / PEGI 3 / USK 0 的结果。当内容变化影响
  答案时，Google 要求重新填写问卷：[官方分级指南](https://support.google.com/googleplay/android-developer/answer/9859655?hl=en)。
- **目标受众：** 最简单的是选 13 岁及以上。也可以包含 13 岁以下（应用没有广告或
  数据收集），但会带来 Families 政策和额外审核；只有想面向儿童推广时
  才选择。
- **广告声明：** 无广告。**应用访问权限：** 所有功能无需登录即可使用。
- 商标注意：商店文案只使用通用名称（Calcudoku，而非 KenKen；日文用 ナンプレ，而非
  有商标的 数独；クロスサム，而非 カックロ）。受启发的游戏使用自己的名称。

## 与其他应用相同的测试者进行封闭测试

2023 年 11 月 13 日之后创建的个人开发者账号必须为**每一款新应用**运行封闭测试：
至少 **12 名测试者连续 14 天保持加入**，然后从 Dashboard 申请正式发布权限。
另一个应用的测试不算作本应用的，但它的测试者名单可以复用。

1. 创建上传密钥（Android Studio → Build → Generate Signed Bundle / APK → create new keystore），
   把密钥和密码保存在仓库之外，设置四个 `PENCILTILE_*` 变量并运行
   `./gradlew :app:bundleRelease`。
2. Play Console → **Create app** → 名称 "Pencil & Tile"，游戏，免费。与已有应用分开。
3. **Test and release → Testing → Closed testing** → 创建轨道 → **Testers**：勾选另一个应用
   使用的**同一邮件列表**（邮件列表属于开发者账号，对所有应用可见），或
   如果另一个应用用的是 **Google Group** 地址，添加同一个地址。
4. 在该轨道创建发布，上传 `app-release.aab`，填写发行说明并发布。
5. 复制该轨道的**加入链接**（Testers 标签页）。测试者必须打开这个新链接并安装本应用，
   即使他们测试过另一个应用：14 天从每位测试者加入*本*应用
   起算。
6. 请测试者在整整 14 天内保持加入并保留应用；保持至少 12 人加入
   （多邀请几个人以防有人退出）。
7. 14 天后：**Dashboard → Apply for production**，回答关于测试的问题。

发给测试者的邀请消息（填入链接）：

> 你好！我做了一款新的谜题应用 Pencil & Tile：32 款离线谜题、文字、纸牌和棋盘游戏。Google
> 要求 12 个人测试 14 天后才能公开上架。如果你愿意帮忙：
> 1. 在 Android 手机上打开这个链接并点"成为测试者"：[OPT-IN LINK]
> 2. 从该页面的 Play 商店链接安装 Pencil & Tile。
> 3. 至少保留安装 14 天，随时玩一玩。欢迎反馈！
> 它和上一个应用是分开的，所以也请加入这次测试。谢谢！

### 公开测试者链接

- 加入链接（封闭测试发布后生效）：https://play.google.com/apps/testing/com.simplegamegen.puzzles
- 已加入测试者的商店页面：https://play.google.com/store/apps/details?id=com.simplegamegen.puzzles
- 封闭测试只接受名单内的测试者。若要公开发布链接，请创建 Google Group（例如
  `pencil-and-tile-testers@googlegroups.com`），**谁可以加入：网上任何人**，把群组地址
  加入封闭测试的测试者（与另一个应用的邮件列表并列），然后发布两个链接。

发到社交媒体或论坛的帖子（填入群组链接）：

> 🧩 帮忙测试 Pencil & Tile，一款免费的 Android 谜题应用：32 款离线谜题、文字、纸牌和棋盘游戏
> （数独、填字游戏、纸牌接龙、词语分组游戏、词义游戏等）。无广告、无账号。
> Google 要求新应用在发布前由 12 人以上测试 14 天。加入方式：
> 1. 加入测试者群组：[GROUP LINK]
> 2. 在 Android 手机上打开 https://play.google.com/apps/testing/com.simplegamegen.puzzles 并点"成为测试者"
> 3. 从 Google Play 安装并至少保留 14 天。欢迎反馈！

## 剩余发布工作

- 隐私政策和开发者联系方式已发布。本地上传签名和
  GitHub 签名密钥已配置；Play 服务账号密钥仍
  需要提供。测试已签名包的 Play 内部轨道安装。
- 在 Android 8、15 和 16 上测试手机和平板，包括窄屏/横屏
  布局、字体缩放、读屏和系统栏导航。
- 测试冷启动"继续"、旋转、后台/前台、进程突然
  终止、Android 备份/恢复和离线游玩。Play 的发布前报告
  会补充这些检查，但不会替代它们。
- 试用所有玩法变体和难度，尤其是较慢的 9×9 杀手数独生成。
- 更换库时验证打包的原生依赖是否支持 16 KB 页大小。
  纯 Kotlin/Java 代码不需要原生对齐调整，但
  依赖可能引入原生二进制。
- 商店图形素材已备好，位于 `docs/store/`：`graphics/icon-512.png`（高清图标）、
  `graphics/feature-1024x500.png`（特色图片，用 `python tools/store_graphics.py` 重新生成）和
  `screenshots/` 中 9:16 的截图（Play 只接受 16:9 或 9:16）：`phone-*` 1080×1920，`tablet7-*`
  在平板密度下 1080×1920，`tablet10-*` 1440×2560（首页、数独、共同线索、五字母、词义、
  麻将）。除非添加本地化截图，否则 Play 对所有语言都显示这些。
- 支持邮箱和隐私政策 URL 已记录在 PRIVACY.md 和应用中。
- 完成内容分级、目标受众、广告/应用访问声明、数据
  安全，以及 Play Console 显示的任何账号专属的测试/验证要求。
  本任务没有进行任何 Play Console 声明或上传。

## 自动发布

推送到 `main` 会启动 `.github/workflows/release.yml`，它会：

1. 运行引擎测试、调试/发布版应用测试和调试/发布版 Android lint；
2. 用 GitHub 密钥中的上传密钥签名并构建发布包；
3. 检查发布包带有已注册的上传证书（SHA-256 `BE:42:70:FE:…:22:8B`）；
4. 把它上传到 **Closed testing - Alpha** 轨道，发行说明取自 `distribution/whatsnew/`
   （每种语言一个文件，最多 500 个字符）。Google 审核通过后才会推送给测试者。
   拉取请求只运行测试。每次 main 推送都有自己的 Play 版本代码：`100` 加
   workflow 运行编号，因为 Play 会拒绝已经接受过的版本代码。通过该检查的版本代码也会
   附加到版本名上（例如 `1.1.3.142`）。

版本标签（`v*`，由 `tools/release.py` 打）会运行相同的测试，构建签名的发布包和
APK，并由 `github-release` 任务把 `pencil-and-tile-vX.Y.Z.apk` 附加到 GitHub Release。
标签不会上传到 Play。标签构建不传 `-PplayVersionCode`，所以 APK
保留提交中的版本名（即标签，如 `1.1.3`）和版本代码（`5`、`6`……）。
这些版本代码保持在 100 以下，位于每次 main 推送发送给 Play 的范围之外。

### 一次性配置（由所有者完成）

Play 账号已允许上传服务账号
`play-ci-upload@standardtune-play.iam.gserviceaccount.com` 查看 Pencil & Tile 并发布到测试
轨道（2026 年 9 月 26 日授权）。四个签名密钥已配置。剩余的
凭据是 Play 服务账号 JSON 密钥：

1. **为服务账号创建密钥。** 在 Google Cloud（项目 `standardtune-play`）：IAM & Admin → Service
   Accounts → `play-ci-upload` → Keys → Add key → Create new key → JSON。会下载一个 `.json` 文件。
2. **GitHub 密钥。** 在已登录 GitHub CLI（`gh auth login`）后：

   ```
   python tools/set_release_secrets.py path/to/the-downloaded-key.json
   ```

   它会读取 `~/.pencil-and-tile/upload.properties` 及其指定的密钥库，并保存
   `PENCILTILE_KEYSTORE_BASE64`、`PENCILTILE_KEYSTORE_PASSWORD`、`PENCILTILE_KEY_ALIAS`、
   `PENCILTILE_KEY_PASSWORD` 和 `PLAY_SERVICE_ACCOUNT_JSON`，过程中不打印任何内容。之后
   删除下载的密钥文件。

在密钥就绪之前，标签构建会以清晰的错误信息失败，不会上传任何内容。

## 官方参考

- [Target API requirements](https://support.google.com/googleplay/android-developer/answer/11926878?hl=en)
- [AGP 8.10 compatibility](https://developer.android.com/build/releases/agp-8-10-0-release-notes)
- [Android 16 behavior changes](https://developer.android.com/about/versions/16/behavior-changes-16)
- [Signing and Play App Signing](https://developer.android.com/studio/publish/app-signing)
- [User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en)
- [Backup behavior and rules](https://developer.android.com/identity/data/autobackup)
- [16 KB page-size compatibility](https://developer.android.com/guide/practices/page-sizes)
