# API 说明

本文档描述 FLFHMCL 对外**可依赖**的接口。写在最前面的是稳定性约定：

| 级别 | 内容 | 说明 |
|------|------|------|
| **稳定** | 启动契约、系统属性、内置模组、日志桥、SSO Bridge 配置与注入键、ModernSyn 清单、HiBerNET 账户存储格式 | 改动会记入 `MIGRATION.md` |
| **实验性** | FLF UI API（`FLFHMCLUIApi`） | 框架在、功能未完成，**当前不要依赖** |
| **内部** | `HiBerNETFactoryRegistry`、各 `Mixin*` 类、`HMCLGameTransformer` | 随时可能调整 |

> 本文档以当前代码为准（HMCL 3.16.4 / agent 0.3.0-alpha）。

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
`org.jackhuang.hmcl.Launcher`（兜底）。代码里还保留了 `EntryPoint`、`Main` 两个候选名，
但当前实现只把 `Launcher` 用作兜底。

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

`flfhmcl.hmclVersion` 系统属性里保存的是**原始**版本号。
`hmcl` 模组的版本用 `getNormalizedGameVersion()`，两者用途不同：前者给运行时代码判断，后者给 Fabric 的依赖解析。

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
| `com.hibernet` | agent 与各 mod 的 log4j 日志 |
| `hibernet-sso-bridge` | SSO Bridge |
| `FLF-Title` / `FLF-UIApi` / `FLF-Test` | 对应 mod 的 `LogCategory` |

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
| `flf-ui-api` | FLF UI API mod | 仅在使用该（实验性）API 时 |
| `hibernet-sso` | HiBerNET SSO | 依赖 SSO 账户时 |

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

## 7. 模块 API

### 7.1 FLFHMCL Agent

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

### 7.2 FLF UI API（实验性，未完成）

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

### 7.3 HiBerNET SSO

#### 常量（`HiBerNETConstants`）

| 常量 | 值 |
|------|----|
| `LOGIN_TYPE` | `hibernetSSO` |
| `DISPLAY_NAME` | `HiBerNET SSO` |
| `ISSUER` | `https://sso.hibernet.top/oidc` |
| `AUTHORIZATION_URL` / `TOKEN_URL` / `USER_INFO_URL` | `.../auth`、`.../token`、`.../me` |
| `LOGOUT_URL` / `JWKS_URL` | `.../session/end`、`.../jwks` |
| `SCOPE` | `openid email profile groups offline_access` |
| `CLIENT_ID` / `CLIENT_SECRET` | 内置常量（公共客户端场景，非机密） |

#### 账户模型

`HiBerNETAccount extends OAuthAccount`，按 HMCL 3.16 的账户模型序列化：

| 存储 | 键 | 说明 |
|------|----|------|
| metadata（`accounts.json`） | `accountID` | 账户记录 ID，格式 `account:<uuid>` |
| metadata | `profileID` | Minecraft profile UUID |
| metadata | `profileName` | 显示名 |
| privateData | `accessToken` | OAuth access token |
| privateData | `refreshToken` | 刷新令牌（可能为空串） |
| privateData | `idToken` | OIDC id token（可能为空串） |
| privateData | `expiresAt` | 过期时间（epoch millis） |

兼容读取：私有数据里若出现旧版的 `username` / `profileUUID`，也能反序列化。

#### 独立账户文件

登录成功后还会写一份 `./.hmcl/config/hibernet_account.json`（供 SSO Bridge 读取）：

```json
{
  "username": "player",
  "uuid": "069a79f4-44e9-4726-a5be-fca90e38aaf5",
  "accessToken": "...",
  "refreshToken": "...",
  "idToken": "...",
  "expiresAt": 1767225600000
}
```

#### 工厂注册

`MixinAccounts` 在 `Accounts.getLoginType` / `getAccountFactory` 首次被调用时，
通过 `HiBerNETFactoryRegistry` 把 `HiBerNETAccountFactory` 注入 HMCL 的静态结构：
`type2factory` / `factory2type` 直接 put，`FACTORIES` 用 `@Shadow @Final @Mutable` 整体替换。
使用 JDK 25 时不要退回反射写 `static final`。

### 7.4 HiBerNET SSO Bridge

#### 模式

```java
public enum Mode { OFF, SYSTEM_PROPERTIES, ENVIRONMENT_VARIABLES }
```

#### 配置文件

| 范围 | 路径 |
|------|------|
| 全局 | `<工作目录>/.hmcl/config/hibernet_sso_bridge.json` |
| 实例 | `<实例根目录>/.hmcl/config/hibernet_sso_bridge.json` |

```json
{ "mode": "SYSTEM_PROPERTIES" }
```

优先级：实例配置存在则用实例，否则回退全局；两者都没有则为 `OFF`。

#### 注入键

`SYSTEM_PROPERTIES` 模式（作为 JVM 参数加入游戏启动命令）：

| 键 | 值 |
|----|----|
| `-DHiBerNET.SSO.username` | 用户名 |
| `-DHiBerNET.SSO.uuid` | profile UUID |
| `-DHiBerNET.SSO.accesstoken` | access token |
| `-DHiBerNET.SSO.idtoken` | id token |
| `-DHiBerNET.SSO.expiresat` | 过期时间 |

`ENVIRONMENT_VARIABLES` 模式：同样的值以**环境变量**注入进程，并额外加
`-DHiBerNET.SSO.useenv=true` 作为“请读环境变量”的标记。

游戏侧读取示例：

```java
String name = System.getProperty("HiBerNET.SSO.username");   // SYSTEM_PROPERTIES
String name2 = System.getenv("HiBerNET.SSO.username");       // ENVIRONMENT_VARIABLES
```

#### 事件

```java
SSOBridgeEvent.onModeChanged(event -> {
    // event.mode(), event.isGlobal(), event.isOverridden()
});
```

### 7.5 ModernSyn

整合包类型 `ModernSyn`，每个实例根目录放一份 `version.mds.json`：

```json
{
  "name": "MyInstance",
  "version": "1.0.0",
  "addons": [
    { "id": "game", "version": "1.21.1" },
    { "id": "neoforge", "version": "21.1.233" }
  ]
}
```

| 字段 | 说明 |
|------|------|
| `name` | 展示名 |
| `version` | 清单版本（随内容变更递增，便于比对） |
| `addons[].id` | 组件标识（`game`、`fabric`、`neoforge`、`forge` 等） |
| `addons[].version` | 期望版本 |

行为：每次启动前读取该文件，与本实例已安装版本比对；不一致则用 HMCL 的 `GameBuilder`
按清单重建版本。文件不存在则直接跳过，不做任何修改。

---

## 8. 兼容性

| HMCL | 状态 | 说明 |
|------|------|------|
| 3.16.4 | ✅ 当前目标 | `testbed/HMCL-3.16.4.jar`，全部模块编译与启动验证通过 |
| 3.16.SNAPSHOT（2026-06 快照） | ⚠️ 仅对照 | 账户 API 相同，但实例模型仍是 `Profile`，`sso-bridge` 不兼容 |
| 3.16.0 ~ 3.16.3 | ⚠️ 未逐一验证 | 同属 `release/3.16`，越早的版本越可能缺后续 API |
| 3.15.x | ❌ 不支持 | 账户与设置页 API 不同，源码已按 3.16 编写 |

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
