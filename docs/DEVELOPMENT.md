# NeoRaven 开发接口速查

项目是 Minecraft 1.8.9 Forge 客户端 Mod，Java 8 源码。下列路径均相对仓库根目录，Java 包路径以 `src/main/java/xyz/daikirai/` 为起点。

视觉与界面开发遵循 **Material Design 3（MD3）**，优先复用现有主题和控件。

## 构建

安装 JDK 17（运行 Gradle）和 JDK 8（编译工具链），使用仓库自带的 Wrapper。

| 操作 | Windows PowerShell | Linux / macOS |
| --- | --- | --- |
| 编译 | `.\gradlew.bat compileJava` | `sh ./gradlew compileJava` |
| 翻译检查 | `.\gradlew.bat localizationCheck` | `sh ./gradlew localizationCheck` |
| 完整构建 | `.\gradlew.bat build` | `sh ./gradlew build` |
| 开发客户端 | `.\gradlew.bat runClient` | `sh ./gradlew runClient` |

发布产物：`build/libs/RavenB4.jar`，安装到目标游戏实例的 `mods/`。

## 功能模块

| 用途 | 源码入口 / 方法 |
| --- | --- |
| 模块基类 | `module/Module.java`：`registerSetting(...)`、`enable()`、`disable()`、`isEnabled()`、`onEnable()`、`onDisable()` |
| 视觉模块快捷接口 | `module/render/VisualModule.java`：`slider(...)`、`mode(...)`、`toggle(...)`、`color(...)`；同包子类可用 |
| 开关设置 | `module/setting/ButtonSetting.java`：`isToggled()`、`setEnabled(boolean)` |
| 数值 / 模式设置 | `module/setting/SliderSetting.java`：`getInput()`；构造参数中的 `options` 用于模式选项 |
| 颜色设置 | `module/setting/ColorSetting.java`：`color()`、`setColor(int)` |
| 注册模块 | `module/ModuleManager.java`；模块清单 `src/main/resources/assets/clickgui/modules.json` |
| Mixin 注入 | `mixin/`；登记到 `src/main/resources/clickgui.mixins.json` |
| OptiFine 注入处理 | `via/OptifineMixinPlugin.java` |

新增视觉模块可参考 `module/render/ChunkAnimationModule.java`。模块类中注册设置，再接入 `ModuleManager` 和模块清单。

## 界面与绘制

主要入口：`gui/onyx/render/UI.java`。常用方法如下，完整参数和重载直接在该文件查找。

| 用途 | 方法 |
| --- | --- |
| 绘制开始 / 结束 | `begin()`、`end()` |
| 透明度 | `alphaPush(float)`、`alphaPop()` |
| 变换 / 裁剪 | `push()`、`pop()`、`translate(...)`、`scale(...)`、`scissorPush(...)`、`scissorPop()` |
| 图形 | `rect(...)`、`rounded(...)`、`outline(...)`、`circle(...)` |
| 渐变 | `gradient(...)`、`gradient4(...)` |
| 图片 | `image(...)`、`imageNearest(...)`、`imageRounded(...)` |
| 阴影 | `shadow(...)`、`softShadow(...)` |
| 毛玻璃 / HUD 背景 | `frost(...)`、`hudBackground(...)`、`overlayBackground(...)` |
| 文字 / 图标 | `text(...)`、`icon(...)` |

其他常用入口：

| 用途 | 文件 / 接口 |
| --- | --- |
| 控件 | `gui/onyx/Widgets.java`：`toggle(...)`、`menu(...)`、`divider(...)`、`stateLayer(...)` |
| 主题 | `gui/onyx/material/Theme.java`；菜单主题 `gui/onyx/menu/MenuTheme.java` |
| 字体 | `gui/onyx/render/Typeface.java`：`DISPLAY`、`HEADLINE`、`BODY`、`LABEL`、`CAPTION` |
| 字体偏好 | `client/FontPreference.java`：`current()`、`select(...)` |
| 背景模糊 | `gui/onyx/render/Blur.java`、`gui/onyx/render/ClickGuiBlur.java` |
| 页面示例 | `gui/onyx/menu/` 中的现有页面 |

## 动画

位于 `gui/onyx/render/`，时间单位为毫秒。

```java
Anim animation = new Anim(0.0F);
animation.to(1.0F, 250.0F, Ease.DECELERATE);
// 每帧更新
animation.update(deltaMs);
float value = animation.value();
```

弹簧动画：`Spring.target(float)` 设置目标，`impulse(float)` 添加速度，每帧 `update(deltaMs)`，通过 `value()` 读取结果。

加载组件可查找：`M3WavyProgress`、`WavyProgressIndicator`、`M3LoadingIndicator`、`M3ShapeMorphProgress`。

## 翻译与常用系统

| 用途 | 入口 |
| --- | --- |
| 翻译 | `client/UiLanguage.java`：`text(...)`、`format(...)`、`moduleName(...)`、`moduleHelp(...)` |
| 中文字典 | `src/main/resources/assets/clickgui/lang/zh_cn.json` |
| 模块下方说明 | `src/main/resources/assets/clickgui/lang/module-help.json` |
| 聊天命令 | `client/ChatCommands.java` |
| 首次启动 | `client/FirstRun.java`；欢迎页说明见 [welcome-screen-handoff.md](welcome-screen-handoff.md) |
| 音乐 | `music/`：`MusicManager`、`AudioEngine`、`NeteaseClient`、`CoverCache`、`LyricsParser` |
| 账号 | `account/AccountManager.java` |
| 协议兼容 | `via/`；依赖说明 `libs/README-via-26.3.md` |

客户端配置位于实际游戏实例的 `keystrokes/`，日志位于该实例的 `logs/`。渲染和交互改动除构建检查外，还需进游戏验证。
