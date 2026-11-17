# FLFHMCL

**给 HMCL（Hello Minecraft! Launcher）提供 Fabric 运行时的加载器。**

HMCL 本身没有任何原生扩展接口，不能以插件、脚本或官方 API 的形式增加功能。FLFHMCL 在 JVM 启动阶段把
Fabric Loader 挂载到 HMCL 上：HMCL 成为 Fabric 的 `GameProvider`，普通 Fabric mod 因而可以加载、用 Mixin
介入 HMCL，并通过 FLF API 获得稳定的扩展接口。

```text
HMCL（无扩展接口）
   └─ FLFHMCL Agent + Fabric Loader
        ├─ Fabric mods：用 Mixin 修改 / 增强 HMCL
        └─ FLF API：给 HMCL 补上类似 Fabric API 的扩展层
```

## 定位（重要）

| 项目 | 定位 |
|------|------|
| **FLFHMCL** | HMCL 的 **Fabric 运行时**。让 HMCL 能加载 Fabric mod，这是目的本身。 |
| **FLF API** | HMCL 的 **Fabric API 式扩展层**：事件总线、注册表、UI/账号/下载/整合包接口。它让 mod 不必直接依赖 HMCL 内部类，从而能跨 HMCL 版本为 HMCL 提供服务。 |
| **跨版本兼容** | **维护手段，不是目的。** 目的是让 HMCL 上的 Fabric 生态可持续维护，而不是为了兼容而兼容。 |
| **FLFHMCLauncher** | **外壳 / 高阶入口**：环境配置、快速启动、版本隔离、缓存等。不是 FLFHMCL 的核心。 |
| **mclhr** | **底层技术手段之一**：共享库解析、按需加载 JavaFX / Fabric 依赖；2.2 起提供 Minecraft 启动计划（版本 JSON / 安装器 args）、制品完整性预检、`-javaagent` 补齐层、两相 **loader-driver** 总线（`ComposeLaunch` / `ApplyJvm`，内嵌 Fabric / Forge / NeoForge 驱动）、mod 目录物化（`mc mods sync`）与驱动 SHA-256 校验。 |

> FLFHMCL 不是“另一个启动器”，也不是“跨版本兼容框架”；它首先是一个 **Fabric 运行时加载器**。
> 跨版本能力来自 FLF API 的抽象层和运行时的兼容维护。

## 目录结构

```
FLFHMCL/
├─ agent/                  FLFHMCL Agent（-javaagent 入口，Fabric Loader 桥接）
├─ mods/                   示例 / 配套 Fabric mod（本仓库维护）
│  ├─ flf-title/           标题栏后缀
│  ├─ flf-ui-api/          UI 扩展 API（侧栏 / 页面 / 设置区）
│  └─ flf-test/            功能自测 mod
├─ extensions/             独立业务模组（各自独立 git 仓库，不纳入本仓库）
├─ HMCL/                   上游 HMCL 仓库克隆（release/3.16，不纳入本仓库版本控制）
├─ testbed/                测试运行环境：runtime/hmcl、runtime/agents、libraries/、mods/、.minecraft/
├─ gradle/                 统一 Gradle wrapper + 版本目录 libs.versions.toml
├─ scripts/                构建 / 运行脚本
├─ docs/                   架构、迁移记录、约定
├─ build.gradle.kts        工作区根构建（组合构建，只做编排）
└─ settings.gradle.kts     组合构建入口（includeBuild 各模块）
```

## 环境要求

| 项 | 要求 |
|----|------|
| 操作系统 | Windows 10/11（测试环境脚本为 PowerShell） |
| JDK | 17 及以上（当前 wrapper 使用系统 JAVA_HOME，实测 JDK 21/25 均可） |
| Gradle | 无需安装，使用仓库自带 wrapper（8.8） |
| 测试环境 | `testbed/`（含 `libraries/` 与各版本 HMCL jar），用于编译与运行 |

> 编译期依赖**不联网**：所有依赖直接取自 `testbed/libraries/`，与运行时完全一致。
> 换机器时整份复制 `testbed/` 即可，无需重新下载依赖。

## 快速开始

```powershell
# 0.（可选）首次使用：检查 testbed、克隆上游 HMCL、跑一次构建
powershell -ExecutionPolicy Bypass -File .\scripts\bootstrap.ps1

# 1. 全量构建（agent + 全部 mods）
.\gradlew.bat buildAll

# 2. 构建并同步进测试环境（agent 放 testbed/runtime/agents，mods 放 testbed/mods/）
.\gradlew.bat installAll

# 3. 启动测试环境
powershell -ExecutionPolicy Bypass -File .\scripts\run-testbed.ps1            # 默认 HMCL-3.16.4
powershell -ExecutionPolicy Bypass -File .\scripts\run-testbed.ps1 -HmclJar HMCL-3.15.3.jar
powershell -ExecutionPolicy Bypass -File .\scripts\run-testbed.ps1 -DebugMode  # 打开 DEBUG 日志
```

也可以直接双击 `testbed/start.bat`（等价于 `run-testbed.ps1` 默认参数）。

### 单独构建某个模块

```powershell
.\gradlew.bat -p agent build
.\gradlew.bat -p mods/flf-ui-api build
```

每个模块都是独立 Gradle 工程，可以单独打开、单独构建；根构建只是把它们组合起来。

## 模块清单

| 模块 | 目录 | 产物 | Fabric mod id | 版本 | 编译目标 HMCL |
|------|------|------|---------------|------|---------------|
| FLFHMCL Agent | `agent/` | `FLFHMCL-<ver>.jar`（`-javaagent`） | `flfhmcl` | 2.1.6 | — |
| FLF API | `mods/flf-api/` | `flf-api-<ver>.jar` | `flf-api` | 1.2.0 | 3.14 / 3.15 / 3.16 |
| FLF UI API | `mods/flf-ui-api/` | `flf-ui-api-<ver>.jar` | `flf-ui-api` | 2.2.0 | 3.16.4 |
| FLF Title | `mods/flf-title/` | `flf-title-<ver>.jar` | `flf-title` | 1.2.1 | 3.14–3.17 |
| FLF Test | `mods/flf-test/` | `flf-test-<ver>.jar` | `flf-test` | 1.0.0 | 3.16.4 |
| FLF Test Two | `mods/flf-test-two/` | `flf-test-two-<ver>.jar` | `flf-test-two` | 1.0.0 | 3.16.4 |

> FLF API 按 HMCL 大版本提供兼容变体（`1.2.0-hmcl3.14` / `3.15` / `3.16`）；
> 这是维护手段，不代表 FLFHMCL 的目标是“兼容所有版本”。
> 当前完整支持 HMCL **3.14.x / 3.15.x / 3.16.x**；3.17 开发版仍在适配。

### HMCL 2.x legacy provider

`agent/.../game/HMCL2GameProvider.java` 为 **HMCL 2.5 / 2.7** 提供独立的 Fabric GameProvider：

- 2.5 主类：`org.jackhuang.hellominecraft.launcher.Main`
- 2.7 主类：`org.jackhuang.hmcl.Main`
- 识别条件：存在 2.x 主类，且不存在 3.x 的 `Launcher` / `Metadata` / `ui.Controllers`
- 2.x 是 Swing，不初始化 JavaFX mod；`flf-title` / FLF API 3.x 组件不适用于 2.x
- AWT 窗口标题会追加 ` - FLFHMCL已修改`（来源是 `Main.makeTitle()`）

## 独立业务模组（extensions/）

`extensions/` 下是运行在 FLFHMCL 环境中的**独立业务模组**（如 SSO、实例同步等）：

- 每个模组**自带 git 仓库**，独立构建、独立发版；
- **不纳入本仓库**（已在 `.gitignore` 中排除），本仓库的 `buildAll` / `installMods` 也不会构建或清理它们；
- 它们依赖 `testbed/libraries/` 作为编译依赖，部署时把产物 jar 放进 `testbed/mods/` 即可；
- 各自的使用说明与接口文档在其仓库内维护。

## 版本管理

所有版本集中在 `gradle/libs.versions.toml`，各模块通过 `settings.gradle.kts` 中的
`versionCatalogs.from(files("../../gradle/libs.versions.toml"))` 引用同一份目录。

`fabric.mod.json` 的 `version` 字段写成 `${version}`，构建时由 Gradle 用工程版本自动填充，
避免出现「jar 版本」与「fabric 元数据版本」不一致。

## 上游 HMCL

`HMCL/` 是 `git@github.com:HMCL-dev/HMCL.git` 的克隆，固定在 **`release/3.16`** 分支（不是 `main`；`main` 已进入 3.17 开发线），不纳入本工作区版本控制。

- `origin` → GitHub（上游权威仓）
- `gitee` → `https://gitee.com/huanghongxun/HMCL.git`（官方镜像，国内拉取用）

当前锁定：

| 项 | 值 |
|----|----|
| 分支 | `release/3.16`（本地同名分支跟踪 `origin/release/3.16`） |
| 提交 | `fbcc17472` — `[release/3.16] Add version entries for 26.3 snapshots and release candidates (#6879)` |
| 发布标签 | `v3.16.4`（同分支上还有 `v3.16.0.347`/`348`/`349`、`v3.16.1`~`v3.16.3`） |
| 编译目标 | `testbed/runtime/hmcl/HMCL-3.16.4.jar`（对应 `v3.16.4`） |

同步 3.16 分支：

```powershell
cd HMCL
git fetch gitee release/3.16
git merge --ff-only gitee/release/3.16
```

> 历史说明：工作区最初使用的 `HMCL-3.16.SNAPSHOT.jar` 是由上游提交 `e9a9efd0c`（2026-06-19，
> “重构启动器配置模型”）的源码构建的 3.16 早期快照，仅有两处本地改动（Gradle wrapper 换腾讯镜像、
> `HMCL/build.gradle.kts` 微调）。该提交同样位于 `release/3.16` 分支上，但早于 3.16 正式发布，
> 实例/设置模型与 3.16.4 差异较大，现已改用 `v3.16.4` 官方发布 jar。

## 测试环境说明

`testbed/` 是完整可运行的运行环境（含 `.minecraft/` 游戏资源），占用约 1 GB。
其中的 `libraries/` 同时是**编译期依赖目录**：模块编译时直接从这里取 `fabric-loader`、`sponge-mixin`、`javafx-*` 等 jar。

测试环境里的二进制（jar、`.minecraft/`、`.hmcl/`）不进版本控制，见 `.gitignore`。

## 文档

- [docs/GUIDE.md](docs/GUIDE.md) — 开发指南：从零写一个 HMCL Fabric mod
- [docs/API.md](docs/API.md) — API 说明：启动契约、系统属性、内置模组、Mod 契约
- [docs/UI-API.md](docs/UI-API.md) — UI API：侧栏、页面、设置区注入、页面钩子与组件复用
- [docs/PIPELINE.md](docs/PIPELINE.md) — 事件总线与扩展注册管线设计
- [docs/ACCOUNT-API.md](docs/ACCOUNT-API.md) — 账户类型标准接口
- [docs/EARLY-LOADER.md](docs/EARLY-LOADER.md) — 启动前 Early Loader 窗口
- [docs/MCLHR.md](docs/MCLHR.md) — mclhr 共享库 / JavaFX 加载
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — 引导链路与内部实现
- [docs/MIGRATION.md](docs/MIGRATION.md) — 从旧目录整理到本工作区的完整映射
- [docs/CONVENTIONS.md](docs/CONVENTIONS.md) — 命名、版本、构建与提交约定
- [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) — 工具链、环境自检、仓库卫生、extensions 独立仓策略
- [docs/LICENSING.md](docs/LICENSING.md) — 各模块许可证
- [docs/README.md](docs/README.md) — 文档索引

## 许可证

FLFHMCL Agent 使用 **LGPL-2.1-only**；各 Fabric mod 使用 **GPL-3.0**（详见 `docs/LICENSING.md`）。
HMCL 本身为 GPL-3.0，`HMCL/` 目录保持上游许可证不变。
