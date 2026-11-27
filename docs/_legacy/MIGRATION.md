# 迁移记录

记录 `K:\FLFHMCL` 这个工作区是怎么来的，便于回溯与复核。

## 一、从 `K:\HMCL-main` 整理（2026-11 初）

旧目录是一个平铺的工作目录，混放了 HMCL 源码快照、FLFHMCL 工程、若干附属项目、测试运行环境和旧打包存档。

### 目录映射（本仓库内）

| 旧位置 | 新位置 | 说明 |
|--------|--------|------|
| `HMCL-main\FLFHMCL\src` | `agent/src` | Agent 源码 |
| `HMCL-main\FLFHMCL\build.gradle.kts` | `agent/build.gradle.kts` | 重写为统一模板 |
| `HMCL-main\FLFHMCL\README.md` | `agent/README.md` | 更新路径与结构 |
| `HMCL-main\FLFHMCL\mod-flf-title` | `mods/flf-title` | 仅取 `src/`，丢弃构建产物 |
| `HMCL-main\FLFHMCL\mod-flf-test` | `mods/flf-test` | 同上 |
| `HMCL-main\FLFHMCL\mod-flf-ui-api` | `mods/flf-ui-api` | 同上 |
| `HMCL-main\test` | `testbed` | 整份复制，含 `.minecraft/`（约 1.07 GB） |
| `HMCL-main`（HMCL 源码部分） | `HMCL/` | 改为上游 git 克隆（`release/3.16`），不再使用快照 |

> HBNS 下的三个业务模组（SSO、SSO Bridge、ModernSyn）当时也一并迁入，
> 后来已拆分为 `extensions/` 下的独立仓库，见本文第五节。

### 未纳入本仓库的内容

| 目录/文件 | 原因 |
|-----------|------|
| `HMCL-main\HBMP` | 另一套方案（纯 Java Agent + Mixin，不依赖 FLFHMCL），按需再评估 |
| `HMCL-main\HMCL-3.15.2` | 上游旧快照，`HMCL/` 已由 git 管理 |
| `HMCL-main\fabric-loader-0.19.3` | Fabric Loader 源码副本，编译不需要 |
| `HMCL-main\lib\JFoenix.jar` | 旧依赖残留 |
| `HMCL-main\FLFHMCL.7z` | 旧打包存档（内容与工程 + 测试环境重复） |
| 各模块 `build/`、`.gradle/` | 构建产物，重新生成即可 |

## 二、迁移时修复的源码问题

`mods/flf-ui-api` 的源码在旧目录中无法编译，整理时做了最小修复：

1. `FLFUIApiModInitializer.java`：两处 `System.out.println(...)` 缺少右括号；
2. `FLFHMCLUIApi.java`：引用了未声明的字段 `categories`、`pendingButtons`、`pendingPages`、`applied`
   → 补上字段声明与 `ConcurrentHashMap` 导入。

## 三、版本对齐

旧目录里 Gradle 版本与 `fabric.mod.json` 版本不一致，已统一（以 fabric 元数据为准）：

| 模块 | 旧 Gradle | 旧 fabric.mod.json | 新版本 |
|------|-----------|--------------------|--------|
| flf-title | 1.1.0 | 1.2.0 | **1.2.0** |
| flf-ui-api | 2.1.0 | 2.2.0 | **2.2.0** |
| flf-test | 1.0.0 | 1.0.0 | 1.0.0 |
| FLFHMCL Agent | 0.3.0-alpha | — | 0.3.0-alpha |

## 四、构建方式的变化

| 项 | 旧 | 新 |
|----|----|----|
| 组织方式 | 各模块散落，无根构建 | 组合构建，根级 `includeBuild` 聚合 |
| 依赖来源 | Maven 仓库 + `../../test/HMCL-*.jar` + `%APPDATA%\.hmcl` 缓存 JavaFX | 统一取 `testbed/libraries/*.jar`（离线） |
| 脚本语言 | Groovy `build.gradle` | Kotlin DSL `build.gradle.kts` |
| 版本管理 | 各文件硬编码 | `gradle/libs.versions.toml` 单一来源 |
| fabric 元数据版本 | 与构建版本独立、易漂移 | `${version}` 由构建注入 |
| Gradle | 部分模块无 wrapper | 工作区统一 wrapper 8.8 |
| group | `com.hibernet` / `com.hibernet.flfmod` 混用 | 统一 `com.hibernet.flfhmcl` |

## 五、业务模组拆分（2026-11 中）

HiBerNET SSO、SSO Bridge、ModernSyn 属于独立业务，不属于 FLFHMCL 本体，已迁出本仓库：

```
FLFHMCL/
├─ agent/  mods/  testbed/ ...     ← 本仓库（FLFHMCL 本体 + 示例 mod）
└─ extensions/                      ← 不纳入本仓库（.gitignore 排除）
   ├─ hibernet-sso/                各自独立 git 仓库
   ├─ sso-bridge/
   └─ modern-syn/
```

处理方式：

- 三个目录整体移动到 `extensions/`，各自 `git init` 并保留独立历史；
- 每个仓库补齐自己的 `gradlew`/wrapper、`gradle/libs.versions.toml`、`LICENSE`（GPL-3.0）；
- 本仓库的 `settings.gradle.kts` / `build.gradle.kts` / 版本目录移除对应条目；
- `installMods` 只清理本仓库模块的 jar，避免每次同步把业务模组的部署产物删掉；
- 业务模组的 3.16.4 适配（账户模型、`HMCLGameRepository`、`modpack` 包迁移等）随源码一起进入各自仓库。

## 六、上游 HMCL 对齐

`HMCL/` 从 `main`（3.17 开发线）切换到 **`release/3.16`** 分支，并换用官方 `v3.16.4` 发布 jar：

| 项 | 旧 | 新 |
|----|----|----|
| 分支 | `main` | `release/3.16`（跟踪 `origin/release/3.16`） |
| 提交 | `70e6b6ade` | `fbcc17472`（`v3.16.4`） |
| 编译 jar | `HMCL-3.16.SNAPSHOT.jar`（6 月快照） | `HMCL-3.16.4.jar` |
| 版本目录 `hmcl` | `3.16.SNAPSHOT` | `3.16.4` |

旧快照的来源也已确认：它由提交 `e9a9efd0c`（2026-06-19，“重构启动器配置模型”）的源码构建，
整树比对只差两处本地改动（Gradle wrapper 换腾讯镜像、`HMCL/build.gradle.kts` 微调）。

## 七、测试环境的整理

- 整份复制到 `testbed/`；
- `testbed/libraries/` 追加 `javafx-*-17.0.13-win.jar`（从 HMCL 依赖缓存复制），使其成为自洽的编译依赖目录；
- 旧版 agent jar 移动到 `testbed/_legacy/`；
- 启动脚本改为调用 `scripts/run-testbed.ps1`，默认 `HMCL-3.16.4.jar`。
