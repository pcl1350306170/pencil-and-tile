# "词义"语境线索

`contexts_en.tsv` 把每句原创句子与目标单词、词性，
以及其答案库使用的精确 Open English WordNet 释义配对。请一起审阅这些内容：
长句子不一定是有用的线索，而且一个正确的释义
对某个特定句子可能是不正确的义项。

每个随包单词都有一条至少 12 个词、包含确切
目标单词的完整线索。请包含动作、结果、对比或其他能
帮助玩家推断目标含义的证据。不要用词典片段凑数。

2026 年 9 月的修复保持全部 337 个词条 ID、难度、释义和答案
用语不变。因此已有的保存回合保留其选中的单词和
分数，同时显示改进后的语境。其他词典义项仍留在
现有的接近答案列表中；它们不会因为显示了句子就自动完全正确。
玩家原有的"我答对了"覆盖仍然保留。

要重新生成，请下载 [官方 2025 WordNet XML](https://en-word.net/downloads)，然后运行：

```text
python tools/meaning/build_meaning_bank.py path/to/english-wordnet-2025.xml.gz
python -m unittest discover -s tools/meaning -p "test_*.py"
```

生成器拒绝缺失或发生变化的经审校义项，而不会因为
另一个含义恰好有词典例句就选它。没有经审校语境的新词汇
会被报告并跳过。`build_open_bank.py` 从词库的 WordNet 例句和单一含义的
Tatoeba 句子写出单独的 `meaning/open.tsv`，不修改本审校文件。CI 会把源语境
与随包题库核对，引擎测试拒绝过短的提示并测试
多义判定。WordNet 的[格式规范](https://globalwordnet.github.io/schemas/)
描述了此次选取所用的义项到 synset 的链接。
