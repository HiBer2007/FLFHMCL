package com.hibernet.flfmod.uiapi.mixin;

import com.hibernet.flfmod.uiapi.FLFHMCLUIApi;
import javafx.scene.Node;
import org.jackhuang.hmcl.ui.construct.AdvancedListBox;
import org.jackhuang.hmcl.ui.main.RootPage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// 在 RootPage 的 Skin 构造完成后，把注册的侧栏内容追加进去。
///
/// <p>{@code RootPage$Skin} 的构造函数最后会 {@code setLeft(sideBar)}；
/// 由于 {@code getLeft()} 返回的是通用容器，这里在子节点里找那个 {@code AdvancedListBox}。</p>
@Mixin(targets = "org.jackhuang.hmcl.ui.main.RootPage$Skin", remap = false)
public abstract class MixinRootPage {

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void flf$injectSidebar(RootPage rootPage, CallbackInfo ci) {
        try {
            for (Node child : rootPage.getLeft().getChildrenUnmodifiable()) {
                if (child instanceof AdvancedListBox sidebar) {
                    FLFHMCLUIApi.instance().attachSidebar(sidebar);
                    return;
                }
            }
        } catch (Throwable ignored) {
            // 侧栏注入失败不应影响启动器
        }
    }
}
