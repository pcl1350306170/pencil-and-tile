# 曼卡拉素材

棋盘和弹珠为原创网格。`tools/mancala/generate_board.py` 在 Blender 中构建它们，并把 GLB 写到 `app/src/main/assets/mancala/`。用下面的命令重新生成：

```
blender --background --python tools/mancala/generate_board.py
```

坑的中心和半径读取自 `MancalaScreen.kt` 中的 `MancalaBoard`，碗与石子所在的余弦面相同。棋盘是一块圆角木板，每方六个坑，两端各一个库。每个杯是带低唇的余弦碗，使用 `MancalaBoard` 中的深度。弹珠是单位球体；应用把它缩放到 `MancalaBoard.stoneRadius`，并逐个染成彩色玻璃。

没有下载任何模型。从磁盘读取的图片文件只有已为飞刀保留的 CC0 Wood051 贴图（`tools/knife-flip/textures/`：Colour、NormalGL、Roughness）。它们内嵌在 `board.glb` 中。Wood051 和 Kiara Interior 的署名见 `knife-flip/ASSETS.md`。曼卡拉在运行时复用 Kiara HDRI 做基于图像的光照，不作为背景绘制。

本机的 Blender glTF 导出器没有 Draco 共享库，所以 GLB 未压缩。
