# 迁移记录

记录从 `K:\HMCL-main`（旧目录）整理到 `K:\FLFHMCL`（本工作区）的完整过程，便于回溯与复核。

## 来源

旧目录 `K:\HMCL-main` 是一个平铺的工作目录，混放了：

- HMCL 源码快照（无 `.git`）
- FLFHMCL 工程（`FLFHMCL/`）
- 两个附属项目（`HBNS/`、`HBMP/`）
- 测试运行环境（`test/`，含 `.minecraft/`）
- 旧打包存档（`FLFHMCL.7z`，约 909 MB）

## 目录映射

| 旧位置 | 新位置 | 说明 |
|--------|--------|------|
| `HMCL-main\FLFHMCL\src` | `agent/src` | Agent 源码 |
| `HMCL-main\FLFHMCL\build.gradle.kts` | `agent/build.gradle.kts` | 重写为统一模板 |
| `HMCL-main\FLFHMCL\README.md` | `agent/README.md` | 更新路径与结构 |
| `HMCL-main\FLFHMCL\mod-flf-title` | `mods/flf-title` | 仅取 `src/`，丢弃 `build/`、`.gradle/` |
| `HMCL-main\FLFHMCL\mod-flf-test` | `mods/flf-test` | 同上 |
| `HMCL-main\FLFHMCL\mod-flf-ui-api` | `mods/flf-ui-api` | 同上 |
| `HMCL-main\HBNS\mod-flf-hibernet-sso` | `mods/flf-hibernet-sso` | 同上 |
| `HMCL-main\HBNS\mod-flf-sso-bridge` | `mods/flf-sso-bridge` | 同上 |
| `HMCL-main\HBNS\mod-flf-modern-syn` | `mods/flf-modern-syn` | 同上 |
| `HMCL-main\test` | `testbed` | 整份复制，含 `.minecraft/`（约 1.07 GB） |
| `HMCL-main`（HMCL 源码部分） | `HMCL/` | 改为上游 git 克隆（main @ `70e6b6a`），不再使用快照 |

## 未纳入工作区的目录

| 目录/文件 | 原因 |
|-----------|------|
| `HMCL-main\HBMP` | 另一套方案（纯 Java Agent + Mixin，不依赖 FLFHMCL）。按需可再纳入，届时建议作为独立模块 `agent-*/hbmp`。 |
| `HMCL-main\HMCL-3.15.2` | 上游旧快照，`HMCL/` 已由 git 管理，无需保留副本。 |
| `HMCL-main\fabric-loader-0.19.3` | Fabric Loader 源码副本，编译不需要。 |
| `HMCL-main\lib\JFoenix.jar` | 旧依赖残留。 |
| `HMCL-main\FLFHMCL.7z` | 旧打包存档（内容与 `FLFHMCL/` + `test/` 重复）。原件保留在旧目录，未复制。 |
| `HMCL-main\FLFHMCL\.gradle`、各模块 `build/` | 构建产物，重新生成即可。 |
| `HMCL-main\FLFHMCL\mod-flf-hibernet-sso` | 空目录残留（只有空的 `src/main/java/.../auth/mixin`），源码以 `HBNS/` 版本为准。 |

## 迁移时修复的源码问题

旧目录中的 `flf-ui-api` 源码无法编译，整理时做了最小修复：

1. `FLFUIApiModInitializer.java`
   - 第 27 行 `System.out.println(...)` 缺少右括号 → 补 `)`
   - 第 71 行 同上
2. `FLFHMCLUIApi.java`
   - 引用了未声明的字段 `categories`、`pendingButtons`、`pendingPages`、`applied`
     → 补上 `CopyOnWriteArrayList` / `ConcurrentHashMap` / `volatile boolean` 字段声明与 `ConcurrentHashMap` 导入

这些是旧目录源码本身的缺陷（旧构建产物可能来自更早的版本），修复后 `buildAll` 通过。

## 版本对齐

旧目录里 Gradle 版本与 `fabric.mod.json` 版本不一致，已统一（以 fabric 元数据为准）：

| 模块 | 旧 Gradle 版本 | 旧 fabric.mod.json | 新版本 |
|------|----------------|--------------------|--------|
| flf-title | 1.1.0 | 1.2.0 | **1.2.0** |
| flf-ui-api | 2.1.0 | 2.2.0 | **2.2.0** |
| flf-test | 1.0.0 | 1.0.0 | 1.0.0 |
| flf-hibernet-sso | 1.0.0 | 1.0.0 | 1.0.0 |
| flf-sso-bridge | 1.0.0 | 1.0.0 | 1.0.0 |
| flf-modern-syn | 1.0.0 | 1.0.0 | 1.0.0 |
| FLFHMCL Agent | 0.3.0-alpha | — | 0.3.0-alpha |

## 构建方式的变化

| 项 | 旧 | 新 |
|----|----|----|
| 组织方式 | 每个模块各自独立，无根构建 | 组合构建，根级 `includeBuild` 聚合 |
| 依赖来源 | Maven 仓库 + `../../test/HMCL-*.jar` + `%APPDATA%\.hmcl` 缓存 JavaFX | 统一取 `testbed/libraries/*.jar`（离线） |
| 脚本语言 | Groovy `build.gradle` | Kotlin DSL `build.gradle.kts` |
| 版本管理 | 各文件硬编码 | `gradle/libs.versions.toml` 单一来源 |
| fabric 元数据版本 | 与构建版本独立、易漂移 | `${version}` 由构建注入 |
| Gradle | 部分模块无 wrapper | 工作区统一 wrapper 8.8 |
| group | `com.hibernet` / `com.hibernet.flfmod` 混用 | 统一 `com.hibernet.flfhmcl` |

## 测试环境的整理

- 整份复制到 `testbed/`；
- `testbed/libraries/` 追加了 `javafx-base/graphics/controls-17.0.13-win.jar`（从 HMCL 依赖缓存复制），
  使其成为完整的、自洽的编译依赖目录；
- 旧版 agent jar（`0.1.1-alpha`、`0.2.0-alpha`、`1.0.0`）移动到 `testbed/_legacy/`，避免与当前构建混淆；
- 启动脚本改为调用 `scripts/run-testbed.ps1`。

## 3.16 适配（2026-11）

三个原先固定在 3.15.x 的模块（`flf-hibernet-sso`、`flf-sso-bridge`、`flf-modern-syn`）已迁移到 HMCL 3.16。

### 背景

HMCL 3.16 重构了账户模型与设置页：

- `Account` / `OAuthAccount` 构造函数要求 `AccountID`，新增抽象方法 `getProfileName()` / `getProfileID()`；
- 账户持久化由 `toStorage()` 的 `Map` 改为 `writeMetadata(JsonObject)` + `writePrivateData(JsonObject)`；
- `AccountFactory.fromStorage(Map)` 改为 `fromStorage(JsonObject metadata, JsonObject privateData)`；
- 3.15 的 `org.jackhuang.hmcl.ui.versions.VersionSettingsPage` 在 3.16 中已不存在（被 `ui.game.GameSettingsPage` 取代）。

### 变更清单

| 文件 | 变更 |
|------|------|
| `mods/flf-hibernet-sso/.../HiBerNETAccount.java` | 重写：`super(AccountID)`、`getProfileName/getProfileID`、`writeMetadata/writePrivateData`、`fromStorage(metadata, privateData)`；保留旧记录兼容读取 |
| `mods/flf-hibernet-sso/.../HiBerNETAccountFactory.java` | `fromStorage(JsonObject, JsonObject)` |
| `mods/flf-hibernet-sso/.../HiBerNETLoginPane.java` | `getUsername/getUUID` → `getProfileName/getProfileID` |
| `mods/flf-hibernet-sso/src/main/java/org/jackhuang/hmcl/auth/AccountID.java` | **删除**：这是 3.15 时代的兼容 shim，3.16 自带 `AccountID`，保留会与 HMCL 的类重名 |
| `mods/flf-sso-bridge/.../MixinVersionSettingsPage.java` | **删除**：3.16 无 `VersionSettingsPage`，保留只会在启动时告警 |
| `mods/flf-sso-bridge/src/main/resources/mixins.hibernet-sso-bridge.json` | 移除 `MixinVersionSettingsPage` |
| `mods/*/build.gradle.kts` | 去掉 3.15.x 的固定编译目标，统一使用版本目录中的 `hmcl` |
| `fabric.mod.json`（hibernet-sso / sso-bridge / modern-syn） | 声明 `"hmcl": ">=3.16"` |
| `gradle/libs.versions.toml` | 三个模块版本 1.0.0 → 1.1.0 |

### 验证

- `.\gradlew.bat cleanAll buildAll installAll` 通过；
- 在 `testbed/` 用 HMCL-3.16.SNAPSHOT 实际启动：11 个 mod 全部加载（`hibernet-sso 1.1.0`、`hibernet-sso-bridge 1.1.0`、`modern-syn 1.1.0`），无 mixin 缺失告警，SSO 侧栏正常注入；
- 账户序列化自测：用合成的 metadata/privateData 走 `HiBerNETAccountFactory.fromStorage` → `writeMetadata/writePrivateData` → 再反序列化，`profileName`、`profileID`、`accountID` 全部一致。

### 追加：对齐到 `release/3.16` / `v3.16.4`（2026-11）

上面的 3.16 适配最初是冲着 `testbed/HMCL-3.16.SNAPSHOT.jar`（由上游提交 `e9a9efd0c`，2026-06-19 构建）做的。
之后工作区改为对齐上游 **`release/3.16`** 分支（`main` 已进入 3.17 开发线），并换用 **`v3.16.4`** 官方发布 jar：

| 项 | 旧 | 新 |
|----|----|----|
| 上游分支 | `main`（3.17 开发线） | `release/3.16`（本地分支跟踪 `origin/release/3.16`） |
| 上游提交 | `70e6b6ade`（main HEAD） | `fbcc17472`（`v3.16.4`） |
| 编译目标 jar | `testbed/HMCL-3.16.SNAPSHOT.jar`（6 月快照） | `testbed/HMCL-3.16.4.jar`（官方发布） |
| 版本目录 `hmcl` | `3.16.SNAPSHOT` | `3.16.4` |

`release/3.16` 内部在 6–9 月之间又做了几轮重构，因此需要额外适配：

| 变化 | 影响 | 处理 |
|------|------|------|
| `org.jackhuang.hmcl.setting.Profile` 移除，`GameSettingsPage` / `LauncherHelper` 改用 `HMCLGameRepository` + `instanceId` | `sso-bridge` 的 `MixinGameSettingsPage`、`MixinLauncherHelper` 编译失败 | 影子字段改为 `HMCLGameRepository`；注入点由 `loadVersion(Profile, String, CallbackInfo)` 改为 `loadInstance(HMCLGameRepository, String, CallbackInfo)`；`profile.getRepository().getVersionRoot(id)` → `repository.getVersionRoot(id)` |
| `Modpack` / `ModpackProvider` 从 `org.jackhuang.hmcl.mod` 迁到 `org.jackhuang.hmcl.modpack` | `modern-syn` 编译失败 | 更新 import；`ModpackProvider` 方法签名不变 |
| JDK 25 禁止反射写 `static final` 字段 | `hibernet-sso` 启动报 `IllegalAccessException: Can not set static final List field Accounts.FACTORIES` | 改用 Mixin `@Shadow @Final @Mutable` 影子字段整体替换 `FACTORIES`；注册逻辑抽到 `HiBerNETFactoryRegistry` |

验证：`cleanAll buildAll installAll` 通过；`testbed/` 用 `HMCL-3.16.4.jar` 实际启动，
11 个 mod 全部加载，`hmcl 3.16.4` 被识别，SSO 侧栏注入正常，启动日志无 WARN/ERROR。
### 影响

- HMCL 3.15.x 不再是支持目标：sso-bridge 在 3.15 下不再提供设置页入口（该 mixin 已移除）；
- 如需临时按 3.15 编译，可 `-PhmclVersion=3.15.3`，但源码已是 3.16 API，预计需要回退对应提交。
