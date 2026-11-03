package com.hibernet.flfmod.uiapi.mixin;

import com.hibernet.flfmod.uiapi.FLFHMCLUIApi;
import javafx.scene.Node;
import org.jackhuang.hmcl.ui.decorator.DecoratorAnimatedPage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// 所有继承 {@link DecoratorAnimatedPage} 的页面在构造完成时都会走到这里，
/// 用于派发“页面被创建”钩子。
///
/// <p>构造阶段字段尚未初始化，因此 API 内部会把钩子延迟到 JavaFX 队列执行。</p>
@Mixin(value = DecoratorAnimatedPage.class, remap = false)
public abstract class MixinDecoratorAnimatedPage {

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void flf$onPageConstructed(CallbackInfo ci) {
        FLFHMCLUIApi.instance().dispatchPageCreated((Node) (Object) this);
    }
}
