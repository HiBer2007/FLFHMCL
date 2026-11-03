# FLFHMCL API 说明

本文档只描述 **FLFHMCL 本体**（Agent 及其提供的运行环境）对外可依赖的契约。

> `extensions/` 下的 HiBerNET SSO、SSO Bridge、ModernSyn 等是**独立业务模组**，
> 不随本仓库发布、不在此文档范围内；它们各自的接口见其仓库文档。

稳定性约定：

| 级别 | 内容 | 说明 |
|------|------|------|
| **稳定** | 启动契约、系统属性、内置模组、日志桥、类加载、Mod 包契约 | 改动会记入 `MIGRATION.md` |
| **实验性** | `flf-ui-api` 示例模组提供的 UI API | 功能未完成，见 [7.2](#72-flf-ui-api实验性) |
| **内部** | Agent 内部类（`FLFAgent`、`HMCLGameProvider` 等） | 随时可能调整，mod 不应直接依赖 |

> 本文档以当前代码为准（agent 0.3.0-alpha / HMCL 3.16.4）。

---

## 1. 启动契约

### 1.1 命令行

```bat
java -javaagent:FLFHMCL-<ver>.jar -jar HMCL-<ver>.jar
```

可选参数：

```bat
java -Dflfhmcl.debug=true ^
     -Dflfhmcl.hmclMainClass=org.jackhuang.hmcl.Launcher ^
     -javaagent:FLFHMCL-<ver>.jar -jar HMCL-<ver>.jar
```

### 1.2 目录要求

```
<工作目录>/
├─ FLFHMCL-<ver>.jar      agent（-javaagent 指向它）
├─ HMCL-<ver>.jar         启动目标
├─ libraries/             agent 在 premain 阶段把这里的 *.jar 全部注册进 system classloader
└─ mods/                  Fabric mod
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

HMCL 和 FLFHMCL 都会被注册成 Fabric 内置模组，其他 mod 可以在 `fabric.mod.json` 里 `depends`：

| mod id | 版本来源 | 元数据 |
|--------|----------|--------|
| `hmcl` | HMCL 版本（规范化后） | name `Hello Minecraft! Launcher`，环境 `client`，许可 `GPL-3.0` |
| `flfhmcl` | agent jar 的 `Implementation-Version` | name `FLFHMCL`，环境 `client`，许可 `LGPL-2.1-only` |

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

### 5.4 打包要求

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

### 7.2 `flf-ui-api`（实验性）

> **状态：框架代码存在，功能未完成。** 页面注册没有接线，按钮注入只在侧栏首次创建时生效，
> 没有移除/更新能力。**请暂时直接写 Mixin，不要依赖本 API。**
> 保留本节是为了让后来者知道现状，而不是承诺接口。

`com.hibernet.flfmod.uiapi.FLFHMCLUIApi` 现有方法：

| 方法 | 说明 | 状态 |
|------|------|------|
| `static FLFHMCLUIApi instance()` | 单例 | 可用 |
| `registerCategory(String id, String name)` | 注册侧栏分类 | 存数据，注入依赖 `applyToExistingSidebar` |
| `registerButton(String categoryId, String buttonId, String title, Runnable action)` | 注册按钮 | 同上 |
| `registerButton(..., String iconPath, Runnable action)` | 带图标按钮 | 图标未实际使用 |
| `registerPage(String pageId, Supplier<DecoratorAnimatedPage>)` | 注册页面 | **未接线** |
| `getCategories()` / `getButtonsForCategory(CategoryEntry)` | 读取注册数据 | 可用 |
| `resolveCategoryName(...)` | i18n 解析（失败回退原文） | 可用 |
| `applyToExistingSidebar(AdvancedListBox)` | 把数据注入侧栏 | Mixin + 轮询兜底，仅首次生效 |
| `markApplied()` / `isApplied()` | 注入状态 | 可用 |

数据类：

```java
public static final class CategoryEntry { public final String id, name; }
public static final class ButtonEntry {
    public final String categoryId, buttonId, title, iconPath;
    public final Runnable action;
}
```

---

## 8. 兼容性

| HMCL | 状态 | 说明 |
|------|------|------|
| 3.16.4 | ✅ 当前目标 | `testbed/HMCL-3.16.4.jar`，构建与启动验证通过 |
| 3.16.SNAPSHOT（2026-06 快照） | ⚠️ 仅对照 | 实例模型仍是 `Profile`，与 3.16.4 不同 |
| 3.16.0 ~ 3.16.3 | ⚠️ 未逐一验证 | 同属 `release/3.16`，越早的版本越可能缺后续 API |
| 3.15.x | ❌ 不支持 | 账户与设置页 API 不同 |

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
