# 更新日志

NeoRaven 是面向 Minecraft 1.8.9 Forge 的客户端，基于 OpenB4 / OpenOnyx / OpenExpo / OpenSlinky 的开源成果重建，界面为 Material 3（Onyx）风格。

> **关于本文件的来源**：条目依据上游仓库 `Matr1ze/NeoRaven` 的 git 记录与合并的 PR 整理。
> 2026-11-29 上游 `main` 被重建为新的基线（`b25cfa4` → `12e35c6`），此前的逐条提交已不在 git 历史中，
> 1.2 及更早的内容依据当时的合并 PR、随包说明与代码现状归纳。
>
> 版本号沿用客户端的 1.x 编号；构建产物为 `build/libs/RavenB4.jar`。

---

## [未发布]

### 已知问题

- `build.gradle.kts` 的 `version` 在基线重建时回退成 `1.0.0`（此前为 `1.2`），因此 FML 日志与
  `mcmod.info` 报告的版本是 1.0.0，与实际功能不符。
- HUD 卡片目前没有投影：`UI.shadow()` 是空实现，卡片贴在画面上。若要恢复立体感，需要新增
  带 padding 的高斯阴影 pass（`onyx_shadow`），不能回到 SDF 形状叠加。

---

## [1.2.1] — 2026-11-29

### 新增

- **首次启动字体选择**（[#21](https://github.com/Matr1ze/NeoRaven/pull/21)）
  - 欢迎界面新增"字体"行，打开独立的选择界面：两张卡片、中英文双语实时预览。
  - 分工固定、不开放配置：**中文一律 MiSans，英文/数字一律 Google Sans Flex**；用户选择的是
    "谁领跑一段文字"（`auto` = Google Sans 领跑、中文回退 MiSans；`misans` = 全部 MiSans 领跑）。
  - 选择存于 `keystrokes/ui-font.txt`，在首帧光栅化之前加载；"完成"才提交，Esc 保持原选择。
  - 随时可用 `.font` 重新打开选择界面，或 `.font auto` / `.font misans` 直接切换。
  - 附 `docs/welcome-screen-handoff.md`，说明启动流程、字体 API，以及欢迎动画重写时必须保留的契约。

### 修复

- **玩家皮肤模糊**（[#15](https://github.com/Matr1ze/NeoRaven/pull/15)）
  HUD 头像绘制把共享的皮肤纹理改成 `GL_LINEAR` 且不还原，导致进入游戏后所有玩家模型发糊、
  帽层透明像素被插值成深色接缝。现在 `UI` 在绘制后还原纹理的 min/mag 过滤，皮肤绘制改走新增的
  `UI.imageNearest()`。

- **附魔光效溢出成实心方框**（[#16](https://github.com/Matr1ze/NeoRaven/pull/16)）
  1.8.9 的附魔光效靠 `GL_EQUAL` 深度测试裁剪到物品轮廓，而 HUD 物品绘制时 Onyx 的 shader 仍绑定、
  矩阵/alpha/depth 状态都不对，导致遮罩失效、光效铺满整格。`RenderUtils.drawItem()` 与 `ChestLoot`
  现在先建立固定管线的 GUI item 契约，画完用 `HandState` 整体还原。

- **主界面全速渲染导致电感啸叫**（[#17](https://github.com/Matr1ze/NeoRaven/pull/17)）
  `getLimitFramerate()` 在"无世界/有界面"时直接返回玩家的 Max Framerate，设为"无限"时菜单会跑到
  显卡极限。新增 `MENU_FPS = 120` 上限：标题屏与任何打开的界面最多 120 fps，玩家设得更低时仍遵守，
  世界内无界面不受影响，最小化仍为 20 fps。

- **手部描边拖影在屏幕留下亮色痕迹**（[#19](https://github.com/Matr1ze/NeoRaven/pull/19)）
  拖影反馈缓冲是预乘 alpha，却用 `ONE / ONE` 纯加色合成，逐帧累加后整屏泛白。改为
  `ONE / ONE_MINUS_SRC_ALPHA`；`Trail` 默认关闭；三个设置项改名为 `Motion trail` /
  `Motion trail fade` / `Motion trail intensity`，让旧档案里存的 `Trail: true` 失效，不再自动带回拖影。

- **HUD 卡片四周的深色硬边**（[#20](https://github.com/Matr1ze/NeoRaven/pull/20)）
  `UI.shadow()` 用 SDF 画投影时 `softness = spread` 但 `expansion = 0`，羽化向外的半边被 quad 裁掉，
  实际画出的是紧贴卡片的硬边色带。阴影绘制已移除，20 个调用点与布局保持不变。

### 维护

- 剥离 Compose UI 相关改动，`main` 回到非 Compose 的树（`12e35c6`）；Compose 内容移到 `compose` 分支。
- 上游修正（`32e33f0`，Tianlol）：字体与设置界面的若干问题。
- 基线重建：`b25cfa4` 以 `RavenB4-2026-11-29-compose-gallery-prewarm-normal.jar` 为准，
  `12e35c6` 以 `RavenB4-2026-11-28-hud-glass-exclusive-restored-normal.jar` 为准。

### 未合并（已关闭）

| PR | 标题 | 说明 |
|---|---|---|
| [#18](https://github.com/Matr1ze/NeoRaven/pull/18) | Fix/render skin glint fps | 跨仓库误开的重复 PR，内容已由 #15/#16/#17 覆盖 |
| [#13](https://github.com/Matr1ze/NeoRaven/pull/13) | 修复 Keybinds 折叠行吞掉模块通知 | 基线重建后分支失效 |
| [#12](https://github.com/Matr1ze/NeoRaven/pull/12) | 统一模块开关通知事件 | 同上 |
| [#11](https://github.com/Matr1ze/NeoRaven/pull/11) | 修复 B2 附魔物品光效溢出 | 由 #16 重新提交并合并 |
| [#7](https://github.com/Matr1ze/NeoRaven/pull/7) | 合并本地 1.2 开发成果 | 内容改由 #10 与后续 PR 分批进入 |
| [#6](https://github.com/Matr1ze/NeoRaven/pull/6) | 安卓兼容修改与 i18n | 未合并 |
| [#5](https://github.com/Matr1ze/NeoRaven/pull/5) | 修复玩家皮肤模糊和帽层黑边 | 由 #15 重新提交并合并 |
| [#4](https://github.com/Matr1ze/NeoRaven/pull/4) | 中文提示、液态玻璃与渲染修复 | 未合并 |

---

## [1.2] — 2026-11-08 ~ 2026-11-24

1.2 是功能面变化最大的一版：界面整体换成 Material 3，并补齐了音乐播放器、启动流程与移动辅助。

### 新增

- **Onyx ClickGUI（Material 3）**：全新的面板式界面，含主题色推导、圆角 SDF 形状、磨砂玻璃、
  页面转场与搜索。
- **Material HUD 套件**：水印岛（Island）、数组列表、Keybinds 卡片、计分板、Tab 列表、目标 HUD、
  药水 HUD、Nametags、信息栏、快捷栏、通知（toast）。
- **音乐播放器**：网易云搜索与登录（扫码）、歌词逐行/逐词高亮、封面取色、HUD 迷你播放器。
- **启动与欢迎流程**：自定义启动动画、首次启动欢迎界面（语言 / 无障碍入口）。
- **账号管理**：Microsoft OAuth 登录、账号列表。
- **协议兼容**：内嵌 ViaVersion / ViaBackwards / ViaRewind 的 Java 8 移植，支持高版本服务端。
- **脚本 API**：JS 脚本模块、事件绑定与反射桥。
- **配置档案（Profiles）**：按档案保存模块状态与设置，支持重命名与默认档案。
- **中文界面与提示**：模块名与说明本地化、ClickGUI 中文搜索。
- **移动辅助**：Telly（Scaffold2）与 Bridge Assist，带可见快捷键与专属 HUD 行。

### 修复

- **B2 GUI 无限制渲染、阴影黑边、玩家皮肤模糊**（[#10](https://github.com/Matr1ze/NeoRaven/pull/10)，2026-11-24）
  限制界面渲染帧率、修正阴影绘制、还原皮肤纹理过滤。
- 液态玻璃的跨界面残留、准星丢失、全屏模糊等问题（11-08 前后的一系列 HUD/玻璃修复）。
- CJK 字体在混合文本中的基线错位、光学对齐问题。

### 变更

- 构建脚本改为产出 `RavenB4.jar`；配置目录统一为 `.minecraft/keystrokes/`。
- 模块数量与分类重整，最终为 **11 个分类、163 个模块**：

  | 分类 | 数量 | 分类 | 数量 |
  |---|---|---|---|
  | render | 60 | network | 7 |
  | player | 28 | client | 6 |
  | combat | 21 | world | 3 |
  | movement | 17 | scripts | 1 |
  | minigames | 10 | profiles | 1 |
  | other | 9 | | |

- 聊天命令 60 余条，入口为 `.help`。

---

## [1.0.0] — 2026-10-25

- 首个版本：Material 3 界面骨架、Onyx ClickGUI、基础模块集与 HUD。
- 仓库历史在 2026-11-29 的基线重建中被压缩，本版仅保留基线描述。

---

## 功能概览（1.2.1）

| 子系统 | 内容 |
|---|---|
| 界面 | Onyx ClickGUI（Material 3）、Android 风格菜单、欢迎/启动流程、颜色编辑器 |
| HUD | Island、ArrayList、Keybinds、Scoreboard、TabList、TargetHud、PotionHud、Nametags、InfoBar、Hotbar、Notifications |
| 模块 | 11 个分类、163 个模块 |
| 命令 | 60 余条，`.help` 查看；含 `.font`、`.hidekey`、`.keysize`、`.blur`、`.bind` 等 |
| 音乐 | 网易云搜索/扫码登录、歌词、封面取色、迷你播放器 |
| 网络 | ViaVersion 协议兼容；SOCKS5 / HTTP / FisProxy 代理 |
| 其它 | 账号管理、配置档案、脚本 API、IRC、Hypixel 快捷加入 |

## 构建

```bash
# 需要 JDK 8 工具链（Gradle 会按 toolchain 解析）
./gradlew build
# 产物：build/libs/RavenB4.jar → 放入 .minecraft/mods/
```

首次构建需要解析 Loom 与 Forge 依赖。配置目录为 `.minecraft/keystrokes/`。

---

仅用于学习研究，与 Mojang / Microsoft / Hypixel 无关，使用风险自负。
