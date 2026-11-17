# 文档索引

## 先厘清定位

| 名称 | 是什么 | 不是什么 |
|------|--------|----------|
| **FLFHMCL** | 给 HMCL 提供 **Fabric 运行时**的加载器；让 HMCL 能加载 Fabric mod。 | 不是另一个启动器，不是“跨版本兼容框架”。 |
| **FLF API** | HMCL 的 **Fabric API 式扩展层**：事件、注册表、UI/账号/下载/整合包接口。 | 不是 HMCL 官方 API；HMCL 原生没有任何扩展接口。 |
| **跨版本** | 维护手段：通过 FLF API 抽象层，让 mod 不必绑定 HMCL 内部类。 | 不是 FLFHMCL 的目的。 |
| **FLFHMCLauncher** | 外壳：环境配置、快速启动、版本隔离、缓存。 | 不是 FLFHMCL 的核心。 |
| **mclhr** | 共享库解析 / 按需加载 JavaFX、Fabric 依赖；Minecraft 启动计划（版本 JSON / 安装器 args / agent）。 | 不是完整启动器，也不是模组加载器。 |

> HMCL 原生没有插件、脚本或扩展 API。FLFHMCL 提供的是 **Fabric 运行时 + FLF API 抽象层**，
> 而不是“调用 HMCL 已有扩展点”。

| 文档 | 内容 | 读者 |
|------|------|------|
| [GUIDE.md](GUIDE.md) | 开发指南：环境、构建、写第一个 mod、调试、版本升级、发布 | 想写 mod / 维护工作区的人 |
| [API.md](API.md) | API 说明：启动契约、系统属性、内置模组、日志、Mod 契约、Agent 内部类 | 需要调用接口或排查兼容问题的人 |
| [UI-API.md](UI-API.md) | UI API：侧栏、自定义页面、设置区注入、页面钩子、组件复用 | 想给启动器加界面的 mod 作者 |
| [EARLY-LOADER.md](EARLY-LOADER.md) | 启动前 Early Loader 窗口：主/子进度条、消息、关闭时机 | 想了解启动流程/定制加载界面的人 |
| [MCLHR.md](MCLHR.md) | mclhr 共享库/JavaFX 加载：库仓、清单、Agent 集成 | 维护启动链路/共享库的人 |
| [MCLHR-MINECRAFT.md](MCLHR-MINECRAFT.md) | mclhr 用于 Minecraft 的可行性：Fabric/Forge/NeoForge 启动契约、JarJar/JiJ、信雅互联、无头验证 | 维护启动链路 / 想接入 mclhr 的人 |
| [ACCOUNT-API.md](ACCOUNT-API.md) | 账户类型标准接口：注册、桥接、存储、限制 | 想接入自定义账户的 mod 作者 |
| [PIPELINE.md](PIPELINE.md) | 事件总线与扩展注册管线设计：生命周期、事件目录、注册表清单、HMCL 注入点 | 参与平台 API 设计/实现的人 |
| [ARCHITECTURE.md](ARCHITECTURE.md) | 架构：启动链路、关键类、类加载、组合构建、测试环境布局 | 想理解内部实现的人 |
| [MIGRATION.md](MIGRATION.md) | 迁移记录：目录映射、源码修复、上游对齐、业务模组拆分 | 需要回溯“为什么是这样”的人 |
| [CONVENTIONS.md](CONVENTIONS.md) | 工程约定：命名、版本、依赖策略、代码风格、Git、发布 | 所有贡献者 |
| [DEVELOPMENT.md](DEVELOPMENT.md) | 开发工具链、环境自检、仓库卫生与 extensions 独立仓策略 | 所有贡献者 |
| [LICENSING.md](LICENSING.md) | 各模块许可证 | 分发/合规 |

工作区总览与命令速查见根目录 [README.md](../README.md)。
