package com.hibernet.flfmod.test2;

import com.hibernet.flfmod.api.account.AccountTypes;
import com.hibernet.flfmod.api.download.DownloadSources;
import com.hibernet.flfmod.api.event.EventPhase;
import com.hibernet.flfmod.api.event.InstanceEvents;
import com.hibernet.flfmod.api.event.LifecycleEvents;
import com.hibernet.flfmod.api.launch.LaunchStrategies;
import com.hibernet.flfmod.api.modpack.ModpackTypes;
import com.hibernet.flfmod.uiapi.FLFComponents;
import com.hibernet.flfmod.uiapi.FLFHMCLUIApi;
import com.hibernet.flfmod.uiapi.FLFHMCLUIApi.SettingsArea;
import com.hibernet.flfmod.uiapi.FLFPage;
import com.hibernet.flfmod.uiapi.UiEvents;
import javafx.scene.control.Label;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.impl.util.log.Log;
import net.fabricmc.loader.impl.util.log.LogCategory;
import org.jackhuang.hmcl.ui.Controllers;
import org.jackhuang.hmcl.ui.SVG;

/// 第二个测试 mod：验证多模组同时注册、以及同一位置的冲突处理。
public final class FLFTestTwoModInitializer implements ModInitializer {

    private static final LogCategory LOG = LogCategory.create("FLF-Test2");

    @Override
    public void onInitialize() {
        FLFHMCLUIApi api = FLFHMCLUIApi.instance();

        registerUi(api);
        registerEvents();
        registerExtensions();

        Log.info(LOG, "FLF 测试 mod 2 已初始化：分类=%d 按钮=%d 账户类型=%d 整合包类型=%d 启动策略=%d",
                api.getCategoryCount(),
                api.getPendingButtonCount(),
                AccountTypes.count(),
                ModpackTypes.count(),
                LaunchStrategies.count());
    }

    private void registerUi(FLFHMCLUIApi api) {
        // 1) 每个 mod 的分类都会自动带上自己的命名空间（flf-test-two:flf-test）
        FLFHMCLUIApi.Category category = api.registerCategory("flf-test", "FLF 测试（mod2）");
        Log.info(LOG, "侧栏分类注册: %s", category.name());

        // 2) 正常的第二个按钮
        api.registerButton("flf-test", "test-two-info", "mod2 按钮", SVG.INFO, () ->
                Controllers.dialog("来自第二个 mod", "FLF 测试"));

        // 3) 同一 mod 内重复的条目 id（应被忽略，返回已有条目）
        FLFHMCLUIApi.Entry duplicate = api.registerButton(
                "flf-test", "test-two-info", "重复按钮（应被忽略）", SVG.INFO, () -> {
                });
        Log.info(LOG, "重复侧栏条目处理: %s", duplicate != null ? duplicate.id() : "null");

        // 4) 跨命名空间的页面 id（应被拒绝）
        try {
            api.registerPage("flf-test:demo", () -> new Label("mod2 覆盖页（不应生效）"));
            Log.warn(LOG, "跨命名空间页面注册未被拒绝");
        } catch (IllegalArgumentException e) {
            Log.info(LOG, "跨命名空间页面注册被拒绝: %s", e.getMessage());
        }

        // 5) 新页面 + 按钮
        api.registerPage("flf-test-two:page", () -> new FLFPage("mod2 页面", FLFComponents.column(
                FLFComponents.title("第二个 mod 的页面"),
                FLFComponents.card(FLFComponents.label("由 flf-test-two 注册")))));
        api.registerPageButton("flf-test", "test-two-page", "打开 mod2 页面", SVG.OPEN_IN_NEW, "flf-test-two:page");

        // 6) 与 flf-test 相同标题的设置分组（应追加两份，而不是互相覆盖）
        api.registerSettingsSection(SettingsArea.LAUNCHER, "FLF 测试设置",
                FLFComponents.card(FLFComponents.label("来自 mod2 的启动器设置")));
        api.registerSettingsSection(SettingsArea.GAME, "FLF 测试设置",
                FLFComponents.card(FLFComponents.label("来自 mod2 的游戏设置")));
    }

    private void registerEvents() {
        LifecycleEvents.REGISTRIES_FROZEN.register(() ->
                Log.info(LOG, "事件(mod2): 注册表已冻结"));
        LifecycleEvents.UI_READY.register(() ->
                Log.info(LOG, "事件(mod2): UI 就绪"));
        InstanceEvents.REFRESHED.register(event ->
                Log.info(LOG, "事件(mod2): 实例列表刷新完成"), EventPhase.EARLY);
        InstanceEvents.REFRESHED.register(event ->
                Log.info(LOG, "事件(mod2/late): 实例列表刷新完成"), EventPhase.LATE);
        UiEvents.PAGE_NAVIGATED.register(page ->
                Log.info(LOG, "事件(mod2): 导航到 %s", page.getClass().getSimpleName()));
    }

    private void registerExtensions() {
        boolean accountFirst = AccountTypes.tryRegister(SecondAccountType.INSTANCE);
        boolean accountDuplicate = AccountTypes.tryRegister(SecondAccountType.INSTANCE);
        Log.info(LOG, "账户类型注册: 首次=%s 重复=%s", accountFirst, accountDuplicate);

        boolean modpackFirst = ModpackTypes.tryRegister(SecondModpackProvider.INSTANCE);
        boolean modpackDuplicate = ModpackTypes.tryRegister(SecondModpackProvider.INSTANCE);
        Log.info(LOG, "整合包类型注册: 首次=%s 重复=%s", modpackFirst, modpackDuplicate);

        boolean launchFirst = LaunchStrategies.tryRegister(SecondLaunchStrategy.INSTANCE);
        boolean launchDuplicate = LaunchStrategies.tryRegister(SecondLaunchStrategy.INSTANCE);
        Log.info(LOG, "启动策略注册: 首次=%s 重复=%s", launchFirst, launchDuplicate);

        boolean downloadFirst = DownloadSources.tryRegister(SecondDownloadProviderFactory.INSTANCE);
        boolean downloadDuplicate = DownloadSources.tryRegister(SecondDownloadProviderFactory.INSTANCE);
        Log.info(LOG, "下载源注册: 首次=%s 重复=%s", downloadFirst, downloadDuplicate);
    }
}
