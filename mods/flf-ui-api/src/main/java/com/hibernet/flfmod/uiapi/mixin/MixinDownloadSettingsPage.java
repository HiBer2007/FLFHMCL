package com.hibernet.flfmod.uiapi.mixin;

import com.hibernet.flfmod.uiapi.FLFHMCLUIApi;
import javafx.scene.Node;
import org.jackhuang.hmcl.ui.main.DownloadSettingsPage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// 下载设置页：构造完成后派发页面钩子。
///
/// <p>该页面本身是 {@code StackPane}，真正的内容在内部 {@code ScrollPane}，
/// 由 {@code FLFComponents.contentContainer} 自动定位。</p>
@Mixin(value = DownloadSettingsPage.class, remap = false)
public abstract class MixinDownloadSettingsPage {

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void flf$onDownloadSettingsPageCreated(CallbackInfo ci) {
        FLFHMCLUIApi.instance().dispatchPageCreated((Node) (Object) this);
    }
}
