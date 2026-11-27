# FLFHMCL API 说明

本文档只描述 **FLFHMCL 本体**（Agent 及其提供的运行环境）对外可依赖的契约。

> `extensions/` 下的 HiBerNET SSO、SSO Bridge、ModernSyn 等是**独立业务模组**，
> 不随本仓库发布、不在此文档范围内；它们各自的接口见其仓库文档。

稳定性约定：

| 级别 | 内容 | 说明 |
|------|------|------|
| **稳定** | 启动契约、系统属性、内置模组、日志桥、类加载、Mod 包契约 | 改动会记入 `MIGRATION.md` |
| **实验性** | `flf-ui-api` 提供的界面扩展 API | 已可用，详见 [UI-API.md](UI-API.md) |
| **内部** | Agent 内部类（`FLFAgent`、`HMCLGameProvider` 等） | 随时可能调整，mod 不应直接依赖 |

> 本文档以当前代码为准（agent 2.1.6 / FLF API 1.2.x）。

---

## 1. 启动契约

### 1.1 命令行

FLFHMCL ≥ 2.1.6 使用 **直启 Knot**（避免 HMCL 被加载两次）：

```bat
java -javaagent:FLFHMCL-<ver>.jar ^
     -Dflf.knot.direct=true ^
     -Dflf.hmcl.jar=<HMCL.jar> ^
     -Dfabric.addMods=<FLFHMCL.jar> ^
     -cp <FLFHMCL.jar> ^
     net.fabricmc.loader.impl.launch.knot.KnotClient ^
     --gameDir <gameDir> ^
     --hmclMainClass org.jackhuang.hmcl.Launcher
```

旧版本（< 2.1.6）仍可用：

```bat
java -javaagent:FLFHMCL-<ver>.jar -jar HMCL-<ver>.jar
```

`FLFHMCLauncher` 会按 Agent 版本自动选择 Provider；外部调用方也可以复用同样的判断。

### 1.2 目录要求

```
<工作目录>/
├─ runtime/agents/FLFHMCL-<ver>.jar   agent
├─ runtime/hmcl/HMCL-<ver>.jar       HMCL
├─ libraries/                        agent 在 premain 阶段注册的依赖
└─ mods/                             Fabric mod
```

`libraries/` 的定位顺序：agent jar 同级目录 → 当前工作目录 → `build/libraries`。

### 1.3 系统属性

| 属性 | 方向 | 含义 |
|------|------|------|
| `flfhmcl.debug` | 输入 | `true` 时 `FLFLogger.debug()` 才输出 |
| `flfhmcl.hmclMainClass` | 输入 | 指定 HMCL 主类，覆盖自动探测 |
| `flfhmcl.gameDir` | 输入/输出 | 游戏/工作目录；未设置时 agent 设为当前目录 |
| `flfhmcl.bootstrapped` | 输出 | agent 完成后设为 `true`，用于防重复引导 |
| `flfhmcl.hmclVersion` | 输出 | HMCL 原始版本号（如 `3.16.4`、`3.16.SNAPSHOT`） |
| `fabric.side` | 输出 | 固定 `client` |

### 1.4 主类探测

优先级：`flfhmcl.hmclMainClass` → HMCL jar 的 `Main-Class`（仅当以 `org.jackhuang.hmcl` 开头）→
`org.jackhuang.hmcl.Launcher`（兜底）。

`locateGame()` 通过特征类判断 jar 是否为 HMCL：`Launcher.class`、`Metadata.class`、`Controllers.class` 任一存在即可。

---

## 2. 内置模组

HMCL 被注册成 Fabric 内置模组，其他 mod 可以在 `fabric.mod.json` 里 `depends`：

| mod id | 版本来源 | 元数据 |
|--------|----------|--------|
| `hmcl` | HMCL 版本（规范化后） | name `Hello Minecraft! Launcher`，环境 `client`，许可 `GPL-3.0` |

`flfhmcl` **不再注册为内置 mod**：它由 `fabric.addMods` 作为普通 mod 加载，版本来自 agent jar 内的
`fabric.mod.json`（由 Gradle 展开 `${version}`），因此模组列表显示的版本与实际构建一致。

### 版本规范化规则

`hmcl` 的版本会去掉预发布后缀并补足三段，保证是合法语义化版本：

| 原始版本 | `hmcl` 模组版本 |
|----------|-----------------|
| `3.16.4` | `3.16.4` |
| `3.16` | `3.16.0` |
| `3.16.SNAPSHOT` | `3.16.0` |
| `3.16.0-alpha.1` | `3.16.0` |
| `3.16.0-beta.2` | `3.16.0` |
| `3.16.0-rc.1` | `3.16.0` |
| `unknown` | `unknown.0.0` |

`flfhmcl.hmclVersion` 系统属性里保存的是**原始**版本号，用于运行时代码判断；
`hmcl` 模组版本用规范化值，用于 Fabric 的依赖解析。

---

## 3. 日志

### 3.1 桥接关系

```
Fabric Loader Log (LogCategory) ──Log4jLogHandler──> Log4j 2
SLF4J ──log4j-slf4j2-impl──> Log4j 2
```

- Fabric 的 `LogCategory` 名就是 Log4j Logger 名（如 `FabricLoader/GameProvider`）；
- `log4j2.xml` 在 agent jar 里，启动时生效；
- HMCL 自身的日志也走同一个 Log4j 上下文，所以格式统一。

### 3.2 `FLFLogger`（仅 agent 内部）

agent 在 Fabric 初始化之前就要打日志，此时 Log4j 尚未接管，因此用 `java.util.logging` 包装：

```java
FLFLogger LOG = FLFLogger.forClass(FLFAgent.class);
LOG.info("premain() invoked");
LOG.error("...", throwable);
```

输出格式：`[HH:mm:ss] [LEVEL] [FLF:类名] message`。
`debug()` 只受 `flfhmcl.debug` 控制。

### 3.3 常用 Logger 名

| Logger | 用途 |
|--------|------|
| `FabricLoader/GameProvider` | `HMCLGameProvider` 定位/启动 HMCL |
| `net.fabricmc` | Fabric Loader 自身 |
| `com.hibernet` | agent 与环境内 mod 的 log4j 日志 |
| mod 自己的 `LogCategory` | 各 mod 自定义，如 `FLF-Title` |

---

## 4. JavaFX 与类加载

- agent 在 `premain` 把 `libraries/*.jar` 追加到 system classloader，因此 mod 和 HMCL 都能看到 Fabric Loader、Mixin、ASM、Log4j 等；
- JavaFX 不在 `libraries/` 里，agent 会扫描 `%APPDATA%\.hmcl\dependencies\<platform>\openjfx\javafx-*.jar` 并注册（不限版本号）；
- HMCL jar 在 `unlockClassPath()` 阶段加入 `KnotClassLoader`，**Mixin 只有在这之后生效**；
- 结论：mod 里可以直接 `import javafx.*` 和 `import org.jackhuang.hmcl.*`，但只能用 `compileOnly`，不能打进 jar。

---

## 5. Mod 契约

### 5.1 `fabric.mod.json` 字段

| 字段 | 必需 | 说明 |
|------|------|------|
| `schemaVersion` | ✅ | 固定 `1` |
| `id` | ✅ | 全小写、短横线；与目录名一致便于维护 |
| `version` | ✅ | 写 `${version}`，由 `processResources` 注入构建版本 |
| `name` / `description` / `authors` | 建议 | 展示用 |
| `license` | 建议 | 如 `GPL-3.0` |
| `environment` | 建议 | `client`（HMCL 是客户端程序） |
| `entrypoints.main` | ✅ | `ModInitializer` 实现类全名 |
| `mixins` | 可选 | mixin 配置文件名 |
| `depends` | 建议 | 见下表 |

### 5.2 可用的 `depends` id

| id | 含义 | 建议约束 |
|----|------|----------|
| `fabricloader` | Fabric Loader | `>=0.16.0` |
| `hmcl` | HMCL 本体 | `>=3.16` |
| `flfhmcl` | FLFHMCL Agent | 需要用到 agent 特性时声明 |
| `flf-ui-api` | 仓库内示例 UI API 模组 | 仅在使用该（实验性）API 时 |

### 5.3 Mixin 要求

- 必须 `remap = false`（HMCL 没有混淆映射）；
- `compatibilityLevel` 用 `JAVA_17`；
- `injectors.defaultRequire` 建议 `1`（强制校验注入点，早期发现版本漂移）；
- 目标类可能随 HMCL 版本消失，跨版本发布时把 `required` 设为 `false` 可降级为告警。

### 5.4 初始化时机

FLFHMCL 会在 **JavaFX 启动完成后**、在 FX 线程上调用各 mod 的 `ModInitializer#onInitialize`：

- 此时 `SVG`、`FLFComponents`、`FLFPage` 等界面类已经可以安全使用；
- 早期逻辑（不依赖界面）请放到 `preLaunch` 入口点，它由 Fabric 在 JavaFX 启动前执行；
- 初始化中抛出的异常会记录为 `HMCLGameProvider: 执行 mod 主入口点失败`，但不会阻止 HMCL 启动。

### 5.5 打包要求

- **瘦包**：只含自己的 class 与资源，不打包 Fabric/JavaFX/HMCL/Log4j；
- jar 需要排除签名文件（`META-INF/*.RSA` 等），构建模板已处理；
- 文件名不参与加载逻辑，但建议保持 `<id>-<version>.jar`。

---

## 6. 编译期契约

### 6.1 依赖来源

全部来自 `testbed/libraries/`，可用 `-PflfLibrariesDir=<dir>` 覆盖：

| 依赖 | 版本 |
|------|------|
| `net.fabricmc:fabric-loader` | 0.19.3 |
| `net.fabricmc:sponge-mixin` | 0.17.3+mixin.0.8.7 |
| `net.fabricmc:tiny-remapper` | 0.14.0 |
| `net.fabricmc:mapping-io` | 0.7.1 |
| `net.fabricmc:class-tweaker` | 0.3.0-beta.2 |
| `org.ow2.asm:asm*` | 9.10.1 |
| `org.apache.logging.log4j:*` | 2.24.3 |
| `com.google.code.gson:gson` | 2.10.1 |
| `com.google.guava:guava` | 33.0.0-jre |
| `org.openjfx:javafx-{base,graphics,controls}` | 17.0.13 (win) |
| HMCL | `testbed/HMCL-<hmclVersion>.jar` |

### 6.2 构建参数

| 参数 | 作用 |
|------|------|
| `-PflfLibrariesDir=<dir>` | 指定依赖目录 |
| `-PhmclVersion=<ver>` | 指定编译目标 HMCL 版本（默认取 `libs.versions.toml` 的 `hmcl`） |
| `-PhmclJar=<path>` | 直接指定 HMCL jar |

Java 17、UTF-8、`--release 17`，由统一模板保证。

---

## 7. 仓库内模块

### 7.1 Agent 内部类

| 类 | 说明 |
|----|------|
| `com.hibernet.flfhmcl.agent.FLFAgent` | `premain` / `agentmain`；注册 `libraries/`、JavaFX jar、注册 `ClassFileTransformer`；拦截入口类后用 ASM 把原 `main` 改成空方法 |
| `com.hibernet.flfhmcl.game.HMCLGameProvider` | Fabric `GameProvider` 实现：定位 HMCL、注册内置模组、`unlockClassPath`、`launch` |
| `com.hibernet.flfhmcl.game.HMCLVersionDetector` | 从 jar 读取版本（`pom.properties` → `MANIFEST` → 兜底）；`detectNormalizedVersion` 做语义化 |
| `com.hibernet.flfhmcl.game.HMCLGameTransformer` | 空 `GameTransformer`，保留扩展点 |
| `com.hibernet.flfhmcl.log.Log4jLogHandler` | Fabric Log → Log4j 2 |
| `com.hibernet.flfhmcl.util.FLFLogger` | agent 阶段日志（`java.util.logging` 包装） |
| `com.hibernet.flfhmcl.util.PlatformUtils` | `OS` 枚举、`getCurrentOS()`、`isWindows()` / `isMacOS()` / `isLinux()`、`getJavaVersion()` |

这些类**不建议**被 mod 直接引用：agent 与 mod 的类加载器边界在不同启动方式下可能变化，
mod 应依赖 Fabric 的公开 API 与 `fabric.mod.json` 声明。

### 7.2 `flf-ui-api`（实验性，已可用）

提供侧栏、页面、设置区、页面钩子四类界面扩展能力，由 API 自带的 Mixin 完成注入。
完整用法、注入点与限制见 **[UI-API.md](UI-API.md)**。

```java
FLFHMCLUIApi api = FLFHMCLUIApi.instance();
api.registerCategory("my-mod", "我的功能");
api.registerButton("my-mod", "hello", "打个招呼", SVG.INFO, () -> Controllers.dialog("Hello", "提示"));
api.registerPage("my-mod:page", () -> new FLFPage("我的页面", FLFComponents.column(...)));
api.registerSettingsSection(SettingsArea.GAME, "我的设置", FLFComponents.card(...));
api.onPageCreated(DownloadPage.class, page -> { /* 往已有页面里加内容 */ });
```

> 状态：核心能力已在 HMCL 3.16.4 上实测通过；没有移除/更新接口，侧栏只支持追加到末尾。

---

### 7.3 平台 API（`flf-api` / 领域 jar）

事件总线与扩展注册表管线，按领域拆成多个 jar：

| jar | 内容 | 文档 |
|-----|------|------|
| `flf-api` | 事件总线、注册表框架、生命周期、HMCL `EventBus` 桥 | [PIPELINE.md](PIPELINE.md) |
| `flf-api-account` | 账户类型标准接口 + `Accounts` 桥 | [ACCOUNT-API.md](ACCOUNT-API.md) |
| `flf-api-modpack` | 整合包类型注册 + `ModpackHelper` 桥 | PIPELINE §7 |
| `flf-api-launch` | 启动方式注册 + `Launcher` 桥 | PIPELINE §7 |
| `flf-api-download` | 下载源注册 + 候选列表桥 | PIPELINE §7 |

```java
// 事件
InstanceEvents.REFRESHED.register(event -> { /* ... */ });
LifecycleEvents.UI_READY.register(() -> { /* ... */ });

// 注册表
AccountTypes.register(new MyAccountType());
ModpackTypes.register(myModpackProvider);
LaunchStrategies.register(myLaunchStrategy);
DownloadSources.register(myDownloadFactory);
```

## 8. 兼容性

> 详细矩阵与 150 次启动记录见 [TEST-MATRIX.md](TEST-MATRIX.md)。FLFHMCL 2.1.6 + flf-title 1.2.1
> 在 HMCL **3.4.202–3.17.0.364** 上通过启动与标题注入验证；更早版本受 HMCL 自身 JDK/JavaFX/JFoenix 限制。

| HMCL | 运行时 / flf-title | FLF API | 说明 |
|------|--------------------|---------|------|
| 3.4.202 – 3.13.x | ✅ 通过 | ⚠️ 按版本适配 | 使用 Knot 直启；非 3.16 需禁用 3.16 专用 API 模组 |
| 3.14.x | ✅ 通过 | ✅ `1.2.0-hmcl3.14` | 3.14.0.341–344、3.14.1 |
| 3.15.x | ✅ 通过 | ✅ `1.2.0-hmcl3.15` | 3.15.0.345/346、3.15.1–3 |
| 3.16.x | ✅ 通过 | ✅ `1.2.0-hmcl3.16` | 3.16.1–4、3.16.SNAPSHOT |
| 3.17.0.364 | ✅ 通过 | ⚠️ 开发版适配中 | 标题注入通过；3.16 API 模组不兼容 |
| 3.0.41 – 3.3.163 | ❌ 失败 | — | HMCL 自身 JDK/JavaFX/JFoenix 兼容问题，见测试报告 |
| **2.5.3 / 2.7.9.55** | ✅ 启动（legacy provider） | — | 由 `HMCL2GameProvider` 接管；Swing，不初始化 JavaFX mod |

### 8.1 HMCL 2.x legacy provider

`agent/.../game/HMCL2GameProvider.java`，Fabric game id `hmcl2`：

| 项 | 值 |
|---|---|
| 2.5.x 主类 | `org.jackhuang.hellominecraft.launcher.Main` |
| 2.7.x 主类 | `org.jackhuang.hmcl.Main` |
| 识别条件 | 存在 2.x 主类，且不存在 3.x 的 `Launcher` / `Metadata` / `ui.Controllers` |
| 版本来源 | jar 文件名 `HMCL-<version>.jar` 优先，其次 pom/manifest |
| UI | Swing/AWT，不启动 JavaFX |
| mod 初始化 | 默认跳过 JavaFX mod 入口点；`flf-title`、FLF API 3.x 组件不适用于 2.x |
| 标题标记 | 轮询 AWT `Frame`/`Dialog`，在 `Hello Minecraft! Launcher` 后追加 ` - FLFHMCL已修改` |
| 2.x mod | 只应加载不依赖 JavaFX、且不要求 `hmcl >= 3` 的 mod |

> 2.x 的窗口标题来源是 `Main.makeTitle()`（2.7：`org.jackhuang.hmcl.Main`；2.5：`org.jackhuang.hellominecraft.launcher.Main`）。
> Provider 用 AWT 轮询补标记，避免为两个旧包名各写一份 Mixin。

---

## 9. 诊断速查

| 日志/异常 | 含义 |
|-----------|------|
| `libraries/ NOT FOUND` | agent 找不到运行时依赖目录 |
| `HMCL not found in classpath` | 启动的 jar 不是 HMCL 或主类名不对 |
| `@Mixin target ... was not found` | 目标类在当前 HMCL 版本不存在 |
| `ClassNotFoundException: org.jackhuang.hmcl.*` | mod 打包了不该打包的 HMCL 类，或版本不匹配 |
| `IllegalAccessException: Can not set static final` | 反射改 final 字段，JDK 25 下禁止 |
| `NoClassDefFoundError: javafx/*` | JavaFX 未被 agent 注册（检查 HMCL 依赖缓存） |

更多排查流程见 [GUIDE.md](GUIDE.md#五调试)。
