# 事件总线与扩展注册管线设计

> 状态：设计稿（v1），待评审后进入 P0 实现。
> 目标：为 FLFHMCL 提供一套稳定、低侵入的「事件总线 + 扩展注册表」管线，
> 让 mod 能监听启动器生命周期、游戏/实例/下载等事件，并注册新的整合包类型、
> 启动方式、下载源、游戏文件夹类型等。

---

## 一、调研结论：HMCL 3.16.4 有哪些可扩展点

### 1.1 已有事件（可直接桥接）

`org.jackhuang.hmcl.event.EventBus` 是一个按事件类分频道的总线，`EventManager`
支持优先级（`HIGHEST/HIGH/NORMAL/LOW/LOWEST`）、弱引用监听器，事件可带
`Event.Result`（`ALLOW/DEFAULT/DENY`）。

目前实际会触发的有 10 个：

| 事件 | 触发点 | 是否带 Result |
|------|--------|---------------|
| `RenameVersionEvent` | 重命名实例前 | ✅ DENY 可阻止 |
| `RemoveVersionEvent` | 删除实例前 | ✅ DENY 可阻止 |
| `GameJsonParseFailedEvent` | 版本 JSON 解析失败 | ✅ ALLOW 可放行 |
| `LoadedOneVersionEvent` | 单个实例加载完成 | ❌ |
| `RefreshingVersionsEvent` | 实例列表刷新前 | ✅ DENY 可阻止 |
| `RefreshedVersionsEvent` | 实例列表刷新后 | ❌ |
| `JVMLaunchFailedEvent` | JVM 启动失败 | ❌ |
| `ProcessExitedAbnormallyEvent` | 进程异常退出 | ❌ |
| `ProcessStoppedEvent` | 进程结束 | ❌ |
| `SpeedEvent`（`FetchTask`） | 下载速度采样 | ❌ |

价值：**高**。桥接成本极低（订阅即可，不需要 Mixin），能立刻覆盖「实例生命周期 + 启动失败 + 下载」。

### 1.2 硬编码注册表（可改造成注册表）

| # | 扩展点 | 现有实现 | 可注册性 | 改造价值 | 改造难度 |
|---|--------|----------|----------|----------|----------|
| 1 | 整合包类型 | `ModpackHelper.providers`（不可变 Map） | ❌ 只能改代码 | ★★★★★ | 低 |
| 2 | 启动方式 | `LauncherHelper` 里硬编码 `new HMCLGameLauncher(...)` | ❌ | ★★★★★ | 低 |
| 3 | 下载源 | `DownloadProviders` 固定 Mojang/BMCLAPI + `DownloadSource` 枚举 | ❌ | ★★★★☆ | 低 |
| 4 | 游戏文件夹类型 | `GameDirectory` 只有 id/path；`GameDirectoryManager` 固定 local/user 两套存储 | ❌ | ★★★★☆ | 中 |
| 5 | 账户类型 | `Accounts.FACTORIES` 静态列表 + 两张映射表 | ⚠️ 已用 Mixin 扩展过（HiBerNET SSO） | ★★★★☆ | 低 |
| 6 | 附加内容源 | `RemoteAddon.Source` 枚举（CurseForge / Modrinth） | ❌ | ★★★☆☆ | 中 |
| 7 | 模组加载器/安装器 | `ModLoaderType` + `LibraryAnalyzer.LibraryType` 枚举，`MojangDownloadProvider.getVersionListById` switch | ❌ | ★★★★★ | 高 |
| 8 | 版本图标 | `VersionIconType` 枚举 | ❌（但支持每实例自定义图标文件） | ★★☆☆☆ | 低 |
| 9 | 崩溃分析规则 | `CrashReportAnalyzer.Rule` 枚举 | ❌ | ★★★☆☆ | 中 |
| 10 | Java 兼容约束 | `JavaVersionConstraint` 枚举 | ❌ | ★★☆☆☆ | 中 |
| 11 | 进程/窗口/优先级等设置 | `GameWindowType`/`ProcessPriority`/`LauncherVisibility` 枚举 | ❌（纯设置项） | ★☆☆☆☆ | 低 |
| 12 | 主题 | 主题包文件（`ThemePackManager`，zip + manifest） | ✅ 已有文件机制 | — | — |

### 1.3 文件/资源型扩展（不需要 API）

| 扩展方式 | 机制 | 备注 |
|----------|------|------|
| 主题包 | `themes/*.zip` + `ThemePackManifest` | 已可用，P2 只需补文档 |
| 实例图标 | 每实例自定义图片 | 已可用 |
| 背景图 | 本地/目录/URL | 已可用 |
| 翻译 | `assets/lang/I18N*.properties` 资源包 | 需验证 mod jar 能否被 `ResourceBundle` 找到（P2） |

### 1.4 小结

- **可直接桥接的事件**：10 个；
- **值得做注册表的**：12 个候选，其中 P0 五个（整合包、启动方式、下载源、账户、设置区/侧栏），
  P1 四个（游戏文件夹类型、附加内容源、崩溃规则、事件补充），P2 三个（模组加载器、图标/主题/i18n 文档化）；
- **需要新 Mixin 的事件点**：约 15 个（详见第六节）。

---

## 二、参考实现：Fabric API Event 与 ModEventBus

### 2.1 Fabric API 的 `Event<T>`

核心思想：

1. **事件即函数式接口**。`Event<T>` 的 `T` 是监听器接口，事件定义就是一个 `static final Event<Xxx>` 字段；
2. **注册期拼接、触发期零反射**。`EventFactory`/`ArrayBackedEvent` 在注册时把监听器
   收集成数组，并用 `Function<T[], T>`（invoker factory）生成一个「聚合监听器」，
   触发时只做一次数组遍历；
3. **阶段/顺序**。`Event` 支持 phase ordering（例如 `Event.DEFAULT_PHASE`），
   监听器按阶段分组，阶段之间有明确先后；
4. **监听器注册后不可撤销**（Fabric 早期设计），后来补充了返回值/句柄能力；
5. 事件触发线程由事件定义者约定，API 不做强制。

### 2.2 NeoForge ModEventBus

核心思想：

1. **按生命周期分总线**：`mod` bus（mod 构造、注册、加载完成，可并行）与
   `game` bus（运行时事件，主线程顺序）；
2. **阶段明确**：构造 → 注册（`RegisterEvent`）→ 加载完成（`LoadCompleteEvent`）→ 运行；
3. **注册表在阶段末冻结**，之后注册直接报错；
4. **监听器有优先级**，异常隔离，单个监听器失败不影响其他监听器；
5. 注册表（`DeferredRegister`）把「注册动作」延迟到正确阶段统一执行。

### 2.3 我们采纳什么、不采纳什么

| 设计点 | Fabric | NeoForge | 我们的选择 |
|--------|--------|----------|------------|
| 事件定义 | 函数式接口 + `static Event<T>` | 事件类 + 注解监听 | ✅ 采用 Fabric 风格（类型安全、无反射注册） |
| 触发性能 | 数组 + invoker factory | 数组 | ✅ 数组快照 + 预生成 invoker |
| 优先级 | phase ordering | int priority | ✅ 采用 int priority（0–2000，含 EARLY/DEFAULT/LATE 常量） |
| 分总线 | 单总线 | mod/game 两条 | ✅ 概念上分「生命周期」与「运行时」，实现上共用 `Event` 类型，由触发点保证线程 |
| 注册表冻结 | 无 | 阶段末冻结 | ✅ 采用（mod 初始化结束即冻结，晚注册 fail-fast） |
| 注册表延迟注册 | 无 | `DeferredRegister` | ⚠️ 不采用：HMCL 是运行时装配，直接注册 + 冻结足够 |
| 监听器撤销 | 后期支持 | 支持 | ✅ 提供 `EventHandle` |
| 可取消事件 | 少 | 有 | ✅ 提供 `EventResult`（PASS/ALLOW/DENY） |
| 异常隔离 | 部分 | ✅ | ✅ 每个监听器 try/catch，记录日志后继续 |

---

## 三、总体架构

```
┌──────────────────────────── mod jars ────────────────────────────┐
│  onInitialize (FX thread, toolkit ready)                         │
│    ├─ FLFEvents.XXX.register(...)      // 事件订阅                │
│    └─ Registries.MODPACK_PROVIDERS.register(...)  // 注册扩展     │
└──────────────────────────────────────────────────────────────────┘
                    │
                    ▼
┌──────────────── flf-api（新模块，平台 API） ─────────────────────┐
│  event/    FLFEvent<T>, EventHandle, EventPhase, EventResult     │
│  registry/ Registry<T>, Identifier, RegistryKey, Registries      │
│  bridge/   HMCL EventBus 桥、静态表代理、Mixin 注入               │
└──────────────────────────────────────────────────────────────────┘
                    │ 查询/注入
                    ▼
┌────────────────────────── HMCL 内部 ─────────────────────────────┐
│  EventBus（10 个事件）                                             │
│  ModpackHelper.providers / DownloadProviders / LauncherHelper …   │
│  RootPage / DecoratorController / SettingsPage …（UI 注入）       │
└──────────────────────────────────────────────────────────────────┘
```

### 3.1 两段式生命周期

| 阶段 | 时机 | 允许注册 | 允许事件 |
|------|------|----------|----------|
| `BOOTSTRAP` | agent premain | 平台内建项 | ❌ |
| `MOD_INIT` | 所有 mod 的 `onInitialize` 执行中（FX 线程） | ✅ | ✅（仅生命周期事件） |
| `REGISTRIES_FROZEN` | 所有 mod 初始化返回后 | ❌（抛异常） | ✅ |
| `UI_READY` | `RootPage$Skin` 构造完成 | ❌ | ✅ |
| `RUNNING` | 用户操作期间 | ❌ | ✅（游戏/下载/UI 事件） |
| `SHUTDOWN` | 退出前 | ❌ | ✅ |

### 3.2 为什么冻结

- HMCL 的静态表（`ModpackHelper.providers` 等）一旦被读取就可能被缓存，
  晚注册会出现「部分代码看得到、部分看不到」的不一致；
- 冻结后 `Registry.register` 直接抛 `IllegalStateException`，把错误暴露在开发期；
- 需要动态增删的场景（例如用户安装新主题包）不属于注册表，走文件监听/事件。

---

## 四、事件 API

### 4.1 核心类型

```java
package com.hibernet.flfmod.api.event;

/// 一个类型化事件。T 是监听器函数式接口。
public interface FLFEvent<T> {
    void register(T listener);
    EventHandle register(T listener, int priority);
    EventHandle register(T listener, EventPhase phase);
    boolean hasListeners();
    /// 聚合后的监听器；触发时调用一次即可。
    T invoker();
}

public interface EventHandle extends AutoCloseable {
    void unregister();
    @Override default void close() { unregister(); }
}

public enum EventPhase {
    EARLY(0), DEFAULT(1000), LATE(2000);
    public int priority();
}

public enum EventResult {
    /// 不表态，交给后续监听器/默认逻辑。
    PASS,
    /// 明确允许（用于“默认拒绝”的事件）。
    ALLOW,
    /// 明确拒绝（用于可取消事件）；触发方遇到 DENY 立即停止并返回。
    DENY
}
```

### 4.2 工厂与实现

```java
public final class FLFEvents {
    /// 通用事件：内部用动态代理生成聚合监听器（实现简单，适合低频事件）。
    public static <T> FLFEvent<T> create(Class<T> type);

    /// 高频事件：由事件定义方提供数组 → 聚合监听器的生成函数（零反射）。
    public static <T> FLFEvent<T> create(Class<T> type, Function<T[], T> invokerFactory);
}
```

实现要点（对齐 Fabric 的 `ArrayBackedEvent`）：

- 内部 `volatile Listener<T>[] snapshot`，注册时 `synchronized` 重建数组；
- `invoker()` 懒生成并缓存，注册/注销后失效重建；
- `EventHandle.unregister()` 把槽位置空并重建快照；
- 通用路径用 `Proxy` + `Method.invoke`；高频事件（如下载进度）走 `create(type, invokerFactory)` 手写聚合；
- 触发时对每个监听器 `try/catch Throwable`：记录 `事件 id + 监听器类 + 异常`，继续执行。

### 4.3 事件定义范式

事件定义放在独立接口里，一个文件一组相关事件：

```java
public interface GameEvents {
    FLFEvent<BeforeLaunch> BEFORE_LAUNCH = FLFEvents.create(BeforeLaunch.class);
    FLFEvent<AfterLaunch> AFTER_LAUNCH = FLFEvents.create(AfterLaunch.class);
    FLFEvent<GameExit> GAME_EXIT = FLFEvents.create(GameExit.class);

    @FunctionalInterface
    interface BeforeLaunch {
        /// 可修改 launchOptions；返回 DENY 取消启动。
        EventResult onLaunch(LaunchContext context);
    }

    @FunctionalInterface
    interface AfterLaunch {
        void onLaunched(LaunchContext context, ManagedProcess process);
    }
}
```

使用：

```java
GameEvents.BEFORE_LAUNCH.register(ctx -> {
    ctx.launchOptions().getGameArguments().add(...);
    return EventResult.PASS;
}, EventPhase.EARLY);

EventHandle handle = GameEvents.GAME_EXIT.register(ctx -> { ... });
```

### 4.4 线程规则

每个事件在定义时约定线程，写入文档与（调试期）运行时检查：

| 线程 | 事件 |
|------|------|
| FX 线程 | 生命周期、页面导航、主题/背景变化、设置变更 |
| HMCL 任务线程 | 下载、整合包安装、实例刷新 |
| 游戏进程监听线程 | 启动失败、进程退出 |

规则：

- 监听器**不得阻塞**；耗时操作自行切线程；
- 需要操作 UI 的监听器自己 `Platform.runLater`（或使用 `FLFUi.runOnFx`）；
- 事件触发方不捕获监听器内部另起的异步任务异常。

### 4.5 可取消事件的结果语义

- 监听器返回 `DENY` → 触发方停止后续监听器并取消操作；
- 返回 `ALLOW` → 记录「显式允许」，继续执行（用于默认拒绝的场景）；
- 返回 `PASS` → 不表态；
- 与 HMCL 现有 `Event.Result` 的桥接：我们的 `DENY` 会写回 `event.setResult(DENY)`。

### 4.6 事件清单（首期 25 个）

**生命周期（5）**

| 事件 | 时机 | 线程 | 可取消 |
|------|------|------|--------|
| `LIFECYCLE.MOD_INIT` | 每个 mod 的 `onInitialize` 前后 | FX | ❌ |
| `LIFECYCLE.REGISTRIES_FROZEN` | 注册表冻结后 | FX | ❌ |
| `LIFECYCLE.UI_READY` | 主界面创建完成 | FX | ❌ |
| `LIFECYCLE.SHUTDOWN` | 退出前 | FX | ❌ |
| `LIFECYCLE.ERROR` | 平台内部错误（注入失败等） | 任意 | ❌ |

**实例与游戏目录（5，均桥接现有 EventBus）**

| 事件 | 来源 |
|------|------|
| `INSTANCE.RENAMED` / `INSTANCE.REMOVED` | `RenameVersionEvent` / `RemoveVersionEvent`（可取消） |
| `INSTANCE.LOADED` | `LoadedOneVersionEvent` |
| `INSTANCE.LIST_REFRESHING` / `LIST_REFRESHED` | `RefreshingVersionsEvent` / `RefreshedVersionsEvent` |
| `GAME_DIRECTORY.SWITCHED` | `GameDirectoryManager.setSelectedGameDirectory`（新 Mixin） |
| `INSTANCE.SELECTED` | `GameDirectoryManager.setSelectedInstance`（新 Mixin） |

**启动与进程（4）**

| 事件 | 时机 | 可取消 |
|------|------|--------|
| `GAME.BEFORE_LAUNCH` | `LauncherHelper` 构造 `LaunchOptions` 之后、创建 `Launcher` 之前 | ✅（可改参数） |
| `GAME.AFTER_LAUNCH` | `launcher.launch()` 返回进程后 | ❌ |
| `GAME.EXITED` | `ProcessStoppedEvent` / `ProcessExitedAbnormallyEvent` | ❌ |
| `GAME.JVM_LAUNCH_FAILED` | `JVMLaunchFailedEvent` | ❌ |

**下载与安装（4）**

| 事件 | 时机 |
|------|------|
| `DOWNLOAD.STARTED` / `DOWNLOAD.FINISHED` | `FetchTask` 生命周期（新 Mixin） |
| `DOWNLOAD.SPEED` | `SpeedEvent`（高频，节流） |
| `MODPACK.INSTALL_STARTED` / `INSTALL_FINISHED` | `ModpackHelper.getInstallTask`（新 Mixin） |
| `MODPACK.UPDATED` | `getUpdateTask` |

**UI（4）**

| 事件 | 时机 |
|------|------|
| `UI.PAGE_NAVIGATED` | `DecoratorController.navigate`（复用现有 Mixin） |
| `UI.PAGE_CREATED` | `DecoratorAnimatedPage.<init>`（复用现有 Mixin） |
| `UI.THEME_CHANGED` | `Themes` 切换（新 Mixin） |
| `UI.BACKGROUND_CHANGED` | 背景设置变更（新 Mixin） |

**账户（3）**

| 事件 | 时机 |
|------|------|
| `ACCOUNT.SELECTED` | 当前账户切换 |
| `ACCOUNT.LOGIN_STARTED` / `LOGIN_FINISHED` | `LauncherHelper.logIn`（新 Mixin） |

---

## 五、注册表 API

### 5.1 核心类型

```java
package com.hibernet.flfmod.api.registry;

/// 命名空间:id，例如 flf:modpack_providers / mymod:curseforge_v2
public record Identifier(String namespace, String path) implements Comparable<Identifier> {
    public static Identifier of(String namespace, String path);
    public static Identifier parse(String value); // 无冒号时 namespace 默认为 "flf"
    @Override public String toString();           // namespace + ":" + path
}

public final class RegistryKey<T> {
    public static <T> RegistryKey<T> of(String id, Class<T> type);
}

public final class Registry<T> {
    public RegistryKey<T> key();
    public T register(Identifier id, T value);          // 冻结后抛异常；重复 id 抛异常
    public Optional<T> get(Identifier id);
    public T getOrThrow(Identifier id);
    public List<Entry<T>> entries();                    // 不可变快照
    public boolean isFrozen();
    public void freeze();

    public record Entry<T>(Identifier id, T value) {}
}
```

### 5.2 冻结与冲突规则

| 规则 | 行为 |
|------|------|
| 冻结时机 | 所有 mod `onInitialize` 返回后（`REGISTRIES_FROZEN`） |
| 冻结后注册 | `IllegalStateException`，日志带提示「请在 onInitialize 中注册」 |
| 重复 id | `IllegalArgumentException`，显示双方来源 |
| 内建项 | 使用 `hmcl:` 命名空间，先于 mod 注册 |
| 查询 | 冻结前后都可用；`entries()` 返回快照，可安全遍历 |
| 线程 | 注册串行（加载阶段单线程）；查询任意线程 |

### 5.3 注册表清单

| 注册表 | 类型 | 阶段 | HMCL 注入点 |
|--------|------|------|-------------|
| `MODPACK_PROVIDERS` | `ModpackProvider` | P0 | `ModpackHelper.providers` 字段替换 + `getProviderByType` / `readModpackManifest` HEAD 注入 |
| `LAUNCH_STRATEGIES` | `LaunchStrategy` | P0 | `LauncherHelper` 的 `new HMCLGameLauncher(...)` → `@Redirect` |
| `DOWNLOAD_PROVIDERS` | `DownloadProviderFactory` | P0 | `DownloadProviders.getCandidates` RETURN 追加；`AutoDownloadProvider` 天然按顺序尝试 |
| `SETTINGS_SECTIONS` | `SettingsSection`（UI 模块） | P0（迁移现有） | `SettingsPage` / `GameSettingsPage`（已有 Mixin） |
| `SIDEBAR_CATEGORIES` | `SidebarCategory`（UI 模块） | P0（迁移现有） | `RootPage$Skin`（已有 Mixin） |
| `ACCOUNT_FACTORIES` | `AccountFactory<?>` | P1 | `Accounts.FACTORIES`（已有外部 Mixin，收编进平台） |
| `GAME_DIRECTORY_TYPES` | `GameDirectoryType` | P1 | `GameDirectoryManager` + 新建目录对话框 |
| `ADDON_SOURCES` | `AddonSource` | P1 | `RemoteAddon.Source` 枚举边界，需替换 repository 查找 |
| `CRASH_ANALYZERS` | `CrashAnalyzer` | P1 | `CrashReportAnalyzer.analyze` HEAD |
| `MOD_LOADERS` | `ModLoaderDescriptor` | P2 | `LibraryAnalyzer` / `ModLoaderType` / 下载 switch（高风险） |
| `VERSION_ICONS` | `VersionIconProvider` | P2 | `VersionIconType` 枚举边界（低价值） |
| `THEME_PACKS` | 文件机制 | P2 | 不需要，补文档即可 |

### 5.4 与 HMCL 静态表的桥接策略

三种手段，按侵入程度递增：

1. **只读代理（首选）**
   把 HMCL 的静态 `Map` 字段替换成 `RegistryBackedMap`：`get()` 先查内建、再查注册表，
   `entrySet()` 返回并集。这样注册表在任何时刻变化都能被看到，不需要重注入。
   适用于 `ModpackHelper.providers`。

2. **RETURN / HEAD 注入**
   在方法返回处追加注册表内容，或在 HEAD 处优先处理注册表项。
   适用于 `DownloadProviders.getCandidates`、`ModpackHelper.getProviderByType`、
   `CrashReportAnalyzer.analyze`。

3. **@Redirect 替换构造/调用**
   把硬编码的 `new HMCLGameLauncher(...)` 换成注册表工厂调用。
   适用于 `LauncherHelper`。

对枚举型扩展点（`ModLoaderType`、`LibraryType`、`RemoteAddon.Source`），
Java 的 `switch` 无法扩展，只能：
- 在入口处拦截（HEAD 注入优先处理），或
- 替换整段逻辑（高风险），或
- 提供平行映射表 + `@Redirect` 所有相关 switch。

因此这类点放 P2，并且优先做「检测/展示」而不是「完整安装流程」。

---

## 六、HMCL 注入点映射

| # | HMCL 位置 | 注入方式 | 用途 | 风险 |
|---|-----------|----------|------|------|
| 1 | `ModpackHelper.providers` | `@Shadow @Final @Mutable` + 代理 Map | 整合包类型 | 低 |
| 2 | `ModpackHelper.getProviderByType` | `@Inject` HEAD | 按 id 查注册表 | 低 |
| 3 | `ModpackHelper.readModpackManifest` | `@Inject` HEAD（命中则返回） | 新类型自动识别 | 中（顺序） |
| 4 | `LauncherHelper` 构造 `HMCLGameLauncher` | `@Redirect` | 自定义启动方式 | 低 |
| 5 | `DownloadProviders.getCandidates` | `@ModifyReturnValue` | 追加下载源 | 低 |
| 6 | `Accounts.FACTORIES` | 已有 Mixin（外部） | 账户类型 | 低 |
| 7 | `GameDirectoryManager.setSelectedGameDirectory` | `@Inject` RETURN | 目录切换事件 | 低 |
| 8 | `GameDirectoryManager.setSelectedInstance` | `@Inject` RETURN | 实例切换事件 | 低 |
| 9 | `LauncherHelper` 的 `logIn(...)` | `@Inject` | 登录事件 | 中 |
| 10 | `FetchTask` 执行入口 | `@Inject` | 下载开始/结束 | 中 |
| 11 | `ModpackHelper.getInstallTask` | `@Inject` | 整合包安装事件 | 低 |
| 12 | `Themes` 应用主题 | `@Inject` | 主题变化事件 | 低 |
| 13 | `DecoratorController.navigate` | 已有 Mixin | 页面导航事件 | 低 |
| 14 | `DecoratorAnimatedPage.<init>` | 已有 Mixin | 页面创建事件 | 低 |
| 15 | `CrashReportAnalyzer.analyze` | `@Inject` HEAD | 自定义崩溃分析 | 中 |

所有注入点集中在 `flf-api` 的 `bridge/mixin` 包，并在启动时做一次「自检」：
检测关键注入是否生效（例如 `RegistryBackedMap` 是否被安装），失败只记 ERROR、不影响启动。

---

## 七、模块与包结构

新增模块 `mods/flf-api`（平台 API，不依赖 JavaFX）：

```
mods/flf-api/
  build.gradle.kts
  src/main/java/com/hibernet/flfmod/api/
    FLFApi.java                     // 版本常量、初始化入口
    event/
      FLFEvent.java
      EventHandle.java
      EventFactory.java              // FLFEvents
      EventPhase.java
      EventResult.java
      LifecycleEvents.java
      GameEvents.java
      InstanceEvents.java
      DownloadEvents.java
      UiEvents.java
      AccountEvents.java
    registry/
      Identifier.java
      RegistryKey.java
      Registry.java
      Registries.java
    bridge/
      HmclEventBridge.java           // 订阅 HMCL EventBus 并转抛
      RegistryBackedMap.java
      LaunchStrategy.java
      DownloadProviderFactory.java
      GameDirectoryType.java
      mixin/…
```

`flf-ui-api` 改为依赖 `flf-api`，把现有的侧栏/设置区实现成两个 UI 注册表
（`SIDEBAR_CATEGORIES`、`SETTINGS_SECTIONS`），对外行为保持兼容。

`fabric.mod.json` 依赖：

```json
"depends": { "flf-api": ">=1.0.0", "flf-ui-api": ">=3.0.0" }
```

---

## 八、实施计划

### P0（事件骨架 + 三个高价值注册表）

1. 新建 `flf-api` 模块，版本目录、`settings.gradle.kts`、根 `build.gradle.kts` 接入；
2. 实现 `FLFEvent` / `EventHandle` / `EventPhase` / `EventResult` / `FLFEvents`；
3. 实现 `Identifier` / `RegistryKey` / `Registry` / `Registries` + 冻结；
4. 生命周期事件（`MOD_INIT`、`REGISTRIES_FROZEN`、`UI_READY`、`SHUTDOWN`）；
5. `HmclEventBridge`：桥接现有 10 个事件；
6. 注册表：`MODPACK_PROVIDERS`、`LAUNCH_STRATEGIES`、`DOWNLOAD_PROVIDERS` + 对应 Mixin；
7. `flf-test` 增加示例：注册一个自定义整合包类型（读取自定义 manifest）、
   一个启动策略（包装器启动）、监听实例刷新/启动失败事件；
8. 验收：`buildAll` + 启动测试，日志可见注册与事件触发，零 WARN。

### P1（更多注册表 + 事件）

- `GAME_DIRECTORY_TYPES`、`ADDON_SOURCES`、`CRASH_ANALYZERS`、`ACCOUNT_FACTORIES`；
- 新增事件：目录/实例切换、登录、下载、整合包安装、主题/背景、页面导航；
- UI 模块迁移到注册表，保持旧 API 兼容。

### P2（高风险/低价值）

- `MOD_LOADERS`（安装器全链路）；
- 版本图标、主题包、i18n 的文档化与验证；
- 枚举型扩展点的评估报告。

### 验收标准（P0）

| 项 | 标准 |
|----|------|
| 构建 | `cleanAll buildAll installAll` 通过 |
| 启动 | HMCL 进入主界面，无 WARN/ERROR |
| 事件 | 日志可见 `MOD_INIT`、`REGISTRIES_FROZEN`、`UI_READY` 及至少 3 个桥接事件 |
| 注册表 | 注册的整合包类型可被识别；启动策略被调用；下载源出现在候选列表 |
| 冻结 | 冻结后注册抛异常（单元测试或示例断言） |

---

## 九、兼容性与风险

| 风险 | 影响 | 缓解 |
|------|------|------|
| HMCL 内部字段/方法改名 | 注入失败 | 启动自检 + 明确 ERROR 日志；集中在 `bridge` 包，单点修复 |
| 枚举型扩展点无法真正扩展 | 只能拦截 | 优先事件/检测层，不做全链路承诺 |
| 静态表被多处缓存 | 注册晚于读取 | 冻结 + 代理 Map（读取时实时查注册表） |
| 事件监听器阻塞 | 卡 UI/启动 | 文档约定 + 调试期检测（监听器执行超 50ms 记 WARN） |
| 高频事件开销 | 下载性能 | 专用 `create(type, invokerFactory)` + 节流（如下载进度 100ms） |
| 版本漂移 | API 失效 | 版本目录固定 `hmclVersion`；升级时跑 P0 验收清单 |

---

## 十、与现有模块的关系

| 模块 | 变化 |
|------|------|
| `agent` | 在 `invokeEntrypoints("main")` 前后触发 `MOD_INIT`；初始化完成后调用 `Registries.freezeAll()` 并触发 `REGISTRIES_FROZEN` |
| `flf-api`（新） | 事件 + 注册表 + HMCL 桥接 |
| `flf-ui-api` | 依赖 `flf-api`；侧栏/设置区改为注册表实现，旧方法保留为薄封装 |
| `flf-test` | 新增事件/注册表示例，作为 P0 验收载体 |
| `extensions/*` | 不受影响；后续可自愿迁移到 `flf-api` 的事件/注册表 |

---

## 十一、开放问题（待确认）

1. 事件命名：`GameEvents.BEFORE_LAUNCH`（接口常量）还是 `FLFEvents.GAME_BEFORE_LAUNCH`（集中常量）？
   本文档采用前者（与 Fabric 一致，按领域分文件）。
2. 注册表项是否需要 `Supplier` 延迟创建（`DeferredRegister` 风格）？
   目前判断不需要：HMCL 的扩展对象都很轻，直接 `register(id, instance)` 更直观。
3. 是否需要 `@SubscribeEvent` 注解式监听（NeoForge 风格）？
   暂不提供，函数式接口 + 静态字段已足够，且避免反射扫描。
4. `LAUNCH_STRATEGIES` 的抽象边界：只允许替换 `Launcher` 实现，还是也允许改写命令行？
   建议 P0 只替换 `Launcher`，参数改写通过 `GAME.BEFORE_LAUNCH` 事件完成。
