# 飞刀素材

网格模型为原创。`tools/knife-flip/generate_models.py` 在 Blender 中构建它们，并把 GLB 写到 `app/src/main/assets/knife-flip/`。用下面的命令重新生成：

```
blender --background --python tools/knife-flip/generate_models.py
```

比例取自 `FlipPhysics`（8 英寸主厨刀、居中的飞刀、展开的折刀，以及 Dekker 的 204 mm 水瓶）。它们不是描摹任何品牌产品。没有下载任何刀、瓶子或房间模型。蝴蝶刀和菜刀保留在 `generate_models.py` 中，只在 `KNIFE_SHELVED=1` 时导出。它们的 GLB 不在应用资产中。

本机的 Blender glTF 导出器没有 Draco 共享库，所以 GLB 未压缩。网格很小。木纹贴图是内嵌的 JPEG。

## 下载的文件（仅 CC0）

| 素材 | 用途 | 来源 | 作者 | 许可 | 修改 |
| --- | --- | --- | --- | --- | --- |
| Kiara Interior 1K HDR | 仅用于基于图像的光照和反射。不作为背景绘制。 | https://polyhaven.com/a/kiara_interior | Greg Zaal | CC0 1.0 | 只下载了 1K 的 `.hdr`（1.7 MB）。没有其他修改。 |
| Wood051 1K | 刀柄 | https://ambientcg.com/view?id=Wood051 | ambientCG / Lennart Demes | CC0 1.0 | 保留 Colour、NormalGL 和 Roughness。没有附带 displacement 贴图、预览图或自带的 `.blend`。刀柄在生成器内使用缩放到 512 px 的副本。 |

源 JPEG 位于 `tools/knife-flip/textures/`，以便重新运行脚本。HDRI 是运行时文件 `app/src/main/assets/knife-flip/kiara_interior_1k.hdr`。

## 为本应用制作

主厨刀、飞刀、折刀、瓶壳和瓶盖、水体、瓶颈、砧板、台面、橱柜、墙壁、窗户、地板、天花板、马克杯和四块木屑。钢的粗糙度是脚本绘制的拉丝贴图。砧板顶面是生成的枫木端面纹理，砧板侧面和木屑是较浅的纵向纹理。台面使用 Wood051 贴图，顶面大约一个重复。

飞刀的钢和缠绳保持在 `FlipModels.THROWING_THICKNESS`（5 mm）之内。轮廓来自 `blade_profiles.py` 中的刀背和刀刃样条：8 英寸主厨刀（200×48 mm，刀背先平直再凸落，刀刃有弧度，刀尖位于三分之一高度），直矛尖飞刀，以及 85×24 mm 的垂尖折刀。折刀刀柄约 110 mm，带衬片、柄贴和背夹。蝴蝶刀和菜刀的轮廓仍留在该脚本中，对应搁置的生成路径。木屑是小块不规则碎片。房间是封闭的盒子，所以 HDRI 只照亮场景，不会作为照片出现在后面。墙壁是带缓慢色调变化的暖色灰泥，台面和窗户之间有瓷砖挡板。砧板顶面是一排排矩形端面木条，每条带部分年轮弧线和略有差异的枫木色调，而不是一片圆形木片。水是不透明的浅蓝色柱体，带弯月面，并被裁剪使液面保持在瓶内。瓶子使用 alpha 混合玻璃（alpha 0.28）而非折射材质，因为 Filament 的透射通道不会显示瓶内的液体。生成的图像在导出前先写成 PNG：打包的像素缓冲区会导出成黑色 JPEG，这曾让砧板、台面和钢的粗糙度渲染成黑色。导出的水体 GLB 是相同半径下未倾斜的柱体。

## 渲染器

飞刀使用 `io.github.sceneview:sceneview` 4.18.0（Apache 2.0），它引入 Filament 1.71.5（Apache 2.0）。4.52.0 更新，但它用 Kotlin 2.4 构建，而目前没有 KSP 发行版支持 Kotlin 2.4。本应用用 KSP 处理 Room，而 KSP 2.3.12 还要求 Android Gradle Plugin 8.12。SceneView 4.18.0 是仍能在此编译的最新版本：Kotlin 2.3.20、KSP 2.3.11、AGP 8.10.1、minSdk 26（该库的 minSdk 是 24）。

SceneView 4.18 针对 Compose BOM 2026.05.01 编译。本应用使用同一个 BOM。固定到较旧的版本（2024.09.00）会移除 `Composer.shouldExecute` 和 `getCurrentCompositeKeyHashCode`，飞刀会在首次组合时、渲染任何一帧之前崩溃。
