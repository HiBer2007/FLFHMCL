# HMCL 3.17.2 破坏性迁移记录

## 版本命名

FLF API 组件统一使用：

```text
FLFAPI主版本号.FLFAPI次版本号.FLFHMCL大版本号.HMCL次级版本号
```

当前：

```text
FLF API 2.0.2.17
UI API 2.3.2.17
API Account/Launch/Modpack/Download 1.0.2.17
FLF Title 1.2.2.17
```

HMCL 3.17.x 的第四段为 `17`；4.1.x 为 `1`。Fabric 版本检测只比较前两段。

## HMCL 3.17 断裂 API

| 3.16 | 3.17.2 |
|---|---|
| `EventBus` / 具体版本事件 | 仅 `Event`、`EventManager`、`EventPriority` |
| `Version` | `GameInstance` / `GameInstanceManifest` |
| `GameRepository` 事件式刷新 | `GameRepositorySnapshot` / `GameRepositoryDraft` |
| `DownloadProvider` 接口 + `getCandidates` | 具体 `DownloadProvider` 类 + `DownloadCandidates` |
| `DecoratorController` | `Decorator` |
| `RootPage$Skin` | `RootPage` 构造函数 / `getSidebar()` |
| `GameSettingsPage(Class)` | `GameSettingsPage(Class, ObservableValue)` |
| `ModpackProvider.readManifest(zip,file,charset)` | `readManifest(zip,file)` |
| `ModpackHelper.readModpackManifest(path,charset)` | `readModpackManifest(path)` |

## 已完成

- FLF API 事件改为 FLF 自有事件记录；
- `MixinDefaultGameRepository` 桥接刷新/重命名/删除事件；
- `LaunchContext` 改为 `GameInstance` + `GameInstanceManifest`；
- `ModpackHelper`、`CompressUtils` 调用签名迁移；
- UI Mixin 迁移到 `Decorator` / `RootPage` / 新构造函数；
- `MixinUpdateChecker` 关闭 HMCL 内置更新检查；
- `hmcl-parallel-download` 通过 legacy/3.17 两套 Mixin 覆盖 3.14–3.17，并增加任务卡片式主进度 + 分片进度；
- 测试模组迁移到新 Modpack/DownloadProvider API；
- `flf-api-download` 改为组合 Provider，在 HMCL 3.17 原生候选后追加 FLF 候选；
- FLF API 2.1 增加 `FLFTasks` / `TaskHandle` 任务列表 API；
- 在 HMCL 3.17.2 与 3.16.4 实测 `Loading Done`。

## 仍需处理

- SSO / SSO Bridge / modern-syn 等扩展仓库尚未完成 3.17 Mixin 迁移；
- 直接使用快速启动器时，更新检查仍需要回到启动器入口才能执行；
- 元数据站新 FLF API/Title 资产已发布并同步 SHA-256；后续改包需再次同步。
