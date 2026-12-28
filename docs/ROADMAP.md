# 路线图

工作从上往下逐项进行，一次只做一项。受其他产品启发的游戏都有自己的
名称、美术和内容；机制是共享的想法，名称和装潢不是。

## 最近完成
- **在 Google Play 发布 1.0.0**，名为 Pencil & Tile（com.simplegamegen.puzzles）：五种语言的商店文案、
  使用 Alpha 测试者列表的封闭测试轨道，2026 年 9 月 26 日送审。
- **墨字格**（灵感来自 LOK）：书写自创的指令词（VUM、DRIF、ZUV、KEL）把字母网格涂黑，
  其效果由玩家自己发现；"发现之旅"一次一个谜题地教会它们。随 1.1.0 发布。
- 共同线索（原创的、由规则生成的词语分组谜题，经证明只有一个答案）
- 五字母（五字母猜词，无颜色标记）
- 词义（所有者的想法）：用句子解释一个单词；释义和例句来自 Open English
  WordNet；在设备上通过能理解"not"的单词检查来判定，配有小型句子模型
  （all-MiniLM-L6-v2）作为平局裁决，以及"我答对了"覆盖。致谢页面列出所有许可。
- 在测试中用真实游戏规则核对教程（数独、杀手数独、聪明格、数和、
  不等式数独、数壹、数织、五字母、共同线索）
- 中文、日本語、Español、Deutsch 的界面、规则、教程和读屏文本

## 下一步
1. **发布 1.1.0**，包含新游戏：提升版本号，更新商店文案中的游戏数量和列表，
   并配置 StandardTune 使用的相同 GitHub Actions 上传（服务账号、`r0adkll/upload-google-play`）。
   封闭测试仍需要 12 名测试者加入 14 天才能正式发布。
2. **各语言的文字内容**（es、de、ja、zh）：词表、线索、格言、五字母
   和共同线索词库，以及各语言的文字游戏教程。

## 为 1.1.0 构建
- **字母链**（灵感来自 Boggle）：把相邻字母连成单词；ENABLE 词典加
  来自 WordNet 的日常词汇层。
- **词语大作战**（灵感来自 Paperback Adventures）：用字母牌拼写单词，对抗一连串怪物。
- **字母拼布**（灵感来自 Knotwords）：放置每块拼布的字母，使横向和纵向的每一段都是单词。
- **单字母**（灵感来自 Scattergories，源自公有领域派对游戏 "Categories"）：一个字母，
  多个类别，电脑对手的匹配答案得零分。词表位于
  `sudoku-engine/src/main/resources/categories/en.tsv`，由 `tools/words/build_categories.py` 生成。

## 营销（免费）
- 商店标签已设置：Crossword、Logic puzzle、Mahjong solitaire、Solitaire、Word。
- `docs/store/listing.md` 已更新到 1.1.0（37 款游戏、新的文字游戏、"free and open source"）。
- 面向文字游戏搜索的 "Word games" 自定义商店文案：`docs/store/listing-word-games.md`，随
  1.1.0 发布。
- 首页显示基础游戏及其下方的变体（杀手和武士数独在数独下，蜘蛛和
  金字塔在纸牌接龙下）；商店仍统计每一款游戏。

## 支持
- 一个独立的支持 Discord，由所有者根据 `docs/community/DISCORD.md` 创建；其邀请链接随后
  写入 设置 → 关于、Play 商店文案和 README。

## 共享词库数据
- **Open English WordNet**（CC BY 4.0，源自 Princeton WordNet）通过
  `tools/meaning/build_meaning_bank.py` 为"词义"提供数据，完整英文词库（`tools/lexicon/build_lexicon_db.py`）
  用于词元查询。经审校的"词义"题库保持独立。填字和藏头词的线索、五字母
  答案，以及猜词游戏和找词游戏的主题也使用这些列表（`tools/words/build_open_content.py`）。
  密码谜题和落字格言加入 Tatoeba CC0 句子。字母网格已在使用 ENABLE 词表。

## 想法
暂时不做。

- **更强的对手。** 已决定：保留手机端玩家。Stockfish 的 NNUE 和 KataGo 的小型 b6c64 网络免费且强大，
  但它们只能在各自的 C++ 引擎里运行，而本应用不构建原生代码。公开的 KataGo ONNX 文件是 28 层的网络，
  约 147 MB，看一步对一回合来说太慢。不要为了下载网络而添加联网权限。不要内嵌 Stockfish 或 KataGo。
- **多人游戏。** 已移除。在 `PRIVACY.md`、应用内隐私说明和 Play 数据安全表单写明游戏可以
  与另一部手机共享之前，不要添加 Wi-Fi、蓝牙、Nearby 或联网对战。它们目前声明应用从不发送任何内容。不做 iPhone 应用。
