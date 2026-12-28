# Pencil & Tile 支持 Discord

为 Pencil & Tile 玩家和测试者准备的支持与反馈服务器，与拥有者的
个人账号完全分开。

## 1. 一个全新的身份（由拥有者完成）

1. 为应用专门注册一个新的 Google 账号（例如 "pencilandtile.support" 的 Gmail）。不要用它
   处理任何个人事务。
2. 用该邮箱在 discord.com 注册。取一个类似 `pencil-and-tile` 的用户名，开启两步验证
   登录（User Settings → My Account），不要关联 Spotify、Xbox、YouTube 或其他个人
   连接。
3. 可选：使用与 Play 商店支持邮箱相同的邮箱，让所有支持集中在一个收件箱。

## 2. 创建服务器

"+" → Create My Own → For a club or community → 名称 **Pencil & Tile**，图标 `docs/store/graphics/icon-512.png`。

然后 Server Settings → Enable Community（这会添加规则页面和公告频道）。

### 频道

| 分类 | 频道 | 用途 |
|---|---|---|
| START HERE | #welcome | 只读。应用是什么、如何加入测试、到哪里提问。 |
| | #rules | 只读。下方的规则。 |
| | #announcements | 只读。新版本及其内容。 |
| HELP | #help | 问题和困难。每个问题一条帖子（可以设为论坛频道，标签：Bug、Question、Solved）。 |
| | #bug-reports | 论坛频道。使用下方模板。 |
| FEEDBACK | #ideas | 游戏创意和建议的论坛频道。 |
| | #translations | 中文、日本語、Español、Deutsch 的错误或改进。 |
| PLAY | #puzzle-chat | 关于游戏的闲聊。 |
| | #screenshots | 分享胜利和有趣时刻。 |
| TESTERS | #testers | 封闭测试讨论。仅 Tester 角色可见。 |

不设语音频道；小团队很难管理它们。

### 角色

- **Developer**：拥有者的支持账号。可以管理消息。
- **Moderator**：可信的管理员，之后添加。
- **Tester**：参加 Play 封闭测试的人。解锁 #testers。
- 其他人：默认。

### 安全设置（Server Settings）

- Moderation → Verification level **Medium**（已验证邮箱，在 Discord 上 5 分钟以上）。
- Moderation → Explicit image filter：**filter messages from all members**。
- AutoMod：开启 **Block spam content**、**Block mention spam**（限制 5）和 **Block commonly flagged
  words**（全部三个列表）。添加一条自定义规则，屏蔽其他服务器的邀请链接。
- Safety Setup → 开启私信和好友请求的垃圾信息防护。
- 隐私：在 #help 提醒大家永远不要发邮箱、电话号码或密码。Pencil & Tile 永远不会
  索要任何账号。

Discord 自身的最低年龄是 13 岁，符合本应用的 Teen / PEGI 12 分级（词语大作战有风格化的
血液）。所有频道保持适合家庭；不需要任何年龄限制频道。

## 3. 待粘贴的文本

### #welcome

> 欢迎来到 Pencil & Tile 服务器！Pencil & Tile 是一款安静的离线谜题、文字、纸牌
> 和棋盘游戏合集：无广告、无账号、无追踪。
>
> • 卡住了或发现 bug？在 #help 或 #bug-reports 发帖。
> • 有游戏创意或修复建议？到 #ideas。
> • 想提前测试新游戏？在 Google Play 加入测试：
>   https://play.google.com/apps/testing/com.simplegamegen.puzzles
>
> 请阅读 #rules。玩得开心！

### #rules

> 1. 友善待人。禁止骚扰、仇恨、侮辱性称呼或人身攻击。
> 2. 保持适合家庭。禁止成人内容、血腥或惊吓图片。
> 3. 保护隐私。不要分享邮箱、电话、地址或密码，无论是自己的还是别人的。
> 4. 禁止垃圾信息、广告或其他服务器的邀请链接。
> 5. 每个频道保持主题相关；长讨论请用帖子。
> 6. 剧透：把谜题答案夹在 ||剧透标记|| 之间。
> 7. 管理员的决定是最终决定。有问题请用 Discord 的举报工具或 @Moderator。

### #bug-reports 发帖模板

> **游戏：**
> **发生了什么：**
> **你期望什么：**
> **复现步骤：**
> **手机型号和 Android 版本：**
> **应用版本**（设置 → 关于）：

## 4. 创建完成之后

发送永久邀请链接（Server Settings → Invites，永不过期，不设成员上限）。它可以放到
应用的 设置 → 关于 界面、Play 商店完整描述和 `README.md` 中。
