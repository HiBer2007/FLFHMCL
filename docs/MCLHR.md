# mclhr 集成

> mclhr = **m**ulti**v**er **c**lass **l**oader **h**andle **r**untime
> 仓库：<https://github.com/HiBer2007/mclhr>

## 为什么

之前 JavaFX 的加载方式是 Agent 里写死扫描 `%APPDATA%\.hmcl\dependencies\*\openjfx\javafx-*.jar`，
库位置固定、无法共享、也不适合启动器的实例隔离模型。

mclhr 把「库坐标 → 文件路径」的解析独立出来：

- 共享库仓：`.flfhmcl/libraries/`（扁平命名 `group_artifact_version[-classifier].jar`）；
- 多 store：实例私有 → 组 → 全局；
- 清单：`mclhr.json` 带 SHA-1；
- JavaFX 模块：优先共享库仓，旧 HMCL 缓存作为迁移期回退。

## Agent 行为

`FLFAgent.premain` 的 JavaFX 注册改为：

1. 通过 `MclhrBridge` 定位 `mclhr.jar`（依次）：
   - `-Dflf.mclhr.jar=<path>`
   - `<gameDir>/mclhr/mclhr.jar`
   - `<gameDir>/.flfhmcl/mclhr/mclhr.jar`
   - `<gameDir>/mclhr.jar`
   - `%APPDATA%/.hmcl/mclhr/mclhr.jar`
2. 用独立 `URLClassLoader`（parent = platform）加载 mclhr，调用
   `MclhrRuntime.resolveJavaFx(hmclHome, store)`；
3. 把返回的 jar 追加到系统 classpath；
4. mclhr 不存在/解析失败时，回退到旧的 HMCL 缓存扫描。

库仓位置：`-Dflf.libraries.dir=<path>`，否则依次尝试
`<gameDir>/.flfhmcl/libraries`、`<gameDir>/libraries`。

## 启动器职责

FLFHMCLauncher 首次运行/安装实例时：

1. 下载或随包释放 `mclhr.jar` 到 `.flfhmcl/mclhr/mclhr.jar`；
2. 把 JavaFX / Fabric / 依赖库统一放进 `.flfhmcl/libraries/`；
3. 生成 `mclhr.json`（库坐标 + SHA-1）；
4. 启动 JVM 时传 `-Dflf.libraries.dir=.flfhmcl/libraries`。

## CLI（调试用）

```bash
java -jar mclhr.jar javafx --store .flfhmcl/libraries --hmcl-home %APPDATA%\.hmcl
java -jar mclhr.jar resolve --manifest mclhr.json --store .flfhmcl/libraries
```

## 实测

```
[FLF:MclhrBridge] mclhr resolved 3 JavaFX jars (store=K:\FLFHMCL\testbed\.\libraries).
[FLF:FLFAgent] Registered 3 JavaFX jars via mclhr.
[FLFApi] UI 就绪
[EarlyLoader] 窗口已关闭（1539 ms）
error: none
```
