# mclhr 集成

> mclhr = **m**ulti**v**er **c**lass **l**oader **h**andle **r**untime
> 仓库：<https://github.com/HiBer2007/mclhr>

mclhr 是 FLFHMCL / FLFHMCLauncher **底层的库解析技术手段**，不是产品核心：
它把「库坐标 → 文件路径」独立出来，让 Agent 和启动器可以共享库、按需加载 JavaFX / Fabric 依赖。

> 2.0 起 mclhr 还提供 **Minecraft 兼容层**（版本 JSON / 安装器 args 文件 / 启动计划 / 模组扫描）
> 与 **Java Agent**（premain 应用 classpath、系统属性、JPMS opens）。完整的可行性结论、
> 四代启动契约与无头验证矩阵见 [MCLHR-MINECRAFT.md](MCLHR-MINECRAFT.md)。

## 为什么

之前 JavaFX 的加载方式是 Agent 里写死扫描 `%APPDATA%\.hmcl\dependencies\*\openjfx\javafx-*.jar`，
库位置固定、无法共享、也不适合启动器的实例隔离模型。

mclhr 把「库坐标 → 文件路径」的解析独立出来：

- 通用库解析：`group:artifact:version[:classifier]` → jar；
- 共享库仓：`.flfhmcl/libraries/`（扁平命名 `group_artifact_version[-classifier].jar`）；
- 多 store：实例私有 → 组 → 全局；
- 清单：`mclhr.json`（modules / libraries，支持 SHA-1、optional）；
- JavaFX 扩展：优先共享库仓，旧 HMCL 缓存作为迁移期回退。

## FLFHMCL 如何依赖 mclhr

mclhr 是**独立仓库**，以 git submodule 形式放在 `third_party/mclhr`，并用 Gradle
组合构建接入：

```kotlin
// agent/settings.gradle.kts
includeBuild("../third_party/mclhr")
```

```kotlin
// agent/build.gradle.kts
dependencies {
    implementation("com.hibernet:mclhr:2.2.0")
}
```

Agent 是 `-javaagent` 启动的，不能依赖外部 classpath，因此 `jar` 任务会把 mclhr
的类一起打进 `FLFHMCL-*.jar`：

```kotlin
tasks.jar {
    from({ configurations.runtimeClasspath.get()
        .filter { it.name.startsWith("mclhr-") }
        .map { zipTree(it) } })
}
```

## Agent 行为

`FLFAgent.premain` 的 JavaFX 注册：

1. `MclhrBridge` 直接调用 `JavaFxSupport.resolve(store, hmclHome)`；
2. 把返回的 jar 追加到系统 classpath；
3. 解析失败时回退到旧的 HMCL 缓存扫描。

库仓位置：`-Dflf.libraries.dir=<path>`，否则依次尝试
`<gameDir>/.flfhmcl/libraries`、`<gameDir>/libraries`。

## 启动器职责

FLFHMCLauncher 首次运行/安装实例时：

1. 把 JavaFX / Fabric / 依赖库统一放进 `.flfhmcl/libraries/`；
2. 生成 `mclhr.json`（库坐标 + SHA-1）；
3. 启动 JVM 时传 `-Dflf.libraries.dir=.flfhmcl/libraries`。

> mclhr 由 Agent 自带，启动器不再需要单独释放 `mclhr.jar`。

## CLI（调试用）

```bash
java -jar mclhr.jar javafx --store .flfhmcl/libraries --hmcl-home %APPDATA%\.hmcl
java -jar mclhr.jar resolve --manifest mclhr.json --store .flfhmcl/libraries
java -jar mclhr.jar resolve --library org.example:engine:1.0 --store .flfhmcl/libraries
```

## Minecraft 兼容层（2.0）

包 `com.hibernet.mclhr.ext.minecraft`，无 Minecraft 依赖：

| 命令 | 说明 |
|------|------|
| `mc info --instance <dir>` | 版本、加载器族、主类、库数量 |
| `mc plan --instance <dir> --side client\|server` | 生成启动计划（`--print command\|argfile\|bat\|desc\|json\|agent`） |
| `mc run --instance <dir> --side server` | 真正执行计划；命中 `--stop-on` 后发 `stop`（无头验证） |
| `mc check --instance <dir>` | 制品完整性预检（缺失 / 重复 / 损坏 / 声明类），默认随 plan/run 执行 |
| `mc mods sync --instance <dir> --mod-dir <dir>` | 把外部 mod 目录物化到 `mods/`（link/copy/symlink） |
| `mc drivers --drivers <dir>` | 列出已加载的加载器驱动 |
| `mc mods --instance <dir>` | 扫描 `mods/`：fabric.mod.json / mods.toml / JarJar / JiJ |
| `mc doctor --instance <dir>` | 信雅互联（Connector）与 FFAPI 的诊断 |

对应能力：

- **库仓**：`MavenStore` 读取 Minecraft `libraries/`，可与扁平共享仓混排；
- **版本 JSON**：`rules`、`natives`、`downloads.artifact.path`、`arguments`、`inheritsFrom`；
- **安装器 args**：`win_args.txt` / `unix_args.txt` 的 `-p`、`-DlegacyClassPath`、`-DignoreList`，
  相对路径全部绝对化；
- **模组**：只读扫描，不把模组或嵌套 jar 塞进 classpath（JarJar / JiJ 由加载器自己处理）；
- **agent**：`-javaagent:mclhr.jar=plan.json` 在 premain 应用 classpath / 属性 / opens。

### 加载器驱动（2.0 / 2.1 / 2.2）

```
mclhr-ld-spi            驱动契约 + 类型化操作总线 + DTO + 日志（独立版本）
mclhr-driver-fabric     Knot / intermediary / fabric.addMods
mclhr-driver-forge      libraryDirectory（Forge 无额外 mod 目录属性）
mclhr-driver-neoforge   libraryDirectory / fml.modFolders
mclhr (core)            总线实现、隔离加载、完整性检查、内嵌驱动、内置 fallback
```

- 两相总线：`ComposeLaunch`（启动器进程产命令行）与 `ApplyJvm`（premain 改 JVM）；
- 驱动只能「贡献 + 抛错」，不能替换流程；
- 每个驱动独立 ClassLoader（child-first），父加载器只暴露 `com.hibernet.mclhr.ld.*`；
- 驱动默认：`--drivers` → `<instance>/.mclhr/drivers` → **core 内嵌驱动**；
  `--no-drivers` 才走内置 fallback；
- 额外 mod 目录：`--mod-dir <dir>`。Fabric → `fabric.addMods`（目录）；
  NeoForge → `fml.modFolders`（驱动展开为 jar）；Forge 无等价属性 →
  用 `mc mods sync --materialize` 物化进 `mods/`；
- agent 相位：`-Dmclhr.drivers=<dirs>`；未指定时 agent 也用内嵌驱动；
- 驱动校验：`mc drivers --write-hashes <file>` / `--verify <file>`（SHA-256）。

日志：`MclhrLog` 统一出口，宿主可 `setSink` 桥接 log4j；无 SLF4J 时退化 stderr；
`-Dmclhr.log.level=DEBUG` 打开明细（扫描逐 jar、驱动挂载、预检进度）。

无头验证：

```powershell
pwsh -NoProfile -File scripts\verify-mclhr-minecraft.ps1
```

覆盖 Forge 1.20.1（args 文件 + JarJar）、信雅互联（Connector + FFAPI + Fabric JiJ，含 agent 模式）、
Fabric 26.3（内置 / agent-only / 驱动 / 外部 mod 目录）、NeoForge 26.3（含外部 mod 目录）、Forge 26.3（shim）、Forge 1.20.1（agent + 驱动 / 物化 / 内置 fallback）。详见
[MCLHR-MINECRAFT.md](MCLHR-MINECRAFT.md)。

## 实测

```
[FLF:MclhrBridge] mclhr resolved 3 JavaFX jars (store=K:\FLFHMCL\testbed\.\libraries).
[FLF:FLFAgent] Registered 3 JavaFX jars via mclhr.
[FLFApi] UI 就绪
[EarlyLoader] 窗口已关闭（1572 ms）
error: none
```
