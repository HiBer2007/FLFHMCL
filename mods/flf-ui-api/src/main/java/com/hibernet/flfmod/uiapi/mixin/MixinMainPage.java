package com.hibernet.flfmod.uiapi.mixin;

import com.hibernet.flfmod.uiapi.FLFHMCLUIApi;
import javafx.scene.Node;
import org.jackhuang.hmcl.ui.main.MainPage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// 主页（MainPage）不是 DecoratorAnimatedPage，单独派发。
@Mixin(value = MainPage.class, remap = false)
public abstract class MixinMainPage {

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void flf$onMainPageCreated(CallbackInfo ci) {
        FLFHMCLUIApi.instance().dispatchPageCreated((Node) (Object) this);
    }
}
