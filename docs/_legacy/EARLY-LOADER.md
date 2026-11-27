# Early Loader（启动前加载窗口）

参考 NeoForge 的 FML Early Loader Screen：在 HMCL 主界面出现之前，用独立窗口显示
Fabric / mod / 注册表的加载进度。窗口在 HMCL GUI 显示完成后**立即关闭**。

窗口由原生 `FLFEarlyLoader.exe`（Win32 + OpenGL）绘制，不依赖 JavaFX，
在 Agent `premain` 最早期启动，早于 mclhr / JavaFX / Fabric / HMCL。

实现位置：`agent/src/main/java/com/hibernet/flfhmcl/ui/EarlyLoader.java`

---

## 一、界面

```
┌──────────────────────────────────────────┐
│ FLFHMCL                                  │
│ Early Loader · Fabric                    │
│ ████████████████░░░░░░  ← 主进度条        │
│ 初始化 mod                               │
│                                          │
│ 初始化 mod                               │
│ ██████████░░░░░░░░░░░░  ← 子进度条        │
│                                          │
│ 加载 mod: flf-test                       │
│ 加载 mod: flf-ui-api                     │
│ 扩展注册表已冻结                         │
└──────────────────────────────────────────┘
```

- **一条主进度条**：按“已完成子任务 + 当前子任务进度 / 计划子任务数”计算；
- **按阶段显示的子进度条**：只显示当前阶段，完成后**从界面移除**，不占位；
- **左下角消息**：逐条显示加载了哪个 mod、注册表状态、错误信息（最多保留 7 条）。

### 子进度阶段

| 子进度 | 覆盖的工作 |
|--------|-----------|
| `启动环境（JavaFX / Fabric / mods）` | JavaFX toolkit、Fabric Loader、发现 mods（这些 bootstrap 工作合并成一条） |
| `初始化 mod` | 逐个执行 mod 的 `onInitialize`，完成后顺带冻结注册表 |
| `启动 HMCL 主界面` | HMCL 主窗口构建，GUI 显示后完成并关闭窗口 |

---

## 二、时序

```
agent premain
  ├─ 注册 libraries/ 与 JavaFX
  ├─ Platform.startup（若尚未启动）
  ├─ EarlyLoader 窗口显示（早于 Fabric / HMCL）
  ├─ 启动 FLFEarlyLoader.exe（原生 OpenGL，450×260）
├─ mclhr 解析并加载 Fabric 依赖
└─ Fabric Loader 启动
       └─ HMCLGameProvider.launch
            ├─ 调用 HMCL main → Application.launch
            ├─ 逐个执行 mod 的 onInitialize（进度条 + 左下角消息）
            ├─ 冻结扩展注册表
            └─ Launcher.start → primaryStage.show()
                 └─ 轮询检测到主窗口 → EarlyLoader.complete() → 关闭
```

- Early Loader **属于 FLFHMCL Agent**，只要装 FLFHMCL 就会显示，与 `flf-api` 是否安装无关；
- 窗口在 `premain` 阶段创建，早于 Fabric Loader 与 HMCL 的任何初始化；
- 主窗口检测由 Agent 的 `Window.getWindows()` 轮询完成（无需 API 注入）；
- 如果 `complete()` 早于窗口创建（极快启动），窗口直接跳过，不显示。

---

## 三、开关

| 系统属性 | 默认 | 说明 |
|----------|------|------|
| `-Dflf.earlyLoader=false` | 开启 | 关闭 Early Loader（CI / 无图形环境） |
| `-Dflf.earlyLoader.hold=<ms>` | `0` | GUI 显示后额外停留时间，仅用于截图/演示 |

---

## 四、失败处理

- 创建窗口失败只记录 WARN，不影响 HMCL 启动；
- 单个 mod 初始化失败：左下角显示 `mod 初始化失败: <id>`，继续执行其余 mod；
- 启动失败：状态栏显示错误并关闭窗口；
- 无 JavaFX / headless 环境下窗口不会显示，日志里只有步骤文本。

---

## 五、限制

- 窗口在 agent `premain` 阶段创建，已尽量早；但仍晚于 JVM 启动和 Agent 自身加载；
- 主题固定为深色，不跟随 HMCL 主题（此时 HMCL 主题尚未加载）；
- 子进度条完成后即移除，历史信息只能从左下角消息里看到。
