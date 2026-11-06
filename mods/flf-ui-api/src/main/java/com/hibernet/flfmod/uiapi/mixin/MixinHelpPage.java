package com.hibernet.flfmod.uiapi.mixin;

import com.hibernet.flfmod.uiapi.FLFHMCLUIApi;
import javafx.scene.Node;
import org.jackhuang.hmcl.ui.main.HelpPage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// 帮助页：构造完成后派发页面钩子。
@Mixin(value = HelpPage.class, remap = false)
public abstract class MixinHelpPage {

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void flf$onHelpPageCreated(CallbackInfo ci) {
        FLFHMCLUIApi.instance().dispatchPageCreated((Node) (Object) this);
    }
}
