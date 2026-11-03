# FLFHMCL

把 **Fabric Loader** 挂载到 **HMCL（Hello Minecraft! Launcher）** 自身，让 Fabric mod 可以通过 Mixin 扩展启动器，
而无需修改 HMCL 源码。

- 核心是一个 `-javaagent` 引导器：JVM 启动时接手 HMCL 入口类，把控制权交给 Fabric Loader 的 `KnotClient`；
- 随后 HMCL 以 Fabric `GameProvider` 的身份运行在 `KnotClassLoader` 下，`mods/` 目录里的 Fabric mod 正常加载；
- 于是任何熟悉 Fabric 的开发者都能用 `@Mixin` 直接改 HMCL 的 UI、账号、启动流程。

本仓库是 **工作区（workspace）**：包含 FLFHMCL Agent、6 个依赖它的 Fabric mod、上游 HMCL 的快照克隆以及可运行的测试环境。

## 目录结构

```
FLFHMCL/
├─ agent/                  FLFHMCL Agent（-javaagent 入口，Fabric Loader 桥接）
├─ mods/                   依赖 FLFHMCL 的 Fabric mod
│  ├─ flf-title/           标题栏后缀
│  ├─ flf-ui-api/          侧栏 UI 注册 API
│  ├─ flf-test/            功能自测 mod
│  ├─ flf-hibernet-sso/    HiBerNET SSO（OIDC 登录）
│  ├─ flf-sso-bridge/      SSO 信息传入 Minecraft
│  └─ flf-modern-syn/      ModernSyn 实例自动同步
├─ HMCL/                   上游 HMCL 仓库克隆（main 分支，不纳入本仓库版本控制）
├─ testbed/                测试运行环境：HMCL 各版本 jar、libraries/、mods/、.minecraft/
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

# 2. 构建并同步进测试环境（agent 放 testbed/，mods 放 testbed/mods/）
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
| FLFHMCL Agent | `agent/` | `FLFHMCL-<ver>.jar`（`-javaagent`） | — | 0.3.0-alpha | — |
| FLF Title | `mods/flf-title/` | `flf-title-<ver>.jar` | `flf-title` | 1.2.0 | 3.16.4 |
| FLF UI API | `mods/flf-ui-api/` | `flf-ui-api-<ver>.jar` | `flf-ui-api` | 2.2.0 | 3.16.4 |
| FLF Test | `mods/flf-test/` | `flf-test-<ver>.jar` | `flf-test` | 1.0.0 | 3.16.4 |
| HiBerNET SSO | `mods/flf-hibernet-sso/` | `flf-hibernet-sso-<ver>.jar` | `hibernet-sso` | 1.1.0 | 3.16.4 |
| HiBerNET SSO Bridge | `mods/flf-sso-bridge/` | `flf-sso-bridge-<ver>.jar` | `hibernet-sso-bridge` | 1.1.0 | 3.16.4 |
| ModernSyn | `mods/flf-modern-syn/` | `flf-modern-syn-<ver>.jar` | `modern-syn` | 1.1.0 | 3.16.4 |

> 全部模块统一编译目标为 HMCL **3.16.4**（`release/3.16` 分支的最新发布版，jar 位于 `testbed/HMCL-3.16.4.jar`）。
> `hibernet-sso` / `sso-bridge` / `modern-syn` 已在 3.16 账户 API（`AccountID` + metadata/privateData 分离序列化）、
> `release/3.16` 的实例/设置模型（`HMCLGameRepository` + `instanceId`，`Profile` 已移除）与整合包 API 上完成适配，
> 产物版本升到 1.1.0，`fabric.mod.json` 声明 `hmcl: >=3.16`。
> HMCL 3.15.x 不再作为支持目标。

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
| 编译目标 | `testbed/HMCL-3.16.4.jar`（对应 `v3.16.4`） |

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
- [docs/API.md](docs/API.md) — API 说明：启动契约、系统属性、内置模组、各模块接口
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — 引导链路与内部实现
- [docs/MIGRATION.md](docs/MIGRATION.md) — 从旧目录整理到本工作区的完整映射
- [docs/CONVENTIONS.md](docs/CONVENTIONS.md) — 命名、版本、构建与提交约定
- [docs/LICENSING.md](docs/LICENSING.md) — 各模块许可证
- [docs/README.md](docs/README.md) — 文档索引

## 许可证

FLFHMCL Agent 使用 **LGPL-2.1-only**；各 Fabric mod 使用 **GPL-3.0**（详见 `docs/LICENSING.md`）。
HMCL 本身为 GPL-3.0，`HMCL/` 目录保持上游许可证不变。
