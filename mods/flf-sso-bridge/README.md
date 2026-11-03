# HiBerNET SSO Bridge — HMCL → Minecraft SSO Info Pass-through Mod

将 HiBerNET SSO 账户信息传递到 Minecraft 游戏内，支持系统参数和环境变量两种方式。

**开源协议：GPL-3.0**

## 功能特性

### 核心功能
- **SSO 信息传递** — 将 SSO 账户的用户名、UUID、令牌等信息传递到 Minecraft 进程
- **双模式支持** — 通过 JVM 系统参数（`-D`）或环境变量两种方式传递
- **实例隔离配置** — 全局设置存储在 `.hmcl/config`，实例设置存储在实例根目录，支持继承/覆写
- **V15/V16 双版本兼容** — 同时支持 HMCL 3.15.x（`VersionSettingsPage`）和 3.16.x（`GameSettingsPage`）

### 传递模式

| 模式 | 传递方式 | Minecraft 读取方式 |
|------|---------|-------------------|
| `OFF` | 不传递 | — |
| `SYSTEM_PROPERTIES` | JVM 参数 `-DHiBerNET.SSO.*` | `System.getProperty("HiBerNET.SSO.username")` |
| `ENVIRONMENT_VARIABLES` | 环境变量 + `-DHiBerNET.SSO.useenv=true` | `System.getenv("HiBerNET.SSO.username")` |

### 传递的信息

| 键 | 来源 | 说明 |
|-----|------|------|
| `HiBerNET.SSO.username` | `hibernet_account.json` | OIDC 用户名 |
| `HiBerNET.SSO.uuid` | `hibernet_account.json` | 确定性 UUID |
| `HiBerNET.SSO.accesstoken` | `hibernet_account.json` | OAuth 访问令牌 |
| `HiBerNET.SSO.idtoken` | `hibernet_account.json` | OIDC ID 令牌（JWT） |
| `HiBerNET.SSO.expiresat` | `hibernet_account.json` | 令牌过期时间戳 |

### 配置持久化

```
test/
├── .hmcl/config/
│   └── hibernet_sso_bridge.json    # 全局配置（传递模式）
├── .minecraft/versions/
│   └── <instance>/
│       └── .hmcl/config/
│           └── hibernet_sso_bridge.json  # 实例配置（覆写时）
```

配置加载优先级：**实例配置 → 全局配置 → 默认（OFF）**

### 用户界面

- **V16 设置页面** (`GameSettingsPage`)：`LineSelectButton<Mode>` + 继承/覆写按钮（`SVG.PUBLIC` / `SVG.TUNE` 图标）
- **V15 设置页面** (`VersionSettingsPage`)：`LineSelectButton<Mode>`，通过 `enableSpecificSettings` 判断覆写
- **侧边栏入口** (`RootPage`)：右键弹出模式选择菜单
- **事件同步**：通过 `SSOBridgeEvent` 在多个页面实例间同步配置变更

## 安装

### 前提条件
- HMCL 3.15.x 或 3.16.x（通过 FLFHMCL 运行）
- Fabric Loader 0.19.3
- FLFHMCL 0.3.0-alpha
- HiBerNET SSO 1.0.0

### 依赖关系
```json
{
  "depends": {
    "fabricloader": ">=0.15.0",
    "hibernet-sso": ">=1.0.0",
    "hmcl": ">=3.15"
  }
}
```

### Mods 目录
```
mods/
├── mod-flf-sso-bridge-1.0.0.jar      # SSO 桥接模块（本模块）
├── mod-flf-hibernet-sso-1.0.0.jar   # SSO 认证模块
└── flf-title-mod.jar                 # 其他 Fabric mod
```

## 使用方式

### 1. 登录 SSO
在 HMCL 侧边栏点击 "HiBerNET" → 点击 "登录" → 在浏览器中完成 OIDC 登录。

### 2. 配置传递模式
在 HMCL 中导航到：
- **实例管理 → 游戏设置**（V16）或 **实例设置**（V15）
- 找到 "桥接设置" → "SSO 传递模式"
- 选择一个模式：
  - **关闭**：不传递 SSO 信息
  - **使用系统参数**：通过 `-D` JVM 参数传递
  - **使用环境变量**：通过环境变量传递

### 3. 实例覆写
在实例设置页面中，点击小圆圈箭头按钮（`◉` / `●`）可在**继承全局**和**使用实例设置**间切换：
- **继承模式**（空心箭头）：使用全局配置文件中的模式
- **覆写模式**（实心圆）：使用实例自己的配置文件中的模式

### 4. 启动游戏
配置完成后正常启动游戏。桥接模块会自动将 SSO 信息注入到游戏进程。

## Minecraft 端读取示例

### Java 代码
```java
// 系统参数模式
String username = System.getProperty("HiBerNET.SSO.username");
String uuid = System.getProperty("HiBerNET.SSO.uuid");
String accessToken = System.getProperty("HiBerNET.SSO.accesstoken");

// 环境变量模式
boolean useEnv = Boolean.parseBoolean(System.getProperty("HiBerNET.SSO.useenv", "false"));
if (useEnv) {
    String username = System.getenv("HiBerNET.SSO.username");
    String uuid = System.getenv("HiBerNET.SSO.uuid");
}
```

## 项目结构

```
mod-flf-sso-bridge/
├── build.gradle                    # Gradle 构建配置
├── settings.gradle                 # Gradle 设置
├── README.md                       # 本文件
└── src/main/
    ├── java/com/hibernet/flfmod/auth/bridge/
    │   ├── SSOBridgeConfig.java          # 配置管理（全局/实例隔离）
    │   ├── SSOBridgeEvent.java           # 配置变更事件总线
    │   ├── SSOBridgeModInitializer.java  # Fabric Mod 入口
    │   └── mixin/
    │       ├── MixinHMCLGameLauncher.java    # JVM 参数注入（V15/V16）
    │       ├── MixinDefaultLauncher.java     # 环境变量注入（V15/V16）
    │       ├── MixinLauncherHelper.java      # 启动进度步骤注入
    │       ├── MixinGameSettingsPage.java    # V16 设置页面 UI
    │       ├── MixinVersionSettingsPage.java # V15 设置页面 UI
    │       └── MixinRootPage.java            # 侧边栏快捷入口
    ├── resources/
    │   ├── fabric.mod.json                  # Fabric Mod 元数据
    │   └── mixins.hibernet-sso-bridge.json  # Mixin 配置
    └── bin/                            # 构建输出
```

## 工作原理

### JVM 参数注入
```
SSO mod 登录 → hibernet_account.json → HIBERNET.SSO.* 字段
                                              ↓
用户选择模式 → hibernet_sso_bridge.json → OFF/SYSTEM_PROPERTIES/ENVIRONMENT_VARIABLES
                                              ↓
游戏启动:
  MixinHMCLGameLauncher.appendJvmArgs()
    ├─ SYSTEM_PROPERTIES → 添加 -DHiBerNET.SSO.username=xxx ...
    └─ ENVIRONMENT_VARIABLES → 添加 -DHiBerNET.SSO.useenv=true
  
  MixinDefaultLauncher.getEnvVars()
    └─ ENVIRONMENT_VARIABLES → 添加 HiBerNET.SSO.username=xxx 到环境变量
                                              ↓
Minecraft 进程 → 读取系统属性或环境变量
```

### 配置继承机制
```
全局设置 (.hmcl/config/hibernet_sso_bridge.json)
  ├── 模式: SYSTEM_PROPERTIES
  
实例 A (继承全局):
  └── 读取全局配置 → 使用系统参数传递

实例 B (覆写):
  ├── 写入实例配置 → mode: ENVIRONMENT_VARIABLES
  └── 启动时优先读取实例配置 → 使用环境变量传递
```

## 相关项目

- [FLFHMCL](../../FLFHMCL/) — Fabric Loader for HMCL（运行时环境）
- [mod-flf-hibernet-sso](../mod-flf-hibernet-sso/) — SSO 认证模块

## 许可证

HiBerNET SSO Bridge is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.

This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for more details.

You should have received a copy of the GNU General Public License along with this program. If not, see <https://www.gnu.org/licenses/>.
