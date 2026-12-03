package com.hibernet.flfmod.uiapi;

import com.hibernet.flfmod.api.ModIds;
import com.hibernet.flfmod.api.registry.Identifier;
import com.hibernet.flfmod.api.registry.Registries;
import com.hibernet.flfmod.api.registry.Registry;
import com.hibernet.flfmod.api.registry.RegistryKey;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.layout.Pane;
import org.jackhuang.hmcl.ui.Controllers;
import org.jackhuang.hmcl.ui.SVG;
import org.jackhuang.hmcl.ui.construct.AdvancedListBox;
import org.jackhuang.hmcl.ui.construct.AdvancedListItem;
import org.jackhuang.hmcl.ui.construct.ComponentList;
import org.jackhuang.hmcl.ui.main.AboutPage;
import org.jackhuang.hmcl.ui.main.DownloadSettingsPage;
import org.jackhuang.hmcl.ui.main.HelpPage;
import org.jackhuang.hmcl.ui.main.SettingsPage;
import org.jackhuang.hmcl.util.i18n.I18n;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/// FLFHMCL UI API —— 把 Fabric mod 的入口挂到 HMCL 界面上。
///
/// <p>三类能力：</p>
/// <ol>
///   <li><b>侧栏</b>：注册分类、按钮、自定义条目（{@link #registerCategory} / {@link #registerButton} / {@link #registerItem}）；</li>
///   <li><b>页面</b>：注册页面工厂并用 {@link #openPage(String)} 打开（{@link FLFPage} 可包装任意内容）；</li>
///   <li><b>设置区</b>：往 HMCL 现成的设置页里追加分组（{@link #registerSettingsSection}）；</li>
///   <li><b>位置</b>：每个页面有稳定的 {@link UiLocations} 位置 ID，用 {@link #onPage} /
///       {@link #inject} 往任意原生页面的槽位注入；</li>
///   <li><b>数据</b>：{@link #registerDataProvider} / {@link #registerInitializer} 提供当前值与初始值，
///       {@link #registerExecutor} 把动作和页面解耦；</li>
///   <li><b>钩子</b>：监听任意界面被创建/打开（{@link #onPageCreated}），向已有页面里追加组件。</li>
/// </ol>
///
/// <p>注入点由本 mod 的 Mixin 提供，调用方不需要自己写 Mixin：</p>
/// <ul>
///   <li>{@code RootPage$Skin} 构造完成 → 把注册的侧栏内容追加进 {@link AdvancedListBox}；</li>
///   <li>{@code DecoratorAnimatedPage} 构造完成、{@code DecoratorController.navigate} 被调用 → 派发页面钩子。</li>
/// </ul>
///
/// <p>线程约定：所有方法都可以在任意线程调用；涉及界面的操作会自动切到 JavaFX 线程。</p>
public final class FLFHMCLUIApi {

    private static final Logger LOG = LogManager.getLogger(FLFHMCLUIApi.class);

    private static final FLFHMCLUIApi INSTANCE = new FLFHMCLUIApi();

    public static FLFHMCLUIApi instance() {
        return INSTANCE;
    }

    // ==================== 数据模型 ====================

    /// 侧栏中的一个条目。`node` 非空时直接使用该节点，否则按 icon/title 创建 {@link AdvancedListItem}。
    public static final class Entry {
        private final String id;
        private final String title;
        private final SVG icon;
        private final Node iconNode;
        private final Node node;
        private final Runnable action;
        private final String pageId;

        private Entry(String id, String title, SVG icon, Node iconNode, Node node, Runnable action, String pageId) {
            this.id = id;
            this.title = title;
            this.icon = icon;
            this.iconNode = iconNode;
            this.node = node;
            this.action = action;
            this.pageId = pageId;
        }

        public String id() {
            return id;
        }

        public String title() {
            return title;
        }

        public Node node() {
            return node;
        }
    }

    /// 侧栏分类（对应 HMCL 侧栏里的一条灰色分组标题）。
    public static final class Category {
        private final String id;
        private final String name;
        private final List<Entry> entries = new ArrayList<>();

        private Category(String id, String name) {
            this.id = id;
            this.name = name;
        }

        public String id() {
            return id;
        }

        public String name() {
            return name;
        }

        public synchronized List<Entry> entries() {
            return List.copyOf(entries);
        }
    }

    /// 页面钩子：只在类型匹配的页面第一次出现时执行一次。
    private static final class Hook {
        final Class<?> type;
        final Consumer<Node> action;

        @SuppressWarnings("unchecked")
        Hook(Class<?> type, Consumer<?> action) {
            this.type = type;
            this.action = (Consumer<Node>) action;
        }
    }

    /// 一个待应用的位置注入。
    private record Injection(String slot, UiPlacement placement, Supplier<? extends Node> content) {
    }

    /// 可以直接追加“设置分组”的 HMCL 设置页。
    ///
    /// <p>追加的内容会接在页面原有分组的末尾，并使用 HMCL 自己的分区标题样式。</p>
    public enum SettingsArea {
        /// 启动器设置 → 通用（{@code SettingsPage}，即“更新/语言/杂项”那一页）。
        LAUNCHER(SettingsPage.class, "启动器通用设置"),
        /// 下载设置页（{@code DownloadSettingsPage}：下载源、并发、缓存）。
        DOWNLOAD(DownloadSettingsPage.class, "下载设置"),
        /// 关于页（{@code AboutPage}：版本、协议、致谢）。
        ABOUT(AboutPage.class, "关于"),
        /// 帮助页（{@code HelpPage}）。
        HELP(HelpPage.class, "帮助"),
        /// 游戏设置：3.16 是 {@code ui.game.GameSettingsPage}，
        /// 3.14/3.15 是 {@code ui.versions.VersionSettingsPage}；用类名匹配避免
        /// 编译期引用 3.14 不存在的类。
        GAME("游戏/实例设置",
                "org.jackhuang.hmcl.ui.game.GameSettingsPage",
                "org.jackhuang.hmcl.ui.versions.VersionSettingsPage");

        private final List<String> pageClassNames;
        private final String displayName;

        SettingsArea(Class<?> pageType, String displayName) {
            this.pageClassNames = List.of(pageType.getName());
            this.displayName = displayName;
        }

        SettingsArea(String displayName, String... pageClassNames) {
            this.pageClassNames = List.of(pageClassNames);
            this.displayName = displayName;
        }

        /// 兼容旧调用：返回第一个当前 HMCL 存在的页面类；不存在时返回 null。
        public Class<?> pageType() {
            for (String name : pageClassNames) {
                try {
                    return Class.forName(name);
                } catch (ClassNotFoundException ignored) {
                }
            }
            return null;
        }

        public boolean matches(Object page) {
            if (page == null) {
                return false;
            }
            for (Class<?> type = page.getClass(); type != null && type != Object.class;
                 type = type.getSuperclass()) {
                for (String name : pageClassNames) {
                    if (type.getName().equals(name)) {
                        return true;
                    }
                }
            }
            return false;
        }

        public String displayName() {
            return displayName;
        }
    }

    /// 一个待追加的设置分组。
    private record Section(String title, Supplier<? extends Node> content, boolean top) {
        Section(String title, Supplier<? extends Node> content) {
            this(title, content, false);
        }
    }

    // ==================== 状态 ====================

    private final Registry<Category> categories = Registries.track(
            Registry.create(RegistryKey.of("flf:ui_categories", categoryClass())));
    private final Map<String, Supplier<? extends Node>> pages = new LinkedHashMap<>();
    private final Map<SettingsArea, List<Section>> settingsSections = new EnumMap<>(SettingsArea.class);
    private final List<Hook> hooks = new CopyOnWriteArrayList<>();

    /// 位置 ID → 页面钩子。
    private final Map<Identifier, List<Consumer<Node>>> idHooks = new ConcurrentHashMap<>();
    /// 位置 ID → 数据提供器 / 初始化器 / 执行器。
    private final Map<Identifier, List<UiDataProvider>> dataProviders = new ConcurrentHashMap<>();
    private final Map<Identifier, List<UiInitializer>> initializers = new ConcurrentHashMap<>();
    private final Map<Identifier, UiExecutor> executors = new ConcurrentHashMap<>();
    /// 位置 ID → 预登记的注入（页面尚未出现时先缓存）。
    private final Map<Identifier, List<Injection>> pendingInjections = new ConcurrentHashMap<>();
    /// 页面实例 → 稳定的位置 ID。
    private final Map<Node, Identifier> pageIds = Collections.synchronizedMap(new WeakHashMap<>());
    /// 页面实例 → 注入上下文（数据提供器写入的值在这里保留）。
    private final Map<Node, UiContext> contexts = Collections.synchronizedMap(new WeakHashMap<>());
    /// 页面实例 → 已执行过的初始化器（避免重建时覆盖用户值）。
    private final Map<Node, Set<UiInitializer>> initialized = Collections.synchronizedMap(new WeakHashMap<>());

    /// 已创建页面的内容容器（弱引用，页面被回收后自动移除）。
    private final Map<Node, Pane> livePages = Collections.synchronizedMap(new WeakHashMap<>());
    /// 已经追加过哪些分组，避免重复追加。
    private final Map<Node, Set<Section>> appliedSections = Collections.synchronizedMap(new WeakHashMap<>());
    private final Set<Node> dispatched = Collections.newSetFromMap(new IdentityHashMap<>());

    private volatile AdvancedListBox sidebar;
    private volatile boolean applied;
    private volatile boolean categoriesApplied;
    private volatile boolean legacyApplied;

    private FLFHMCLUIApi() {
    }

    // ==================== 侧栏：注册 ====================

    /// 注册一个侧栏分类。重复 id 时返回已有分类。
    public synchronized Category registerCategory(String id, String name) {
        Identifier key = categoryKey(id);
        Category existing = categories.get(key).orElse(null);
        if (existing != null) {
            if (!existing.name().equals(name)) {
                LOG.info("[FLF-UIApi] 侧栏分类 {} 已存在，多个 mod 共用（显示名保持「{}」）", id, existing.name());
            }
            return existing;
        }
        Category category = new Category(id, name);
        categories.register(key, category);
        if (applied) {
            appendCategory(category);
        }
        return category;
    }

    /// 外部 id → 注册表 id：命名空间固定为当前 mod，路径做一次合法化。
    private static Identifier categoryKey(String id) {
        String path = id == null ? "unnamed" : id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
        return Identifier.of(ModIds.current(), path.isEmpty() ? "unnamed" : path);
    }

    /// 页面 id 必须带当前 mod 的命名空间。
    private static String requireNamespaced(String value) {
        if (value == null || value.indexOf(':') < 0) {
            throw new IllegalArgumentException("页面 id 必须带 mod 命名空间（例如 modid:demo）: " + value);
        }
        Identifier id = Identifier.parse(value);
        String modId = ModIds.current();
        if (!id.namespace().equals(modId)) {
            throw new IllegalArgumentException("页面 id 命名空间必须为 " + modId + ": " + value);
        }
        return value;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Class<Category> categoryClass() {
        return (Class) Category.class;
    }

    /// 注册一个普通按钮（点击执行 action）。
    public Entry registerButton(String categoryId, String buttonId, String title, Runnable action) {
        return registerButton(categoryId, buttonId, title, (SVG) null, action);
    }

    /// 注册一个带 HMCL 内置图标（{@link SVG}）的按钮。
    public Entry registerButton(String categoryId, String buttonId, String title, SVG icon, Runnable action) {
        return addEntry(categoryId, new Entry(buttonId, title, icon, null, null, action, null));
    }

    /// 注册一个带自定义图标节点的按钮。
    public Entry registerButton(String categoryId, String buttonId, String title, Node icon, Runnable action) {
        return addEntry(categoryId, new Entry(buttonId, title, null, icon, null, action, null));
    }

    /// 注册一个“点击打开已注册页面”的按钮。
    public Entry registerPageButton(String categoryId, String buttonId, String title, SVG icon, String pageId) {
        return addEntry(categoryId, new Entry(buttonId, title, icon, null, null, null, requireNamespaced(pageId)));
    }

    /// 注册无图标页面按钮（由 API 统一提供默认图标）。
    public Entry registerPageButton(String categoryId, String buttonId, String title, String pageId) {
        return registerPageButton(categoryId, buttonId, title, SVG.PUBLIC, pageId);
    }

    /// 直接挂一个自定义节点（例如自己配置过的 {@link AdvancedListItem}）。
    public Entry registerItem(String categoryId, Node node) {
        return addEntry(categoryId, new Entry(null, null, null, null, node, null, null));
    }

    private Entry addEntry(String categoryId, Entry entry) {
        Category category;
        synchronized (this) {
            category = categories.get(categoryKey(categoryId)).orElse(null);
        }
        if (category == null) {
            throw new IllegalArgumentException("未注册的侧栏分类: " + categoryId
                    + "（请先调用 registerCategory）");
        }
        synchronized (category) {
            if (entry.id() != null) {
                for (Entry existing : category.entries) {
                    if (entry.id().equals(existing.id())) {
                        LOG.warn("[FLF-UIApi] 侧栏条目 id 冲突，忽略后注册者: {} / {}", categoryId, entry.id());
                        return existing;
                    }
                }
            }
            category.entries.add(entry);
        }
        if (applied) {
            appendEntry(entry);
        }
        return entry;
    }

    // ==================== 页面 ====================

    /// 注册一个页面工厂。打开时每次调用工厂创建新实例。
    public synchronized void registerPage(String pageId, Supplier<? extends Node> supplier) {
        pageId = requireNamespaced(pageId);
        if (pages.containsKey(pageId)) {
            LOG.warn("[FLF-UIApi] 页面 id 已被注册，忽略后注册者: {}", pageId);
            return;
        }
        pages.put(pageId, supplier);
    }

    public synchronized boolean hasPage(String pageId) {
        return pages.containsKey(pageId);
    }

    /// 打开已注册页面。返回 false 表示没有注册该 id。
    public boolean openPage(String pageId) {
        Supplier<? extends Node> supplier;
        synchronized (this) {
            supplier = pages.get(pageId);
        }
        if (supplier == null) {
            LOG.warn("[FLF-UIApi] 打开页面失败，未注册: {}", pageId);
            return false;
        }

        Runnable task = () -> {
            try {
                Node node = supplier.get();
                if (node == null) {
                    LOG.warn("[FLF-UIApi] 页面工厂返回 null: {}", pageId);
                    return;
                }
                Controllers.navigate(node);
                LOG.debug("[FLF-UIApi] 已打开页面: {}", pageId);
            } catch (Throwable t) {
                LOG.error("[FLF-UIApi] 打开页面失败: " + pageId, t);
            }
        };
        runOnFx(task);
        return true;
    }

    /// 直接导航到任意页面节点（不注册）。
    public void navigate(Node page) {
        if (page != null) {
            runOnFx(() -> Controllers.navigate(page));
        }
    }

    // ==================== 页面钩子 ====================

    /// 当某个界面第一次被创建/打开时执行 hook。
    ///
    /// <p>匹配规则是 {@code pageType.isInstance(page)}，因此可以监听接口或基类。
    /// hook 在 JavaFX 线程上执行；同一个页面实例只会触发一次。</p>
    ///
    /// @param pageType 关注的页面类型，例如 {@code LauncherSettingsPage.class}
    /// @param hook     拿到页面实例后追加/修改组件
    public <T extends Node> void onPageCreated(Class<T> pageType, Consumer<T> hook) {
        if (pageType == null || hook == null) {
            throw new NullPointerException("pageType / hook 不能为空");
        }
        hooks.add(new Hook(pageType, hook));
    }

    // ==================== 位置 ID / 注入 ====================

    /// 页面的稳定位置 ID（例如 {@code hmcl:settings.download}）。
    public Identifier pageId(Node page) {
        if (page == null) {
            return UiLocations.pageId(null);
        }
        return pageIds.computeIfAbsent(page, UiLocations::pageId);
    }

    /// 给原生/自定义页面类绑定位置 ID。未绑定时使用内置表或类名回退。
    public void registerPageLocation(Class<?> pageType, Identifier id) {
        UiLocations.bind(pageType, id);
    }

    /// 槽位 ID：`<page-id>.<slot>`，例如 `hmcl:settings.download.content`。
    public Identifier slotId(Identifier pageId, String slot) {
        return UiLocations.slotId(pageId, slot);
    }

    /// 页面内容容器；页面未就绪时可能为 null。
    public Pane contentContainer(Node page) {
        if (page == null) {
            return null;
        }
        return livePages.get(page);
    }

    /// 按位置 ID 监听页面第一次创建。hook 在 FX 线程执行。
    public void onPage(Identifier pageId, Consumer<Node> hook) {
        if (pageId == null || hook == null) {
            throw new NullPointerException("pageId / hook 不能为空");
        }
        idHooks.computeIfAbsent(pageId, k -> new CopyOnWriteArrayList<>()).add(hook);
    }

    /// 注册数据提供器：页面容器就绪后、hook 之前执行，可写当前值。
    public void registerDataProvider(Identifier pageId, UiDataProvider provider) {
        if (pageId == null || provider == null) {
            throw new NullPointerException("pageId / provider 不能为空");
        }
        dataProviders.computeIfAbsent(pageId, k -> new CopyOnWriteArrayList<>()).add(provider);
    }

    /// 注册初始化器：页面第一次创建时执行一次，用来写默认值/初始值。
    public void registerInitializer(Identifier pageId, UiInitializer initializer) {
        if (pageId == null || initializer == null) {
            throw new NullPointerException("pageId / initializer 不能为空");
        }
        initializers.computeIfAbsent(pageId, k -> new CopyOnWriteArrayList<>()).add(initializer);
    }

    /// 注册执行器：动作与具体页面节点解耦，页面重建后仍可复用。
    public void registerExecutor(Identifier id, UiExecutor executor) {
        if (id == null || executor == null) {
            throw new NullPointerException("id / executor 不能为空");
        }
        executors.put(id, executor);
    }

    /// 在当前页面上下文里执行已注册的执行器。
    public boolean execute(Identifier id, Node page) {
        UiExecutor executor = executors.get(id);
        if (executor == null) {
            LOG.warn("[FLF-UIApi] 未注册的 UI 执行器: {}", id);
            return false;
        }
        runOnFx(() -> {
            try {
                executor.execute(context(page, UiLocations.SLOT_CONTENT));
            } catch (Throwable t) {
                LOG.error("[FLF-UIApi] UI 执行器失败: " + id, t);
            }
        });
        return true;
    }

    /// 构造页面上下文；同一页面实例复用同一个上下文，数据提供器写入的值可被后续
    /// 执行器/hook 读到。
    public UiContext context(Node page, String slot) {
        if (page == null) {
            return new UiContext(null, UiLocations.pageId(null), slot, null);
        }
        synchronized (contexts) {
            UiContext existing = contexts.get(page);
            if (existing != null && (existing.container() != null || contentContainer(page) == null)) {
                return existing;
            }
            UiContext created = new UiContext(page, pageId(page), slot, contentContainer(page));
            contexts.put(page, created);
            return created;
        }
    }

    /// 往指定页面的槽位追加节点（页面还没出现时先缓存）。
    public void inject(Identifier pageId, String slot, Node node) {
        inject(pageId, slot, UiPlacement.BOTTOM, () -> node);
    }

    public void inject(Identifier pageId, String slot, UiPlacement placement, Node node) {
        inject(pageId, slot, placement, () -> node);
    }

    public void inject(Identifier pageId, String slot, Supplier<? extends Node> content) {
        inject(pageId, slot, UiPlacement.BOTTOM, content);
    }

    /// 位置注入主入口。`slot` 见 {@link UiLocations#SLOT_CONTENT} 等常量。
    public void inject(Identifier pageId, String slot, UiPlacement placement, Supplier<? extends Node> content) {
        if (pageId == null || content == null) {
            throw new NullPointerException("pageId / content 不能为空");
        }
        Injection injection = new Injection(slot == null ? UiLocations.SLOT_CONTENT : slot,
                placement == null ? UiPlacement.BOTTOM : placement, content);
        pendingInjections.computeIfAbsent(pageId, k -> new CopyOnWriteArrayList<>()).add(injection);
        runOnFx(() -> applyInjectionToLivePages(pageId, injection));
    }

    private void applyInjectionToLivePages(Identifier pageId, Injection injection) {
        List<Map.Entry<Node, Pane>> snapshot;
        synchronized (livePages) {
            snapshot = new ArrayList<>(livePages.entrySet());
        }
        for (Map.Entry<Node, Pane> entry : snapshot) {
            if (pageId.equals(pageId(entry.getKey()))) {
                applyInjection(entry.getKey(), entry.getValue(), injection);
            }
        }
    }

    private void applyInjection(Node page, Pane container, Injection injection) {
        try {
            Node node = injection.content().get();
            if (node == null) {
                return;
            }
            if (UiLocations.SLOT_SIDEBAR.equals(injection.slot()) && sidebar != null) {
                sidebar.add(node);
                LOG.info("[FLF-UIApi] 已注入侧栏槽位: {}", node.getClass().getSimpleName());
                return;
            }
            // 页面级槽位：header 顶插、footer/content 底插；更细的槽位可在
            // UiLocations 扩展后由页面自己的容器解析。
            boolean top = injection.placement() == UiPlacement.TOP
                    || UiLocations.SLOT_HEADER.equals(injection.slot());
            if (top) {
                container.getChildren().add(0, node);
            } else {
                container.getChildren().add(node);
            }
            LOG.info("[FLF-UIApi] 已注入 {}#{}: {}", pageId(page), injection.slot(),
                    node.getClass().getSimpleName());
        } catch (Throwable t) {
            LOG.error("[FLF-UIApi] 位置注入失败: " + injection.slot(), t);
        }
    }

    private void applyPendingInjections(Node page, Pane container) {
        Identifier id = pageId(page);
        List<Injection> pending = pendingInjections.get(id);
        if (pending == null || pending.isEmpty()) {
            return;
        }
        for (Injection injection : pending) {
            applyInjection(page, container, injection);
        }
    }

    private void dispatchDataProviders(Node page, Pane container, Identifier id) {
        UiContext context = context(page, UiLocations.SLOT_CONTENT);
        List<UiDataProvider> providers = dataProviders.get(id);
        if (providers != null) {
            for (UiDataProvider provider : providers) {
                try {
                    provider.provide(context);
                } catch (Throwable t) {
                    LOG.error("[FLF-UIApi] 数据提供器失败: " + id, t);
                }
            }
        }
        List<UiInitializer> pageInitializers = initializers.get(id);
        if (pageInitializers != null) {
            Set<UiInitializer> done = initialized.computeIfAbsent(page, k -> new HashSet<>());
            for (UiInitializer initializer : pageInitializers) {
                if (done.add(initializer)) {
                    try {
                        initializer.initialize(context);
                    } catch (Throwable t) {
                        LOG.error("[FLF-UIApi] 初始化器失败: " + id, t);
                    }
                }
            }
        }
    }

    /// 由 Mixin 调用：页面被创建或即将显示。
    ///
    /// <p>构造器阶段拿到的实例字段还没初始化，因此统一延迟到 FX 队列执行。</p>
    public void dispatchPageCreated(Node page) {
        dispatchPageCreated(page, null);
    }

    /// 同上，但由调用方明确给出“往哪里追加内容”的容器。
    ///
    /// <p>例如 {@code GameSettingsPage} 不是 {@code ScrollPane}，内容容器是它的私有
    /// {@code rootPane}，由对应的 Mixin 直接传进来。</p>
    public void dispatchPageCreated(Node page, Pane contentContainer) {
        dispatchPageCreated(page, contentContainer, 0);
    }

    private boolean hasSettingsSectionsFor(Node page) {
        synchronized (this) {
            for (Map.Entry<SettingsArea, List<Section>> entry : settingsSections.entrySet()) {
                if (!entry.getValue().isEmpty() && entry.getKey().matches(page)) {
                    return true;
                }
            }
        }
        return false;
    }

    /// 页面创建派发。部分页面（如 AboutPage 的 SpinnerPane）在构造返回时内容还没
    /// 装进 `content`，此时容器为 null；这里在 FX 队列里轮询最多 80 个脉冲，拿到
    /// 容器后再执行设置分组/hook，避免“节点被后续初始化覆盖”或静默丢失。
    private void dispatchPageCreated(Node page, Pane contentContainer, int attempt) {
        if (page == null) {
            return;
        }
        // 关键：即使当前已经在 FX 线程（构造器里的注入就是这种情况），也必须把派发
        // 排到事件队列末尾。否则页面构造尚未完成、FXML/initialize() 还没跑，
        // 此时往容器里塞的节点会被后续初始化整体覆盖。
        Runnable task = () -> {
            if (dispatched.contains(page)) {
                return;
            }
            Pane container = contentContainer != null
                    ? contentContainer
                    : FLFComponents.contentContainer(page);
            int maxAttempts = hasSettingsSectionsFor(page) ? 600 : 80;
            if (container == null && attempt < maxAttempts) {
                dispatchPageCreated(page, null, attempt + 1);
                return;
            }
            if (!dispatched.add(page)) {
                return;
            }
            try {
                UiEvents.PAGE_CREATED.invoker().onCreated(page);
            } catch (Throwable t) {
                LOG.error("[FLF-UIApi] 页面事件监听器异常", t);
            }
            if (container != null) {
                livePages.put(page, container);
            }
            Identifier id = pageId(page);
            dispatchDataProviders(page, container, id);
            if (container != null) {
                applyPendingInjections(page, container);
            }
            applySettingsSections(page, container);
            for (Consumer<Node> hook : idHooks.getOrDefault(id, List.of())) {
                try {
                    hook.accept(page);
                } catch (Throwable t) {
                    LOG.error("[FLF-UIApi] 位置钩子执行失败: " + id, t);
                }
            }
            for (Hook hook : hooks) {
                if (!hook.type.isInstance(page)) {
                    continue;
                }
                try {
                    hook.action.accept(page);
                } catch (Throwable t) {
                    LOG.error("[FLF-UIApi] 页面钩子执行失败: " + page.getClass().getName(), t);
                }
            }
        };
        try {
            Platform.runLater(task);
        } catch (IllegalStateException toolkitNotReady) {
            // 单元测试 / 极早期调用：退回同步执行。
            task.run();
        }
    }

    // ==================== 设置区追加 ====================

    /// 往 HMCL 现成设置页的末尾追加一个分组。
    ///
    /// <pre>{@code
    /// api.registerSettingsSection(SettingsArea.LAUNCHER, "我的设置",
    ///         FLFComponents.card(FLFComponents.label("hello")));
    /// }</pre>
    ///
    /// @param area   目标设置页
    /// @param title  分组标题（会按 i18n key 尝试翻译）
    /// @param content 分组内容；如果本身就是 `ComponentList` 就直接使用，否则自动包一层卡片
    public void registerSettingsSection(SettingsArea area, String title, Node content) {
        registerSettingsSection(area, title, () -> content);
    }

    /// 把设置分组插到目标设置页顶部。适合需要在页面打开时立刻可见、
    /// 不能依赖用户滚到底部的模块（例如多线程下载）。
    public void registerSettingsSectionAtTop(SettingsArea area, String title, Node content) {
        registerSettingsSectionAtTop(area, title, () -> content);
    }

    public void registerSettingsSectionAtTop(SettingsArea area, String title,
                                             Supplier<? extends Node> content) {
        if (area == null || title == null || content == null) {
            throw new NullPointerException("area / title / content 不能为空");
        }
        Section section = new Section(title, content, true);
        synchronized (this) {
            settingsSections.computeIfAbsent(area, k -> new ArrayList<>()).add(section);
        }
        LOG.debug("[FLF-UIApi] 已登记顶部设置分组: {} / {}", area.displayName(), title);
        runOnFx(() -> applySectionToLivePages(area, section));
    }

    /// 同上，内容延迟创建（页面每次创建时调用一次，适合有状态的组件）。
    ///
    /// <p>如果目标页面已经存在（比如启动时 HMCL 已经建好了游戏设置页），
    /// 新登记的分组会立刻补加到现有页面上。</p>
    public void registerSettingsSection(SettingsArea area, String title, Supplier<? extends Node> content) {
        if (area == null || title == null || content == null) {
            throw new NullPointerException("area / title / content 不能为空");
        }
        Section section = new Section(title, content);
        synchronized (this) {
            settingsSections.computeIfAbsent(area, k -> new ArrayList<>()).add(section);
        }
        LOG.debug("[FLF-UIApi] 已登记设置分组: {} / {}", area.displayName(), title);
        runOnFx(() -> applySectionToLivePages(area, section));
    }

    /// 把新登记的分组补加到已经存在的页面实例上。
    private void applySectionToLivePages(SettingsArea area, Section section) {
        List<Map.Entry<Node, Pane>> snapshot;
        synchronized (livePages) {
            snapshot = new ArrayList<>(livePages.entrySet());
        }
        for (Map.Entry<Node, Pane> entry : snapshot) {
            if (area.matches(entry.getKey())) {
                applySection(entry.getKey(), entry.getValue(), section);
            }
        }
    }

    private void applySettingsSections(Node page, Pane container) {
        if (container == null) {
            return;
        }
        List<Section> pending = new ArrayList<>();
        synchronized (this) {
            for (Map.Entry<SettingsArea, List<Section>> entry : settingsSections.entrySet()) {
                if (entry.getKey().matches(page)) {
                    pending.addAll(entry.getValue());
                }
            }
        }
        for (Section section : pending) {
            applySection(page, container, section);
        }
    }

    private void applySection(Node page, Pane container, Section section) {
        if (container == null) {
            return;
        }
        Set<Section> applied;
        synchronized (appliedSections) {
            applied = appliedSections.computeIfAbsent(page, k -> new HashSet<>());
        }
        synchronized (applied) {
            if (!applied.add(section)) {
                return;
            }
        }
        try {
            Node content = section.content().get();
            if (content == null) {
                return;
            }
            Node body = content instanceof ComponentList ? content : FLFComponents.card(content);
            var titleNode = ComponentList.createComponentListTitle(resolveName(section.title()));
            if (section.top()) {
                container.getChildren().addAll(0, List.of(titleNode, body));
            } else {
                container.getChildren().addAll(titleNode, body);
            }
            LOG.info("[FLF-UIApi] 已向 {} 追加设置分组: {}", page.getClass().getSimpleName(), section.title());
        } catch (Throwable t) {
            LOG.error("[FLF-UIApi] 追加设置分组失败: " + section.title(), t);
        }
    }

    // ==================== 由 Mixin 调用的侧栏注入 ====================

    /// 把已注册内容注入侧栏。由 {@code RootPage$Skin} 构造完成后调用。
    public void attachSidebar(AdvancedListBox box) {
        if (box == null) {
            return;
        }
        sidebar = box;
        applied = true;
        applyAll();
        LOG.info("[FLF-UIApi] 侧栏注入完成: {} 个分类", getCategoryCount());
    }

    /// 兼容旧接口。
    public void applyToExistingSidebar(AdvancedListBox box) {
        attachSidebar(box);
    }

    private void applyAll() {
        List<Category> snapshot;
        synchronized (this) {
            snapshot = getCategories();
        }
        for (Category category : snapshot) {
            List<Entry> entries;
            synchronized (category) {
                entries = List.copyOf(category.entries);
            }
            if (entries.isEmpty()) {
                continue;
            }
            if (Platform.isFxApplicationThread()) {
                writeCategory(category, entries);
            } else {
                Platform.runLater(() -> writeCategory(category, entries));
            }
        }
        categoriesApplied = true;
        legacyApplied = true;
    }

    private void writeCategory(Category category, List<Entry> entries) {
        AdvancedListBox box = sidebar;
        if (box == null) {
            return;
        }
        box.startCategory(resolveName(category.name()).toUpperCase(Locale.ROOT));
        for (Entry entry : entries) {
            box.add(toNode(entry));
        }
    }

    private void appendCategory(Category category) {
        List<Entry> entries;
        synchronized (category) {
            entries = List.copyOf(category.entries);
        }
        if (entries.isEmpty()) {
            return;
        }
        runOnFx(() -> writeCategory(category, entries));
    }

    private void appendEntry(Entry entry) {
        runOnFx(() -> {
            AdvancedListBox box = sidebar;
            if (box != null) {
                box.add(toNode(entry));
            }
        });
    }

    private Node toNode(Entry entry) {
        if (entry.node != null) {
            return entry.node;
        }
        AdvancedListItem item = new AdvancedListItem();
        item.getStyleClass().add("navigation-drawer-item");
        if (entry.title != null) {
            item.setTitle(resolveName(entry.title));
        }
        if (entry.icon != null) {
            item.setLeftIcon(entry.icon);
        } else if (entry.iconNode != null) {
            item.setLeftGraphic(entry.iconNode);
        }
        Runnable action = entry.action;
        if (action != null) {
            item.setOnAction(e -> action.run());
        } else if (entry.pageId != null) {
            item.setOnAction(e -> openPage(entry.pageId));
        }
        return item;
    }

    // ==================== 查询 / 兼容接口 ====================

    public synchronized int getCategoryCount() {
        return categories.size();
    }

    public synchronized int getPendingButtonCount() {
        int count = 0;
        for (Category category : getCategories()) {
            count += category.entries().size();
        }
        return count;
    }

    public synchronized List<Category> getCategories() {
        return categories.entries().stream().map(Registry.Entry::value).toList();
    }

    public List<Entry> getEntries(String categoryId) {
        Category category;
        synchronized (this) {
            category = categories.get(categoryKey(categoryId)).orElse(null);
        }
        return category != null ? category.entries() : List.of();
    }

    public boolean isApplied() {
        return applied;
    }

    public void markApplied() {
        applied = true;
    }

    /// i18n 解析：命中语言文件则翻译，否则原样返回。
    public String resolveName(String name) {
        if (name == null) {
            return "";
        }
        try {
            String translated = I18n.i18n(name);
            return translated != null ? translated : name;
        } catch (Throwable ignored) {
            return name;
        }
    }

    // ==================== 工具 ====================

    private static void runOnFx(Runnable task) {
        if (Platform.isFxApplicationThread()) {
            task.run();
        } else {
            Platform.runLater(() -> {
                try {
                    task.run();
                } catch (Throwable ignored) {
                    // 已经由具体调用点记录日志
                }
            });
        }
    }

    /// 旧 API 兼容：分类计数之外的自检信息，便于调试。
    @Override
    public String toString() {
        return "FLFHMCLUIApi[categories=" + getCategoryCount()
                + ", pages=" + pages.size()
                + ", hooks=" + hooks.size()
                + ", applied=" + applied + "]";
    }
}
