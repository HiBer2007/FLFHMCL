package com.hibernet.flfmod.api.launch.mixin;

import com.hibernet.flfmod.api.launch.LaunchContext;
import com.hibernet.flfmod.api.launch.LaunchContexts;
import com.hibernet.flfmod.api.launch.LaunchEnvironment;
import com.hibernet.flfmod.api.launch.LaunchStrategies;
import com.hibernet.flfmod.api.launch.LauncherProvider;
import org.jackhuang.hmcl.launch.DefaultLauncher;
import org.jackhuang.hmcl.launch.Launcher;
import org.jackhuang.hmcl.util.platform.CommandBuilder;
import org.jackhuang.hmcl.util.platform.ManagedProcess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/// 把启动策略和环境/参数注入统一挂到 HMCL DefaultLauncher。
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

        LauncherProvider provider = LaunchStrategies.select(context);
        if (provider == null) {
            return;
        }

        FLF_IN_STRATEGY.set(Boolean.TRUE);
        try {
            cir.setReturnValue((ManagedProcess) provider.launch(context));
        } finally {
            FLF_IN_STRATEGY.set(Boolean.FALSE);
        }
    }

    /// 环境变量：所有 LauncherProvider 的 inject 都会执行，而不仅是接管启动的那个。
    @Inject(method = "getEnvVars", at = @At("RETURN"), remap = false)
    private void flf$injectEnvironment(Path nativeFolder,
                                       CallbackInfoReturnable<Map<String, String>> cir) {
        try {
            LaunchEnvironment environment = environment();
            if (environment.environment().isEmpty()) {
                return;
            }
            Map<String, String> merged = new LinkedHashMap<>();
            if (cir.getReturnValue() != null) {
                merged.putAll(cir.getReturnValue());
            }
            merged.putAll(environment.environment());
            cir.setReturnValue(merged);
        } catch (Throwable ignored) {
            // 注入失败不影响启动
        }
    }

    /// JVM 参数：-D 系统属性与额外 JVM 参数。
    @Inject(method = "appendJvmArgs", at = @At("RETURN"), remap = false)
    private void flf$injectJvmArgs(CommandBuilder builder, CallbackInfo ci) {
        try {
            LaunchEnvironment environment = environment();
            environment.systemProperties().forEach((key, value) ->
                    builder.add("-D" + key + "=" + value));
            environment.jvmArguments().forEach(builder::add);
        } catch (Throwable ignored) {
            // 注入失败不影响启动
        }
    }

    private LaunchEnvironment environment() {
        LaunchContext context = LaunchContexts.from((Launcher) (Object) this);
        LaunchEnvironment environment = new LaunchEnvironment(context);
        LaunchStrategies.injectAll(environment);
        return environment;
    }
}
