package com.hibernet.flfmod.uiapi.mixin;

import com.hibernet.flfmod.uiapi.FLFHMCLUIApi;
import javafx.animation.Interpolator;
import javafx.scene.Node;
import javafx.util.Duration;
import org.jackhuang.hmcl.ui.animation.TransitionPane;
import org.jackhuang.hmcl.ui.decorator.DecoratorController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// {@code DecoratorController.navigate} 是所有页面切换的唯一入口。
///
/// <p>在这里派发页面钩子，可以覆盖不继承 {@link org.jackhuang.hmcl.ui.decorator.DecoratorAnimatedPage}
/// 的页面（例如 {@code NBTEditorPage}、{@code DownloadPage} 的某些实现）。</p>
@Mixin(value = DecoratorController.class, remap = false)
public abstract class MixinDecoratorController {

    @Inject(method = "navigate(Ljavafx/scene/Node;Lorg/jackhuang/hmcl/ui/animation/TransitionPane$AnimationProducer;Ljavafx/util/Duration;Ljavafx/animation/Interpolator;)V", at = @At("HEAD"), remap = false)
    private void flf$onNavigate(Node node, TransitionPane.AnimationProducer animationProducer,
                                Duration duration, Interpolator interpolator, CallbackInfo ci) {
        FLFHMCLUIApi.instance().dispatchPageCreated(node);
    }
}
