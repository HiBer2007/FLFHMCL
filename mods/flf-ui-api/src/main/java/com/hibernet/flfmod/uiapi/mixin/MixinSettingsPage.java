package com.hibernet.flfmod.uiapi.mixin;

import com.hibernet.flfmod.uiapi.FLFHMCLUIApi;
import javafx.scene.Node;
import org.jackhuang.hmcl.ui.main.SettingsPage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// 启动器“通用设置”页（{@code SettingsPage}）创建后派发页面钩子 / 设置分组。
///
/// <p>它是 {@code ScrollPane}，内容容器就是 {@code getContent()}。</p>
@Mixin(value = SettingsPage.class, remap = false)
public abstract class MixinSettingsPage {

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void flf$onSettingsPageCreated(CallbackInfo ci) {
        FLFHMCLUIApi.instance().dispatchPageCreated((Node) (Object) this);
    }
}
