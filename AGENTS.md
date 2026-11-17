# AGENTS.md

给在本仓库工作的 AI 代理 / 协作者的约定。人类开发者同样适用。

## 工作区是什么

`K:\FLFHMCL` 是一个 **Gradle 组合构建工作区**：

- `agent/`、`mods/*` 各自是独立 Gradle 工程（`settings.gradle.kts` + `build.gradle.kts`）；
- 根 `settings.gradle.kts` 用 `includeBuild` 把它们组合起来；
- 依赖版本唯一来源：`gradle/libs.versions.toml`；
- `testbed/` 既是运行环境，也是编译期依赖目录（`testbed/libraries/*.jar`）；
- `HMCL/` 是上游克隆，固定在 `release/3.16` 分支（**不要切回 `main`**，main 已是 3.17 开发线），**不要修改、不要提交**（已在 `.gitignore` 中）；
- `extensions/` 存放**独立业务模组**（SSO、实例同步等），每个都是独立 git 仓库，**不属于本仓库**：
  不要在这里做改动、不要提交、不要把它们加回 `settings.gradle.kts` 或版本目录；
  本仓库的 `buildAll` / `installMods` 也不负责构建或清理它们。
- `third_party/mclhr/` 是**独立项目 mclhr** 的子模块检出（同一上游仓库）。
  它的文档（`README` / `DESIGN` / `PLAN` / `MINECRAFT`）、验证脚本（`scripts/`）与测试模组
  （`testmods/`）都归它自己维护；本仓库只作为消费方（`agent` 依赖 + 对接文档），
  不要把 mclhr 的功能代码或测试资产放进本仓库的 `scripts/`、`docs/`。

## 常用命令

```powershell
.\gradlew.bat buildAll      # agent + 全部 mods
.\gradlew.bat installAll    # 构建并同步到 testbed/
.\gradlew.bat -p mods/flf-title build   # 单模块
```

## 改代码时要遵守

1. **版本只在** `gradle/libs.versions.toml` **改**，不要在 `build.gradle.kts` 里写死依赖版本。
2. `fabric.mod.json` 的 `version` 必须是 `${version}`，由 Gradle 展开；不要写死。
3. 模块编译目标 HMCL 版本见各自 `build.gradle.kts` 的 `hmclVersion`；跨版本升级 API 时先改这里再改代码。
4. 新增 mod：复制 `mods/flf-title/` 结构 → 在根 `settings.gradle.kts` 加 `includeBuild` → 根 `build.gradle.kts` 的 `modBuilds` 列表加名字 → 版本写进版本目录。
5. 不要提交 `build/`、`.gradle/`、`testbed/*.jar`、`testbed/.minecraft/`。
6. 提交信息使用 Conventional Commits：`feat(ui-api): ...`、`fix(agent): ...`、`chore(build): ...`。
7. 业务模组的新增/修改请到 `extensions/<name>/` 各自的仓库里做，本仓库只保留平台与示例 mod。

## 验证方式

改动后至少跑通：

```powershell
.\gradlew.bat cleanAll buildAll
```

如果动了 agent 或测试环境，还要用 `scripts/run-testbed.ps1` 实际启动一次并确认 HMCL 能进主界面。

提交前运行：

```powershell
pwsh -NoProfile -File scripts\verify-repo.ps1
```

`extensions/` 已整体忽略，当前历史审计无 `extensions/` 路径；不要把它的源码、jar 或构建配置带回本仓库。

