# 英文词库

供游戏使用的只读 SQLite 查询：传入小写化的词元，返回词典义项
（词性、释义，以及在有例句时的一条例句）。
经审校的"词义"题库（`meaning/en.tsv`，由
`tools/meaning/build_meaning_bank.py` 构建）不被替换。`meaning/open.tsv`
用相同的释义和句子补充单词：已经是完整句子的 WordNet 例句，
或当单词只有一个含义时的一条 Tatoeba 句子（`tools/meaning/build_open_bank.py`）。
MiniLM / ONNX 判定保持不变。

## 仅使用自由且开放的来源

随包发布的每一行都来自自由、可再分发的来源。没有专有
词典、商业 API，也没有许可不明确的转储数据。特别是本词库
不使用 Merriam-Webster、Oxford、Wordnik、Urban
Dictionary、Collins 或类似服务。

随包来源（也列在 设置 → 致谢与许可 中）：

| 角色 | 来源 | 许可 |
|---|---|---|
| 可玩成员 | ENABLE（`enable1.txt`，过滤为 `all.txt.gz`） | 公有领域 |
| 释义与义项结构 | Open English WordNet 2025 核心版 | CC BY 4.0，源自 Princeton WordNet |
| 例句 | 该 synset 的 OEWN 例句，否则一条 Tatoeba 英文 CC0 句子 | CC BY 4.0 或 CC0 |

词元按小写化形式连接（`ice_cream` 和 `Ice Cream` 都是 `ice cream`）。
一个义项是一个 OEWN synset id 加它的释义。优先使用该
synset 的 OEWN 例句，尤其是包含该词元的例句。Tatoeba 只在
该 synset 没有例句时补缺，且是宽松的词元匹配，
不是经过核对的义项。每个义项最多存一条短例句。

`./gradlew :sudoku-engine:buildLexiconDb` 会把 `lexicon.db`（和一个 sha256）
写到 `sudoku-engine/build/lexicon/`。应用任务 `copyLexiconDb` 把它打包为
`assets/lexicon/lexicon.db`。该数据库中的任何内容都不提交到仓库；首次
构建会把来源下载到 `tools/lexicon/cache/`（已 gitignore）。向脚本传
`--oewn`、`--enable` 和 `--tatoeba` 可从本地文件构建。

## 来源

- **Open English WordNet 2025**，核心版（非 2025+）：释义、synset
  id 和例句。CC BY 4.0，源自 Princeton WordNet 并遵循
  WordNet 许可。与"词义"相同的署名。
- **ENABLE**（公有领域，`enable1.txt`）：成员检查。可玩
  标记是随包发布的字母游戏词表 `all.txt.gz`，来自
  `tools/words/build_dictionary.py`（ENABLE，2–15 个字母，移除 `blocked.txt`），
  所以字母游戏接受的单词与词库行使用相同的键。
- **Tatoeba English CC0**（`eng_sentences_CC0.tsv.bz2`）：当某义项没有 OEWN 例句时，
  为该词元提供一条短例句。

专有名词条目（OEWN 书写形式中有大写字母）只有在
小写化的词元已可玩时才存储。像 "ice cream" 这样的普通多词词元
会收录但不可玩。`blocked.txt` 中的词元及其
屈折形式会被省略，构建器中有一小段例外列表，用于处理
"butter" 和 "assess" 这类后缀冲突。这些例外除非随包词表
已经包含，否则保持不可玩。

## 例句

OEWN 例句挂在 synset 上，所以有时会使用 synset 的另一个
成员（"dog" 的某个义项例句中出现 "chase"）。构建器优先选
包含该词元作为完整单词的 OEWN 例句，否则保留
最短的 OEWN 例句。它不会编造文本。

当某义项没有 OEWN 例句时，该词元每个这样的义项都会附上一条 Tatoeba CC0 句子。
该句子必须在单词边界处包含该词元
（所以 "dog" 匹配 "dog's"、不匹配 "dogma"；开头的撇号会保留，所以
"'hood" 不匹配 "hood"），长度为 5–16 个词，且看起来像普通句子。
功能词会被跳过。这个句子只是展示单词，不是经过核对的
义项。仍然没有合适句子的义项只存释义。

## 模式

`words(id, lemma, playable)`、`senses(id, word_id, pos, definition, oewn_synset_id)`、
`examples(sense_id, sentence, source)`，其中 `source` 为 `oewn` 或 `tatoeba_cc0`。
小写化词元上的唯一索引、`word_id` 上的索引、`examples.sense_id` 上的唯一索引。
没有全文搜索，也没有 synset 关系图。`meta`
表记录来源 URL。

## Hugging Face

版本 1 不从 Hugging Face 下载。构建器保留下面的官方
文件。镜像不能替代这些下载。

优先使用官方文件，而不是 Hub 上的副本：

- **Open English WordNet**：来自 en-word.net 的 2025 核心 XML。Hub 上的副本如
  `marksverdhei/wordnet-definitions-en-2021` 是较旧的子集（约 44,000
  条同时有释义和例句的记录），不是 2025 核心版。
- **Tatoeba**：官方英文 CC0 导出
  （`eng_sentences_CC0.tsv.bz2`）。`Helsinki-NLP/tatoeba` 是一组 CC BY 许可的平行
  句对，不是那个 CC0 英文文件。

以后可选、且不构成拖延版本 1 的理由：

- **`mjbommar/opengloss-dictionary`**（CC BY 4.0）：约 150,000 个词位和
  537,000 个义项，带合成的百科式释义。质量可能
  参差不齐。只有在 OEWN 缺口需要更丰富的释义且额外
  体积可接受时才值得考虑。
- **`nandhakumarms/qualc-wordnet-en`**：通过 NLTK 导出的 WordNet，约
  207,000 行义项。它重复 OEWN，不是第二本词典。

不要把这些打进 APK：

- **`cstr/en-wiktionary-sqlite-all`** 和 **`jake-anto/wiktionary`**：CC BY-SA，
  且巨大（超过一百万条）。与下面 Wiktionary 注释相同的
  相同方式共享和体积理由。

## 考虑过但未采用

版本 1 不下载这些。释义只来自 OEWN。

- **Webster 1913（公有领域）或 GCIDE 0.54（GPL-3.0-or-later）**是唯一
  值得考虑的后续释义来源，且只用于 OEWN 没有
  定义的词元。GCIDE 是 Webster 1913 加后续修订；`gcide-0.54.tar.gz` 压缩后约
  18 MB。文字带标记且常显古旧，所以不在 v1 内。
  现代 Merriam-Webster 是不同的专有作品，不能替代
  1913 文本。
- **Princeton WordNet Gloss Corpus**：在 WordNet 许可下自由，但它
  给 OEWN 已包含的释义和例句标注义项。它不能补充
  缺失的句子，所以不是轻松的缺口填补。
- **SemCor**：带义项标注的句子，但文本是 Brown 语料库，
  不可自由再分发。排除，不是阶段 2 的选项。
- **Tatoeba 完整英文导出**（CC BY 2.0 FR）：自由，句子比
  CC0 文件更多，但每句都需要署名。留作显式
  可选启用。
- **通过 wiktextract 的 Wiktionary**：工具是 MIT；文本是 CC BY-SA 和 GFDL。
  英文 JSONL 原始约 22.9 GB / gzip 后 2.6 GB。相同方式共享和体积让它
  被排除。它不是缺失 OEWN 定义的认可替代品。
- **FreeDict**：自由的双语 TEI 词典（每个文件许可不同，常为 GPL）。
  不是英文释义词典。
- **FrameNet**：存在标注过的句子，但它们绑定到框架而不是
  OEWN synset。1.5 版是非商业的；在将其视为自由之前
  请确认之后的授权。这里不使用。
- **OEWN 2025+**：字母游戏不需要的额外专有名词。
- **运行时 LLM 例句**、更换 Needle 3 / MiniLM，以及对
  "词义"题库的修改。
