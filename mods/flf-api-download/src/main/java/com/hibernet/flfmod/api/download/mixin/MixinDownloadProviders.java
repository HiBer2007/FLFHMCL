package com.hibernet.flfmod.api.download.mixin;

import com.hibernet.flfmod.api.download.DownloadSources;
import org.jackhuang.hmcl.download.DownloadProvider;
import org.jackhuang.hmcl.setting.DownloadProviders;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/// HMCL 3.17 的下载入口只返回一个 DownloadProvider。
///
/// 在返回前用组合 Provider 追加 FLF 注册的候选 URL；没有注册源时
/// 保持原生行为不变。
@Mixin(value = DownloadProviders.class, remap = false)
public abstract class MixinDownloadProviders {

    @Inject(method = "getDownloadProvider", at = @At("RETURN"), remap = false)
    private static void flf$compose(CallbackInfoReturnable<DownloadProvider> cir) {
        DownloadProvider primary = cir.getReturnValue();
        if (primary == null) {
            return;
        }
        DownloadProvider composed = DownloadSources.compose(primary);
        if (composed != primary) {
            cir.setReturnValue(composed);
        }
    }
}
