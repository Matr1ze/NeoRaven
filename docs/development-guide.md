# NeoRaven 开发指南

本文根据 2026-12-09 本地 `feat/block-animation` 分支、提交 `047b03d` 的源码整理。后续开发以实际代码为准，历史对话中的接口和版本号可能已经过时。

## 1. 项目与构建环境

这是 Minecraft **1.8.9 Forge 客户端 Mod**，源代码主要使用 Java，构建脚本使用 Kotlin DSL；不是独立 Minecraft 启动器工程。

| 项目 | 当前配置 |
| --- | --- |
| 构建入口 | 仓库自带的 Gradle Wrapper，无需安装系统 Gradle |
| Gradle | 8.8，见 `gradle/wrapper/gradle-wrapper.properties` |
| 推荐运行 Gradle 的 JDK | JDK 17；本机默认 `java` 当前为 JDK 21，不能据此判断编译目标 |
| 编译工具链 | JDK 8，`java.toolchain.languageVersion = 8` |
| Minecraft | 1.8.9 |
| Forge | 11.15.1.2318 |
| MCP mappings | `mcp_stable:22-1.8.9` |
| Loom | Essential Architectury Loom `0.10.0.5`，Forge 平台 |
| Mixin | 内嵌 `libs/mixin-0.7.11-SNAPSHOT.jar` |
| 发布产物 | `build/libs/RavenB4.jar`，由 `remapJar` 指定文件名 |
| 编码 | Java 编译使用 UTF-8 |

安装 JDK 17 和 JDK 8，让 Gradle 能发现 Java 8 工具链。新代码保持 Java 8 语法和运行时兼容性，不要直接使用 Java 9+ API。Gradle 自己使用较新 JDK，不代表客户端也可以使用那些 API。

Windows PowerShell 常用命令（在仓库根目录执行）：

```powershell
# 当前终端选择 JDK 17，不修改系统环境变量
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"

# 确认 Wrapper 和工具链
.\gradlew.bat --version
.\gradlew.bat javaToolchains

# 编译、检查、构建发布包
.\gradlew.bat compileJava
.\gradlew.bat localizationCheck
.\gradlew.bat build

# 启动开发客户端
.\gradlew.bat runClient
```

上面的 JDK 17 路径是本机已有目录，其他开发者需要按自己的安装位置修改。首次构建需要联网下载 Gradle、Minecraft、Forge、mappings 和 Maven 依赖；`libs/` 中的本地依赖也必须完整保留。依赖不全时，离线构建无法代替首次下载。

`build` 会走 `check`，其中额外执行 `localizationCheck`，入口为 `src/test/java/xyz/daikirai/client/UiLanguageCheck.java`。这项检查不代表已验证所有游戏内渲染和交互。

正式实例安装时使用重映射后的 `RavenB4.jar`，放进该实例实际使用的 `mods/` 目录。PCL 开启版本隔离时以实例目录为准，不能一律写到公共 `.minecraft/mods/`。避免同时加载两个 NeoRaven 版本。本次文档整理未执行构建或部署。

## 2. 目录与入口

以下路径均相对仓库根目录。

| 路径 | 用途 |
| --- | --- |
| `build.gradle.kts` | 插件、依赖、Java 工具链、资源处理、打包和检查任务 |
| `settings.gradle.kts` | 插件仓库和 Loom 插件解析 |
| `src/main/java/xyz/daikirai/ClickGuiMod.java` | Forge Mod 入口、初始化、GUI 切换和事件分发 |
| `src/main/java/xyz/daikirai/module/` | 功能模块、模块注册和设置模型 |
| `src/main/java/xyz/daikirai/client/` | 配置、聊天命令、首次启动、字体偏好、界面语言、声音等 |
| `src/main/java/xyz/daikirai/gui/onyx/` | Onyx ClickGUI、控件、主题、HUD 和菜单 |
| `src/main/java/xyz/daikirai/gui/onyx/render/` | 2D 绘制、字体、模糊和动画组件 |
| `src/main/java/xyz/daikirai/gui/onyx/menu/` | 主菜单、Android 风格界面、欢迎页、启动动画 |
| `src/main/java/xyz/daikirai/render/` | 世界、手部、粒子等效果渲染器；`weaponmodel/` 为武器模型相关实现 |
| `src/main/java/xyz/daikirai/mixin/` | Minecraft 渲染、输入、网络等注入点 |
| `src/main/java/xyz/daikirai/music/` | 网易云请求、登录、播放、封面缓存、歌词与音乐界面 |
| `src/main/java/xyz/daikirai/account/` | 游戏账号和代理相关实现 |
| `src/main/java/xyz/daikirai/script/` | 脚本桥接、反射和事件分发 |
| `src/main/java/xyz/daikirai/via/` | 协议兼容、版本选择及现代内容适配 |
| `src/main/resources/` | Mixin 配置、Mod 元数据及 `assets/` 资源 |
| `libs/` | 随包内嵌的本地依赖与 Via 运行时说明 |
| `docs/` | 开发与交接文档 |

Mod ID 仍为 `clickgui`，Java 包名仍为 `xyz.daikirai`。项目的 Gradle 版本和 `@Mod` 版本当前为 `1.0.0`，发布文件名却为 `RavenB4.jar`；文件名、窗口标题和 Mod 版本是不同入口，发布时需分别核对。

## 3. 可以直接复用的 UI 与渲染能力

### 页面和控件

优先参考 `gui/onyx/Widgets.java` 和现有页面的调用方式。主题实现位于 `gui/onyx/material/Theme.java`，菜单主题还有 `menu/MenuTheme.java`；`util/Theme.java` 是另一套已有主题工具，接入前确认调用对象。

菜单入口和切换可参考 `MenuStyle`、`SettingsStyle`、`MenuStyleSwitch`、`AndroidScreens`。列表页、设置页可参考 `AndroidListScreen`、`AndroidSettingsScreen`；现有账号、代理和协议选择页面也可作为扩展入口参考。

### 统一 2D 绘制

`gui/onyx/render/UI.java` 已有以下能力，无需每个界面重写：

| 能力 | 可查阅的方法 |
| --- | --- |
| 绘制开始、结束 | `begin()`、`end()` |
| 透明度栈 | `alphaPush()`、`alphaPop()` |
| 变换与裁剪 | `push()`、`pop()`、`translate()`、`scale()`、`scissorPush()`、`scissorPop()` |
| 基础图形 | `rect()`、`rounded()`、`outline()`、`circle()` |
| 渐变 | `gradient()`、`gradient4()` |
| 图片 | `image()`、`imageNearest()`、`imageRounded()` |
| 阴影 | `shadow()`、`softShadow()` |
| 毛玻璃 | `frost()`、`frostCorners()`、`hudFrost()` |
| HUD 与覆盖面板背景 | `hudBackground()`、`overlayBackground()`、`hudDispersion()` |
| 文字与图标 | `text()`、`icon()` |

具体参数以方法签名和现有调用点为准。像素图和皮肤类图片可参考 `imageNearest()`，不要随意改变全局纹理采样状态。阴影应按已有软阴影接口接入，避免额外叠加硬黑色外框。

`Blur` 管理模糊准备和纹理，`ClickGuiBlur` 管理 GUI 背景绘制及关闭过渡。毛玻璃、液态玻璃涉及背景捕获和渲染时序，仅调用一个圆角填充函数并不能替代完整接入；新面板优先沿用同类面板的背景调用链。

### 字体和语言

- `Typeface` 提供 `DISPLAY`、`HEADLINE`、`BODY`、`LABEL`、`CAPTION` 等文字样式；`TtfFont` 负责字体加载和绘制。
- `FontPreference.current()` / `select(...)` 管理用户字体偏好；`FontSelectScreen` 是现成的选择页。
- 默认 AUTO 使用 Google Sans 领跑、中文回退 MiSans；MISANS 模式让 MiSans 同时绘制中英文。不能把它描述成“所有模式英文都固定为 Google Sans”。
- `Typeface.google(...)` / `misans(...)` 可固定预览字体。字体对象和图集应复用，避免逐帧加载或反复清缓存。
- 当前客户端翻译入口为 `client/UiLanguage`：`text()`、`format()`、`moduleName()`、`moduleHelp()`。
- 字典为 `assets/clickgui/lang/zh_cn.json`，模块说明为同目录 `module-help.json`。
- 翻译显示文字时保留模块 ID、设置键和命令标识，避免破坏配置读取。不要根据历史对话直接接旧版 `Lang` / `ClientLanguage` 接口。

### 动画和进度组件

- `Anim`：固定时长插值；`to(target, durationMs, ease)` 后按帧调用 `update(deltaMs)`，再读 `value()`。
- `Spring`：带速度的弹簧；`target(...)`、`impulse(...)`、`update(deltaMs)`；适合卡片、按钮、转场。
- `Ease`：已有缓动曲线。
- `GuiOpenAnimation`、`HudTransition`：界面和 HUD 过渡相关实现。
- `M3WavyProgress`、`WavyProgressIndicator`、`M3LoadingIndicator`、`M3ShapeMorphProgress`：现有 MD3 加载效果，可按需求参考。
- `EarlySplash`、`StartupAnimation`、`StartupProgress`、`WaitingParticles`：早期启动、启动进度和等待阶段效果。

动画时间增量使用毫秒；不要用“每帧固定加一个值”实现速度，否则帧率变化会改变动画节奏。

## 4. 添加功能模块和命令

模块基类是 `module/Module.java`，统一持有名称、分类、快捷键、启用状态和设置列表。新增模块通常需要：

1. 在对应分类目录创建 `Module` 子类，参考同类现有模块的构造和事件处理。
2. 通过 `registerSetting(...)` 注册设置；现成类型有 `ButtonSetting`、`SliderSetting`、`ColorSetting`、`DescriptionSetting`。
3. 在 `ModuleManager` 的现有注册流程中接入，检查名称、配置兼容和 GUI 显示。
4. 核对启停时的事件注册、状态恢复和资源释放。涉及世界对象时处理未进世界、切服和退出世界的情况。
5. 补齐 `UiLanguage` 对应显示文字；需要命令时在 `client/ChatCommands.java` 分发处接入并更新 `.help`。

不要绕过模块生命周期直接修改 `enabled` 字段：基类还负责 HUD 时间、声音和其他启停行为。快捷键隐藏也有独立状态：`gui/onyx/hud/KeybindsHidden` 会参与模块启停提示判断；如果按键生效但通知不显示，应同时检查 `.hidekey` 设置，不能只查按键事件。

Mixin 配置位于 `src/main/resources/clickgui.mixins.json`。新增注入类时检查配置注册、目标方法、refmap 和 OptiFine 兼容；不要仅以开发环境能编译作为发布环境有效的依据。

## 5. 首次启动和交接接口

当前流程：

1. `ClickGuiMod.init()` 先执行 `FirstRun.capture()`，依据游戏目录下 `keystrokes/` 是否已存在判断首次启动。
2. 加载 `FontPreference`、`UiLanguage`，随后初始化模块并加载客户端配置。
3. `ClickGuiMod.onGuiOpen()` 在首次主菜单打开、尚未进入世界时，用 `WelcomeScreen` 替换主菜单。
4. 欢迎页保留字体选择入口；完成流程调用 `FirstRun.dismissed()`，再进入所选菜单。

`capture()` 必须在配置目录被创建前调用。当前首次启动检测不依赖旧对话里的 `soar-setup-v1.done` 标记文件。

欢迎动画交接仍可参考 `docs/welcome-screen-handoff.md`，但该文档描述的 tick 入口和部分字体规则已落后于当前实现；以本节、`FirstRun`、`ClickGuiMod` 和 `Typeface` 的代码为准。后续重写视觉时保留首次启动入口、字体入口、完成动作，并核对页面缩放与鼠标坐标反算的一致性。

## 6. 配置、账号与音乐

配置根目录由 `ClientConfig.DIR` 定义，为 **当前 Minecraft 游戏目录下的 `keystrokes/`**，不是固定指向某一个 PCL 实例。

| 文件或目录 | 用途 |
| --- | --- |
| `keystrokes/config.txt` | 客户端基础配置 |
| `keystrokes/profiles/` | 模块配置；部分保存流程有 `backup/` 备份 |
| `keystrokes/ui-font.txt` | 字体偏好 |
| `keystrokes/ui-language.txt` | 当前客户端 UI 语言 |
| `keystrokes/accounts.json` | 游戏账号管理数据 |

网易云代码可以复用 `MusicManager`、`AudioEngine`、`NeteaseClient`、`NeteaseHttp`、`CoverCache`、`LyricsParser`。音乐界面、灵动岛和歌词显示分别参考 `MusicScreen`、`MusicIsland`、`LyricHud`、`WorldLyrics`、`FullscreenLyricsScreen`。网络请求、音频解码、封面加载应沿用现有异步和缓存逻辑，避免放到绘制循环里阻塞。

音乐登录会话由网易云 HTTP 层管理，游戏账号由 `AccountManager` 管理，两者不是同一个登录。测试首次欢迎页时，先完整备份实例配置并单独保留音乐登录数据；不要为了重跑欢迎页直接删除整个 `keystrokes/`。配置、账号文件和 Cookie 不应进入 PR 或诊断输出。

## 7. 已有依赖与边界

| 依赖 | 用途 |
| --- | --- |
| LWJGL / OpenGL、Forge、Minecraft API | 游戏与渲染环境提供 |
| Mixin 0.7.11 | 修改 Minecraft 行为和注入渲染入口 |
| JLayer | Java 8 下的 MP3 解码 |
| ZXing core 3.5.3 | 音乐二维码登录的二维码生成 |
| JOML 1.10.5 | 数学计算 |
| `via-protocol-java8-26.3.jar` | Java 8 可用的协议兼容运行时 |

`embed` 配置中的依赖会经 `zipTree` 合入 jar。更新依赖时核对 Java 8 支持、重复类、服务描述和许可证，不要把一整套现代客户端运行时直接塞进当前 Mod。

Via 的组件版本和来源见 `libs/README-via-26.3.md` 及相邻 JSON。该说明引用了 `tools/build_via_runtime.py`，但本分支没有 `tools/` 目录，不能直接照抄重建命令；常规客户端构建使用现有运行时 jar 即可。

## 8. 修改后的验证

- 一般逻辑改动先执行 `compileJava`，发布前执行 `build`；翻译修改应通过 `localizationCheck`。
- UI 修改手动验证窗口、最大化、F11、不同 GUI 缩放、中文/英文、两种字体和页面返回。
- 玻璃与 HUD 修改核对背景捕获、窗口尺寸变化、透明度、阴影、皮肤清晰度和附魔裁剪；成对恢复深度、混合、透明度、纹理、裁剪和帧缓冲状态。
- 菜单与启动动画保留现有帧率控制，避免额外忙循环或取消限帧；出现硬件电流声时先比较帧率和 GPU 负载。
- 功能模块核对启停、快捷键、配置加载、换世界和资源释放。
- 游戏日志查看实际实例的 `logs/latest.log`；开发运行另保留 Gradle 终端输出。概率性输入问题需要现场状态和复现步骤，单靠编译不能确认修复。

## 9. Git 与交付

修改前查看 `git status`，确认当前分支和用户已有改动。按功能单独提交，PR 写明问题、最终行为、验证结果和未验证项。配置和登录数据不随源码提交；编译产物按项目发布流程交付。创建 PR 和合并 PR 是两个操作，是否合并按当次明确要求执行。
