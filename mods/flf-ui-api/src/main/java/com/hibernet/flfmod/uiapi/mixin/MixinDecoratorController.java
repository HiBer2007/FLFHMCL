package com.hibernet.flfmod.uiapi.mixin;

import com.hibernet.flfmod.uiapi.FLFHMCLUIApi;
import com.hibernet.flfmod.uiapi.UiEvents;
import javafx.scene.Node;
import org.jackhuang.hmcl.ui.animation.TransitionPane;
import org.jackhuang.hmcl.ui.decorator.Decorator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// {@code Decorator.navigate} 是 HMCL 3.17 页面切换的唯一入口。
///
/// HMCL 3.17 用 {@code Decorator} 取代了旧的
/// {@code DecoratorController}，导航方法只保留 node + animation。
@Mixin(value = Decorator.class, remap = false)
public abstract class MixinDecoratorController {

    @Inject(
            method = "navigate(Ljavafx/scene/Node;Lorg/jackhuang/hmcl/ui/animation/TransitionPane$AnimationProducer;)V",
            at = @At("HEAD"),
            remap = false)
    private void flf$onNavigate(Node node, TransitionPane.AnimationProducer animationProducer,
                                CallbackInfo ci) {
        try {
            UiEvents.PAGE_NAVIGATED.invoker().onNavigated(node);
        } catch (Throwable ignored) {
            // UI 事件失败不影响导航
        }
        FLFHMCLUIApi.instance().dispatchPageCreated(node);
    }
}
