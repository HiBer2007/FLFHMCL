package com.hibernet.flfmod.test;

import com.hibernet.flfmod.api.account.AccountTypes;
import com.hibernet.flfmod.api.event.DownloadEvents;
import com.hibernet.flfmod.api.event.EventResult;
import com.hibernet.flfmod.api.event.GameEvents;
import com.hibernet.flfmod.api.event.InstanceEvents;
import com.hibernet.flfmod.api.event.LifecycleEvents;
import com.hibernet.flfmod.api.launch.LaunchStrategies;
import com.hibernet.flfmod.api.modpack.ModpackTypes;
import com.hibernet.flfmod.api.registry.Identifier;
import com.hibernet.flfmod.uiapi.FLFComponents;
import com.hibernet.flfmod.uiapi.FLFHMCLUIApi;
import com.hibernet.flfmod.uiapi.FLFHMCLUIApi.SettingsArea;
import com.hibernet.flfmod.uiapi.FLFPage;
import com.hibernet.flfmod.uiapi.UiEvents;
import com.hibernet.flfmod.uiapi.UiLocations;
import javafx.application.Platform;
import javafx.scene.control.Label;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.impl.util.log.Log;
import net.fabricmc.loader.impl.util.log.LogCategory;
import org.jackhuang.hmcl.Metadata;
import org.jackhuang.hmcl.ui.Controllers;
import org.jackhuang.hmcl.ui.SVG;
import org.jackhuang.hmcl.ui.construct.MessageDialogPane;
import org.jackhuang.hmcl.ui.main.AboutPage;
import org.jackhuang.hmcl.ui.main.DownloadSettingsPage;
import org.jackhuang.hmcl.ui.main.LauncherSettingsPage;
import org.jackhuang.hmcl.ui.main.RootPage;

/// FLFHMCL 功能自测 mod：覆盖 UI API、事件总线、账户/整合包/启动方式注册。
public final class FLFTestModInitializer implements ModInitializer {

    private static final LogCategory LOG = LogCategory.create("FLF-Test");

    @Override
    public void onInitialize() {
        registerUi();
        registerEvents();
        registerExtensions();

        FLFHMCLUIApi api = FLFHMCLUIApi.instance();
        Log.info(LOG, "FLF 测试 mod 已初始化：分类=%d 按钮=%d 账户类型=%d 整合包类型=%d 启动策略=%d",
                api.getCategoryCount(),
                api.getPendingButtonCount(),
                AccountTypes.count(),
                ModpackTypes.count(),
                LaunchStrategies.count());

        // 调试用：启动后立即构造设置页，便于验证“设置区追加”是否生效
        if (Boolean.getBoolean("flf.test.openSettings")) {
            Platform.runLater(() -> Controllers.getSettingsPage());
        }
    }

    private void registerUi() {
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
        api.registerSettingsSection(SettingsArea.LAUNCHER, "FLF 测试设置",
                FLFComponents.card(
                        FLFComponents.label("这一行来自 flf-test mod（启动器 → 通用设置）。"),
                        FLFComponents.label("由 registerSettingsSection(LAUNCHER, …) 注入。")));

        api.registerSettingsSection(SettingsArea.GAME, "FLF 测试设置",
                FLFComponents.card(
                        FLFComponents.label("这一行来自 flf-test mod（游戏 / 实例设置）。"),
                        FLFComponents.label("同一个接口同时覆盖全局预设和单实例设置。")));

        // 仅测试用：验证 DOWNLOAD / ABOUT 两个新增区域；正式环境不会默认注入。
        if (Boolean.getBoolean("flf.test.extraAreas")) {
            Identifier downloadPage = UiLocations.SETTINGS_DOWNLOAD;
            api.registerInitializer(downloadPage, ctx -> {
                ctx.initial("probe", "initial");
                Log.info(LOG, "初始化器触发: %s initial=%s", ctx.pageId(), ctx.initial("probe"));
            });
            api.registerDataProvider(downloadPage, ctx -> {
                ctx.provide("probe", "runtime");
                ctx.add(FLFComponents.card(
                        FLFComponents.label("数据提供器: " + ctx.value("probe")),
                        FLFComponents.button("执行器测试", () -> {
                            boolean ok = api.execute(Identifier.of("flf-test", "probe"), ctx.page());
                            Log.info(LOG, "执行器触发: ok=%s", ok);
                        })));
                // 自动触发一次，保证无鼠标环境下也能验证执行器链路。
                api.execute(Identifier.of("flf-test", "probe"), ctx.page());
                Log.info(LOG, "数据提供器触发: %s value=%s", ctx.pageId(), ctx.value("probe"));
            });
            api.registerExecutor(Identifier.of("flf-test", "probe"),
                    ctx -> Log.info(LOG, "执行器执行: %s value=%s", ctx.pageId(), ctx.value("probe")));

            api.registerSettingsSection(SettingsArea.DOWNLOAD, "FLF 下载设置测试",
                    FLFComponents.card(
                            FLFComponents.label("这一行来自 flf-test mod（下载设置页）。"),
                            FLFComponents.label("验证 registerSettingsSection(DOWNLOAD, …) 与页面内容容器。")));
            api.registerSettingsSection(SettingsArea.ABOUT, "FLF 关于页测试",
                    FLFComponents.card(
                            FLFComponents.label("这一行来自 flf-test mod（关于页）。"),
                            FLFComponents.label("验证 registerSettingsSection(ABOUT, …)。")));
            api.onPage(downloadPage, page -> Log.info(LOG, "位置钩子触发: %s", api.pageId(page)));
            api.onPageCreated(DownloadSettingsPage.class, page ->
                    Log.info(LOG, "页面钩子触发: DownloadSettingsPage"));
            api.onPageCreated(AboutPage.class, page ->
                    Log.info(LOG, "页面钩子触发: AboutPage"));
        }

        // ---------------------------------------------------------------- 页面钩子
        api.onPageCreated(LauncherSettingsPage.class, page ->
                Log.info(LOG, "页面钩子触发: LauncherSettingsPage"));
        api.onPageCreated(RootPage.class, page ->
                Log.info(LOG, "页面钩子触发: RootPage，侧栏已注入=%s", api.isApplied()));
    }

    private void registerEvents() {
        LifecycleEvents.REGISTRIES_FROZEN.register(() ->
                Log.info(LOG, "事件: 注册表已冻结"));
        LifecycleEvents.UI_READY.register(() -> {
            Log.info(LOG, "事件: UI 就绪");
            // 冻结后注册应当失败（fail-fast）
            try {
                ModpackTypes.register(DemoModpackProvider.INSTANCE);
                Log.warn(LOG, "注册表冻结检查失败: 冻结后仍可注册");
            } catch (IllegalStateException e) {
                Log.info(LOG, "注册表冻结生效");
            } catch (Throwable t) {
                Log.warn(LOG, "注册表冻结检查异常: %s", t);
            }

            // 所有 mod 注册完成后再看一次下载候选（两个演示源都在时应为 3）
            try {
                Class<?> providers = Class.forName("org.jackhuang.hmcl.setting.DownloadProviders");
                var method = providers.getDeclaredMethod("getCandidates",
                        org.jackhuang.hmcl.setting.DownloadSource.class);
                method.setAccessible(true);
                Object result = method.invoke(null, org.jackhuang.hmcl.setting.DownloadSource.OFFICIAL);
                Log.info(LOG, "UI 就绪后下载候选数量: %d", ((java.util.List<?>) result).size());
            } catch (Throwable t) {
                Log.warn(LOG, "下载候选复查失败: %s", t);
            }
        });

        InstanceEvents.REFRESHED.register(event ->
                Log.info(LOG, "事件: 实例列表刷新完成"));
        InstanceEvents.RENAMED.register(event -> {
            Log.info(LOG, "事件: 重命名实例 %s -> %s",
                    event.getFromVersion(), event.getToVersion());
            return EventResult.PASS;
        });

        GameEvents.JVM_LAUNCH_FAILED.register(event ->
                Log.info(LOG, "事件: JVM 启动失败"));
        GameEvents.PROCESS_STOPPED.register(event ->
                Log.info(LOG, "事件: 游戏进程结束"));

        // 高频事件：示例不打印，避免刷屏
        DownloadEvents.SPEED.register(speed -> {
        });

        UiEvents.PAGE_NAVIGATED.register(page ->
                Log.info(LOG, "事件: 导航到 %s", page.getClass().getSimpleName()));
    }

    private void registerExtensions() {
        AccountTypes.register(DemoAccountType.INSTANCE);
        ModpackTypes.register(DemoModpackProvider.INSTANCE);
        LaunchStrategies.register(DemoLaunchStrategy.INSTANCE);
        com.hibernet.flfmod.api.download.DownloadSources.register(DemoDownloadProviderFactory.INSTANCE);

        // 强制加载启动器类，确认启动策略 Mixin 能正常应用
        try {
            Class.forName("org.jackhuang.hmcl.launch.DefaultLauncher");
            Log.info(LOG, "启动策略注入类加载成功");
        } catch (Throwable t) {
            Log.warn(LOG, "启动策略注入类加载失败: %s", t);
        }

        // 账户往返：写入 metadata/privateData 再读回，并反查工厂
        try {
            DemoAccount created = DemoAccountFactory.INSTANCE.create(null, "roundtrip", null, null, null);
            com.google.gson.JsonObject metadata = new com.google.gson.JsonObject();
            created.writeMetadata(metadata);
            com.google.gson.JsonObject privateData = new com.google.gson.JsonObject();
            created.writePrivateData(privateData);
            DemoAccount loaded = DemoAccountFactory.INSTANCE.fromStorage(metadata, privateData);
            org.jackhuang.hmcl.auth.AccountFactory<?> factory =
                    org.jackhuang.hmcl.setting.Accounts.getAccountFactory(loaded);
            Log.info(LOG, "账户往返成功: name=%s factory=%s",
                    loaded.getProfileName(), factory.getClass().getSimpleName());
        } catch (Throwable t) {
            Log.warn(LOG, "账户往返失败: %s", t);
        }

        // 下载候选：确认注册的下载源会被追加
        try {
            Class<?> providers = Class.forName("org.jackhuang.hmcl.setting.DownloadProviders");
            var method = providers.getDeclaredMethod("getCandidates",
                    org.jackhuang.hmcl.setting.DownloadSource.class);
            method.setAccessible(true);
            Object result = method.invoke(null, org.jackhuang.hmcl.setting.DownloadSource.OFFICIAL);
            Log.info(LOG, "下载候选数量: %d", ((java.util.List<?>) result).size());
        } catch (Throwable t) {
            Log.warn(LOG, "下载候选检查失败: %s", t);
        }

        // 自检：确认 live 视图已经能看到新类型
        try {
            org.jackhuang.hmcl.auth.AccountFactory<?> factory =
                    org.jackhuang.hmcl.setting.Accounts.getAccountFactory("flf-test:demo");
            Log.info(LOG, "账户类型反查成功: %s（共 %d 种）",
                    factory.getClass().getSimpleName(),
                    org.jackhuang.hmcl.setting.Accounts.FACTORIES.size());
        } catch (Throwable t) {
            Log.warn(LOG, "账户类型反查失败: %s", t);
        }
        try {
            org.jackhuang.hmcl.modpack.ModpackProvider provider =
                    org.jackhuang.hmcl.game.ModpackHelper.getProviderByType("flf-demo");
            Log.info(LOG, "整合包类型反查成功: %s", provider != null ? provider.getName() : "null");

            // 自动识别：临时 zip + flf-demo.json
            java.nio.file.Path zip = java.nio.file.Files.createTempFile("flf-demo", ".zip");
            try (java.util.zip.ZipOutputStream out = new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(zip))) {
                out.putNextEntry(new java.util.zip.ZipEntry(DemoModpackProvider.MANIFEST_ENTRY));
                out.write("{\"name\":\"FLF Auto Detect\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                out.closeEntry();
            }
            org.jackhuang.hmcl.modpack.Modpack modpack =
                    org.jackhuang.hmcl.game.ModpackHelper.readModpackManifest(zip, java.nio.charset.StandardCharsets.UTF_8);
            Log.info(LOG, "整合包自动识别成功: %s", modpack.getName());
            java.nio.file.Files.deleteIfExists(zip);
        } catch (Throwable t) {
            Log.warn(LOG, "整合包类型反查/识别失败: %s", t);
        }
    }
}
