package com.hibernet.flfmod.uiapi.mixin;

import com.hibernet.flfmod.uiapi.FLFHMCLUIApi;
import javafx.application.Platform;
import org.jackhuang.hmcl.ui.main.RootPage;
import org.jackhuang.hmcl.ui.construct.AdvancedListBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/// 在 RootPage.getMainPage() 返回后注入 UI 扩展。
/// getMainPage() 内部会创建 Skin，侧栏已就绪。
@Mixin(value = RootPage.class, remap = false)
public abstract class MixinRootPage {

    @Inject(method = "getMainPage", at = @At("RETURN"))
    private void afterMainPageReady(CallbackInfoReturnable<?> cir) {
        Platform.runLater(() -> {
            try {
                if (FLFHMCLUIApi.instance().isApplied()) return;
                var root = (RootPage) (Object) this;
                var left = root.getLeft();
                if (left == null) return;
                var kids = left.getChildrenUnmodifiable();
                if (kids.isEmpty() || !(kids.get(0) instanceof AdvancedListBox sb)) return;
                FLFHMCLUIApi.instance().applyToExistingSidebar(sb);
            } catch (Exception ignored) {}
        });
    }
}
