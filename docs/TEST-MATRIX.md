# HMCL 2.x / 3.x 兼容性测试矩阵

- 测试时间：2026-11-05 13:30–15:30（Asia/Shanghai）
- 工作区：`K:\FLFHMCL`
- 被测：**FLFHMCL 2.1.6**（agent）+ **flf-title 1.2.1**（mod），Fabric Loader 0.19.3，Mixin 0.8.7，mclhr
- 运行环境：Microsoft OpenJDK **25.0.3**（默认）；另用 17.0.4.1 对 3.0.54 / 3.1.95 做对照
- 覆盖：150 次启动（2.x 2 个、3.0–3.3 89 个、3.4–3.17 59 个；其中含本地 `3.16.SNAPSHOT` 1 个）

## 结论摘要

| 结论 | 内容 |
|---|---|
| ✅ 兼容区间 | **HMCL 3.4.202 – 3.17.0.364** 全部启动成功，`flf-title` 全部注入 ` - FLFHMCL已修改` 标题 |
| ❌ 不兼容区间 | HMCL **2.5 / 2.7**（GameProvider 无法识别 HMCL）；HMCL **3.0 – 3.3**（HMCL 自身与 JDK 17+/JavaFX 17 不兼容） |
| ✅ agent 历史版本 | FLFHMCL **2.1 / 2.1.4 / 2.1.5 / 2.1.6** 在 HMCL 3.14.1 / 3.15.3 / 3.16.4 上全部通过（12/12） |
| ✅ 崩溃接管 | `CrashReporterMixin` 在 3.1.63+ / 3.2 / 3.3 的 JavaFX 线程崩溃中被触发并写出 FLF 崩溃报告；3.0/3.1 早期的启动期异常发生在 JavaFX 初始化前，不经过 CrashReporter |
| ⚠️ 环境缺口 | 原 testbed 的 JavaFX 库只有 base/graphics/controls，缺少 `javafx-fxml`；补入后 3.4.x 才能稳定通过（见 §6.6） |

## 1. 环境与测试方法

### 1.1 启动参数

所有主矩阵运行都通过既有脚本发起，未修改业务源码或脚本源码：

```powershell
pwsh -NoProfile -File scripts/run-testbed.ps1 -HmclJar HMCL-<版本>.jar -AgentJar FLFHMCL-2.1.6.jar -Channel <stable|dev>
```

- **3.16.4**：`-Channel stable`，加载全部 mod（17 个），作为基准配置。
- **其余版本**：`-Channel dev`，脚本自动追加
  `-Dfabric.debug.disableModIds=flf-api,flf-api-account,flf-api-download,flf-api-launch,flf-api-modpack,flf-ui-api,flf-test,flf-test-two,hibernet-sso,hibernet-sso-bridge,modern-syn`，
  只保留 `flfhmcl` + `flf-title`。这样不会让按 3.16 API 编译的测试模组干扰跨版本结论。
- FLFHMCL ≥ 2.1.6 使用 **Knot 直启**；< 2.1.6 使用脚本的 **legacy `-jar`** 回退。

### 1.2 观测与清理

- 用 `Start-Process` 启动测试脚本，stdout/stderr 重定向到 `testbed/logs/matrix-<版本>.log` / `.err.log`。
- 观察窗口 **15 秒**（旧版本关键样本用 25–35 秒复核；历史 agent 用 25 秒复测）。
- 检查项：`Loading Done!`、`FLF Title ... start.`、`[FLF-Title] [N] label: ...`、`Done at attempt`、`CrashReporterMixin`、`Exception/Error`、`flfhmcl.hmclVersion=`。
- 结束后只 `Stop-Process` 本次启动的 **java 子进程 PID**（按 pwsh 父 PID 或命令行特征定位），不触碰 Gradle 守护进程和系统 java 进程。

### 1.3 配置隔离

HMCL 以 portable 模式读写 `testbed/.hmcl/hmcl.json`。3.16 配置与 3.0–3.3 互写会造成解析污染（`pack_version` 报错、Configuration 未加载）。因此：

- 测试前备份 `testbed/.hmcl` 到 `testbed/matrix/backup-hmcl/`；
- 每批（稳定版批次、历史 agent 批次）开始前恢复备份，避免旧版改写影响新版本结论；
- 报告中的旧版失败结论都在“配置已恢复”的前提下复现。

### 1.4 JavaFX 依赖补充（testbed 产物）

原 `testbed/libraries` 中 JavaFX 只有：

```
javafx-base-17.0.13-win.jar
javafx-graphics-17.0.13-win.jar
javafx-controls-17.0.13-win.jar
```

HMCL 3.1–3.4 的界面使用 FXML，缺 `javafx-fxml` 时会 `NoClassDefFoundError: javafx/fxml/FXMLLoader`。测试中补入：

```
testbed/libraries/javafx-fxml-17.0.13-win.jar
```

这是 **testbed 产物**，不是业务源码修改。补入后 3.4.x 的 FXML 崩溃消失；3.1–3.3 仍因 JFoenix/JavaFX 17 不兼容失败（见 §6）。

## 2. 覆盖统计

### 2.1 按小版本

| 小版本 | 测试数 | 通过 | 失败 |
|---|---:|---:|---:|
| 2.5 | 1 | 0 | 1 |
| 2.7 | 1 | 0 | 1 |
| 3.0 | 13 | 0 | 13 |
| 3.1 | 36 | 0 | 36 |
| 3.2 | 37 | 0 | 37 |
| 3.3 | 3 | 0 | 3 |
| 3.4 | 6 | 6 | 0 |
| 3.5 | 6 | 6 | 0 |
| 3.6 | 10 | 10 | 0 |
| 3.7 | 5 | 5 | 0 |
| 3.8 | 2 | 2 | 0 |
| 3.9 | 2 | 2 | 0 |
| 3.10 | 4 | 4 | 0 |
| 3.11 | 2 | 2 | 0 |
| 3.12 | 4 | 4 | 0 |
| 3.13 | 2 | 2 | 0 |
| 3.14 | 5 | 5 | 0 |
| 3.15 | 5 | 5 | 0 |
| 3.16 | 5 | 5 | 0 |
| 3.17 | 1 | 1 | 0 |
| **合计** | **150** | **59** | **91** |

### 2.2 哪些没测到

- 稳定版：150 个稳定版 tag 中完成 **140 个**。未完成 10 个：
  - `3.0.34`–`3.0.40`（7 个，GitHub 下载在夜间集中超时，未拿到完整 jar）
  - `3.0.43`（下载到的文件 zip 损坏，已删除）
  - `3.2.101`、`3.2.140`（release 本身没有 jar 资产）
- 夜间构建：142 个 4 段版本 tag 中只测了本地已有的 7 个（3.14.0.341–344、3.15.0.345/346、3.17.0.364）；其余因下载耗时未覆盖。
- 2.x：只测各小版本最新补丁（2.5.3、2.7.9.55），其余 22 个 2.x tag 未逐个跑。
- 历史 agent：按要求只覆盖 2.1 / 2.1.4 / 2.1.5 / 2.1.6；0.3.0-alpha、2.1.1–2.1.3 未测。

## 3. 主矩阵（全部 150 行）

> 说明：
> - `内部版本` 来自 agent 的 `HMCLVersionDetector`（优先 `pom.properties`，其次 `MANIFEST.MF`）。3.1.81 及更早的 jar 没有这两种元数据，显示 `unknown`（但 jar 本身可正常定位）。
> - `3.2.160` 的内部版本实际是 **3.3.160**，`3.1.98` 实际是 **3.2.0**，`3.2.105` 实际是 **3.2.104**——上游 release 的资产/版本号错位，按实际内部版本为准。
> - 表中所有行均为 FLFHMCL **2.1.6**；除 3.16.4 使用 stable 全量 mod 外，其余使用 dev 禁用 API 模组。

| HMCL 版本 | 内部版本 | FLFHMCL | 启动方式 | 启动结果 | flf-title 标识 | 失败摘要 |
|---|---|---|---|---|---|---|
| 3.17.0.364 | 3.17.0.364 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.16.4 | 3.16.4 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.16.3 | 3.16.3 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.16.2 | 3.16.2 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.16.1 | 3.16.1 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.16.SNAPSHOT | 3.16.SNAPSHOT | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.15.3 | 3.15.3 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.15.2 | 3.15.2 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.15.1 | 3.15.1 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.15.0.346 | 3.15.0.346 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.15.0.345 | 3.15.0.345 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.14.1 | 3.14.1 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.14.0.344 | 3.14.0.344 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.14.0.343 | 3.14.0.343 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.14.0.342 | 3.14.0.342 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.14.0.341 | 3.14.0.341 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.13.2 | 3.13.2 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.13.1 | 3.13.1 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.12.4 | 3.12.4 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.12.3 | 3.12.3 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.12.2 | 3.12.2 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.12.1 | 3.12.1 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.11.2 | 3.11.2 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.11.1 | 3.11.1 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.10.4 | 3.10.4 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.10.3 | 3.10.3 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.10.2 | 3.10.2 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.10.1 | 3.10.1 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.9.2 | 3.9.2 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.9.1 | 3.9.1 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.8.2 | 3.8.2 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.8.1 | 3.8.1 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.7.6 | 3.7.6 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.7.5 | 3.7.5 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.7.3 | 3.7.3 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.7.2 | 3.7.2 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.7.1 | 3.7.1 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.6.20 | 3.6.20 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.6.19 | 3.6.19 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.6.18 | 3.6.18 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.6.17 | 3.6.17 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.6.16 | 3.6.16 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.6.15 | 3.6.15 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.6.14 | 3.6.14 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.6.13 | 3.6.13 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.6.12 | 3.6.12 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.6.11 | 3.6.11 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.5.10 | 3.5.10 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.5.9 | 3.5.9 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.5.8 | 3.5.8 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.5.7 | 3.5.7 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.5.6 | 3.5.6 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.5.5 | 3.5.5 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.4.212 | 3.4.212 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.4.211 | 3.4.211 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.4.210 | 3.4.210 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.4.209 | 3.4.209 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.4.208 | 3.4.208 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.4.202 | 3.4.202 | 2.1.6 | Knot 直启 | ✅ 通过 | ✅ `- FLFHMCL已修改` |  |
| 3.3.163 | 3.3.163 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.3.162 | 3.3.162 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.3.161 | 3.3.161 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.160 | 3.3.160 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.139 | 3.2.139 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.138 | 3.2.138 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.137 | 3.2.137 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.136 | 3.2.136 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.135 | 3.2.135 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.134 | 3.2.134 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.133 | 3.2.133 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.132 | 3.2.132 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.131 | 3.2.131 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.130 | 3.2.130 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.129 | 3.2.129 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.128 | 3.2.128 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.127 | 3.2.127 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（JFXTextFieldSkin NPE） |
| 3.2.126 | 3.2.126 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（JFXTextFieldSkin NPE） |
| 3.2.124 | 3.2.124 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（JFXTextFieldSkin NPE） |
| 3.2.123 | 3.2.123 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（JFXTextFieldSkin NPE） |
| 3.2.121 | 3.2.121 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.120 | 3.2.120 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.119 | 3.2.119 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.117 | 3.2.117 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.116 | 3.2.116 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.115 | 3.2.115 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.114 | 3.2.114 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.112 | 3.2.112 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.111 | 3.2.111 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.110 | 3.2.110 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.109 | 3.2.109 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.108 | 3.2.108 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.107 | 3.2.107 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.106 | 3.2.106 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.105 | 3.2.104 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.104 | 3.2.104 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.103 | 3.2.103 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.102 | 3.2.102 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.100 | 3.2.100 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.2.99 | 3.2.99 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.1.98 | 3.2.0 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | 旧版 HMCL 未能加载当前 hmcl.json（Configuration 未加载） |
| 3.1.95 | 3.1.95 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | 旧版 HMCL 未能加载当前 hmcl.json（Configuration 未加载） |
| 3.1.94 | 3.1.94 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | 旧版 HMCL 未能加载当前 hmcl.json（Configuration 未加载） |
| 3.1.93 | 3.1.93 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | 旧版 HMCL 未能加载当前 hmcl.json（Configuration 未加载） |
| 3.1.92 | 3.1.92 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | 旧版 HMCL 未能加载当前 hmcl.json（Configuration 未加载） |
| 3.1.91 | 3.1.91 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | 旧版 HMCL 未能加载当前 hmcl.json（Configuration 未加载） |
| 3.1.90 | 3.1.90 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | 旧版 HMCL 未能加载当前 hmcl.json（Configuration 未加载） |
| 3.1.89 | 3.1.89 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | 旧版 HMCL 未能加载当前 hmcl.json（Configuration 未加载） |
| 3.1.87 | 3.1.87 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | 旧版 HMCL 未能加载当前 hmcl.json（Configuration 未加载） |
| 3.1.86 | 3.1.86 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | 旧版 HMCL 未能加载当前 hmcl.json（Configuration 未加载） |
| 3.1.85 | 3.1.85 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | 旧版 HMCL 未能加载当前 hmcl.json（Configuration 未加载） |
| 3.1.84 | 3.1.84 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | 旧版 HMCL 未能加载当前 hmcl.json（Configuration 未加载） |
| 3.1.83 | 3.1.83 | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | 旧版 HMCL 未能加载当前 hmcl.json（Configuration 未加载） |
| 3.1.81 | unknown | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | 旧版 HMCL 未能加载当前 hmcl.json（Configuration 未加载） |
| 3.1.80 | unknown | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.1.79 | unknown | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.1.78 | unknown | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.1.77 | unknown | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.1.76 | unknown | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.1.75 | unknown | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.1.74 | unknown | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.1.73 | unknown | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.1.72 | unknown | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.1.71 | unknown | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.1.70 | unknown | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.1.65 | unknown | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.1.64 | unknown | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.1.63 | unknown | 2.1.6 | Knot 直启 | ❌ 崩溃 | — | JFoenix 与 JavaFX 17 不兼容（IllegalAccessError: arrowButton） |
| 3.1.62 | unknown | 2.1.6 | Knot 直启 | ❌ 启动失败 | — | HMCL 3.0/3.1 早期 ReflectionHelper 在 JDK 17+ 下 Unsafe NPE |
| 3.1.61 | unknown | 2.1.6 | Knot 直启 | ❌ 启动失败 | — | HMCL 3.0/3.1 早期 ReflectionHelper 在 JDK 17+ 下 Unsafe NPE |
| 3.1.60 | unknown | 2.1.6 | Knot 直启 | ❌ 启动失败 | — | HMCL 3.0/3.1 早期 ReflectionHelper 在 JDK 17+ 下 Unsafe NPE |
| 3.1.59 | unknown | 2.1.6 | Knot 直启 | ❌ 启动失败 | — | HMCL 3.0/3.1 早期 ReflectionHelper 在 JDK 17+ 下 Unsafe NPE |
| 3.1.58 | unknown | 2.1.6 | Knot 直启 | ❌ 启动失败 | — | HMCL 3.0/3.1 早期 ReflectionHelper 在 JDK 17+ 下 Unsafe NPE |
| 3.1.57 | unknown | 2.1.6 | Knot 直启 | ❌ 启动失败 | — | HMCL 3.0/3.1 早期 ReflectionHelper 在 JDK 17+ 下 Unsafe NPE |
| 3.1.56 | unknown | 2.1.6 | Knot 直启 | ❌ 启动失败 | — | HMCL 3.0/3.1 早期 ReflectionHelper 在 JDK 17+ 下 Unsafe NPE |
| 3.1.55 | unknown | 2.1.6 | Knot 直启 | ❌ 启动失败 | — | HMCL 3.0/3.1 早期 ReflectionHelper 在 JDK 17+ 下 Unsafe NPE |
| 3.0.54 | unknown | 2.1.6 | Knot 直启 | ❌ 启动失败 | — | HMCL 3.0/3.1 早期 ReflectionHelper 在 JDK 17+ 下 Unsafe NPE |
| 3.0.53 | unknown | 2.1.6 | Knot 直启 | ❌ 启动失败 | — | HMCL 3.0/3.1 早期 ReflectionHelper 在 JDK 17+ 下 Unsafe NPE |
| 3.0.52 | unknown | 2.1.6 | Knot 直启 | ❌ 启动失败 | — | HMCL 3.0/3.1 早期 ReflectionHelper 在 JDK 17+ 下 Unsafe NPE |
| 3.0.51 | unknown | 2.1.6 | Knot 直启 | ❌ 启动失败 | — | HMCL 3.0/3.1 早期 ReflectionHelper 在 JDK 17+ 下 Unsafe NPE |
| 3.0.50 | unknown | 2.1.6 | Knot 直启 | ❌ 启动失败 | — | HMCL 3.0/3.1 早期 ReflectionHelper 在 JDK 17+ 下 Unsafe NPE |
| 3.0.49 | unknown | 2.1.6 | Knot 直启 | ❌ 启动失败 | — | HMCL 3.0/3.1 早期 ReflectionHelper 在 JDK 17+ 下 Unsafe NPE |
| 3.0.48 | unknown | 2.1.6 | Knot 直启 | ❌ 启动失败 | — | 3.0 早期版本无 Launcher 类（启动脚本固定主类） |
| 3.0.47 | unknown | 2.1.6 | Knot 直启 | ❌ 启动失败 | — | 3.0 早期版本无 Launcher 类（启动脚本固定主类） |
| 3.0.46 | unknown | 2.1.6 | Knot 直启 | ❌ 启动失败 | — | 3.0 早期版本无 Launcher 类（启动脚本固定主类） |
| 3.0.45 | unknown | 2.1.6 | Knot 直启 | ❌ 启动失败 | — | 3.0 早期版本无 Launcher 类（启动脚本固定主类） |
| 3.0.44 | unknown | 2.1.6 | Knot 直启 | ❌ 启动失败 | — | 3.0 早期版本无 Launcher 类（启动脚本固定主类） |
| 3.0.42 | unknown | 2.1.6 | Knot 直启 | ❌ 启动失败 | — | 3.0 早期版本无 Launcher 类（启动脚本固定主类） |
| 3.0.41 | unknown | 2.1.6 | Knot 直启 | ❌ 启动失败 | — | 3.0 早期版本无 Launcher 类（启动脚本固定主类） |
| 2.7.9.55 | （未识别） | 2.1.6 | Knot 直启 | ❌ 未被 FLFHMCL 接管 | — | 未识别 HMCL（缺少 3.x 签名类/包名不同） |
| 2.5.3 | （未识别） | 2.1.6 | Knot 直启 | ❌ 未被 FLFHMCL 接管 | — | 未识别 HMCL（缺少 3.x 签名类/包名不同） |

## 4. flf-title 1.2.1 专项验证

要求覆盖的 4 个版本全部通过，日志证据如下（完整日志见 `testbed/logs/matrix-<版本>.log`）：

| HMCL 版本 | 实际窗口/标签文本 | `Done at` | 结论 |
|---|---|---|---|
| 3.14.1 | `Hello Minecraft! Launcher v3.14.1 - FLFHMCL已修改` | `Done at attempt 0.` | ✅ |
| 3.15.3 | `Hello Minecraft! Launcher v3.15.3 - FLFHMCL已修改` | `Done at attempt 0.` | ✅ |
| 3.16.4 | `Hello Minecraft! Launcher v3.16.4 - FLFHMCL已修改` | `Done at attempt 0.` | ✅ |
| 3.17.0.364 | `Hello Minecraft! Launcher 3.17.0.364 - FLFHMCL已修改` | `Done at attempt 0.` | ✅ |

原始日志片段（3.16.4）：

```text
Loading Done! (0 min, 3 s)
[13:47:27] [INFO ] [FabricLoader/FLF-Title] [0] label: Hello Minecraft! Launcher v3.16.4 - FLFHMCL已修改
[13:47:27] [INFO ] [FabricLoader/FLF-Title] Done at attempt 0.
```

3.17 的标题串没有 `v` 前缀（`Hello Minecraft! Launcher 3.17.0.364`），`flf-title` 仍能匹配并注入，说明它按 `Hello Minecraft! Launcher` 前缀工作，不依赖版本号格式。

- 在 3.4–3.17 的 **59 次通过运行中，59 次都出现了 `label:` 和 `Done at attempt 0`**，没有超时（`Timeout after 60s` 未出现）。
- 在 2.x / 3.0–3.3 的失败运行中，`flf-title` 的 `start.` 日志有时已出现（3.1–3.3），但 HMCL 在窗口稳定前崩溃，因此没有 `label:`；这是 HMCL 侧失败，不是 flf-title 的匹配问题。
- `flf-title` 只依赖 `fabricloader >= 0.16.0` 和 JavaFX，不依赖 HMCL 版本；与 3.16 的 `flf-api` 完全解耦（测试中通过 `disableModIds` 禁用了全部 API 模组，标题仍正常）。

## 5. FLFHMCL 历史版本（agent）验证

固定 HMCL 3.14.1 / 3.15.3 / 3.16.4，切换 `testbed/runtime/agents` 下的 4 个 agent：

| HMCL | FLFHMCL 2.1（legacy `-jar`） | 2.1.4（legacy `-jar`） | 2.1.5（legacy `-jar`） | 2.1.6（Knot 直启） |
|---|---|---|---|---|
| 3.14.1 | ✅ 启动 + 标题 | ✅ 启动 + 标题 | ✅ 启动 + 标题 | ✅ 启动 + 标题 |
| 3.15.3 | ✅ 启动 + 标题 | ✅ 启动 + 标题 | ✅ 启动 + 标题 | ✅ 启动 + 标题 |
| 3.16.4 | ✅ 启动 + 标题 | ✅ 启动 + 标题 | ✅ 启动 + 标题 | ✅ 启动 + 标题 |

- 12/12 通过，全部出现 `Loading Done!`、`FLF-Title ... label: ... - FLFHMCL已修改`、`Done at attempt 0.`。
- 2.1.6 由脚本使用 `-Dflf.knot.direct=true` + `KnotClient` 直启；2.1 / 2.1.4 / 2.1.5 自动回退 legacy `-jar`，agent 通过 `ClassFileTransformer` 拦截 `org/jackhuang/hmcl/Main` 后引导 Fabric，同样能加载 `flf-title`。
- 首轮在并行下载 jar 期间以 15 秒窗口观测，`3.16.4-a2.1.4`、`3.16.4-a2.1`、`3.15.3-a2.1.5` 因启动超过 15 秒被误判为失败；系统空闲后以 25 秒复测 12/12 全通过。**本表为 25 秒复测结果**，原始误报日志保留在 `testbed/logs/matrix-3.16.4-a2.1.4.log` 等文件中。

## 6. 失败根因

### 6.1 HMCL 2.x：GameProvider 根本不识别

- `2.5.3` 的入口是 `org.jackhuang.hellominecraft.launcher.Main`（旧包名），jar 中不存在 `org/jackhuang/hmcl/*`。
- `2.7.9.55` 的入口是 `org.jackhuang.hmcl.Main`，但只有 `Main.class`，没有 `Launcher.class` / `Metadata.class` / `ui/Controllers.class`。
- `HMCLGameProvider.isHMCLContainer` 只认上述 3 个 3.x 签名类，因此日志报：

```text
[ERROR] [FabricLoader/GameProvider] HMCLGameProvider: HMCL not found in classpath!
[ERROR] [FabricLoader] Uncaught exception in thread "main"
java.lang.RuntimeException: None of the game providers (Hello Minecraft! Launcher, Minecraft) were able to locate their game!
```

- 即使补上签名类，2.x 是 Swing UI，而 `flf-title` 是 JavaFX mod，2.x 也没有 Fabric/JavaFX 生命周期可挂接。**2.x 不在支持范围。**

### 6.2 HMCL 3.0.41–3.0.48：没有 `Launcher` 类，脚本固定主类

> 3.0.34–3.0.40 因下载失败未测；已测样本中 3.0.41–3.0.48 均属此类。

- 这些 jar 只有 `org.jackhuang.hmcl.Main`，没有 `org.jackhuang.hmcl.Launcher`。
- `run-testbed.ps1` 在 Knot 分支固定传 `--hmclMainClass org.jackhuang.hmcl.Launcher`，`HMCLGameProvider.launch()` 先 `loader.loadClass(Launcher)`，再回退 `Class.forName(Launcher)`，两者都失败：

```text
Caused by: java.lang.ClassNotFoundException: org.jackhuang.hmcl.Launcher
	at com.hibernet.flfhmcl.game.HMCLGameProvider.launch(HMCLGameProvider.java:354)
```

- 这属于**启动脚本/Provider 的主类假设**，不是 Mixin 失败；若改为读取 manifest 的 `Main-Class` 或回退到 `Main`，这些版本预计能进入 HMCL 自身初始化（但仍可能撞上 §6.3 的 JDK 问题，需另行实测）。

### 6.3 HMCL 3.0.49–3.0.54、3.1.55–3.1.62：ReflectionHelper / Unsafe 在 JDK 17+ 直接 NPE

```text
java.lang.ExceptionInInitializerError
	at org.jackhuang.hmcl.util.OperatingSystem.<clinit>(OperatingSystem.java:106)
	...
Caused by: java.lang.NullPointerException
	at sun.misc.Unsafe.objectFieldOffset(Unsafe.java:641)
	at org.jackhuang.hmcl.util.ReflectionHelper.<clinit>(ReflectionHelper.java:48)
```

- 在 JDK **17.0.4.1** 和 **25.0.3** 上都能复现（3.0.54、3.1.95 做过 17 对照），不是 JDK 25 特有。
- HMCL 3.0/3.1 早期代码依赖旧 JDK 的 `Unsafe` 行为；FLFHMCL agent 的字节码是 Java 17（major 61），无法在 JDK 8 上加载，因此**没有可同时满足两者的 JDK**。

### 6.4 HMCL 3.1.63–3.1.98：JFoenix / Configuration 未加载

- 3.1.63–3.1.80：崩在 JFoenix 的 `ComboBoxListViewSkin.getArrowButton`，`IllegalAccessError: Cannot access arrowButton`（与 §6.5 同源）。
- 3.1.81、3.1.83–3.1.98：崩在更早的配置初始化阶段：

```text
java.lang.IllegalStateException: Configuration hasn't been loaded
	at org.jackhuang.hmcl.setting.ConfigHolder.config(ConfigHolder.java:48)
	at org.jackhuang.hmcl.setting.Theme.foregroundFillBinding(Theme.java:133)
	at org.jackhuang.hmcl.ui.Decorator.<init>(Decorator.java:179)
```

- 已尝试恢复 3.16.4 的 `hmcl.json` 后再跑，仍复现；说明 3.1 的 ConfigHolder/Theme 与 JavaFX 17 的 CSS/属性初始化不兼容（HMCL 侧），不是配置文件单点问题。

### 6.5 HMCL 3.2 / 3.3：JFoenix 绑定 JavaFX 8 内部 API

- 主因（50 次）：

```text
java.lang.IllegalAccessError: Cannot access arrowButton, this should not happen.
	at com.jfoenix.adapters.skins.ComboBoxListViewSkin.getArrowButton(ComboBoxListViewSkin.java:38)
	at com.jfoenix.skins.JFXComboBoxListViewSkin.<init>(JFXComboBoxListViewSkin.java:100)
	at com.jfoenix.controls.JFXComboBox.createDefaultSkin(JFXComboBox.java:103)
```

- 次因（4 次，3.2.123–3.2.127）：

```text
java.lang.NullPointerException: Cannot invoke "javafx.scene.Node.getLayoutBounds()" because "this.textNode" is null
	at com.jfoenix.skins.JFXTextFieldSkin.updateTextPos(JFXTextFieldSkin.java:95)
```

- HMCL 3.2/3.3 自带的 JFoenix 版本按 JavaFX 8 的内部字段/行为编译，JavaFX 17 的模块与访问控制使其失败。要修只能在 testbed 侧换 JavaFX 8 运行时，但 agent 要求 JDK 17+，二者冲突。

### 6.6 环境缺口：缺 `javafx-fxml`

- 原 `testbed/libraries` 只有 JavaFX 的 base/graphics/controls 三个 jar；HMCL 3.1–3.4 的 `FXUtils.loadFXML` 需要 `javafx.fxml.FXMLLoader`。
- 未补 fxml 时，3.4.212 在 `MainPage` 初始化时崩溃（早于本次补测）：

```text
java.lang.NoClassDefFoundError: javafx/fxml/FXMLLoader
	at org.jackhuang.hmcl.ui.FXUtils.loadFXML(FXUtils.java:282)
	at org.jackhuang.hmcl.ui.construct.MessageDialogPane.<init>(MessageDialogPane.java:69)
```

- 补入 `testbed/libraries/javafx-fxml-17.0.13-win.jar` 后，3.4.202–3.4.212 全部通过；说明 **`mclhr` 的 JavaFX 解析需要把 `javafx-fxml` 纳入**（`JavaFxSupport.JAVAFX_JAR` 目前只匹配 base/graphics/controls）。

### 6.7 CrashReporterMixin 观测

- 通过区间的 59 次运行中 `CrashReporterMixin` 未触发（无崩溃），日志中不出现属正常。
- 3.1.63+ / 3.2 / 3.3 的 JavaFX 线程崩溃运行中均出现：

```text
[FLF] CrashReporterMixin invoked
FLFHMCL crash report saved to C:\Users\<user>\.hmcl\crash-report\flfhmcl-crash-<时间>.txt
```

- 说明 `CrashReporterMixin` 对 `org.jackhuang.hmcl.util.CrashReporter` 的注入在 3.1.63+ / 3.2 / 3.3 上同样有效；但它的接管会**吞掉原始崩溃窗口**，排查时需看 FLF 崩溃报告（路径已在上方日志）。

## 7. 结论与建议

### 7.1 兼容性结论

| HMCL 范围 | 启动 | flf-title | 说明 |
|---|---|---|---|
| 2.5 / 2.7 | ❌ | ❌ | GameProvider 不识别；Swing 架构 |
| 3.0.41–3.0.48 | ❌ | ❌ | 无 `Launcher` 类 + 脚本固定主类（3.0.34–3.0.40 未测） |
| 3.0.49–3.0.54 | ❌ | ❌ | `ReflectionHelper`/Unsafe NPE（JDK 17+） |
| 3.1.55–3.1.62 | ❌ | ❌ | 同上 |
| 3.1.63–3.1.98 | ❌ | ❌ | JFoenix / Configuration 未加载 |
| 3.2.99–3.3.163 | ❌ | ❌ | JFoenix 与 JavaFX 17 不兼容 |
| **3.4.202–3.17.0.364** | ✅ | ✅ | 59/59 通过；含 3.4–3.16 全补丁、3.14.0/3.15.0 夜间构建、3.17.0.364 |

> 3.4–3.17 的通过依赖：JDK 17+、JavaFX 17（含 `javafx-fxml`）、Fabric Loader 0.19.3，以及 `-Channel dev` 对 3.16 API 模组的禁用。若直接用 3.16 编译的 API 模组跑 3.4–3.15，预计会因 API 差异失败（本矩阵已隔离）。

### 7.2 建议（按优先级）

1. **`run-testbed.ps1` / `HMCLGameProvider` 不要硬编码 `org.jackhuang.hmcl.Launcher`**：优先读 manifest 的 `Main-Class`，找不到再回退 `Main`。这样 3.0.41–3.0.48 预计能进入 HMCL 自身初始化，且不影响 3.4+（3.0.34–3.0.40 未测）。
2. **`mclhr` 的 JavaFX 坐标补 `javafx-fxml`**（以及需要 FXML/WebView 时的 `javafx-web`/`javafx-media`），否则 3.1–3.4 会在 FXML 处崩溃；这是本次测试暴露的最大环境缺口。
3. **`HMCLVersionDetector` 增加 `org.jackhuang.hmcl.Metadata.VERSION` 回退**：3.1.81 及更早的 jar 没有 `pom.properties` / `Implementation-Version`，当前会得到 `hmcl@unknown`（不影响启动，但影响日志与 mod 依赖判断）。
4. **文档标注最低支持版本为 3.4.202**，并在 `docs/API.md` 的兼容性表中更新 3.15.x 的结论（原文档写“3.15.x ❌ 不支持”，本次实测 3.15.1–3.15.3 全部通过）。
5. **不建议为 3.0–3.3 做兼容**：其根因是 HMCL 自身与 JavaFX 17/JDK 17 不兼容，修复成本高于收益；若确需支持，需另起 JavaFX 8 + JDK 8 的测试通道，而 FLFHMCL agent 目前是 Java 17 字节码，无法在该通道运行。
6. `flf-title` 无需改动；其对 3.17 无 `v` 前缀标题的匹配已验证。

## 8. 复现与产物

### 8.1 单版本复现

```powershell
# 3.16.4（全量 mod）
pwsh -NoProfile -File scripts/run-testbed.ps1 -HmclJar HMCL-3.16.4.jar -Channel stable

# 其他版本（禁用 3.16 API 模组，保留 flf-title）
pwsh -NoProfile -File scripts/run-testbed.ps1 -HmclJar HMCL-3.14.1.jar -Channel dev
```

批量与观测脚本（testbed 产物，未改 `scripts/run-testbed.ps1`）：

- `testbed/matrix/run-one.ps1`：启动、等待、按 PID 清理、解析日志、写 `results/<版本>.json`
- `testbed/matrix/run-batch.ps1`：按计划批量执行
- `testbed/matrix/fetch.ps1` / `parallel-fetch.ps1` / `bulk-fetch.ps1`：下载 HMCL jar
- `testbed/matrix/validate-jars.ps1`：zip 完整性校验（剔除 0 字节/半包）
- `testbed/matrix/analyze.ps1` / `gen-report.ps1`：汇总分类与生成表格
- `testbed/matrix/final-results.json` / `.csv`：150 行的结构化结果
- `testbed/matrix/matrix-table.md`：本报告 §3 的表格源文件

### 8.2 日志与崩溃报告

- 每个版本：`testbed/logs/matrix-<版本>.log`、`testbed/logs/matrix-<版本>.err.log`
- 历史 agent：`testbed/logs/matrix-<版本>-a<agent>.log`
- FLF 崩溃报告：`%APPDATA%\.hmcl\crash-report\flfhmcl-crash-*.txt`（3.1.63+ / 3.2 / 3.3 的 JavaFX 崩溃时生成；3.0/3.1 早期启动期异常不经过 CrashReporter）
- HMCL 配置备份：`testbed/matrix/backup-hmcl/`

### 8.3 测试产物变更说明

本次只新增/修改了测试报告与 testbed 产物，未改动 `agent/`、`mods/`、`HMCL/`、`scripts/` 等业务源码：

- 新增 `docs/TEST-MATRIX.md`（本文件）
- 新增 `testbed/matrix/*`（脚本、计划、结果、表格、备份）
- 新增 `testbed/runtime/hmcl/HMCL-*.jar`（下载的测试版本）
- 新增 `testbed/libraries/javafx-fxml-17.0.13-win.jar`（testbed 依赖补充）
- 新增 `testbed/logs/matrix-*.log`（运行日志）
