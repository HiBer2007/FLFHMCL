package com.hibernet.flfmod.uiapi.mixin;

import com.hibernet.flfmod.uiapi.FLFHMCLUIApi;
import javafx.scene.Node;
import javafx.scene.layout.VBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// 游戏设置页（{@code GameSettingsPage}）创建后派发页面钩子 / 设置分组。
///
/// <p>这个页面不是 {@code ScrollPane}，追加目标是它的私有字段 {@code rootPane}，
/// 因此这里用 {@code @Shadow} 取出来直接交给 API。</p>
@Mixin(targets = "org.jackhuang.hmcl.ui.game.GameSettingsPage", remap = false)
public abstract class MixinGameSettingsPage {

    @Shadow(remap = false)
    private VBox rootPane;

    @Inject(method = "<init>(Ljava/lang/Class;Ljavafx/beans/value/ObservableValue;)V",
            at = @At("RETURN"), remap = false)
    private void flf$onGameSettingsPageCreated(CallbackInfo ci) {
        FLFHMCLUIApi.instance().dispatchPageCreated((Node) (Object) this, rootPane);
    }
}
