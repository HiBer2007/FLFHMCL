# FLFHMCL UI API 使用说明

`flf-ui-api` 提供的界面扩展能力：**往 HMCL 里加侧栏入口、加页面、往现成页面（尤其设置区）里加内容**，
全部由 API 内部的 Mixin 完成注入，使用方不需要自己写 Mixin。

> 适用版本：HMCL 3.16.4（已验证）。API 依赖 HMCL 内部类结构，升级 HMCL 时请按 [GUIDE 的升级步骤](GUIDE.md#六与-hmcl-版本的关系)重新验证。

---

## 一、能力一览

| 能力 | API | 典型用途 |
|------|-----|----------|
| 侧栏分类 / 按钮 | `registerCategory` / `registerButton` / `registerPageButton` / `registerItem` | 给启动器加一个功能入口 |
| 自定义页面 | `registerPage` + `openPage`，或 `FLFPage` | 展示自己的界面 |
| 设置区追加 | `registerSettingsSection` | 往设置页（通用 / 下载 / 关于 / 帮助 / 游戏）里加一段配置 |
| 任意页面注入 | `onPage(位置 ID, …)` / `inject(位置 ID, 槽位, …)` | 往任意已有页面里加组件 |
| 数据提供器 / 初始化器 | `registerDataProvider` / `registerInitializer` | 给页面提供当前值和初始值，而不是只塞节点 |
| 执行器 | `registerExecutor` / `execute` | 按钮、行、命令背后的真实动作 |
| 组件复用 | `FLFComponents` / `FLFPage` | 用 HMCL 自己的样式拼界面 |

入口：

```java
FLFHMCLUIApi api = FLFHMCLUIApi.instance();
```

---

## 二、生命周期与线程

### 2.1 mod 初始化时机

FLFHMCL 在 **JavaFX 启动完成后**、在 FX 线程上调用各 mod 的 `ModInitializer#onInitialize`。

- 因此你在 `onInitialize()` 里可以安全使用 `SVG`、`FLFComponents`、`FLFPage` 等界面类；
- `preLaunch` 入口点仍然在 JavaFX 启动前执行（由 Fabric 自己调用），适合做纯逻辑的早期准备；
- 如果你需要在没有界面的环境（如 CI）跑，初始化仍会执行，只是页面相关操作不会生效。

### 2.2 线程约定

| 操作 | 线程 |
|------|------|
| `registerCategory` / `registerButton` / `registerPage` / `registerSettingsSection` | 任意线程，内部自动切 FX |
| `onPage` / `registerDataProvider` / `registerInitializer` / `registerExecutor` | 任意线程，注册只记录数据 |
| `onPage` / `onPageCreated` 的回调 | FX 线程 |
| `openPage` / `navigate` / `execute` | 任意线程，内部自动切 FX |

注册本身只记录数据；真正创建 JavaFX 组件发生在注入时（FX 线程）。

### 2.3 注入点（API 内部实现）

| HMCL 位置 | 用途 |
|-----------|------|
| `RootPage$Skin` 构造完成 | 把注册的侧栏内容追加到 `AdvancedListBox` |
| `DecoratorAnimatedPage` 构造完成 | 派发“页面已创建”钩子（覆盖大部分页面） |
| `DecoratorController.navigate(...)` | 派发“页面即将显示”钩子（覆盖不继承 `DecoratorAnimatedPage` 的页面） |
| `MainPage` / `ListPageBase` 构造完成 | 覆盖主页与列表页 |
| `SettingsPage` 构造完成 | 启动器 → 通用设置的分组追加 |
| `GameSettingsPage` 构造完成 | 游戏 / 实例设置的分组追加（用 `@Shadow` 取私有 `rootPane`） |
| `DownloadSettingsPage` / `AboutPage` / `HelpPage` | 下载 / 关于 / 帮助设置页 |
| `SettingsPage` 等页面构造后 | `registerDataProvider` / `registerInitializer` 在容器就绪后执行 |

---

## 三、侧栏注入

### 3.1 最小示例

```java
FLFHMCLUIApi api = FLFHMCLUIApi.instance();

api.registerCategory("my-mod", "我的功能");           // 分类（灰色分组标题）
api.registerButton("my-mod", "hello", "打个招呼", SVG.INFO, () ->
        Controllers.dialog("Hello from my mod!", "我的功能"));
```

效果：启动器左侧出现「我的功能」分组和一个带图标的按钮。

### 3.2 注册入口的几种形式

| 方法 | 说明 |
|------|------|
| `registerButton(categoryId, id, title, Runnable)` | 无图标按钮 |
| `registerButton(categoryId, id, title, SVG, Runnable)` | 用 HMCL 内置图标（`SVG.INFO`、`SVG.SETTINGS`、`SVG.DOWNLOAD`…） |
| `registerButton(categoryId, id, title, Node, Runnable)` | 自定义图标节点 |
| `registerPageButton(categoryId, id, title, SVG, pageId)` | 点击直接打开已注册页面 |
| `registerItem(categoryId, Node)` | 挂任意节点（例如自己配置过的 `AdvancedListItem`） |

注意：必须**先** `registerCategory`，否则 `registerButton` 会抛 `IllegalArgumentException`。

### 3.3 命名空间

- 分类 / 条目的注册 id 会自动加上当前 mod 的命名空间（例如 `flf-test:flf-test`），
  不同 mod 即使写同名 id 也不会互相覆盖；
- 页面 id 必须写成 `modId:path`，否则抛 `IllegalArgumentException`；
- 因此不再有“多个 mod 抢同一个位置”的情况：冲突只可能发生在同一个 mod 内部。

### 3.4 顺序与晚注册

- 分类与条目按注册顺序展示；
- 如果侧栏已经建好（`RootPage` 已出现）之后再注册，内容会追加到侧栏末尾；
- 目前没有“插入到指定位置”或“删除”的接口。

---

## 四、自定义页面

### 4.1 用 `FLFPage` 包装内容

```java
api.registerPage("my-mod:page", () -> new FLFPage("我的页面",
        FLFComponents.column(
                FLFComponents.title("欢迎"),
                FLFComponents.card(FLFComponents.label("这是 mod 自己的页面")),
                FLFComponents.button("关闭", () -> {/* … */}))));

api.registerPageButton("my-mod", "open", "打开页面", SVG.OPEN_IN_NEW, "my-mod:page");
// 或在任意回调里： api.openPage("my-mod:page");
```

`FLFPage` 参数：

```java
new FLFPage(title, content);                 // 可返回 + 内容可滚动
new FLFPage(title, content, backable, scrollable);
```

页面工厂在**每次打开**时调用，因此不要返回同一个节点实例两次。

### 4.2 直接导航

```java
api.navigate(new FLFPage("临时页面", someNode));
```

---

## 五、往设置区追加分组（重点）

### 5.1 支持的位置

```java
public enum SettingsArea {
    LAUNCHER,   // 启动器 → 通用设置（SettingsPage）
    DOWNLOAD,   // 启动器 → 下载设置（DownloadSettingsPage）
    ABOUT,      // 启动器 → 关于（AboutPage）
    HELP,       // 启动器 → 帮助（HelpPage）
    GAME        // 游戏 / 实例设置（GameSettingsPage，全局预设与单实例共用）
}
```

### 5.2 用法

```java
api.registerSettingsSection(SettingsArea.LAUNCHER, "我的设置",
        FLFComponents.card(
                FLFComponents.label("这段内容出现在“设置 → 通用”的末尾")));

api.registerSettingsSection(SettingsArea.GAME, "我的设置",
        FLFComponents.card(
                FLFComponents.label("这段内容同时出现在全局预设和单实例设置里")));
```

- 分组标题使用 HMCL 自己的 `ComponentList.createComponentListTitle` 样式；
- 内容可以传普通 `Node`（API 自动包一层 `ComponentList` 卡片），也可以直接传 `ComponentList`；
- 内容也可以用 `Supplier<Node>` 延迟创建（页面每次创建时调用一次，适合带状态控件）；
- **分组追加在页面末尾**，不会插到 HMCL 原有分组中间。

### 5.3 页面已经存在时

设置页可能是懒创建的（`LauncherSettingsPage` 的 tab）。API 做了两件事：

- 注册早于页面创建 → 页面构造完成时自动追加；
- 注册晚于页面创建 → 立即补加到**当前存活**的同类型页面上（弱引用跟踪，页面销毁后自动清理）。

因此不需要关心“我注册的时候设置页是不是已经打开了”。

### 5.4 想加别的设置页（外观、下载、关于…）

3.16.4 起，常用设置页已经内置：

| SettingsArea | 页面 | 位置 ID |
|---|---|---|
| `LAUNCHER` | 启动器 → 通用 | `hmcl:settings.general` |
| `DOWNLOAD` | 启动器 → 下载 | `hmcl:settings.download` |
| `ABOUT` | 启动器 → 关于 | `hmcl:settings.about` |
| `HELP` | 启动器 → 帮助 | `hmcl:settings.help` |
| `GAME` | 游戏 / 实例设置 | `hmcl:game.settings` |

外观页等不在枚举里的页面，用位置 ID + 槽位注入：

```java
api.registerPageLocation(PersonalizationPage.class, Identifier.of("hmcl", "settings.personalization"));
api.inject(Identifier.of("hmcl", "settings.personalization"),
        UiLocations.SLOT_CONTENT, UiPlacement.BOTTOM,
        FLFComponents.card(FLFComponents.label("…")));
```

不需要自己写 `@Mixin` 去取内部容器。确实无法解析的页面，才用 `api.dispatchPageCreated(page, container)` 补一个显式容器。

---

## 六、位置 ID、槽位与数据提供器

### 6.1 位置 ID

每个原生页面都有稳定的 `hmcl:<path>` 位置 ID，定义在
`UiLocations`（`mods/flf-ui-api/.../UiLocations.java`）：

| 页面 | 位置 ID |
|---|---|
| 根页面 / 主页 | `hmcl:root` / `hmcl:main` |
| 设置入口页 | `hmcl:settings.launcher` |
| 设置 → 通用 / 下载 / 外观 / Java / 帮助 / 关于 / 反馈 | `hmcl:settings.general`、`hmcl:settings.download`、`hmcl:settings.personalization`、`hmcl:settings.java`、`hmcl:settings.help`、`hmcl:settings.about`、`hmcl:settings.feedback` |
| 游戏 / 实例设置 | `hmcl:game.settings` |
| 下载页 / 版本列表 | `hmcl:download` / `hmcl:versions` |
| 实例列表 / 实例页 | `hmcl:instances` / `hmcl:version` |
| mod / 资源包 / 数据包 / 世界 | `hmcl:mods`、`hmcl:resourcepacks`、`hmcl:datapacks`、`hmcl:worlds` |
| 世界管理 / 信息 / 备份 / 导出 | `hmcl:worlds.manage`、`hmcl:worlds.info`、`hmcl:worlds.backups`、`hmcl:worlds.export` |
| 账户 / 游戏目录 | `hmcl:accounts` / `hmcl:directory` |
| 整合包 / 导出向导 | `hmcl:modpack`、`hmcl:modpack.selection`、`hmcl:modpack.remote`、`hmcl:modpack.local`、`hmcl:modpack.export` |
| 联机 / NBT / 内置浏览器 | `hmcl:terracotta`、`hmcl:nbt-editor`、`hmcl:web` |

槽位 ID 是 **页面 ID + `.` + 槽位名**，例如：

- `hmcl:settings.download.content`
- `hmcl:settings.about.content`
- `hmcl:mods.header`

槽位常量：`SLOT_CONTENT`、`SLOT_HEADER`、`SLOT_FOOTER`、`SLOT_SIDEBAR`、`SLOT_SETTINGS`。

```java
Identifier page = UiLocations.SETTINGS_DOWNLOAD;
Identifier slot = api.slotId(page, UiLocations.SLOT_CONTENT); // hmcl:settings.download.content
```

未登记的新页面会自动得到 `hmcl:<simple-name>`；也可以用
`api.registerPageLocation(MyPage.class, Identifier.of("my-mod", "my-page"))` 绑定稳定 ID。

### 6.2 注入

```java
// 页面出现时注入
api.inject(UiLocations.SETTINGS_DOWNLOAD, UiLocations.SLOT_CONTENT,
        UiPlacement.BOTTOM, FLFComponents.card(FLFComponents.label("…")));

// 或监听位置 ID（不依赖 HMCL 类名）
api.onPage(UiLocations.SETTINGS_ABOUT, page -> {
    // page 已就绪，可以继续操作
});
```

页面尚未出现时 `inject` 会先缓存，页面创建后自动应用；页面已存在时会立即应用。

### 6.3 数据提供器与初始化器

UI 不只需要“看得到”，还需要有值。API 提供三种角色：

| 接口 | 时机 | 用途 |
|---|---|---|
| `UiDataProvider` | 页面容器就绪后、hook 前，每次页面创建 | 提供当前值（账户列表、下载源、状态） |
| `UiInitializer` | 页面第一次创建，仅一次 | 写初始值/默认值，不覆盖用户修改 |
| `UiExecutor` | 由按钮/行/命令显式触发 | 执行真实动作 |

```java
Identifier pageId = UiLocations.SETTINGS_DOWNLOAD;

api.registerInitializer(pageId, ctx -> {
    ctx.initial("threads", 8);          // 默认值
    ctx.initial("source", "official");
});

api.registerDataProvider(pageId, ctx -> {
    ctx.provide("threads", settings.getThreads());   // 当前值
    ctx.provide("source", settings.getSource());
    ctx.add(FLFComponents.card(FLFComponents.label("当前并发：" + ctx.value("threads"))));
});

api.registerExecutor(Identifier.of("my-mod", "apply"), ctx -> {
    settings.setThreads(ctx.value("threads"));
});

// 页面里触发执行器（page 可以是任意 Node）
api.execute(Identifier.of("my-mod", "apply"), page);
```

`UiContext` 还提供：

- `page()` / `pageId()` / `slot()` / `slotId()`；
- `value(key)` / `initial(key)` / `has(key)`；
- `add(node)` / `addTop(node)` / `addBottom(node)`。

### 6.4 容器解析规则

`FLFComponents.contentContainer(Node page)` 依次尝试：

1. `ScrollPane` → `getContent()`；
2. 页面类里名为 `rootPane` 的私有字段；
3. `SpinnerPane` → `getContent()` 内的 `ScrollPane` / `VBox`；
4. `DecoratorAnimatedPage` → `getCenter()`；
5. 页面自身或内部第一个 `ScrollPane` / `VBox`。

解析结果可能为 `null`，API 会在 FX 队列里重试最多 80 个脉冲。

### 6.5 注意

- hook/初始化器对同一个页面实例只执行一次；
- `onPage(位置 ID, …)` 覆盖所有已导航页面；未登记的类也会回退到 `hmcl:<simple-name>`；
- 升级 HMCL 后请跑 `scripts/run-testbed.ps1` 重新确认位置 ID 与容器。

---

## 七、复用 HMCL 组件

`FLFComponents` 把常用 HMCL 组件包了一层，保证外观与启动器一致：

| 方法 | 对应 HMCL 组件 | 说明 |
|------|----------------|------|
| `title(text)` / `title(text, help)` | `ComponentList.createComponentListTitle` | 分区标题 |
| `card(nodes...)` | `ComponentList` | 圆角卡片容器 |
| `sublist(title, nodes...)` | `ComponentSublist` | 带标题的卡片 |
| `sublist(title, subtitle, nodes...)` | `ComponentSublist` | 带副标题 |
| `item(title, icon, action)` | `AdvancedListItem` | 侧栏/列表行 |
| `classTitle(text)` | `ClassTitle` | 粗体分组标题 |
| `label(text)` | `Label` | 普通文本 |
| `button(text, action)` | `JFXButton`（`dialog-accept`） | 主操作按钮 |
| `linkButton(text, action)` | `JFXButton`（`dialog-cancel`） | 次要按钮 |
| `column(nodes...)` | `VBox`（内边距 10、间距 10） | 页面主体 |
| `separator()` | `Separator` | 分割线 |
| `grow(node)` / `fillWidth(node)` | `VBox.setVgrow` / `maxWidth` | 布局辅助 |

如果想直接用 HMCL 的组件（`LineSelectButton`、`AdvancedListBox`、`SpinnerPane`…），
因为它们就在 HMCL jar 里，`import` 即可——参考 `mods/flf-test` 和 `extensions/` 下业务模组的写法。

---

## 八、完整示例

`mods/flf-test` 是 API 的使用样例，覆盖侧栏、页面、设置区、位置 ID、数据提供器和钩子：

```java
FLFHMCLUIApi api = FLFHMCLUIApi.instance();

// 1. 侧栏
api.registerCategory("flf-test", "FLF 测试");
api.registerButton("flf-test", "test-info", "显示测试信息", SVG.INFO, () ->
        Controllers.dialog("...", "FLF 测试", MessageDialogPane.MessageType.INFO));

// 2. 页面
api.registerPage("flf-test:demo", () -> new FLFPage("FLF 演示页",
        FLFComponents.column(
                FLFComponents.title("由 FLFHMCL UI API 创建"),
                FLFComponents.card(FLFComponents.label("这个页面没有写任何 Mixin。")))));
api.registerPageButton("flf-test", "test-demo-page", "打开演示页", SVG.OPEN_IN_NEW, "flf-test:demo");

// 3. 设置区
api.registerSettingsSection(SettingsArea.LAUNCHER, "FLF 测试设置",
        FLFComponents.card(FLFComponents.label("启动器 → 通用设置")));
api.registerSettingsSection(SettingsArea.GAME, "FLF 测试设置",
        FLFComponents.card(FLFComponents.label("游戏 / 实例设置")));

// 4. 页面钩子
api.onPageCreated(LauncherSettingsPage.class, page -> { /* 页面出现时执行一次 */ });
```

调试：`-Dflf.test.openSettings=true` 会在启动后立即构造设置页，便于验证设置区注入。

---

## 九、已验证与限制

| 项 | 状态 |
|----|------|
| HMCL 3.16.4 | ✅ 侧栏、自定义页面、5 个设置区、位置 ID / 槽位、数据提供器与执行器 |
| 移除/更新已注册内容 | ❌ 未提供 |
| 侧栏插入位置 | ⚠️ 只支持追加到末尾 |
| 新增设置页 tab | ❌ 未提供（`LauncherSettingsPage` 的 tab 是 HMCL 内部结构） |
| 其他设置页（外观/下载） | ⚠️ 需用 `onPageCreated` 自行找容器 |

HMCL 内部类结构变化会影响这些注入点；升级 HMCL 后请重新跑一遍
`mods/flf-test` 的四个示例并检查启动日志。

---

## 十、依赖与事件

`flf-ui-api` 从 2.2.0 起依赖核心 `flf-api`：

- 侧栏分类内部改用核心的 `Registry` 存储（公开方法签名不变）；
- 页面创建 / 导航通过核心的 `FLFEvent` 派发，可以用事件替代自己的 Mixin：

```java
UiEvents.PAGE_CREATED.register(page -> { /* 每个页面实例一次 */ });
UiEvents.PAGE_NAVIGATED.register(page -> { /* 每次导航 */ });
```

`fabric.mod.json` 里的依赖：

```json
"depends": { "flf-api": ">=0.1.0", "fabricloader": ">=0.16.0" }
```

其余公开 API（`FLFHMCLUIApi`、`FLFPage`、`FLFComponents`）保持不变。