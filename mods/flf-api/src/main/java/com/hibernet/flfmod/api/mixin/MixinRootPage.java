package com.hibernet.flfmod.api.mixin;

import com.hibernet.flfmod.api.FLFApi;
import org.jackhuang.hmcl.ui.main.RootPage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// 主界面构造完成后广播 `UI_READY`。
///
/// HMCL 3.17 删除了 `RootPage$Skin`，直接注入 `RootPage` 构造函数。
@Mixin(value = RootPage.class, remap = false)
public abstract class MixinRootPage {

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void flf$onUiReady(CallbackInfo ci) {
        FLFApi.onUiReady();
    }
}
