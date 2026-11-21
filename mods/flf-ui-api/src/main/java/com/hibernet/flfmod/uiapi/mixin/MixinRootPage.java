package com.hibernet.flfmod.uiapi.mixin;

import com.hibernet.flfmod.uiapi.FLFHMCLUIApi;
import org.jackhuang.hmcl.ui.construct.AdvancedListBox;
import org.jackhuang.hmcl.ui.main.RootPage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// 在 RootPage 构造完成后，把注册的侧栏内容追加进去。
///
/// HMCL 3.17 删除了 `RootPage$Skin`，并且 `DecoratorAnimatedPage`
/// 直接暴露了 `getSidebar()`。
@Mixin(value = RootPage.class, remap = false)
public abstract class MixinRootPage {

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void flf$injectSidebar(CallbackInfo ci) {
        try {
            AdvancedListBox sidebar = ((RootPage) (Object) this).getSidebar();
            FLFHMCLUIApi.instance().attachSidebar(sidebar);
        } catch (Throwable ignored) {
            // 侧栏注入失败不应影响启动器
        }
    }
}
