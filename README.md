# 特别鸣谢
- [OpenB4](https://codeberg.org/abusez/OpenB4/releases)
- [OpenOnyx](https://github.com/OpenAi-Italian-Industries/OpenOnyx)
- [OpenExpo](https://github.com/NoHackClient/OpenExpo)
- [OpenSlinky](https://github.com/Skid-Technology/OpenSlinky)

## 没有这些开源项目，就不会有现在的NeoRaven。


  


- **构建**：安装 JDK 17 和 JDK 8，使用 JDK 17 运行 Gradle Wrapper：Windows 执行 `.\gradlew.bat build`，Linux/macOS 执行 `./gradlew build`（Wrapper 使用 Gradle 8.8，编译与检查使用 Java 8 工具链，无需另装 Gradle）。将 `build/libs/RavenB4.jar` 放入 `.minecraft/mods/`。首次构建需要下载 Wrapper 并解析 Loom 与 Forge 依赖。
- **配置目录**：`.minecraft/keystrokes/`
- **命令**：游戏里输入 `.help` 
- 仅用于学习研究，与 Mojang / Microsoft / Hypixel 无关，使用风险自负。

## 开发文档

构建环境、运行命令、可复用 UI 和渲染组件、模块扩展及配置说明见 [NeoRaven 开发指南](docs/development-guide.md)。
