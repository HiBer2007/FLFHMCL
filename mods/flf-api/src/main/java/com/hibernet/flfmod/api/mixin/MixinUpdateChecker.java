package com.hibernet.flfmod.api.mixin;

import org.jackhuang.hmcl.upgrade.UpdateChannel;
import org.jackhuang.hmcl.upgrade.UpdateChecker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// 关闭 HMCL 自带的更新检查。
///
/// HMCL 的更新检查以“版本号是否落后于官方 HMCL”为前提，无法理解
/// FLFHMCL 的 Agent / FLF API / mclhr 架构，也不应该由 HMCL 自己弹更新。
/// 更新统一由 FLFHMCLauncher 在启动 HMCL 前检查。
@Mixin(value = UpdateChecker.class, remap = false)
public abstract class MixinUpdateChecker {

    @Inject(method = "init", at = @At("HEAD"), cancellable = true, remap = false)
    private static void flf$disableInit(CallbackInfo ci) {
        ci.cancel();
    }

    @Inject(method = "requestCheckUpdate", at = @At("HEAD"), cancellable = true, remap = false)
    private static void flf$disableRequest(UpdateChannel channel, boolean preview, CallbackInfo ci) {
        ci.cancel();
    }
}
