package org.jackhuang.hmcl.util;

import com.hibernet.flfhmcl.crash.CrashBridge;

/// FLFHMCL 注入到 HMCL jar 的崩溃处理器。
///
/// <p>保持与 HMCL 原类相同的构造器与接口，接管
/// {@link Thread.UncaughtExceptionHandler}，把崩溃交给
/// {@link CrashBridge} 保存并退出。</p>
public final class CrashReporter implements Thread.UncaughtExceptionHandler {

    /// 是否显示 HMCL 原生崩溃窗口；接管后不再使用。
    private final boolean showCrashWindow;

    /// 创建处理器。
    public CrashReporter(boolean showCrashWindow) {
        this.showCrashWindow = showCrashWindow;
    }

    /// 接管未捕获异常。
    @Override
    public void uncaughtException(Thread thread, Throwable error) {
        CrashBridge.handle(thread, error);
    }
}
