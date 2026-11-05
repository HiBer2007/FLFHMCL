# mclhr 集成

> mclhr = **m**ulti**v**er **c**lass **l**oader **h**andle **r**untime
> 仓库：<https://github.com/HiBer2007/mclhr>

mclhr 是 FLFHMCL / FLFHMCLauncher **底层的库解析技术手段**，不是产品核心：
它把「库坐标 → 文件路径」独立出来，让 Agent 和启动器可以共享库、按需加载 JavaFX / Fabric 依赖。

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
    implementation("com.hibernet:mclhr:0.2.0")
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

## 实测

```
[FLF:MclhrBridge] mclhr resolved 3 JavaFX jars (store=K:\FLFHMCL\testbed\.\libraries).
[FLF:FLFAgent] Registered 3 JavaFX jars via mclhr.
[FLFApi] UI 就绪
[EarlyLoader] 窗口已关闭（1572 ms）
error: none
```
