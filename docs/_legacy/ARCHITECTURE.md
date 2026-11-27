# 架构说明

## 一句话

FLFHMCL 是 **HMCL 的 Fabric 运行时**：用 Java Agent 在 JVM 启动阶段把 Fabric Loader 挂到 HMCL 上，
让 HMCL 成为 Fabric `GameProvider`，从而加载 Fabric mod、用 Mixin 介入 HMCL，并通过 FLF API 获得扩展接口。

> 目的始终是“给 HMCL 一个 Fabric 运行时”。跨版本兼容是长期维护手段，不是产品目标。
> HMCL 原生没有任何扩展接口；FLF API 提供的是新增的抽象层，不是调用 HMCL 已有的扩展点。

## 启动链路

```
java -javaagent:FLFHMCL.jar -jar HMCL.jar
   │
   ├─ FLFAgent.premain()
   │    1. 扫描 <agent jar 同级>/libraries/*.jar → appendToSystemClassLoaderSearch
   │    2. 注册 HMCL 缓存里的 javafx-*.jar
   │    3. 设置 fabric.side=client、flfhmcl.* 系统属性
   │    4. 注册 ClassFileTransformer
   │
   ├─ JVM 加载 org.jackhuang.hmcl.Main
   │    5. 拦截到目标类 → 反射调用 KnotClient.main(["--gameDir", ..., "--hmclMainClass", ...])
   │    6. Fabric Loader 启动：
   │         - ServiceLoader 发现 HMCLGameProvider
   │         - locateGame() 定位 HMCL jar
   │         - 初始化 Mixin、扫描 mods/、执行 ModInitializer
   │    7. HMCLGameProvider.launch() 在 KnotClassLoader 下启动 HMCL
   │
   └─ 原 Main.main() 被 ASM 改写为空方法，避免二次启动
```

## 关键类

| 类 | 位置 | 职责 |
|----|------|------|
| `FLFAgent` | `agent/.../agent/` | premain 入口、libraries 注册、入口类拦截、错误对话框 |
| `HMCLGameProvider` | `agent/.../game/` | Fabric `GameProvider` 实现：定位 HMCL、注册内置 mod、启动 |
| `HMCLVersionDetector` | `agent/.../game/` | 读取 HMCL 版本并标准化为语义版本 |
| `HMCLGameTransformer` | `agent/.../game/` | 空 `GameTransformer`（保留扩展点） |
| `Log4jLogHandler` | `agent/.../log/` | Fabric Log → Log4j 2 桥接 |
| `FLFLogger` / `PlatformUtils` | `agent/.../util/` | agent 阶段日志与平台检测 |

## Fabric mod 与 HMCL 的关系

- HMCL 被注册成内置 mod `hmcl`（版本经 `HMCLVersionDetector` 标准化），其它 mod 可用 `depends` 声明版本要求；
- FLFHMCL 自身通过 `fabric.addMods` 作为普通 mod 加载，版本来自 `fabric.mod.json`，不再注册为内置 mod；
- 各 mod 的 `fabric.mod.json` 使用标准 Fabric 元数据，加载顺序与冲突处理交给 Fabric Loader；
- FLF API 是 **新增的抽象层**：HMCL 没有原生扩展接口，FLF API 不会“调用 HMCL 已有扩展点”，而是提供事件、注册表和接口，隔离 HMCL 内部类。

模块编译时使用 `testbed/libraries/` 中的 jar 作为 `compileOnly` 依赖：
`fabric-loader`、`sponge-mixin`、`javafx-*`、以及对应版本的 `HMCL-*.jar`。
运行时这些 jar 由 agent 注入或由 HMCL 自带，因此 mod jar 保持「瘦包」，不打包任何依赖。

## 组合构建结构

```
根 build.gradle.kts (rootProject = flfhmcl-workspace)
├─ includeBuild("agent")            → 独立于 mods，产出 -javaagent
├─ includeBuild("mods/flf-ui-api")  → 其它 mod 的编译依赖
├─ includeBuild("mods/flf-test")    → 自身 settings 里再 includeBuild(../flf-ui-api)
│                                     并通过 dependencySubstitution 把
│                                     com.hibernet.flfhmcl:flf-ui-api 解析为工程输出
└─ includeBuild("mods/...")         → 其余 mod
```

`flf-test` 对 `flf-ui-api` 的依赖用 **模块坐标 + 依赖替换** 表达，因此：
- 在组合构建里自动使用最新的 `flf-ui-api` 工程输出（不会用到旧的 jar）；
- 单独构建 `mods/flf-test` 时也能通过其自身 settings 的替换规则解析。

## 测试环境布局

```
testbed/
├─ FLFHMCL-<ver>.jar     agent（installAgent 同步）
├─ HMCL-3.15.2.jar       HMCL 各版本
├─ HMCL-3.15.3.jar
├─ HMCL-3.16.SNAPSHOT.jar
├─ libraries/            运行时依赖，同时是编译期依赖目录
├─ mods/                 Fabric mod（installMods 同步）
├─ .minecraft/           游戏数据（不进版本控制）
└─ .hmcl/                HMCL 全局配置（不进版本控制）
```
