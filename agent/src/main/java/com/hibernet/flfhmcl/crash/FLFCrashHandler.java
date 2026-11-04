package com.hibernet.flfhmcl.crash;

/// 崩溃处理扩展接口。实现类可通过 ServiceLoader 或
/// {@link CrashBridge#register(FLFCrashHandler)} 注册。
public interface FLFCrashHandler {
    /// 返回 true 表示已处理；内置处理器仍会先保存崩溃报告。
    boolean handle(FLFCrashContext context);
}
