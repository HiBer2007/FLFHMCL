# 工程约定

## 目录命名

| 类型 | 规则 | 示例 |
|------|------|------|
| Agent | `agent/` | — |
| Fabric mod | `mods/flf-<功能>/` | `mods/flf-title` |
| Gradle 工程名 | 与目录名一致 | `rootProject.name = "flf-title"` |
| 产物名 | 默认 `<工程名>-<版本>.jar`，agent 例外为 `FLFHMCL-<版本>.jar` | `flf-ui-api-2.2.0.jar` |

Fabric `mod id` 沿用历史值（`flf-title`、`flf-ui-api`、`flf-test`、`hibernet-sso`、`hibernet-sso-bridge`、`modern-syn`），
不要因为目录改名而改 mod id —— 否则已有整合包/配置会失效。

## 版本

- 唯一来源：`gradle/libs.versions.toml`
- 模块版本键：`flfTitle`、`flfUiApi`、`flfHibernetSso`、`flfSsoBridge`、`flfModernSyn`、`flfTest`、`flfhmcl`
- 依赖版本键：`fabricLoader`、`spongeMixin`、`asm`、`log4j` 等
- 语义化版本；预发布用 `-alpha`/`-beta` 后缀
- `fabric.mod.json` 中写 `${version}`，由 `processResources` 展开

## 构建脚本模板

每个 mod 的 `build.gradle.kts` 结构一致，只改 4 处：

1. `version = libs.versions.<模块>.get()`
2. `hmclVersion` 默认值（若需要固定旧版本 HMCL）
3. `compileLibraries` 里额外的库（如 `log4j-api`、`gson`）
4. `Implementation-Title`

模板包含：Java 17、UTF-8、`-release 17`、依赖齐备检查、`fabric.mod.json` 版本注入、
去掉签名文件、`duplicatesStrategy = EXCLUDE`。

## 依赖策略

- **编译期依赖全部来自 `testbed/libraries/`**，不联网；
- 新的依赖必须先放进 `testbed/libraries/`，再在版本目录登记版本号；
- `compileOnly` 优先：mod jar 必须保持瘦包，运行时依赖由 FLFHMCL agent / HMCL 提供；
- 需要随 agent 分发的依赖（如 `libraries/` 整套）由 `installAgent`/`testbed` 维护，不打包进 agent jar。

## 编译目标 HMCL

全部模块统一编译目标为 **3.16.4**（版本键 `hmcl`，对应上游 `release/3.16` 分支的 `v3.16.4` 标签）。

| 模块 | 依赖的 3.16 API |
|------|-----------------|
| flf-title / flf-ui-api / flf-test | UI 类（`RootPage`、`Metadata` 等） |
| flf-hibernet-sso | 账户模型：`AccountID` + `writeMetadata`/`writePrivateData` |
| flf-sso-bridge | 实例模型：`HMCLGameRepository` + `instanceId`（`Profile` 已移除）、启动器链路 |
| flf-modern-syn | 整合包 API：`org.jackhuang.hmcl.modpack.*` |

升级编译目标时：先改版本目录中的 `hmcl`，把对应 jar 放进 `testbed/`，再修编译错误，最后实际启动验证。
`release/3.16` 分支内部仍有模型重构（例如 6 月的 3.16 快照还有 `Profile`，9 月的 3.16.4 已改为 `HMCLGameRepository`），
所以“3.16”不等于同一个 API，务必以 `testbed/` 里实际使用的 jar 为准。

## 代码风格

- UTF-8，LF 换行（`.gitattributes` 已约定，`.bat`/`.ps1` 为 CRLF）
- 4 空格缩进，不用 Tab
- 包名：`com.hibernet.flfhmcl.*`（agent）、`com.hibernet.flfmod.*`（mod）
- 中文注释保留；新增公共 API 建议补 Javadoc（`///` 行内文档风格沿用现有代码）

## Git

- 主分支 `main`，功能分支 `feat/<主题>`、修复分支 `fix/<主题>`
- 提交信息用 Conventional Commits：
  - `feat(ui-api): 支持注册自定义页面`
  - `fix(agent): 修复 libraries 目录定位失败`
  - `chore(build): 升级 fabric-loader 到 0.19.4`
  - `docs: 更新架构说明`
- 一个提交只做一件事；构建配置与源码改动尽量分开提交

## 发布

1. 改 `gradle/libs.versions.toml` 中的模块版本
2. `.\gradlew.bat cleanAll buildAll`
3. `.\gradlew.bat installAll` 后跑一次 `scripts/run-testbed.ps1` 冒烟
4. 打 tag：`agent-v0.3.0-alpha`、`flf-ui-api-v2.2.0`，并附上 `build/libs` 产物
