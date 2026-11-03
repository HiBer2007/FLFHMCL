package com.hibernet.flfmod.test;

import com.hibernet.flfmod.uiapi.FLFComponents;
import com.hibernet.flfmod.uiapi.FLFHMCLUIApi;
import com.hibernet.flfmod.uiapi.FLFPage;
import com.hibernet.flfmod.uiapi.FLFHMCLUIApi.SettingsArea;
import javafx.scene.control.Label;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.impl.util.log.Log;
import net.fabricmc.loader.impl.util.log.LogCategory;
import org.jackhuang.hmcl.Metadata;
import org.jackhuang.hmcl.ui.Controllers;
import org.jackhuang.hmcl.ui.SVG;
import org.jackhuang.hmcl.ui.construct.MessageDialogPane;
import org.jackhuang.hmcl.ui.main.LauncherSettingsPage;
import org.jackhuang.hmcl.ui.main.RootPage;

/// FLFHMCL 功能自测 mod：演示 UI API 的三种用法。
///
/// <ol>
///   <li>侧栏：注册分类 + 按钮；</li>
///   <li>页面：注册自定义页面并在按钮里打开；</li>
///   <li>钩子：监听 HMCL 已有界面被创建，往里追加内容或做检测。</li>
/// </ol>
public final class FLFTestModInitializer implements ModInitializer {

    private static final LogCategory LOG = LogCategory.create("FLF-Test");

    @Override
    public void onInitialize() {
        FLFHMCLUIApi api = FLFHMCLUIApi.instance();

        // ---------------------------------------------------------------- 侧栏
        api.registerCategory("flf-test", "FLF 测试");

        api.registerButton("flf-test", "test-info", "显示测试信息", SVG.INFO, () ->
                Controllers.dialog(
                        "=== FLFHMCL 测试信息 ===\n\n"
                                + "标题: " + Metadata.FULL_TITLE + "\n"
                                + "版本: " + Metadata.VERSION + "\n"
                                + "构建通道: " + Metadata.BUILD_CHANNEL,
                        "FLF 测试", MessageDialogPane.MessageType.INFO));

        api.registerButton("flf-test", "test-system", "系统信息", SVG.SETTINGS, () ->
                Controllers.dialog(
                        "Java: " + System.getProperty("java.version") + "\n"
                                + "OS: " + System.getProperty("os.name"),
                        "系统信息", MessageDialogPane.MessageType.INFO));

        // ---------------------------------------------------------------- 页面
        api.registerPage("flf-test:demo", () -> new FLFPage("FLF 演示页", FLFComponents.column(
                FLFComponents.title("由 FLFHMCL UI API 创建"),
                FLFComponents.card(
                        new Label("这个页面完全由 mod 提供，没有写任何 Mixin。"),
                        new Label("侧栏按钮 → openPage() → 页面工厂 → Controllers.navigate()。")),
                FLFComponents.sublist("复用 HMCL 组件",
                        FLFComponents.label("ComponentList / ComponentSublist / AdvancedListItem 都是 HMCL 自己的样式。")))));

        api.registerPageButton("flf-test", "test-demo-page", "打开演示页", SVG.OPEN_IN_NEW, "flf-test:demo");

        // ---------------------------------------------------------------- 设置区
        // 往 HMCL 现成的设置页末尾追加分组（不需要自己写 Mixin）
        api.registerSettingsSection(SettingsArea.LAUNCHER, "FLF 测试设置",
                FLFComponents.card(
                        FLFComponents.label("这一行来自 flf-test mod（启动器 → 通用设置）。"),
                        FLFComponents.label("由 registerSettingsSection(LAUNCHER, …) 注入。")));

        api.registerSettingsSection(SettingsArea.GAME, "FLF 测试设置",
                FLFComponents.card(
                        FLFComponents.label("这一行来自 flf-test mod（游戏 / 实例设置）。"),
                        FLFComponents.label("同一个接口同时覆盖全局预设和单实例设置。")));

        // ---------------------------------------------------------------- 钩子
        // 启动时 HMCL 会导航到 LauncherSettingsPage，可用来确认钩子生效。
        api.onPageCreated(LauncherSettingsPage.class, page ->
                Log.info(LOG, "页面钩子触发: LauncherSettingsPage"));

        api.onPageCreated(RootPage.class, page ->
                Log.info(LOG, "页面钩子触发: RootPage，侧栏已注入=%s", api.isApplied()));

        Log.info(LOG, "FLF 测试 mod 已初始化，分类数=%d，页面按钮数=%d",
                api.getCategoryCount(), api.getPendingButtonCount());

        // 调试用：启动后立即构造设置页，便于验证“设置区追加”是否生效
        // （正常运行时应由用户点击侧栏“设置”触发）
        if (Boolean.getBoolean("flf.test.openSettings")) {
            javafx.application.Platform.runLater(() -> org.jackhuang.hmcl.ui.Controllers.getSettingsPage());
        }

    }
}
