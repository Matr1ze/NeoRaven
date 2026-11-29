# 特别鸣谢
- [OpenB4](https://codeberg.org/abusez/OpenB4/releases)
- [OpenOnyx](https://github.com/OpenAi-Italian-Industries/OpenOnyx)
- [OpenExpo](https://github.com/NoHackClient/OpenExpo)
- [OpenSlinky](https://github.com/Skid-Technology/OpenSlinky)

## 没有这些开源项目，就不会有现在的NeoRaven。


  


- **构建**：Gradle 7.6.4 使用 JDK 17 执行 `build`，将 `build/libs/RavenB4.jar` 放入 `.minecraft/mods/`。首次构建需要解析 Compose 和 Kotlin 依赖。
- **配置目录**：`.minecraft/keystrokes/`
- **命令**：游戏里输入 `.help` 
- 仅用于学习研究，与 Mojang / Microsoft / Hypixel 无关，使用风险自负。

## Compose UI（普通版）

进入世界后在聊天框输入 `/composeui`，可体验 Material 3 开关、滑块和重置按钮。按 Esc 关闭预览。运行库随普通版 JAR 打包，游戏运行环境仍为 Forge 1.8.9 和 Java 8。

新界面可以继承 `xyz.daikirai.gui.compose.ComposeGuiScreen`，在 `Content()` 中编写 `@Composable` 内容。基类管理游戏内绘制、鼠标和滚轮、键盘导航、界面缩放和关闭时的资源释放。
