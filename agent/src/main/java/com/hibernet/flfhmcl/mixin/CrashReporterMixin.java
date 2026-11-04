package com.hibernet.flfhmcl.mixin;

import com.hibernet.flfhmcl.crash.CrashBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// 接管 HMCL 的全局崩溃入口。
///
/// <p>HMCL 的所有未捕获异常最终都会进入
/// `CrashReporter.uncaughtException`；这里在方法开头交给
/// {@link CrashBridge}，保存 FLFHMCL 崩溃报告后退出，
/// 不再显示 HMCL 自己的崩溃窗口。</p>
@Mixin(targets = "org.jackhuang.hmcl.util.CrashReporter")
public abstract class CrashReporterMixin {

    /// 拦截 HMCL 原生崩溃处理。
    @Inject(method = "uncaughtException(Ljava/lang/Thread;Ljava/lang/Throwable;)V",
            at = @At("HEAD"), cancellable = true)
    private void flf$handleCrash(Thread thread, Throwable error, CallbackInfo callback) {
        System.err.println("[FLF] CrashReporterMixin invoked");
        try {
            if (CrashBridge.handle(thread, error)) {
                callback.cancel();
            }
        } catch (Throwable t) {
            System.err.println("[FLF] CrashBridge failed: " + t);
            t.printStackTrace();
        }
    }
}
