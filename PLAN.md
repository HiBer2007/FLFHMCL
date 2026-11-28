# FLFHMCL 平台设计（PLAN）

> 状态：生效  
> 适用：FLFHMCL Agent、FLF API、FLFHMCLauncher、mclhr 的集成部分  
> 本文是目录语义与元数据登记的最终依据；旧文档中与此冲突的 `--gameDir` 说法作废。

## 1. Fabric 是通用模组加载器

Fabric Loader 本身不依赖 Minecraft。它提供的是：

- 一个可插拔的 `GameProvider`，把任意 Java 程序封装成“游戏”；
- 一套 Mixin / 类加载 / 入口点机制；
- 一个可由宿主决定工作目录、classpath、mod 列表的启动模型。

因此“GameDir”“mods”“game”这些词必须按**被托管的 Java 程序**重新解释，而不是按 Minecraft 解释。

## 2. HMCL 是被托管的“游戏”

FLFHMCL 的启动链：

```text
Java
 └─ FLFHMCL Agent (-javaagent)
     └─ Fabric Loader / Knot
         └─ HMCLGameProvider
             └─ HMCL
```

`HMCLGameProvider` 把 HMCL 注册为 Fabric 的内置“游戏”，于是：

- HMCL 运行在 KnotClassLoader 下；
- FLF/第三方 Fabric mod 可以用 Mixin 修改 HMCL；
- HMCL 的工作目录就是 Fabric 的 `GameDir`。

## 3. GameDir 的重新解释

**Fabric GameDir = 被托管程序 HMCL 的工作目录。**

因此 HMCL 实例的 Fabric 启动参数必须是：

```text
--gameDir <实例>/.hmcl
```

不能用 `.minecraft`，也不能用 `.flfhmcl`，更不能再造一个 `hmcl-runtime`。

`.hmcl` 是 HMCL 这个“游戏”的工作目录，包含：

- HMCL 账户、设置、实例列表；
- HMCL 的日志与状态；
- HMCL 侧运行时文件；
- Fabric 在 HMCL 工作目录下扫描的 `mods/` 位置。

`.minecraft` 是 **HMCL 要启动的 Minecraft 实例目录**，不是 HMCL 自己的工作目录。它必须通过单独的系统属性传给 Agent：

```text
-Dflfhmcl.gameDir=<实例>/.minecraft
```

`.flfhmcl` 是 FLFHMCL 的私有运行时目录，存放 Agent、库、profile、HMCL 自身 mod 等：

```text
-Dflf.home=<实例>/.flfhmcl
-Dflf.modsDir=<实例>/.flfhmcl/mods/<uuid>
```

### 目录契约

| 目录 | 语义 | 谁使用 |
|---|---|---|
| `<实例>/.hmcl` | HMCL 工作目录 / Fabric GameDir | Fabric、HMCL |
| `<实例>/.minecraft` | Minecraft 游戏实例目录 | Agent、HMCL 在启动游戏时使用 |
| `<实例>/.flfhmcl` | FLFHMCL 私有运行时 | Agent、mclhr、启动器 |

禁止把这三个目录互换。

## 4. FLF API 的定位

FLF API 是 **HMCL 的 Fabric API 式扩展层**：

- Fabric API 服务 Minecraft；
- FLF API 服务 HMCL；
- 事件、注册表、UI、账户、下载、启动、整合包模块都属于 HMCL 运行时。

FLF API 版本号遵循：

```text
FLFAPI主.FLFAPI次.FLFHMCL大.HMCL次级
```

这是 FLF API 的专用规则，不适用于 NSum Bridge、FLFHMCLauncher 等普通项目。

## 5. mclhr 的定位

mclhr 是一个 Java 库 / Agent，负责：

- 库解析；
- 启动计划组装；
- 加载器驱动运行时；
- 为 HMCL 与 Minecraft 启动复用库和程序。

mclhr 不是面向普通用户的启动器，文档只保留架构、功能、API、ABI、库引入方式、实例。

## 6. 元数据（Metadata）

### 6.1 元数据是干什么的

`HiBer2007/metadata` 是 **发布元数据站点**，不是更新程序本身。它提供：

- 项目当前最新版本；
- 每个版本的下载地址、发布页、SHA-256；
- FLFHMCL / FLF API / Title 的依赖和版本约束；
- 启动器安装实例时选择 Agent、FLF API、HMCL 组件；
- NSum / NSum Bridge / MCDR 等组件的版本对应关系。

运行时通过：

```text
GET https://metadata.hibernet.top/api/metadata?type=<type>
```

取得 JSON。`lib/metadata-mapping.ts` 负责 `type` 到 JSON 文件的映射。

### 6.2 已登记类型

| type | 文件 | 用途 |
|---|---|---|
| `flfhmcl` | `FLFHMCL.json` | FLFHMCL Agent |
| `flfhmlauncher` | `FLFHMCLauncher.json` | FLFHMCLauncher |
| `flfapi` | `flfapi.json` | FLF API 模块 |
| `flftitle` | `flftitle.json` | Title 组件 |
| `nsum-bridge` | `nsum-bridge.json` | NSum Bridge |
| `nsum-bridge-mcdr` | `nsum-bridge-mcdr.json` | MCDR Bridge |
| `NSUM` | `NSUM.json` | NSum Runtime |

### 6.3 版本规则

- FLF API 及其模块：四段版本，保持原规则。
- FLFHMCL Agent、FLFHMCLauncher、NSum Bridge：三段普通版本。
- NSum Bridge 不得使用 `0.4.5.17` 这类四段号；当前为 `0.4.6`。
- 元数据 `Latest`、`List[].version`、下载文件名、Release tag 必须一致。
- 每个版本必须提供 `sha_256`，发布资产必须上传到 Metadata Release。
- 历史版本可以保留旧资产文件名，但 `version` 字段必须是规范版本。

### 6.4 登记流程

1. 构建产物并计算 SHA-256。
2. 在 `HiBer2007/metadata` 创建 Release，上传资产。
3. 更新对应 JSON 的 `Latest` 和 `List`。
4. 新类型同时更新 `lib/metadata-mapping.ts` 与 `metadata/service_list.json`。
5. 运行 `npm run build`，确认 JSON 和 Next.js 构建通过。
6. 提交并推送 `metadata` 仓库。

## 7. 文档多版本

文档库必须区分：

- **当前版本**：主分支/文档分支上的页面；
- **历史版本**：旧版本页面，按版本号归档，不得覆盖当前语义；
- **版本选择**：通过 `versions.json` 提供版本列表和归档地址。

旧版文档中的错误语义（尤其是把 `--gameDir` 当 `.minecraft`）必须：

1. 在当前文档中彻底修正；
2. 在历史版本中标记为过时；
3. 不把错误语义复制到新版本。

## 8. 非目标

- 不把 HMCL 当成 Minecraft 实例；
- 不用 `.minecraft` 作为 HMCL 的 Fabric GameDir；
- 不为 NSum Bridge 使用 FLF API 的四段版本；
- 不把业务模组（NSum/SSO 等）写进 FLFHMCL 文档。
