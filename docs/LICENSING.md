# 许可证

本工作区包含多个独立许可证的模块，按模块区分如下：

| 模块 | 许可证 | 依据 |
|------|--------|------|
| `agent/`（FLFHMCL Agent） | LGPL-2.1-only | 原 FLFHMCL README 声明 |
| `mods/flf-api/`（FLF API） | GPL-3.0 | FLF 组件体系 |
| `mods/flf-api-account/`、`flf-api-download/`、`flf-api-launch/`、`flf-api-modpack/` | GPL-3.0 | 同上 |
| `mods/flf-title/` | GPL-3.0 | 原项目未单独声明，随 `flf-ui-api` 体系 |
| `mods/flf-ui-api/` | GPL-3.0 | 同上 |
| `mods/flf-test/`、`flf-test-two/` | GPL-3.0 | 同上 |
| `third_party/mclhr/`（独立仓库） | LGPL-2.1 | 以 mclhr 仓库 `LICENSE` 为准 |
| `HMCL/` | GPL-3.0 | 上游 HMCL 仓库自带 `LICENSE`，保持不变 |

许可证全文见：

- `LICENSES/LGPL-2.1.txt`
- `LICENSES/GPL-3.0.txt`
- 根目录 `LICENSE` 为 FLFHMCL Agent 的 LGPL-2.1 全文

> 说明：Fabric mod 通过 `fabric.mod.json` 的 `license` 字段声明许可证，
> 若后续要统一为其它许可证，需同时更新该字段与本文件。
>
> `extensions/` 下的独立业务模组不随本仓库分发，许可证由各自仓库的 `LICENSE` 声明。
