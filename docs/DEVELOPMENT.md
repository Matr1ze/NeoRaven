# NeoRaven 开发注意事项（交接文档）

本文写给接手 NeoRaven 开发的人。目的是让你少踩已经踩过的坑。界面欢迎页的交接另见 [welcome-screen-handoff.md](welcome-screen-handoff.md)。

---

## 1. 环境与构建

| 项目 | 版本 / 说明 |
|---|---|
| 游戏 | Minecraft 1.8.9 + Forge `11.15.1.2318` |
| 语言 | Java 8（`build.gradle.kts` 里用 toolchain 固定为 8） |
| 构建 | Gradle 8.8 + Essential Loom `0.10.0.5` |
| 映射 | MCP `stable_22`（源码里用 MCP 名，比如 `func_179834_f()` 这种是没有 MCP 名的方法） |
| Mixin | 内嵌 `libs/mixin-0.7.11-SNAPSHOT.jar`，配置文件 `src/main/resources/clickgui.mixins.json`，refmap 名 `clickgui.refmap.json` |
| 产物 | `build/libs/RavenB4.jar`（`remapJar` 输出，**只用这个**，不要拿未 remap 的 jar） |

构建：

```bash
./gradlew build
```

- 构建过程会跑一次本地化检查，看到 `Localization checks passed` 才算通过。
- `gradle.properties` 里守护进程是 `-Xmx2g`。**游戏开着的时候构建，可能因为系统内存不足导致 Gradle 守护进程崩溃**（根目录会多出 `hs_err_pid*.log`，日志里写着 `Native memory allocation (mmap) failed`）。这不是代码问题，关掉游戏重新构建即可。根目录这些 `hs_err_pid*.log` / `replay_pid*.log` 可以直接删，建议加进 `.gitignore`。
- 编译输出里有一条 `MixinGuiIngameTotemVia ... Cannot find target method "func_175180_a(F)V"` 的警告，是老问题：它同时写了 MCP 名和 SRG 名两个目标，有一个找不到是正常的，不影响运行。
- 拷贝 jar 部署时，**一定要先确认构建成功再拷**。在脚本里用 `| tail` 截输出会吞掉 Gradle 的失败退出码，导致把旧 jar 当新 jar 部署。

## 2. 测试环境

- 启动器开了**版本隔离**：游戏目录是 `.minecraft/versions/1.8.9-Forge_11.15.1.2318/`，不是 `.minecraft/` 根目录。mods、日志、配置都在版本目录下面。
- 日志：看 `versions/1.8.9-Forge_11.15.1.2318/logs/fml-client-latest.log`。模组里 `System.out` / `System.err` 的输出都在这里（`latest.log` 里没有）。根目录 `.minecraft/logs` 是很久以前的旧日志，别看错。
- 客户端配置：`versions/1.8.9-Forge_11.15.1.2318/keystrokes/`
  - `config.txt`：分类面板位置、好友等全局配置。
  - `profiles/`：模块开关和滑块数值存在 profile 里。**没保存过 profile 的话这里是空的，重启后滑块会回到代码里的默认值。**
- 改模块默认值有两处：
  - 模块是否默认开启：`src/main/resources/assets/clickgui/modules.json` 里对应条目的 `"enabled"`。
  - 滑块 / 开关默认值：模块类里 `slider(...)` / `toggle(...)` 的第二个参数。
- 同时测**单人世界**和**多人服务器**（Hypixel）。单人世界走内置服务器，很多问题只在一边出现（见第 4 节）。

## 3. Git 与 PR 流程

- 远端：
  - `upstream` = `Matr1ze/NeoRaven`（主仓库，PR 合到这里的 `main`）
  - `origin` = 你自己的 fork
- 流程：从最新的 `upstream/main` 拉功能分支 → 本地构建并进游戏测试 → 推分支 → 向 `Matr1ze/NeoRaven` 的 `main` 开 PR → 合并 → 删除功能分支（上游、fork、本地三处）。
  ```bash
  gh pr create -R Matr1ze/NeoRaven --base main --head <分支名>
  ```
- 提交说明沿用现有风格：`feat(render): ...`、`fix(...): ...`，英文。
- 提交只用你自己的身份。项目约定**不加 AI 署名**（不要 `Co-Authored-By: Claude ...`，PR 描述里也不要 “Generated with ...”）。用 AI 工具辅助开发时，记得在工具里设置好这一条。
- 遗留状态（交接时）：
  - 有人 fork 的 `main` 比上游多出提交、和上游分叉了，推 `main` 会被拒。**不要强推**，先看清多出来的是什么。
  - 本地有大量 `backup/*`、`codex/*`、`local/*` 等旧分支，以及一个 `feat/warp-fakeworld`。删之前用 `git branch --merged main` 或 `git merge-base --is-ancestor <分支> main` 确认已经合进 main。

## 4. 代码结构与容易踩的坑

代码在 `src/main/java/xyz/daikirai/`：`module/`（各功能模块）、`mixin/`、`hook/`、`render/`、`gui/`、`via/`（版本协议转换）等。

### 4.1 新增模块

- 在 `modules.json` 里登记，设置 `category`、默认开关等。
- 界面文字要加中文翻译：`src/main/resources/assets/clickgui/lang/zh_cn.json`。模块名、每个设置项的名字都要加，否则本地化检查可能不通过，或者界面上显示英文。
- 删除某个设置项时，**记得把对应的翻译条目也删掉**。

### 4.2 事件总线（重要）

1.8.9 有两条事件总线，挂错了要么收不到事件，要么出怪问题：

- `MinecraftForge.EVENT_BUS`：渲染事件（`RenderWorldLastEvent`、`RenderHandEvent`、`EntityViewRenderEvent` 等）、世界 / 实体事件、声音事件。
- `FMLCommonHandler.instance().bus()`：`TickEvent`（`ClientTickEvent`、`RenderTickEvent`）、`InputEvent`（`KeyInputEvent`、`MouseInputEvent`）。

**不要往事件总线注册匿名类**（`register(new Object() { @SubscribeEvent ... })`）。用具名的 public 类。

已知问题：`GameLogModule.link()` 就是这样把 `KeyInputEvent` 用匿名类注册到了 `MinecraftForge.EVENT_BUS`，B2.5 版本因此崩溃（`ClassCastException: SoundLoadEvent cannot be cast to KeyInputEvent`，栈顶是 `GameLogModule$1.onKey`）。**这个还没修**，修法是改成具名类并注册到 FML 总线，改完要进游戏确认不再崩、Game Console 快捷键仍然可用。

### 4.3 收包钩子

- 服务端发来的包都经过 `MixinNetworkManager` → `Hooks.onReceive(packet, handler)` → 各模块的 `onReceivePacket`，返回 `false` 表示拦下这个包。
- `Hooks.onReceive` 里各模块的调用**有先后顺序**。Warp Transition 放在最前面，因为它会暂存包、稍后按原顺序回放；放在后面会让其他模块先处理一遍、回放时再处理一遍。
- **单人世界的内置服务器也走同一个钩子**（线程名 `Netty Local Client IO`）。只想处理客户端自己的连接时，先判断 `handler instanceof INetHandlerPlayClient`。
- 处理 `S08PacketPlayerPosLook` 时要看相对坐标标志（`func_179834_f()`），带标志的坐标是相对于玩家当前位置的偏移，不是绝对坐标。
- 拦包要非常小心：拦住的时间长了，服务器会以为客户端没收到，反复重发，表现为世界卡死、天空和手臂闪烁。保活（`S00`）、断线（`S40`）、压缩设置（`S46`）永远不要拦。

### 4.4 Mixin

- 所有 mixin 都要登记在 `clickgui.mixins.json`。
- 方法名用 MCP 名；没有 MCP 名的方法写 SRG 名（`func_xxx`）。
- OptiFine 会改写不少原版方法，和 OptiFine 冲突的 mixin 由 `via/OptifineMixinPlugin.java` 处理。改渲染相关的 mixin 后，**装着 OptiFine 再测一次**。
- `Minecraft.loadWorld` 上挂了多个 Warp Transition 相关的注入（跳过加载画面、跳过 `System.gc()`、保留旧世界渲染器）。改这个方法相关的 mixin 时先看清已有的几个。

## 5. Warp Transition 模块速览

文件：`module/render/WarpTransitionModule.java`、`render/WarpRenderer.java`、着色器 `assets/onyx/shaders/core/onyx_warp.fsh`。

- 状态机：`IDLE → CAPTURE → SWEEP（由远到近收束）→ BLACK（黑屏等新世界加载）→ REVEAL（由脚下向外扩散）→ IDLE`。
- 触发：
  - `S08` 位移超过 8 格 → 同世界传送。
  - `S01 JoinGame`（BungeeCord 跨服，比如 Hypixel `/hub`）或 `S07 Respawn` → 跨世界传送。
  - 死亡重生、末影珍珠落地不触发；结束后 2 秒冷却，避免服务器后续的 `S08` 重复触发。
- 传送本身**不延迟**：包只暂存约一个 tick 就回放，服务器那边玩家已经过去了，只是画面还停留在出发点。
- 收束期间每帧开头把真实玩家临时钉在出发点（跨世界时再把 `mc.theWorld` 临时换成旧世界），帧结束时还原，见 `swapIn` / `swapOut`。**不创建相机实体，也不切换 `renderViewEntity`**（以前这么做过，短动画会明显卡顿）。
- 跨世界时，`loadWorld` 被拦住不重绑渲染器，渲染器停在旧世界；收束扫过的区块列会逐列卸载，收束结束后再把渲染器交给新世界。
- 默认时长：收束 / 扩散各 0.25 秒（可调范围 0.2–8 秒）。调试动画连贯性时可以临时拉到 5 秒以上。
- 已知小问题：跨服时回放暂存包，日志里会刷一批 `replay failed for S3EPacketTeams: NullPointerException`。功能上没看到影响，但没查根因。

## 6. 交接时待办

- [ ] 修复 `GameLogModule` 事件注册导致的崩溃（第 4.2 节）。
- [ ] 查 Warp Transition 回放 `S3EPacketTeams` 时的 NPE（第 5 节）。
- [ ] 处理 fork 的 `main` 和上游分叉的问题（第 3 节）。
- [ ] 清理已合并的旧本地分支；把 `hs_err_pid*.log`、`replay_pid*.log` 加进 `.gitignore`。
