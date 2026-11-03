package com.hibernet.flfmod.uiapi;

import javafx.application.Platform;
import javafx.stage.Window;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.impl.util.log.Log;
import net.fabricmc.loader.impl.util.log.LogCategory;
import org.jackhuang.hmcl.ui.Controllers;
import org.jackhuang.hmcl.ui.main.RootPage;
import org.jackhuang.hmcl.ui.construct.AdvancedListBox;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

/// FLFHMCL UI API Mod 入口点（v2.2 — Mixin + 轮询双保险）。
///
/// <p>
/// 首选 Mixin 注入（createDefaultSkin 返回后），
/// 同时保留轮询作为备用（如果 Mixin 因初始化问题未生效）。
/// </p>
public class FLFUIApiModInitializer implements ModInitializer {

    private static final LogCategory LOG = LogCategory.create("FLF-UIApi");
    private static final int MAX_ATTEMPTS = 30;

    @Override
    public void onInitialize() {
        System.out.println("[FLF-UIApi] " + String.format("FLFHMCL UI API v2.3 (Mixin+polling)"));
        // API 自举注册已在 FLFHMCLUIApi 构造函数中完成。
        // 其他 mod 可在自己的 ModInitializer 中调用 api.registerCategory/registerButton。

        // 备用轮询（如果 Mixin 因初始化问题未生效）
        FLFHMCLUIApi api = FLFHMCLUIApi.instance();
        new Thread(() -> backupPolling(api), "UIApi-Poll").start();
    }

    private void backupPolling(FLFHMCLUIApi api) {
        for (int i = 1; i <= MAX_ATTEMPTS; i++) {
            if (api.isApplied()) break; // Mixin 已生效，停止轮询
            try { Thread.sleep(1000); } catch (InterruptedException e) { return; }

            final int attempt = i;
            CompletableFuture<Boolean> f = new CompletableFuture<>();
            Platform.runLater(() -> f.complete(tryInjectOnFx(api, attempt)));

            try { if (f.get()) return; }
            catch (InterruptedException | ExecutionException ignored) {}
        }
        if (!api.isApplied()) Log.warn(LOG, "Polling timeout — UI not injected.");
    }

    private static boolean tryInjectOnFx(FLFHMCLUIApi api, int attempt) {
        if (api.isApplied()) return true;
        try {
            RootPage root = Controllers.getRootPage();
            if (root == null || root.getLeft() == null) return false;
            var children = root.getLeft().getChildrenUnmodifiable();
            if (children.isEmpty() || !(children.get(0) instanceof AdvancedListBox sidebar)) return false;

            for (FLFHMCLUIApi.CategoryEntry cat : api.getCategories()) {
                sidebar.startCategory(api.resolveCategoryName(cat).toUpperCase(java.util.Locale.ROOT));
                for (FLFHMCLUIApi.ButtonEntry btn : api.getButtonsForCategory(cat)) {
                    var item = new org.jackhuang.hmcl.ui.construct.AdvancedListItem();
                    item.setTitle(api.resolveCategoryName(btn));
                    item.setOnAction(e -> {
                        if (btn.action != null) Platform.runLater(btn.action);
                    });
                    sidebar.add(item);
                }
            }
            api.markApplied();
            System.out.println("[FLF-UIApi] " + String.format("UI injected via polling at attempt %d.", attempt));
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
