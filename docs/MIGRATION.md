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
