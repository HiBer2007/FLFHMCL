package com.hibernet.flfmod.uiapi;

import javafx.application.Platform;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import net.fabricmc.loader.impl.util.log.Log;
import net.fabricmc.loader.impl.util.log.LogCategory;
import org.jackhuang.hmcl.ui.Controllers;
import org.jackhuang.hmcl.ui.construct.AdvancedListBox;
import org.jackhuang.hmcl.ui.main.RootPage;
import org.jackhuang.hmcl.ui.decorator.DecoratorAnimatedPage;
import org.jackhuang.hmcl.ui.decorator.DecoratorPage;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

/// FLFHMCL UI API —— Fabric mod 可调用的注册中心。
/// 
/// <p>
/// 允许其他 Fabric mod 通过此 API 在 HMCL 主界面左侧注册
/// 新的按钮、分类、UI 界面。所有操作自动在 JavaFX 线程执行。
/// </p>
/// 
/// <h3>使用示例</h3>
/// <pre>{@code
/// // 注册一个新分类和一个页面
/// FLFHMCLUIApi api = FLFHMCLUIApi.instance();
/// api.registerCategory("tools", "工具");
/// api.registerPage("tools", "nbt-editor", "NBT 编辑器",
///     () -> new NBTEditorPage());
///
/// // 在已有分类"tool"中添加按钮
/// api.registerButton("tools", "my-button", "我的功能",
///     () -> Controllers.navigate(new MyCustomPage()));
/// }</pre>
public final class FLFHMCLUIApi {

    private static final FLFHMCLUIApi INSTANCE = new FLFHMCLUIApi();

    /// 已注册的分类（线程安全，供 Mixin / 轮询两条注入路径并发读取）
    private final List<CategoryEntry> categories = new CopyOnWriteArrayList<>();
    /// 待注入到侧栏的按钮
    private final List<ButtonEntry> pendingButtons = new CopyOnWriteArrayList<>();
    /// 待注入的自定义页面
    private final Map<String, Supplier<DecoratorAnimatedPage>> pendingPages = new ConcurrentHashMap<>();
    /// 是否已经完成侧栏注入（避免 Mixin 与轮询重复注入）
    private volatile boolean applied;


    /// 轻量日志——不依赖 Fabric LogCategory.create() 避免 <clinit> 中 NPE
    private static void log(String fmt, Object... args) {
        System.out.println("[FLF-UIApi] " + String.format(fmt, args));
    }

    private FLFHMCLUIApi() {
        // 自举注册演示项
        registerCategory("flf-tools", "FLF 工具");
        registerButton("flf-tools", "flf-demo", "FLF 演示",
            () -> Controllers.dialog("FLFHMCL UI API v2.4 — 侧栏注入成功！",
                "FLFHMCL UI API",
                org.jackhuang.hmcl.ui.construct.MessageDialogPane.MessageType.INFO));
    }

    /// 获取单例。
    public static FLFHMCLUIApi instance() { return INSTANCE; }

    // ==================== 注册 API ====================

    /// 注册一个左侧分类（如"工具"、"插件"等）。
    /// 
    /// @param id    唯一标识符
    /// @param name  显示名称（支持 i18n key）
    public void registerCategory(String id, String name) {
        categories.add(new CategoryEntry(id, name));
        log("Registered category: %s → '%s'", id, name);
    }

    /// 注册一个按钮到指定分类。
    /// 
    /// @param categoryId  目标分类 ID（需先 registerCategory）
    /// @param buttonId    按钮唯一标识符
    /// @param title       按钮文本
    /// @param action      点击时执行的动作（在 FX 线程中调用）
    public void registerButton(String categoryId, String buttonId, String title, Runnable action) {
        pendingButtons.add(new ButtonEntry(categoryId, buttonId, title, null, action));
        log("Registered button: %s/%s → '%s'", categoryId, buttonId, title);
    }

    /// 注册一个带图标的按钮到指定分类。
    /// 
    /// @param categoryId  目标分类 ID
    /// @param buttonId    按钮唯一标识符
    /// @param title       按钮文本
    /// @param iconPath    图标路径（如 "/assets/img/icon.png"）
    /// @param action      点击时执行的动作
    public void registerButton(String categoryId, String buttonId, String title, String iconPath, Runnable action) {
        pendingButtons.add(new ButtonEntry(categoryId, buttonId, title, iconPath, action));
        log("Registered button with icon: %s/%s → '%s'", categoryId, buttonId, title);
    }

    /// 注册一个自定义页面。
    /// 
    /// @param pageId   页面唯一标识符
    /// @param supplier 页面工厂（每次导航时创建新实例）
    public void registerPage(String pageId, Supplier<DecoratorAnimatedPage> supplier) {
        pendingPages.put(pageId, supplier);
        log("Registered page: %s", pageId);
    }

    /// 获取已注册的分类数量。
    public int getCategoryCount() { return categories.size(); }

    /// 获取待注册的按钮数量。
    public int getPendingButtonCount() { return pendingButtons.size(); }

    // ==================== Mixin 注入入口 ====================

    /// 当 MixinRootPage 检测到侧栏就绪时调用此方法。
    public void applyToExistingSidebar(AdvancedListBox sidebar) {
        if (applied) return;
        applied = true;

        for (CategoryEntry cat : categories) {
            sidebar.startCategory(resolveName(cat.name).toUpperCase(Locale.ROOT));
            for (ButtonEntry btn : pendingButtons) {
                if (btn.categoryId.equals(cat.id)) {
                    addButtonToSidebar(sidebar, btn);
                }
            }
        }

        log("Mixin: applied %d categories, %d buttons to sidebar.",
            categories.size(), pendingButtons.size());
    }

    private void addButtonToSidebar(AdvancedListBox sidebar, ButtonEntry btn) {
        var item = new org.jackhuang.hmcl.ui.construct.AdvancedListItem();
        item.setTitle(resolveName(btn.title));
        item.setOnAction(e -> {
            if (btn.action != null) Platform.runLater(btn.action);
        });
        item.getStyleClass().add("navigation-drawer-item");
        sidebar.add(item);
    }

    /// 内部数据类：分类定义
    public static final class CategoryEntry {
        public final String id, name;
        CategoryEntry(String id, String name) { this.id = id; this.name = name; }
    }

    /// 内部数据类：按钮定义
    public static final class ButtonEntry {
        public final String categoryId, buttonId, title, iconPath;
        public final Runnable action;
        ButtonEntry(String cid, String bid, String t, String ic, Runnable a) {
            categoryId = cid; buttonId = bid; title = t; iconPath = ic; action = a;
        }
    }

    // ==================== 公共访问方法 ====================

    /// 获取已注册的分类列表（供外部轮询使用）
    public List<CategoryEntry> getCategories() {
        return new ArrayList<>(categories);
    }

    /// 获取某分类下的按钮列表
    public List<ButtonEntry> getButtonsForCategory(CategoryEntry cat) {
        List<ButtonEntry> result = new ArrayList<>();
        for (ButtonEntry btn : pendingButtons) {
            if (btn.categoryId.equals(cat.id)) result.add(btn);
        }
        return result;
    }

    /// 获取分类的显示名称
    public String resolveCategoryName(CategoryEntry cat) {
        return resolveName(cat.name);
    }

    /// 获取按钮的显示名称
    public String resolveCategoryName(ButtonEntry btn) {
        return resolveName(btn.title);
    }

    /// 标记已应用（供外部轮询使用）
    public void markApplied() { applied = true; }

    /// 是否已应用
    public boolean isApplied() { return applied; }

    /// 解析名称（如果是 i18n key 则尝试国际化，否则直接使用）
    private String resolveName(String name) {
        try {
            return org.jackhuang.hmcl.util.i18n.I18n.i18n(name);
        } catch (Exception e) {
            return name;
        }
    }
}
