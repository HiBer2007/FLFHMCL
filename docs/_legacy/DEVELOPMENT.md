# 开发工具链

本文只描述 **FLFHMCL 平台仓**（Agent + `mods/*` + testbed）的开发工具链。
`extensions/` 下的业务模组不在本仓库，见文末策略。

## 1. 工具版本

| 工具 | 要求 | 说明 |
|---|---|---|
| JDK | 17+（实测 25.0.3） | Agent 字节码目标为 Java 17 |
| Gradle | 仓库自带 wrapper 8.8 | 不要用系统 Gradle 覆盖 wrapper |
| PowerShell | 7（`pwsh`） | `scripts/*.ps1` 使用 UTF-8；`start.bat` 已切到 `pwsh` |
| Git | 2.40+ | 组合构建 + submodule |
| HMCL 测试 jar | `testbed/runtime/hmcl/` | 3.4.202–3.17 已测；2.5/2.7 由 legacy provider 接管 |
| Fabric Loader | `testbed/libraries/` | 0.19.3，与运行时一致 |
| mclhr | `third_party/mclhr` **2.2+** | 扁平 + Maven store；构建时同时产出 core 与 3 个 loader driver |
| CMake / Qt（仅 Launcher） | Qt 6.11 static | 见 `FLFHMCLauncher/README.md` |

## 2. 常用命令

```powershell
# 环境自检
pwsh -NoProfile -File scripts\doctor.ps1

# 全量构建（agent + 平台 mods，不含 extensions）
.\gradlew.bat buildAll

# 构建并同步到 testbed
.\gradlew.bat installAll

# 启动测试（stable / dev）
pwsh -NoProfile -File scripts\run-testbed.ps1 -Channel stable
pwsh -NoProfile -File scripts\run-testbed.ps1 -Channel dev

# 单模块
.\gradlew.bat -p agent build
.\gradlew.bat -p mods\flf-api build

# 仓库卫生检查（禁止 extensions / 测试 jar 被跟踪）
pwsh -NoProfile -File scripts\verify-repo.ps1

# 构建/安装 mclhr 2.2 core + drivers 到 testbed/runtime/tools
pwsh -NoProfile -File scripts\install-mclhr.ps1
```

## 3. 目录职责

```
agent/            FLFHMCL Agent：GameProvider、Knot 引导、崩溃接管、mclhr 桥
mods/             平台 mods：FLF API、UI API、flf-title、flf-test
testbed/          运行/编译环境，不提交二进制
scripts/          构建、启动、环境自检、仓库校验
docs/             架构、API、兼容矩阵、本工具链
extensions/       独立业务模组（忽略，不入库）
third_party/      mclhr 等 submodule
```

## 4. 改动后的最低验证

```powershell
.\gradlew.bat cleanAll buildAll
pwsh -NoProfile -File scripts\run-testbed.ps1 -Channel stable
```

改了 Agent / 入口 / 崩溃 / 2.x Provider 时，额外跑：

```powershell
pwsh -NoProfile -File scripts\run-testbed.ps1 -HmclJar HMCL-2.5.3.jar -AgentJar FLFHMCL-2.1.6.jar
pwsh -NoProfile -File scripts\run-testbed.ps1 -HmclJar HMCL-2.7.9.55.jar -AgentJar FLFHMCL-2.1.6.jar
```

## 5. extensions/ 策略（强制）

`extensions/` 下的模组 **不属于本仓库**：

- 每个模组有自己的 git 仓库，部分闭源；
- 已整体加入 `.gitignore`，不会被 `git add`；
- 不得加入 `settings.gradle.kts` 的 `includeBuild`；
- 不得加入根 `build.gradle.kts` 的 `modBuilds`；
- 不得把它们的 jar 提交到 `testbed/mods/`；
- 本地测试可以把 jar 放进 `testbed/mods/`，该目录的 jar 已被忽略。

### 历史审计

当前历史审计结果：

```text
git log --all --name-only --pretty=format: | findstr extensions
（无输出）
```

平台仓历史中 **没有** `extensions/` 路径。若未来误提交，使用：

```bash
git filter-repo --path extensions --invert-paths
git push --force-with-lease
```

> 强制推送前必须先备份所有协作分支；该操作会改写 commit hash。

## 6. 发布

1. 改 `gradle/libs.versions.toml` 里的版本；
2. `.\gradlew.bat cleanAll buildAll`；
3. `.\gradlew.bat installAll`，跑 stable + 相关 HMCL 版本；
4. 产物：`agent/build/libs/FLFHMCL-<ver>.jar`、各 `mods/*/build/libs/*.jar`；
5. 发布到 metadata 仓，更新 `FLFHMCL.json` / `FLFAPI.json` / `FLFTITLE.json`；
6. `scripts/verify-repo.ps1` 通过后再提交。
