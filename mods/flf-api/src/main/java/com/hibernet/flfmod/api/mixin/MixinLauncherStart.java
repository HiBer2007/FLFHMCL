package com.hibernet.flfmod.api.mixin;

import javafx.animation.AnimationTimer;
import javafx.stage.Stage;
import org.jackhuang.hmcl.Launcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// 监听主窗口的“显示”事件，在窗口真正绘制出一帧后再关闭 Early Loader。
///
/// <p>{@code Launcher#start} 的 RETURN 早于窗口完成绘制，直接关闭会露出桌面；
/// 这里在 HEAD 注册 `showingProperty` 监听，显示后等一个 JavaFX 帧再关闭。</p>
@Mixin(targets = "org.jackhuang.hmcl.Launcher", remap = false)
public abstract class MixinLauncherStart {

    @Inject(method = "start(Ljavafx/stage/Stage;)V", at = @At("HEAD"), remap = false)
    private void flf$watchWindowShown(Stage primaryStage, CallbackInfo ci) {
        // 在 HMCL 构建界面前先把 Early Loader 显示出来（当前就在 FX 线程）
        try {
            Class<?> earlyLoader = Class.forName("com.hibernet.flfhmcl.ui.EarlyLoader");
            earlyLoader.getMethod("beginNow").invoke(null);
        } catch (Throwable ignored) {
            // 没装 agent / Early Loader
        }

        try {
            primaryStage.showingProperty().addListener((observable, wasShowing, isShowing) -> {
                if (Boolean.TRUE.equals(isShowing)) {
                    // 等窗口完成第一帧绘制，避免关闭 Early Loader 后短暂露出桌面
                    new AnimationTimer() {
                        @Override
                        public void handle(long now) {
                            stop();
                            completeEarlyLoader();
                        }
                    }.start();
                }
            });
        } catch (Throwable ignored) {
            // 监听失败时由 agent 的窗口轮询兜底
        }
    }

    private static void completeEarlyLoader() {
        try {
            Class<?> earlyLoader = Class.forName("com.hibernet.flfhmcl.ui.EarlyLoader");
            earlyLoader.getMethod("complete").invoke(null);
        } catch (Throwable ignored) {
            // 没装 agent / Early Loader
        }
    }
}
