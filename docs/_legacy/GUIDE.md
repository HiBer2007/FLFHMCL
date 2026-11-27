# 开发指南

本指南面向两类人：

- **想给 HMCL 加功能**：HMCL 没有官方扩展接口；用 Fabric mod + Mixin 注入，或通过 FLF API 的抽象层接入；
- **要维护本工作区**：改 FLFHMCL Agent、加 mod、发版本。

API 的逐项说明见 [API.md](API.md)，架构原理见 [ARCHITECTURE.md](ARCHITECTURE.md)。

---

## 一、先理解三件事

1. **HMCL 被当成一个“游戏”**。FLFHMCL Agent 在 `premain` 阶段拦截 HMCL 入口类，把控制权交给 Fabric Loader 的 `KnotClient`；随后 `HMCLGameProvider` 把 HMCL 声明为 Fabric 的“游戏”，HMCL 就在 `KnotClassLoader` 下运行。
2. **mod 就是普通 Fabric mod**。标准 `fabric.mod.json` + `ModInitializer` + `@Mixin`，没有私有 API。区别只有两点：
   - `@Mixin(..., remap = false)`：HMCL 没有混淆映射表，必须关闭 remap；
   - 可以 `depends` 内置模组 `hmcl` / `flfhmcl`，以及仓库内示例模组 `flf-ui-api`。
3. **编译不联网**。所有编译期依赖都取自 `testbed/libraries/`，与运行时同一套 jar。换机器时整份复制 `testbed/` 即可。

---

## 二、环境与准备

| 项 | 要求 |
|----|------|
| 系统 | Windows 10/11（脚本为 PowerShell） |
| JDK | 17+（实测 21 / 25 均可） |
| Gradle | 用仓库自带 wrapper（8.8），无需安装 |
| 运行环境 | `testbed/`：HMCL jar、`libraries/`、`mods/`、`.minecraft/` |

首次准备（已有 testbed 时可跳过克隆）：

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\bootstrap.ps1
```

---

## 三、构建与运行

| 命令 | 作用 |
|------|------|
| `.\gradlew.bat buildAll` | 构建 agent + 全部 mods |
| `.\gradlew.bat buildAgent` / `buildMods` | 只构建一部分 |
| `.\gradlew.bat installAll` | 构建并把产物同步进 `testbed/` |
| `.\gradlew.bat -p mods/flf-title build` | 单模块构建 |
| `.\gradlew.bat cleanAll` | 清理全部构建产物 |

运行测试环境：

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\run-testbed.ps1
powershell -ExecutionPolicy Bypass -File .\scripts\run-testbed.ps1 -DebugMode
powershell -ExecutionPolicy Bypass -File .\scripts\run-testbed.ps1 -HmclJar HMCL-3.16.SNAPSHOT.jar
```

等价的手工命令（在 `testbed/` 下执行）：

```bat
java -Dflfhmcl.debug=true -javaagent:FLFHMCL-0.3.0-alpha.jar -jar HMCL-3.16.4.jar
```

产物位置：

```
agent/build/libs/FLFHMCL-<ver>.jar
mods/<name>/build/libs/<name>-<ver>.jar
```

---

## 四、写第一个 mod

以 `mods/flf-hello` 为例。

### 1. 建目录

```
mods/flf-hello/
├─ settings.gradle.kts
├─ build.gradle.kts
└─ src/main/
   ├─ java/com/hibernet/flfmod/hello/HelloModInitializer.java
   └─ resources/fabric.mod.json
```

### 2. Gradle 配置

`settings.gradle.kts`（照抄现有模块，只改工程名）：

```kotlin
rootProject.name = "flf-hello"

dependencyResolutionManagement {
    versionCatalogs {
        create("libs") { from(files("../../gradle/libs.versions.toml")) }
    }
}
```

`build.gradle.kts` 直接复制 `mods/flf-title/build.gradle.kts`，改三处：
模块版本键、`Implementation-Title`、额外依赖（一般不需要）。
编译依赖模板已包含 `fabric-loader`、`sponge-mixin`、`javafx-*` 与 HMCL jar。

### 3. `fabric.mod.json`

```json
{
  "schemaVersion": 1,
  "id": "flf-hello",
  "version": "${version}",
  "name": "FLF Hello",
  "description": "最小示例",
  "authors": ["your-name"],
  "license": "GPL-3.0",
  "environment": "client",
  "entrypoints": {
    "main": ["com.hibernet.flfmod.hello.HelloModInitializer"]
  },
  "depends": {
    "fabricloader": ">=0.16.0",
    "hmcl": ">=3.16"
  }
}
```

要点：

- `version` 必须写 `${version}`，构建时由 Gradle 注入，避免与构建版本漂移；
- `depends.hmcl` 用来挡住不兼容的 HMCL 版本（`hmcl` 是内置模组，见 [API.md](API.md)）；
- 需要 Mixin 时加 `"mixins": ["mixins.hello.json"]`。

### 4. 入口类

```java
package com.hibernet.flfmod.hello;

import javafx.application.Platform;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.impl.util.log.Log;
import net.fabricmc.loader.impl.util.log.LogCategory;
import org.jackhuang.hmcl.ui.Controllers;

public final class HelloModInitializer implements ModInitializer {
    private static final LogCategory LOG = LogCategory.create("FLF-Hello");

    @Override
    public void onInitialize() {
        Log.info(LOG, "hello mod loaded");
        // HMCL 的 UI 还没起来，所有界面操作都要等 FX 线程就绪
        Platform.runLater(() -> Controllers.dialog("Hello from FLFHMCL!", "FLF Hello"));
    }
}
```

注意：

- FLFHMCL 会在 **JavaFX 就绪后、FX 线程上**调用 `onInitialize()`，因此 `SVG`、`FLFComponents`、`FLFPage`
  等界面类可以直接使用；但此时 HMCL 主窗口可能还没显示，不要假设 Stage 已存在；
- 需要在界面里加入口时，优先用 [UI-API.md](UI-API.md)（侧栏 / 页面 / 设置区），不要自己写 Mixin；
- 不依赖界面的早期逻辑放到 `preLaunch` 入口点（Fabric 在 JavaFX 启动前调用）；
- 日志优先用 Fabric 的 `Log`/`LogCategory`，它会经 `Log4jLogHandler` 汇入 Log4j，
  与 HMCL 自身日志格式一致。

### 5.（可选）加 Mixin

`src/main/resources/mixins.hello.json`：

```json
{
  "required": true,
  "minVersion": "0.8",
  "package": "com.hibernet.flfmod.hello.mixin",
  "compatibilityLevel": "JAVA_17",
  "mixins": ["MixinRootPage"],
  "injectors": { "defaultRequire": 1 }
}
```

```java
@Mixin(value = org.jackhuang.hmcl.ui.main.RootPage.class, remap = false)
public abstract class MixinRootPage {
    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void onInit(CallbackInfo ci) { /* ... */ }
}
```

`remap = false` 是硬性要求；目标类不存在时 Fabric 会输出
`@Mixin target ... was not found` 并跳过（`required: true` 时视为致命错误）。

### 6. 注册进工作区

1. 根 `settings.gradle.kts` 加 `includeBuild("mods/flf-hello")`；
2. 根 `build.gradle.kts` 的 `modBuilds` 列表加 `"flf-hello"`；
3. `gradle/libs.versions.toml` 加版本键，并在根 `build.gradle.kts` 的 `modVersionKeys` 里登记映射。

### 7. 构建、部署、验证

```powershell
.\gradlew.bat buildAll installAll
powershell -ExecutionPolicy Bypass -File .\scripts\run-testbed.ps1 -DebugMode
```

`testbed/mods/` 应出现 `flf-hello-<ver>.jar`，启动日志里能看到
`- flf-hello <ver>` 以及你自己的日志行。

---

## 五、调试

### 关键日志

正常启动的日志顺序（可用来快速定位卡在哪一步）：

```
[FLF:FLFAgent] premain() invoked
[FLF:FLFAgent] Registered N jars from libraries/.
[FLF:FLFAgent] Intercepted org/jackhuang/hmcl/Main — bootstrapping Fabric Loader...
[FabricLoader/GameProvider] HMCLGameProvider: found HMCL at .../HMCL-3.16.4.jar
[FabricLoader/GameProvider] HMCLGameProvider: 注册内置模组 hmcl@3.16.4
[FabricLoader] Loading N mods:
```

### 常见失败模式

| 现象 | 常见原因 | 处理 |
|------|----------|------|
| `libraries/ NOT FOUND` | agent jar 不在 `testbed/` 根目录，或 `libraries/` 缺失 | 用 `installAgent`，检查 `testbed/libraries/` |
| `HMCL not found in classpath` | 启动的 jar 不是 HMCL，或主类名不对 | 确认 `-jar HMCL-*.jar`，或用 `-Dflfhmcl.hmclMainClass=` 指定 |
| `@Mixin target ... was not found` | 目标类在当前 HMCL 版本不存在 | 对照 `HMCL/` 源码确认类/方法，或把 mixin 的 `required` 设为 `false` |
| `ClassNotFoundException: org.jackhuang.hmcl.*` | mod 自己打包了 HMCL 类，或版本不匹配 | 保持瘦包；`compileOnly` 依赖不要打进 jar |
| `NoClassDefFoundError: javafx/*` | JavaFX 未被加载 | 确认 `%APPDATA%\.hmcl\dependencies\*\openjfx\` 存在 JavaFX jar |
| 出现两份同名 mod、启动报重复 id | `testbed/mods` 里残留旧版本 jar | `installMods` 会自动清理旧版本；手工部署时要删 |
| `IllegalAccessException: Can not set static final ...` | JDK 25 禁止反射写 `static final` | 用 Mixin `@Shadow @Final @Mutable` 影子字段，别用反射 |

### 打开全部调试输出

- `-Dflfhmcl.debug=true`：`FLFLogger.debug(...)` 生效；
- `log4j2.xml` 里 `com.hibernet` 已设为 `DEBUG`；
- 想更详细可临时把 `<Root level="INFO">` 改成 `DEBUG`（注意日志量）。

---

## 六、与 HMCL 版本的关系

本工作区编译目标是 **HMCL 3.16.4**（上游 `release/3.16` 分支的 `v3.16.4`）。

特别注意：**“3.16”不是一个固定 API**。同一个 `release/3.16` 分支在 6 月到 9 月之间做过多次模型重构：

| 时间点 | 关键变化 |
|--------|----------|
| 2026-06（`e9a9efd0c`） | 仍是 `Profile` + `VersionSettingsPage` 模型 |
| 2026-09（`v3.16.4`） | `Profile` 被移除，改为 `HMCLGameRepository` + `instanceId`；`Modpack*` 迁到 `org.jackhuang.hmcl.modpack` |

所以升级编译目标时，务必以 `testbed/` 里那个 jar 为准，并重新跑一遍启动验证。
升级步骤：

1. 把新 jar 放进 `testbed/`；
2. 改 `gradle/libs.versions.toml` 的 `hmcl`；
3. `.\gradlew.bat cleanAll buildAll`，按编译错误逐项适配；
4. 实机启动，确认无 `was not found` / `NoSuchMethodError`。

---

## 七、发布

1. 改 `gradle/libs.versions.toml` 中的模块版本；
2. `.\gradlew.bat cleanAll buildAll installAll`；
3. `scripts/run-testbed.ps1` 冒烟；
4. 打 tag（如 `flf-title-v1.2.0`），附 `build/libs` 产物。

细节与提交规范见 [CONVENTIONS.md](CONVENTIONS.md)。

---

## 八、延伸阅读

- [API.md](API.md) — 系统属性、内置模组、Mod 契约
- [UI-API.md](UI-API.md) — 侧栏、页面、设置区注入、页面钩子、组件复用
- [ARCHITECTURE.md](ARCHITECTURE.md) — 启动链路、类加载、组合构建
- [MIGRATION.md](MIGRATION.md) — 目录迁移与 3.16 适配记录
- [CONVENTIONS.md](CONVENTIONS.md) — 命名、版本、依赖策略、Git 约定
