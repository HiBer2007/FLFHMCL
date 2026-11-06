package com.hibernet.flfmod.uiapi.mixin;

import com.hibernet.flfmod.uiapi.FLFHMCLUIApi;
import javafx.scene.Node;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// HMCL 3.14/3.15 的游戏/实例设置页（3.16 改名为 GameSettingsPage）。
@Mixin(targets = "org.jackhuang.hmcl.ui.versions.VersionSettingsPage", remap = false)
public abstract class MixinVersionSettingsPage {

    @Inject(method = "<init>(Z)V", at = @At("RETURN"), remap = false)
    private void flf$onVersionSettingsPageCreated(boolean advanced, CallbackInfo ci) {
        FLFHMCLUIApi.instance().dispatchPageCreated((Node) (Object) this);
    }
}
