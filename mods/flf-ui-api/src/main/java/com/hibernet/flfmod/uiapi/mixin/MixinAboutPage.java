package com.hibernet.flfmod.uiapi.mixin;

import com.hibernet.flfmod.uiapi.FLFHMCLUIApi;
import javafx.beans.value.ChangeListener;
import javafx.scene.Node;
import org.jackhuang.hmcl.ui.main.AboutPage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// 关于页：构造完成后派发页面钩子。
///
/// <p>AboutPage 是 `SpinnerPane`，构造返回时 `content` 往往还是空的，赞助者/依赖
/// 列表稍后才装进去。这里监听 `contentProperty`，内容就绪后再派发，避免设置分组
/// 因为容器为 null 而静默丢失。</p>
@Mixin(value = AboutPage.class, remap = false)
public abstract class MixinAboutPage {

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void flf$onAboutPageCreated(CallbackInfo ci) {
        AboutPage page = (AboutPage) (Object) this;
        ChangeListener<Node> listener = (obs, oldValue, newValue) -> {
            if (newValue != null) {
                FLFHMCLUIApi.instance().dispatchPageCreated(page);
            }
        };
        page.contentProperty().addListener(listener);
        if (page.getContent() != null) {
            FLFHMCLUIApi.instance().dispatchPageCreated(page);
        }
    }
}
