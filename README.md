# 特别鸣谢
- [OpenB4](https://codeberg.org/abusez/OpenB4/releases)
- [OpenOnyx](https://github.com/OpenAi-Italian-Industries/OpenOnyx)
- [OpenExpo](https://github.com/NoHackClient/OpenExpo)
- [OpenSlinky](https://github.com/Skid-Technology/OpenSlinky)

## 没有这些开源项目，就不会有现在的NeoRaven。


  


- **最新 JAR 下载**：[RavenB4.jar](https://github.com/Matr1ze/NeoRaven/releases/latest/download/RavenB4.jar)（[构建记录](https://github.com/Matr1ze/NeoRaven/actions/workflows/build-jar.yml)、[SHA-256 校验文件](https://github.com/Matr1ze/NeoRaven/releases/latest/download/RavenB4.jar.sha256)）。
- **自动构建**：每天北京时间 00:00 和每次 main 更新后触发，构建并检查通过后发布到 Releases。GitHub 定时任务可能延迟；下载入口指向最近一次成功发布，构建失败时保留上一版。维护者也可在 Actions → Build latest JAR → Run workflow 手动触发。
- **构建**：安装 JDK 17、JDK 8 和 Gradle 8.8，使用 JDK 17 执行 `gradle build`（编译与检查使用 Java 8 工具链），将 `build/libs/RavenB4.jar` 放入 `.minecraft/mods/`。首次构建需要解析 Loom 与 Forge 依赖。
- **配置目录**：`.minecraft/keystrokes/`
- **命令**：游戏里输入 `.help` 
- 仅用于学习研究，与 Mojang / Microsoft / Hypixel 无关，使用风险自负。
