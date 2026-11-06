package com.hibernet.flfmod.uiapi.mixin;

import com.hibernet.flfmod.uiapi.FLFHMCLUIApi;
import javafx.scene.Node;
import org.jackhuang.hmcl.ui.main.PersonalizationPage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// 外观设置页是 StackPane，不在 DecoratorAnimatedPage 体系内。
@Mixin(value = PersonalizationPage.class, remap = false)
public abstract class MixinPersonalizationPage {

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void flf$onPersonalizationPageCreated(CallbackInfo ci) {
        FLFHMCLUIApi.instance().dispatchPageCreated((Node) (Object) this);
    }
}
