# Early Loader（启动前加载窗口）

参考 NeoForge 的 FML Early Loader Screen：在 HMCL 主界面出现之前，用独立窗口显示
Fabric / mod / 注册表的加载进度。窗口在 HMCL GUI 显示完成后**立即关闭**。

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
  └─ Fabric Loader 启动
       └─ HMCLGameProvider.launch
            ├─ 调用 HMCL main → Application.launch
            ├─ 逐个执行 mod 的 onInitialize（进度条 + 左下角消息）
            ├─ 冻结扩展注册表
            └─ Launcher.start（FX 线程）
                 ├─ HEAD（Mixin）：同步创建 Early Loader，先于 HMCL 构建界面
                 ├─ 注册 primaryStage.showingProperty 监听
                 └─ primaryStage.show() → 窗口绘制第一帧 → EarlyLoader.complete() → 关闭
```

- 窗口在 `Launcher#start` 的 HEAD 创建（FX 线程），此时 HMCL 还没开始构建界面；
- `primaryStage.showingProperty` 监听 + 一个 `AnimationTimer` 帧后关闭，保证窗口已绘制；
- 如果 `complete()` 早于窗口创建（极快启动），窗口直接跳过，不显示；
- 兜底：即使没有 `flf-api`，窗口轮询 `Window.getWindows()` 检测到主窗口后也会关闭。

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

- 窗口在 JavaFX toolkit 就绪、`Launcher.start` 开始时才出现，无法覆盖更早的阶段；
- 主题固定为深色，不跟随 HMCL 主题（此时 HMCL 主题尚未加载）；
- 子进度条完成后即移除，历史信息只能从左下角消息里看到。
