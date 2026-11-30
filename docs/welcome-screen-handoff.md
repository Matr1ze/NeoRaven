# 首次启动欢迎流程 · 交接说明

本文写给接下来接手**欢迎界面动画**的开发者。字体选择功能已经完成并接进流程，动画部分按本文的边界自由发挥即可。

---

## 1. 现在的流程

```
FMLInitializationEvent
  └─ ClickGuiMod.init()
       ├─ FirstRun.capture()        // 在 keystrokes/ 目录被创建之前采样
       ├─ FontPreference.load()     // 在第一帧光栅化字形之前读到用户选过的字体
       └─ ClientConfig.load()       // 这一步会创建 keystrokes/ 目录

GuiOpenEvent（ClickGuiMod.onGuiOpen）
  └─ 若 pending() 且请求 GuiMainMenu → 将 event.gui 设为 WelcomeScreen 后直接返回
     在主菜单初始化与绘制前完成路由，不等待 client tick

WelcomeScreen
  ├─ 语言行      → GuiLanguage
  ├─ 无障碍行    → GuiOptions
  ├─ 字体行      → FontSelectScreen（返回 WelcomeScreen）
  └─ Get started → FirstRun.dismissed() + MenuStyle.current().screen()
```

判定"首次启动"的依据是 `keystrokes/` 目录不存在（`FirstRun.capture()`），**必须**在任何会创建该目录的代码之前调用。这一点不要动，否则老用户会被重新弹一遍欢迎页。

---

## 2. 字体功能（已完成，视为稳定接口）

### 规则

欢迎页切换语言时同步客户端文案与默认字体：中文使用 MiSans，英文使用 Google Sans Flex。
用户仍可从字体行手动覆盖；返回欢迎页时，语言未改变就保留手动字体选择：

| 选项 | id | 含义 |
|---|---|---|
| `AUTO`（默认） | `auto` | Google Sans 领跑，遇到它画不了的字符（中文）回退 MiSans |
| `MISANS` | `misans` | MiSans 领跑，中英文共用一套骨架 |

### 代码位置

| 文件 | 职责 |
|---|---|
| `client/FontPreference.java` | 枚举、读写 `keystrokes/ui-font.txt`、切换时复用已加载字体 |
| `gui/onyx/menu/FontSelectScreen.java` | 选择界面（两个选项卡片 + 实时预览 + 完成按钮） |
| `gui/onyx/render/Typeface.java` | `font()` 按偏好选字；`google()` / `misans()` 锁定单一字体；`invalidate()` 清缓存 |

### 可调用的 API

```java
FontPreference.Face face = FontPreference.current();   // 当前选项
FontPreference.select(FontPreference.Face.MISANS);     // 切换 + 落盘 + 字型缓存失效
new FontSelectScreen(parentScreen);                    // 打开选择界面，返回 parentScreen
```

聊天命令：`.font`（打开选择界面）、`.font auto`、`.font misans`。

### 预览为什么两行不同字体

`FontSelectScreen` 里英文示例用 `Typeface.google(...)`、中文示例用 `Typeface.misans(...)`，两个方法都**绕过**用户偏好锁定单一字体 —— 这样预览展示的就是真实映射，而不是示意图。改动画时如果要挪这块，保持"英文示例用 google()、中文示例用 misans()"即可。

### 内存注意

MiSans 是 8 MB 的 CJK 字体，9pt 那一份由 `Typeface.fallback()` 共享单例；24pt 那一份（大字号）单独加载、图集 2048。**不要在动画里每帧 new 字体对象**，也不要频繁调用 `invalidate()` —— 它会让下一次绘制重新光栅化。

---

## 3. 动画交接：可以改 / 必须留

### 可以自由重写

- `WelcomeScreen` 的全部视觉：cookie 剪影、弧线、出现动画、排版、配色推导；
- 页面数量与切换方式（当前是单页；`Progect` 仓库历史里的 `f8208c1` 是六页版本，可参考）；
- 新增任何装饰性元素、粒子、转场。

### 必须保留（对外契约）

1. **入口**：由 `ClickGuiMod.onGuiOpen` 在请求标题屏时直接路由到 `WelcomeScreen`，覆盖 Android / Onyx / 原版。不得等标题屏绘制后再用 tick 替换。
2. **字体入口**：流程里必须能走到 `FontSelectScreen`（当前是"字体"行）。可以换位置、换样式、做成页面之一，但不能删 —— 否则新用户没有入口选择字体，只能用 `.font`。
3. **结束动作**：完成时调用 `FirstRun.dismissed()`，然后 `mc.displayGuiScreen(MenuStyle.current().screen())`。漏掉 `dismissed()` 会让欢迎页在同一次启动里反复弹出。
4. **不暂停游戏**：`doesGuiPauseGame()` 返回 `false`。
5. **设计坐标系**：`640x396` 设计空间 + `Theme.screenScale(fit)` 缩放 + `ox/oy` 偏移，输入坐标用 `mouseX / scale - ox` 反算。`FontSelectScreen` 用的是同一套，两个界面可以互相切换而不跳变。

### 建议的接法

动画如果需要多页，把每页做成一个步骤，字体选择作为其中一步（例如第 2 页），步骤之间用你自己的转场；只要每页都能回到 `FontSelectScreen`、且最后一步执行上面的"结束动作"即可。

---

## 4. 自测清单

- 备份并移走 `keystrokes/` 目录后启动 → 启动加载结束直接显示欢迎页，之前不显示主菜单；
- 点"字体"行 → 打开选择界面，两个卡片都有中英文预览；
- 选 MiSans → 完成 → 整个客户端界面（含 ClickGUI、HUD 文本）换成 MiSans 领跑；
- 重开客户端 → 选择被记住（`keystrokes/ui-font.txt`）；
- 老配置（已有 `keystrokes/`）启动 → **不**弹欢迎页；
- `.font` 随时能改回来。
