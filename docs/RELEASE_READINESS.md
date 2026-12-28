# 发布就绪状态 — 2026 年 9 月 26 日

## 最新更新：1.1.1（版本代码 3）

于 2026 年 9 月 26 日上传并提交到现有的封闭 Alpha 轨道。
控制台显示 **Changes in review**，快速检查仍在运行。待处理的
变更是 `1.1.1 / Start full rollout`，面向现有 Alpha 受众的 100%。
托管发布（Managed publishing）已关闭；在本次更新到达测试者之前仍
需通过检查并获得 Google 批准。未请求正式发布。

在这次上传之前，控制台确认 1.1.0 为 **Available to selected testers**。
那是最后一个确认可用的版本；下文记录的 code 2 审核状态已成为历史。

- 包含提交 `d09b283` 中填字游戏的 UI/插画、棋盘移动、点格棋控制/分数和
  "词义"语境修复。
- 引擎测试（286）、发布版应用测试（96）、发布版 lint 和签名的发布
  包均通过。三个语境导入检查也通过。调试/模拟器
  证据见 [PUZZLE_UI_VERIFICATION.md](PUZZLE_UI_VERIFICATION.md)。
- `jarsigner -verify` 验证了发布包的完整性。预期的自签名证书
  和缺少时间戳的警告依然存在；Google 已接受该上传证书。
- 检查了合并后的发布清单：包名 `com.simplegamegen.puzzles`，版本
  代码 3，名称 1.1.1，最低 API 26，目标 API 36。
- 发布包包含准确更新后的语境资源和已翻译的界面字符串。
- 五种商店语言都提供了发行说明，每份不超过 500 个字符。
- Google 验证：没有阻塞性错误；有缺少反混淆映射
  和原生调试符号文件的警告。代码混淆保持禁用。
- Google 估算在其显示的参考设备上新安装约 33.6 MB。

上传产物：`app/build/outputs/bundle/release/app-release.aab`

SHA-256：`357129AD66E77BB53C42BF8F94F670B18A86059F8DDCBD4CFC220333A766D8B4`

## 较早的 code 2 发布记录

结论：签名的本地发布候选版，附带 Android 8/15/16 冒烟测试；
版本 1.1.0（代码 2）用于封闭测试。公开上架 Google Play
受账号的正式发布权限测试要求所阻。签名的
code 2 发布包通过 Windows 原生文件选择器上传，五种语言的发行说明
已填写，Alpha 更新已提交。控制台
现在将其列在 "Changes in review" 下；快速检查仍在运行，必须先
通过才能进入 Google 审核。该更新尚未获批或发布。

## 本地已验证

- 通过 Gradle 重新检查了引擎测试、调试/发布版应用测试、两种 lint 变体、发布
  包和发布版 APK。构建成功。未变化的检查复用了 Gradle
  前一次完整运行的 up-to-date 结果。
- 377 个不同测试：284 个引擎、93 个应用；包括发布版
  应用测试在内共 470 次执行，零失败/错误/跳过。Lint：每个变体零错误、
  15 个警告和两条提示。警告是依赖更新提示和两条 KTX 建议。
- 应用 ID `com.simplegamegen.puzzles`，最低 API 26，目标 API 36，
  版本 1.1.0，版本代码 2。目标 API 符合当前 Play 提交规则。
- 发布版合并清单没有联网或危险权限，也没有
  debuggable 标志。其唯一请求的权限是应用自有的签名权限。
- AAB 签名完整性已验证。APK 签名使用 v2 签名验证通过。
  两者都与仓库 workflow 中记录的上传证书一致：
  `BE:42:70:FE:B7:74:35:DB:88:FB:32:52:49:2D:98:31:3A:79:08:B6:1B:99:85:3F:11:39:7D:A5:21:46:22:8B`。
  未独立核对是否与 Play Console 注册的证书一致。
- 发布版 APK 通过 `zipalign -c -P 16 -v 4`。检查了 arm64-v8a 和 x86_64
  原生 LOAD 段均使用 16 KB 对齐。这不能证明在
  每台 16 KB 设备上的运行时兼容性。随后的 x86_64 16 KB 运行时冒烟
  测试成功加载了 ONNX；真机 arm64 覆盖仍待完成。
- 公开的隐私政策可访问，包含开发者联系方式和备份
  披露，并与"设置"使用的 URL 一致。五个商店文案
  和五个发行说明文件都通过了各自的字符数限制。
- 之前的 Android 16 调试设备检查覆盖了词语大作战的战斗、奖励、
  商店、新旧存档恢复和较大字体；见 VERIFICATION.md。
- 之前的 code 1 签名发布 APK 已安装到独立的 Android 8（API 26）、Android 16
  （API 36）和 Android 15 16 KB（API 35）模拟器。Android 8 生成了
  可玩的数独。Android 16 在切到后台、强行停止后通过"继续"恢复了
  手动输入在第 1 行第 1 列的 6。
- 在 1920x1200、密度 240、字体缩放 1.3 下，数独的控件通过滚动仍可
  到达。其全宽棋盘在横屏下过大；
  这是遗留的布局打磨限制，并不声称平板体验理想。
- API 35 返回 PAGE_SIZE=16384。"词义"打开后，原生加载器
  报告 ONNX JNI 加载成功，提交的释义得到
  "Right!" 和两分。没有出现应用崩溃。模拟器的 system_server
  在应用安装前的初次启动时崩溃并恢复；该事件
  保留在 build/release16-crash.log 中，不归因于应用。
- 四个 GitHub 签名密钥现已配置并核对了名称。
  workflow 现在以引擎测试、调试/发布版应用测试和
  两种 Android lint 变体作为发布门槛。未提供服务账号凭据。

## 发布前待办

1. 正式发布权限被锁定。经认证的控制台仪表板显示只有一位
   已加入的测试者；至少需要 12 名测试者连续加入
   14 天才能申请正式发布权限。
2. 等待 Google 对提交的 code 2 Alpha 更新进行快速检查和审核。
   控制台接受了发布包，没有阻塞性验证错误和两条
   警告：没有反混淆映射、没有原生调试符号。发布版
   精简/混淆已禁用；原生崩溃符号化仍然有限。
   提交的变更只针对现有封闭 Alpha 轨道的 100%。
   托管发布已关闭，所以审核通过后会直接发布给这些测试者。
   之前的 code 1 / 1.0.0 Alpha 版本仍是最后一个确认可用的构建。
3. 测试 Play 下发的已签名构建并查看其发布前报告。
   真机 arm64 硬件、读屏、系统备份/恢复和
   全游戏完整回归仍未验证。上述模拟器冒烟检查
   先于仅修改版本号的提交；code 2 已通过构建/测试/lint 门槛。
4. 控制台的 App content 页面报告没有未完成任务。IARC 已完成，
   地区评级中包含 ESRB Teen 和 PEGI 12。问卷的确切
   答案和分级描述未核实；提交前请确认它们反映了
   奇幻战斗和可选的血液/墨水效果。
5. 自动发布仍需要 PLAY_SERVICE_ACCOUNT_JSON。四个签名
   密钥已配置。浏览器上传不需要该凭据。
6. 玩法测试结果不构成受参考游戏启发的游戏的法律
   审查结论。最终的内容/品牌权利审查仍待完成。

控制台通过所有者已登录的 Edge 会话于 2026 年 9 月 26 日检查。
没有复制任何浏览器配置文件。扩展连接
凭据未存储在仓库文件中。代码改动在 `more-games` 分支；
没有打发布标签或推送。之前的实现是提交 `7024813`。

## 产物

`app/build/outputs/bundle/release/app-release.aab`

SHA-256：`50E2755959ED7426E17BD987A7F3613844C470312E7727161AFF58F1EBB764B9`

## 查阅的参考

- [Google Play target API requirements](https://support.google.com/googleplay/android-developer/answer/11926878?hl=en)
- [Content ratings](https://support.google.com/googleplay/android-developer/answer/9859655?hl=en)
- [Android 16 KB checks](https://developer.android.com/guide/practices/page-sizes)
- [Published privacy policy](https://github.com/unexpear/pencil-and-tile/blob/main/PRIVACY.md)
