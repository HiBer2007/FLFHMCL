package com.hibernet.flfmod.uiapi.mixin;

import com.hibernet.flfmod.uiapi.FLFHMCLUIApi;
import javafx.scene.Node;
import org.jackhuang.hmcl.ui.ListPageBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// 列表页基类（ModListPage / ResourcePackListPage / WorldListPage 等）不是
/// DecoratorAnimatedPage，在基类构造返回时统一派发。
@Mixin(value = ListPageBase.class, remap = false)
public abstract class MixinListPageBase {

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void flf$onListPageCreated(CallbackInfo ci) {
        FLFHMCLUIApi.instance().dispatchPageCreated((Node) (Object) this);
    }
}
