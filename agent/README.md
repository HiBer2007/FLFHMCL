# FLFHMCL Agent — Fabric Loader for Hello Minecraft! Launcher

将 Fabric Loader 挂载到 HMCL 自身，为 HMCL 提供 Fabric 运行时，使 Fabric mod 可以加载并通过 Mixin 介入 HMCL。
这是 FLFHMCL 的目的；跨版本兼容只是维护手段。

**开源协议：LGPL-2.1-only**

> 本目录只是工作区中的 **Agent 模块**。完整工作区（含依赖它的 Fabric mod、上游 HMCL 克隆、测试环境）
> 见上级目录 [`../README.md`](../README.md)。

## 功能特性

### 核心功能
- **Fabric Loader 桥接** — 将 HMCL 封装为 Fabric `GameProvider`，运行在 KnotClassLoader 下
- **Mixin 支持** — 任何 Fabric mod 均可通过 `@Mixin` 注入 HMCL 的 Java 类
- **Mod 发现** — 自动扫描 `mods/` 目录加载 Fabric mod
- **Java Agent 引导** — 通过 `-javaagent:FLFHMCL.jar` 在 premain 阶段启动 Fabric Loader，无需修改 HMCL 自身

### 日志系统
- **Log4j 集成** — 将 Fabric Loader 的日志输出路由到 Log4j 2
- **SLF4J 桥接** — `log4j-slf4j2-impl` 使所有 SLF4J 调用也路由到 Log4j
- **可配置** — 通过 `log4j2.xml` 自定义日志级别和输出格式
- **调试模式** — `-Dflfhmcl.debug=true` 启用 DEBUG 级日志

### 模组兼容性
- **HMCL 版本注册** — 将 HMCL 注册为 Fabric 内置模组 (`hmcl`)，其他 mod 可通过 `depends` 声明版本依赖
- **FLFHMCL 自身模组** — 通过 `fabric.addMods` 作为普通 mod 加载，版本来自 `fabric.mod.json`
- **版本号标准化** — 自动将非语义版本（如 `3.16.SNAPSHOT`）标准化为语义版本（如 `3.16.0`）
- **HMCL 版本号系统属性** — `flfhmcl.hmclVersion` 供运行时检查

### 错误处理
- **原生错误对话框** — 模组兼容性错误或引导失败时，使用 Swing 显示错误详情窗口，不依赖 JavaFX
- **详细错误信息** — 显示完整异常栈

### 游戏启动
- **KnotClassLoader 托管** — HMCL 运行在 Fabric 的类加载器下
- **自动代理注入** — `lwjgl-unsafe-agent` 自动注入以解决 LWJGL 内存问题
- **JavaFX 自动发现** — 自动从 HMCL 依赖缓存加载 JavaFX

## 构建

在工作区根目录：

```powershell
.\gradlew.bat buildAgent        # 只构建 agent
.\gradlew.bat installAgent      # 构建并复制到 testbed/
```

或在模块目录单独构建：

```powershell
.\gradlew.bat -p agent build
```

输出：`agent/build/libs/FLFHMCL-<version>.jar`。

编译依赖取自 `../testbed/libraries/`（与运行时一致的固定依赖集），不联网。

## 运行

```powershell
# 工作区根目录
powershell -ExecutionPolicy Bypass -File .\scripts\run-testbed.ps1
```

等价于在 `testbed/` 下执行：

```bat
java -javaagent:FLFHMCL-0.3.0-alpha.jar -jar HMCL-3.16.SNAPSHOT.jar
```

调试模式：

```bat
java -Dflfhmcl.debug=true -javaagent:FLFHMCL-0.3.0-alpha.jar -jar HMCL-3.16.SNAPSHOT.jar
```

## 运行目录结构

```
testbed/
├── FLFHMCL-0.3.0-alpha.jar    # FLFHMCL Agent
├── HMCL-3.16.SNAPSHOT.jar      # HMCL Launcher（3.15.2 / 3.15.3 亦可）
├── libraries/                   # 运行时依赖
│   ├── fabric-loader-0.19.3.jar
│   ├── sponge-mixin-*.jar
│   ├── log4j-api-2.24.3.jar
│   ├── log4j-core-2.24.3.jar
│   ├── log4j-slf4j2-impl-2.24.3.jar
│   └── ...
└── mods/                        # Fabric mods
    ├── flf-title-1.2.0.jar
    ├── flf-ui-api-2.2.0.jar
    ├── flf-hibernet-sso-1.0.0.jar
    └── ...
```

## 项目结构

```
agent/
├── build.gradle.kts                  # Gradle 构建配置
├── settings.gradle.kts               # 导入工作区版本目录
├── README.md                         # 本文件
└── src/main/
    ├── java/com/hibernet/flfhmcl/
    │   ├── agent/
    │   │   └── FLFAgent.java         # Java Agent 入口（premain + ClassFileTransformer）
    │   ├── game/
    │   │   ├── HMCLGameProvider.java  # GameProvider 实现（定位 HMCL、注册内置模组）
    │   │   ├── HMCLGameTransformer.java  # 空 GameTransformer
    │   │   └── HMCLVersionDetector.java # HMCL 版本检测
    │   ├── log/
    │   │   └── Log4jLogHandler.java   # Fabric Log → Log4j 桥接
    │   └── util/
    │       ├── FLFLogger.java         # 传统日志工具（Agent 阶段使用）
    │       └── PlatformUtils.java     # 平台检测
    └── resources/
        ├── log4j2.xml                 # Log4j 配置
        └── META-INF/services/
            └── net.fabricmc.loader.impl.game.GameProvider  # ServiceLoader 注册
```

Fabric mod 现已拆分为独立模块，位于工作区 `mods/` 目录。

## 工作原理

### 启动流程
1. JVM 调用 `FLFAgent.premain()`（`-javaagent:` 参数触发）
2. Agent 将 `libraries/` 下所有 jar 加载到系统类加载器
3. Agent 注册 `ClassFileTransformer` 拦截 HMCL 入口类
4. 当 HMCL 入口类被加载时，Agent 通过反射启动 `KnotClient.main()`
5. Fabric Loader 加载 `HMCLGameProvider`（通过 `ServiceLoader` 发现）
6. `HMCLGameProvider.locateGame()` 在 classpath 中定位 HMCL jar
7. Fabric Loader 初始化 Mixin、加载 mod、调用 `preLaunch` 入口点
8. `HMCLGameProvider.launch()` 通过 KnotClassLoader 启动 HMCL

## 为 HMCL 编写 Fabric Mod

FLFHMCL 启动后，Fabric mod 放在 `mods/` 目录下即可被加载。参考工作区内的模块：

- [`../mods/flf-ui-api/`](../mods/flf-ui-api/) — 侧栏 UI 注册 API
- [`../mods/flf-title/`](../mods/flf-title/) — 标题栏修改
- [`../mods/flf-test/`](../mods/flf-test/) — 功能自测
- [`../mods/flf-hibernet-sso/`](../mods/flf-hibernet-sso/) — SSO 认证
- [`../mods/flf-sso-bridge/`](../mods/flf-sso-bridge/) — SSO 信息传入游戏
- [`../mods/flf-modern-syn/`](../mods/flf-modern-syn/) — ModernSyn 实例同步

示例：

```java
// 用 Mixin 注入 HMCL 的 UI 类
@Mixin(org.jackhuang.hmcl.ui.main.RootPage.class)
public class MixinRootPage {
    @Inject(method = "start", at = @At("HEAD"))
    private void onStart(CallbackInfo ci) {
        System.out.println("HMCL 被 Fabric mod 拦截！");
    }
}
```

## 许可证

FLFHMCL Agent is free software: you can redistribute it and/or modify it under the terms of the GNU Lesser General Public License as published by the Free Software Foundation, either version 2.1 of the License, or (at your option) any later version.

This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Lesser General Public License for more details.

You should have received a copy of the GNU Lesser General Public License along with this program. If not, see <https://www.gnu.org/licenses/>.
