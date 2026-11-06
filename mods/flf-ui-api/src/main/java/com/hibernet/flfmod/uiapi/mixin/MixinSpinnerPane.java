package com.hibernet.flfmod.uiapi.mixin;

import com.hibernet.flfmod.uiapi.FLFHMCLUIApi;
import javafx.scene.Node;
import org.jackhuang.hmcl.ui.construct.SpinnerPane;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// SpinnerPane 基类：FeedbackPage、AboutPage 等页面不是 DecoratorAnimatedPage，
/// 在基类构造返回时统一派发；内容异步装入时由 API 的容器重试兜底。
@Mixin(value = SpinnerPane.class, remap = false)
public abstract class MixinSpinnerPane {

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void flf$onSpinnerPaneCreated(CallbackInfo ci) {
        FLFHMCLUIApi.instance().dispatchPageCreated((Node) (Object) this);
    }
}
