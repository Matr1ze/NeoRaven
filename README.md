# 人生有梦，各自精彩
### 以后新版本将不再对外公开，直到高版本26.4 Fabric（[Nihilum](https://github.com/Matr1ze/Nihilum)）写好，大概27年1月左右



# 特别鸣谢
- [OpenB4](https://codeberg.org/abusez/OpenB4/)
- [OpenOnyx](https://github.com/Corpselan/OpenOnxy)
- [OpenExpo](https://github.com/NoHackClient/OpenExpo)
- [OpenSlinky](https://github.com/Skid-Technology/OpenSlinky)
- [Tritium Music](https://github.com/IzumiiKonata/tritium-music)
- [OpenRise](https://github.com/NoHackClient/Rise-6.9.5)
- [FuriahVisuals](https://github.com/4everdies/furiahvisuals)

## 没有这些开源项目，就不会有现在的NeoRaven。


  


- **构建**：安装 JDK 17 和 JDK 8，使用 JDK 17 运行 Gradle Wrapper：Windows 执行 `.\gradlew.bat build`，Linux/macOS 执行 `./gradlew build`（Wrapper 使用 Gradle 8.8，编译与检查使用 Java 8 工具链，无需另装 Gradle）。将 `build/libs/RavenB4.jar` 放入 `.minecraft/mods/`。首次构建需要下载 Wrapper 并解析 Loom 与 Forge 依赖。
- **配置目录**：`.minecraft/keystrokes/`
- **命令**：游戏里输入 `.help` 
- 仅用于学习研究，与 Mojang / Microsoft / Hypixel 无关，使用风险自负。

## 开发文档

常用模块、绘制、动画和翻译接口见 [开发指南](docs/DEVELOPMENT.md)。
