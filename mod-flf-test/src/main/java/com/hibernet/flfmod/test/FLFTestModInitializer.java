package com.hibernet.flfmod.test;

import com.hibernet.flfmod.uiapi.FLFHMCLUIApi;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.impl.util.log.Log;
import net.fabricmc.loader.impl.util.log.LogCategory;
import org.jackhuang.hmcl.Metadata;
import org.jackhuang.hmcl.ui.Controllers;
import org.jackhuang.hmcl.ui.construct.MessageDialogPane;
import java.io.PrintWriter;
import java.io.StringWriter;

/// FLF 测试模组（兼容 UI API v2.1 轮询模式）。
public class FLFTestModInitializer implements ModInitializer {

    private static final LogCategory LOG = LogCategory.create("FLF-Test");

    @Override
    public void onInitialize() {
        Log.info(LOG, "=== FLF Test Mod v1.1 ===");
        FLFHMCLUIApi api = FLFHMCLUIApi.instance();

        // 测试 1：单例验证
        Log.info(LOG, "[1] API instance: %s", api);

        // 测试 2~4：注册按钮
        api.registerCategory("flf-test", "FLF 测试");
        api.registerButton("flf-test", "test-info", "显示测试信息",
            () -> Controllers.dialog(
                "=== FLFHMCL 测试信息 ===\n\n"
                + "标题: " + Metadata.FULL_TITLE + "\n"
                + "版本: " + Metadata.VERSION + "\n"
                + "构建通道: " + Metadata.BUILD_CHANNEL,
                "FLF 测试", MessageDialogPane.MessageType.INFO));
        api.registerButton("flf-test", "test-system", "系统信息",
            () -> Controllers.dialog(
                "Java: " + System.getProperty("java.version") + "\n"
                + "OS: " + System.getProperty("os.name"),
                "系统信息", MessageDialogPane.MessageType.INFO));
        api.registerButton("flf-test", "test-exception", "异常测试",
            () -> {
                try { throw new RuntimeException("测试异常"); }
                catch (RuntimeException ex) {
                    StringWriter sw = new StringWriter();
                    ex.printStackTrace(new PrintWriter(sw));
                    Controllers.dialog("异常被正确捕获：\n" + sw.toString(),
                        "异常测试", MessageDialogPane.MessageType.WARNING);
                }
            });
        Log.info(LOG, "=== FLF Test Mod v1.1 done ===");
    }
}
