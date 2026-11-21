package com.hibernet.flfmod.api.launch.mixin;

import com.hibernet.flfmod.api.launch.LaunchContext;
import com.hibernet.flfmod.api.launch.LaunchContexts;
import com.hibernet.flfmod.api.launch.LaunchStrategies;
import com.hibernet.flfmod.api.launch.LaunchStrategy;
import org.jackhuang.hmcl.launch.DefaultLauncher;
import org.jackhuang.hmcl.launch.Launcher;
import org.jackhuang.hmcl.util.platform.ManagedProcess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/// 在真正启动进程之前，把控制权交给注册的启动策略。
@Mixin(value = DefaultLauncher.class, remap = false)
public abstract class MixinDefaultLauncher {

    /// 防止策略内部调用 `launcher.launch()` 时再次进入本注入。
    private static final ThreadLocal<Boolean> FLF_IN_STRATEGY = ThreadLocal.withInitial(() -> Boolean.FALSE);

    @Inject(method = "launch", at = @At("HEAD"), cancellable = true, remap = false)
    private void flf$launch(CallbackInfoReturnable<ManagedProcess> cir) throws Exception {
        if (Boolean.TRUE.equals(FLF_IN_STRATEGY.get())) {
            return;
        }

        LaunchContext context;
        try {
            context = LaunchContexts.from((Launcher) (Object) this);
        } catch (Throwable ignored) {
            return;
        }

        LaunchStrategy strategy = LaunchStrategies.select(context);
        if (strategy == null) {
            return;
        }

        FLF_IN_STRATEGY.set(Boolean.TRUE);
        try {
            cir.setReturnValue((ManagedProcess) strategy.launch(context));
        } finally {
            FLF_IN_STRATEGY.set(Boolean.FALSE);
        }
    }
}
