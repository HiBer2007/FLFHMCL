# FLFHMCL — Fabric Loader for Hello Minecraft! Launcher

将 Fabric Loader 挂载到 HMCL 自身，使 Fabric mod 可以通过 Mixin 扩展 HMCL 功能。

## 核心原理

Fabric Loader 在设计上允许挂载于**任意 Java 应用程序**（不仅是 Minecraft）。其机制是：

1. `KnotClient.main()` 启动 Fabric Loader 的 `Knot` 框架
2. Knot 通过 `ServiceLoader` 加载 `GameProvider` 实现
3. `GameProvider.locateGame()` 在 classpath 中定位目标应用
4. Fabric Loader 初始化 Mixin、加载 mod、调用 `preLaunch` 入口点
5. `GameProvider.launch(classLoader)` 通过反射启动目标应用

FLFHMCL 实现了 `HMCLGameProvider`，将 HMCL 适配为 Fabric "游戏"。

## 项目结构

```
FLFHMCL/
├── build.gradle.kts                  # Gradle 构建（含 fat jar 支持）
├── settings.gradle.kts               # Gradle 设置
├── gradle/wrapper/                   # Gradle Wrapper
└── src/main/
    ├── java/com/hibernet/flfhmcl/
    │   ├── agent/
    │   │   └── FLFAgent.java         # Java Agent 入口
    │   ├── game/
    │   │   ├── HMCLGameProvider.java  # GameProvider 实现
    │   │   ├── HMCLGameTransformer.java
    │   │   └── HMCLVersionDetector.java
    │   └── util/
    │       ├── FLFLogger.java         # 日志工具
    │       └── PlatformUtils.java     # 平台检测
    └── resources/
        └── META-INF/services/
            └── net.fabricmc.loader.impl.game.GameProvider
```

## 构建

```bash
cd FLFHMCL
gradlew build
```

输出在 `build/libs/FLFHMCL-[version].jar`。

## 使用方式

### 方式一：Java Agent（推荐）

```bash
java -javaagent:FLFHMCL.jar -jar HMCL.jar
```

FLFAgent 会拦截 HMCL 的 `EntryPoint.main()`，将控制权交给 Fabric Loader。

### 方式二：直接通过 KnotClient 启动

```bash
java -cp "FLFHMCL.jar;HMCL.jar;JavaFX/javafx-*.jar" \
     net.fabricmc.loader.impl.launch.knot.KnotClient \
     --gameDir . --hmclMainClass org.jackhuang.hmcl.Launcher
```

### 方式三：test/start.bat（结合 HBMP）

```bash
echo "Launching HMCL with Fabric Loader..."
java -javaagent:FLFHMCL.jar -jar HMCL-3.16.SNAPSHOT.jar
pause
```

## 为 HMCL 编写 Fabric Mod

FLFHMCL 启动后，Fabric mod 放在 `mods/` 目录下即可被加载。示例 mod：

```java
// 用 Mixin 注入 HMCL 的 Launcher 类
@Mixin(org.jackhuang.hmcl.Launcher.class)
public class MixinLauncher {
    @Inject(method = "start", at = @At("HEAD"))
    private void onStart(Stage stage, CallbackInfo ci) {
        System.out.println("HMCL 被 Fabric mod 拦截！");
    }
}
```

## 调试

设置 JVM 属性启用调试日志：

```bash
java -Dflfhmcl.debug=true -javaagent:FLFHMCL.jar -jar HMCL.jar
```

## 技术依赖

- **Fabric Loader 0.19.3** — Knot 框架、GameProvider 接口、Mixin 子系统
- **ASM 9.7** — 字节码操作
- **Java 17+** — 与 HMCL 一致的 Java 版本要求
- **JavaFX** — HMCL 的 UI 框架（需在 classpath 中）

## 许可

本项目的许可证与 HMCL 保持一致。
