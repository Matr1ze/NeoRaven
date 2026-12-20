# NeoRaven B2.6-Fix 反编译源码工程（已移除 WeaponModel）

这是对 `NeoRaven-B2.6-Fix.jar` 的源码重建工程，并在重建基础上完整移除了 `WeaponModel` 模块。

- 输入 JAR：`NeoRaven-B2.6-Fix.jar`（46,937,067 字节，SHA-256 `9b6799536ae277aaf3e0c8ebbe598086055959287ed35cf65c271d13dafcfbb`）
- 当前产物：`dist/NeoRaven-B2.6-Fix-rebuilt.jar`（44,290,467 字节，SHA-256 `2ab345e6f1d144f671407dba0a1f00bd5e6fa31eceab3fa26366130a7f758f15`）
- 目标平台：Minecraft 1.8.9 / Forge 11.15.1.2318 / Java 8
- 反编译：Vineflower 1.12.0；疑难控制流用 CFR 0.152 对照字节码校对

## 构建

要求：PATH 中有 JDK 8 或更高版本（本工程用 Temurin 8 实测），以及 Gradle 8.14.3 分发包（Wrapper 可自动下载，或使用本机已有缓存）。

```powershell
cd D:\NeoRaven-Final\NeoRaven-Source
.\gradlew.bat clean build
```

Linux / macOS：

```bash
./gradlew clean build
```

输出文件固定为 `dist/NeoRaven-B2.6-Fix-rebuilt.jar`。构建依赖均已放在 `libs/`，编译和打包过程不需要联网；只有 Wrapper 首次下载 Gradle 分发包时需要网络。Wrapper 下载超时已放宽到 120 秒。

## WeaponModel 移除范围

已从有效源码、资源和最终 JAR 中删除：

- `WeaponModelModule` 模块本体及其在 `ModuleManager` 中的注册分支。
- `MissingWeaponModelScreen` 缺失模型提示界面。
- `xyz.daikirai.render.weaponmodel` 整个包（15 个源文件：Block Delta 资源加载、武器/玩家动作、第一/第三人称渲染、YSM 手部适配、音效、网格与动画等）。
- 专用 Mixin：`MixinModelPlayerWeapon`、`ModelBoxWeaponAccessor`。
- `ClickGuiMod` 启动时创建模型目录的逻辑。
- Offhand / Modern 渲染 Mixin 中的 WeaponModel 分支和 YSM 武器模型定位分支。
- `assets/onyx/shaders/core/weapon_model.fsh` 与 `weapon_model.vsh`。
- `assets/clickgui/modules.json` 中的 `WeaponModel` 模块条目。
- `zh_cn.json` 中 23 个仅由该模块/提示界面使用的翻译键，以及 `module-help.json` 中的 `WeaponModel` 帮助条目。
- `clickgui.mixins.json` 中 2 个 Mixin 配置项，以及 `clickgui.refmap.json` 中对应的 4 个映射块。

保留了与 WeaponModel 模块无关的功能，例如 `WeaponWispsModule`、`ViaModernWeaponModel`、`ViaModernWeaponRenderer` 和其它 held-item / offhand 逻辑。原 JAR 与 `reference/decompiled-full-raw.jar` 是未修改的历史输入/原始反编译快照，其中仍可查到原模块；它们不参与当前构建，也不会进入新产物。

## 目录结构

| 路径 | 内容 |
| --- | --- |
| `src/main/java/xyz/daikirai/` | 当前可编辑的 NeoRaven 源码，999 个 `.java` 文件 |
| `src/main/resources/` | 提取并更新的资源，17,412 个文件 |
| `libs/neo-raven-thirdparty.jar` | 原 JAR 中的第三方 `.class`（7,404 个），作为二进制依赖原样参与重打包 |
| `libs/forge-1.8.9-11.15.1.2318-srg.jar` | 与本 JAR 的 SRG 成员命名匹配的 Forge 1.8.9 编译依赖 |
| `libs/compile/` | Minecraft 1.8.9 运行库（LWJGL、Gson、Guava、Netty、Log4j、LaunchWrapper、JNA、Authlib 等） |
| `reference/decompiled-dependencies/` | 其余 4,050 个第三方源码文件，仅供查阅，不参与编译 |
| `reference/decompiled-full-raw.jar` | 首次反编译得到的原始全量 `.java` 归档（5,068 个 Java 文件，含移除前快照） |
| `verification/` | 当前构建、结构、类加载与自测验证记录 |

> 干净源码 ZIP 只包含 `src/`、`libs/`、Gradle Wrapper、构建脚本、`.gitignore` 和本说明。`dist/`、`reference/`、`verification/`、Gradle 缓存及构建输出仅存在于完整工作区，不进入源码压缩包。

## 范围说明

原 JAR 是包含大量第三方类的胖包，其中 ViaVersion、ViaBackwards、ViaRewind、mcstructs、fastutil、jvmdowngrader、LuaJ、Mixin 等类由上游构建工具降级到 Java 8 后裁剪、合并而来。它们可以作为第三方源码参考，但工程采用 Mod 重建的常规边界：

- **NeoRaven 自身源码**从字节码恢复并重新编译。
- **第三方类**按原字节保留，不重写、不二次降级，与 NeoRaven 类一起打入最终 JAR。
- **资源**提取为可编辑文件，由 Gradle 重新处理并打包。

## 重建阶段已做的反编译修复

1. **Mixin 目标强转**：`(Target)this` 改为 `(Target)(Object)this`，`this == ...` 与 `this instanceof ...` 经 `Object` 拓宽，共修复 53 个文件、105 处。
2. **Mixin 私有字段访问**：`MixinGuiTextFieldIme` 用 `@Shadow private int field_146219_i` 恢复对 `GuiTextField.height` 的访问。
3. **控制流/作用域**：修复 `ProxyScreen` catch 变量、`ViaRenderUpdateQueue.drain` 不可达分支、`SpeedBuildersModule.axisFor` 丢失的 `return null`、`JellyAnimation.main` 断言。
4. **Java 语法与类型**：修复 `BedWarsModule` / `BhopModule` 重复局部变量、`ScriptManager` 拆箱 switch、`PotionHud` / `WeatherModule` 泛型、`DebugAcModule` 的 `Double` 常量转换。
5. **重载/命名解析**：修复 `Strings.health`、`FallViewModule`、`ViewPacketsModule`、`ViaForgeHandshakeReset` 的调用解析。
6. **SRG 接口适配**：`ViaElytraLayer` 与 `ViaModernMobRenderer` 补回当前 Forge 依赖要求的覆盖方法。

## 验证结果

- `gradlew.bat clean build`：**BUILD SUCCESSFUL**（Gradle 8.14.3，Temurin JDK 8，离线依赖）。
- 999 个源文件生成 **1,840 个 NeoRaven `.class`**，全部为 Java 8 字节码（major 52）。
- 与移除前相比，恰好删除 **47 个 NeoRaven 类**和 **2 个 Shader**，没有新增类。
- 最终 JAR 共 **9,244 个 class**：1,840 个重建类 + 7,404 个第三方类；第三方类字节内容与原 JAR 100% 一致。
- 当前 17,412 个资源中，除 2 个删除的 Shader 和 5 个有意编辑的 JSON 外，全部与原 JAR 一致；5 个 JSON 均可正常解析。
- `modules.json` 从 180 项降为 179 项，`module-help.json` 同步降为 179 项；`zh_cn.json` 精确删除 23 个相关键。
- 147 个已配置 Mixin 与 130 个 Refmap 映射全部能在重建类中找到对应类。
- 重建的 NeoRaven 字节码中未发现被删除模块的类名、资源路径或 Mixin 标记残留。
- Manifest 保留 `TweakClass`、`TweakOrder`、`MixinConfigs`、`FMLCorePluginContainsFMLMod`、`ForceLoadAsMod`。
- JDK 8 `-Xverify:all` 类加载检查：**1,840 / 1,840 成功，0 失败**。
- `xyz.daikirai.render.JellyAnimation` 自测通过。

未启动完整 Minecraft 客户端进行实机对局/界面测试；本工程验证的是源码可编译性、JAR 结构完整性、字节码可加载性与独立自测。
