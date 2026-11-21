package com.hibernet.flfmod.title;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import javafx.stage.Window;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.impl.util.log.Log;
import net.fabricmc.loader.impl.util.log.LogCategory;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

/// FLFHMCL 标题修改 Mod 入口点（v1.2.0）。
/// 
/// <p>
/// 纯 JavaFX 方式，不使用 Mixin。在 Fabric 初始化完成后，
/// 通过轮询 + Platform.runLater 等待 HMCL 窗口出现后修改标题。
/// </p>
public class FLFModInitializer implements ModInitializer {

    private static final String SUFFIX = " - FLFHMCL已修改";

    @Override
    public void onInitialize() {
        Log.info(LogCategory.create("FLF-Title"), "FLF Title Mod v1.2.2.17 start.");
        new Thread(this::pollAndInject, "FLF-TitlePoller").start();
    }

    private void pollAndInject() {
        for (int i = 0; i < 60; i++) {
            try { Thread.sleep(1000); } catch (InterruptedException e) { return; }

            CompletableFuture<Boolean> f = new CompletableFuture<>();
            final int attempt = i;
            Platform.runLater(() -> f.complete(tryInject(attempt)));

            try {
                if (f.get()) return;
            } catch (InterruptedException | ExecutionException ignored) {}
        }
        Log.warn(LogCategory.create("FLF-Title"), "Timeout after 60s.");
    }

    private static boolean tryInject(int attempt) {
        boolean ok = false;
        for (Window w : Window.getWindows()) {
            if (w instanceof Stage s) {
                String t = s.getTitle();
                if (t != null && t.contains("HMCL") && !t.contains("FLFHMCL")) {
                    if (s.titleProperty().isBound()) s.titleProperty().unbind();
                    s.setTitle(t + SUFFIX);
                    Log.info(LogCategory.create("FLF-Title"), "[%d] stage: %s", attempt, s.getTitle());
                    ok = true;
                }
            }
            if (w.getScene() != null && w.getScene().getRoot() != null) {
                if (patchLabel(w.getScene().getRoot(), attempt)) ok = true;
            }
        }
        if (ok) Log.info(LogCategory.create("FLF-Title"), "Done at attempt %d.", attempt);
        return ok;
    }

    private static boolean patchLabel(Node node, int attempt) {
        if (node instanceof Label l) {
            String t = l.getText();
            if (t != null && t.contains("Hello Minecraft! Launcher") && !t.contains("FLFHMCL")) {
                if (l.textProperty().isBound()) l.textProperty().unbind();
                l.setText(t + SUFFIX);
                Log.info(LogCategory.create("FLF-Title"), "[%d] label: %s", attempt, l.getText());
                return true;
            }
        }
        if (node instanceof Parent p) {
            for (Node child : p.getChildrenUnmodifiable()) {
                if (patchLabel(child, attempt)) return true;
            }
        }
        return false;
    }
}
