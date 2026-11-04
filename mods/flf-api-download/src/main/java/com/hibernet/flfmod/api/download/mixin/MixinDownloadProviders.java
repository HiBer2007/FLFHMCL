package com.hibernet.flfmod.api.download.mixin;

import com.hibernet.flfmod.api.download.DownloadSources;
import org.jackhuang.hmcl.download.DownloadProvider;
import org.jackhuang.hmcl.setting.DownloadProviders;
import org.jackhuang.hmcl.setting.DownloadSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/// 把注册表里的下载源追加到 HMCL 的候选列表。
@Mixin(value = DownloadProviders.class, remap = false)
public abstract class MixinDownloadProviders {

    @Inject(
            method = "getCandidates",
            at = @At("RETURN"),
            cancellable = true,
            remap = false
    )
    private static void flf$appendCandidates(DownloadSource source,
                                             CallbackInfoReturnable<List<DownloadProvider>> cir) {
        List<DownloadProvider> baseline = cir.getReturnValue();
        if (baseline == null) {
            return;
        }
        List<DownloadProvider> combined = DownloadSources.candidates(source, baseline);
        if (combined.size() != baseline.size()) {
            cir.setReturnValue(combined);
        }
    }
}
