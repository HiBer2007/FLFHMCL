# HiBerNET SSO — HMCL OIDC Authentication Mod

通过 OIDC Authorization Code + PKCE 流程为 HMCL 提供 SSO 登录认证。

**开源协议：GPL-3.0**

## 功能特性

### 核心功能
- **OIDC 认证** — 标准 Authorization Code 流程 + PKCE S256（无设备码流）
- **JWT 客户端认证** — 使用 HS256 Client Secret JWT 进行 OIDC 客户端认证
- **令牌刷新** — 支持 `refresh_token` 刷新过期令牌
- **独立账户存储** — 账户持久化到 `.hmcl/config/hibernet_account.json`，不依赖 HMCL 账户管理器
- **确定性 UUID** — 从 OIDC `sub` 声明通过 SHA-256 生成稳定的 Minecraft UUID

### 用户界面
- **登录对话框** — JavaFX 对话框，状态机驱动：初始化 → 浏览器授权 → 等待回调 → 完成/失败
- **账户管理面板** — 显示用户信息、刷新令牌、退出登录
- **侧边栏集成** — 在 HMCL 左侧边栏添加 HiBerNET 区域，显示登录状态
- **右键菜单** — 右键侧边栏项可快速登录/登出/刷新令牌

### 安全特性
- **PKCE S256** — 授权码交换时需要 code_verifier，防止授权码拦截攻击
- **CSRF 防护** — `state` 参数验证
- **独立回调服务器** — 纯 JDK HTTP 服务器，无第三方 HTTP 库依赖，防止与 HMCL 内置 NanoHTTPD 冲突

### 日志系统
- 使用 Log4j 2（由 FLFHMCL 提供运行时依赖）替代 Java Util Logging

## 安装

### 前提条件
- HMCL 3.15.x 或 3.16.x（通过 FLFHMCL 运行在 Fabric Loader 下）
- Fabric Loader 0.19.3
- FLFHMCL 0.3.0-alpha（提供 Fabric Loader 和 Log4j 运行时）

### 依赖关系
```
fabricloader >=0.15.0
flfhmcl >=0.3.0-alpha  (提供 Fabric Loader + Log4j 运行时)
```

### Mods 目录结构
```
mods/
├── mod-flf-hibernet-sso-1.0.0.jar    # SSO 认证模块（本模块）
├── mod-flf-sso-bridge-1.0.0.jar     # SSO 桥接模块（将 SSO 信息传递到游戏）
└── flf-title-mod.jar                 # FLF 标题修改模块（示例）
```

## OIDC 配置

OIDC 端点在 `HiBerNETConstants.java` 中配置：

| 配置项 | 值 |
|--------|-----|
| Issuer | `https://sso.hibernet.top/oidc` |
| 授权端点 | `/auth` |
| 令牌端点 | `/token` |
| 用户信息端点 | `/me` |
| 登出端点 | `/session/end` |
| Scope | `openid email profile groups offline_access` |
| Client ID | `c22FUljpLTZBPGLo` |

## 认证流程

```
┌─────────┐     ┌──────────────┐     ┌───────────┐     ┌──────────┐
│  用户    │     │ HMCL + SSO   │     │ 浏览器    │     │ OIDC     │
│         │     │ Mod          │     │           │     │ 服务端   │
└────┬────┘     └──────┬───────┘     └─────┬─────┘     └────┬─────┘
     │ 点击"登录"       │                   │                │
     │────────────────→│                   │                │
     │                 │ 启动回调服务器     │                │
     │                 │ (localhost:29121)  │                │
     │                 │────··············→│ (内部)         │
     │                 │                   │                │
     │                 │ 打开浏览器         │                │
     │                 │──────────────────→│                │
     │                 │                   │ 授权请求        │
     │                 │                   │───────────────→│
     │ 用户登录         │                   │                │
     │←················│                   │                │
     │                 │                   │ 授权码重定向    │
     │                 │                   │←──────────────│
     │                 │ 回调服务器收到code │                │
     │                 │←··················│                │
     │                 │ 渲染成功页面      │                │
     │                 │··················→│                │
     │                 │                   │                │
     │                 │ POST /token       │                │
     │                 │ (code + code_     │                │
     │                 │  verifier + JWT)  │                │
     │                 │──────────────────────────────────→│
     │                 │ access_token +    │                │
     │                 │ id_token          │                │
     │                 │←──────────────────────────────────│
     │                 │ 保存到 JSON       │                │
     │                 │ 刷新侧边栏        │                │
     │                 │────··············→│ (UI更新)       │
     │  登录完成        │                   │                │
     │←────────────────│                   │                │
```

## 项目结构

```
mod-flf-hibernet-sso/
├── build.gradle                    # Gradle 构建配置
├── settings.gradle                 # Gradle 设置
├── src/main/
│   ├── java/com/hibernet/flfmod/auth/
│   │   ├── HiBerNETSSOModInitializer.java  # Fabric Mod 入口
│   │   ├── HiBerNETConstants.java          # OIDC 配置常量
│   │   ├── HiBerNETService.java            # OIDC 认证服务
│   │   ├── HiBerNETSession.java            # 会话数据模型
│   │   ├── HiBerNETAccount.java            # HMCL OAuthAccount 实现
│   │   ├── HiBerNETAccountFactory.java     # 账户工厂
│   │   ├── HiBerNETLoginPane.java          # 登录对话框
│   │   ├── HiBerNETAccountPane.java        # 账户管理面板
│   │   ├── HiBerNETLoginEvent.java         # 事件总线
│   │   ├── IndependentCallbackServer.java  # 独立 OIDC 回调服务器
│   │   ├── OidcCallbackServer.java         # 备用 NanoHTTPD 回调服务器
│   │   ├── LogoutCallbackServer.java       # 登出回调服务器
│   │   └── mixin/
│   │       ├── MixinAccounts.java          # 注册账户工厂
│   │       ├── MixinAccountAdvancedListItem.java  # 副标题处理
│   │       └── MixinRootPage.java          # 侧边栏 SSO 区域
│   ├── resources/
│   │   ├── fabric.mod.json                 # Fabric Mod 元数据
│   │   ├── mixins.hibernet-sso.json        # Mixin 配置
│   │   └── assets/hibernet_auth.html       # 认证模板 HTML
│   └── org/jackhuang/hmcl/auth/
│       └── AccountID.java                  # HMCL 3.16+ 兼容 Shim
```

## 相关项目

- [FLFHMCL](../../FLFHMCL/) — Fabric Loader for HMCL（运行时环境）
- [mod-flf-sso-bridge](../mod-flf-sso-bridge/) — SSO 桥接模块（将 SSO 信息传递到 Minecraft 游戏）

## 许可证

HiBerNET SSO is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.

This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for more details.

You should have received a copy of the GNU General Public License along with this program. If not, see <https://www.gnu.org/licenses/>.
