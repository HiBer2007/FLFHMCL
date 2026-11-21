package com.hibernet.flfmod.api.launch;

/// 启动注入的超类接口。
///
/// <p>所有注册到 FLF 的启动提供者都必须实现 {@link #inject(LaunchEnvironment)}；
/// FLF API 在 HMCL 生成环境变量 / JVM 参数时统一调用，业务模组不需要再写
/// `MixinDefaultLauncher`。</p>
public interface LauncherProvider {

    String name();

    /// 是否接管本次启动；只做环境注入的提供者返回 `false`。
    boolean handles(LaunchContext context);

    /// 接管启动；通常返回 `context.launcher().launch()`。
    Object launch(LaunchContext context) throws Exception;

    /// 每次启动都会调用，用于追加环境变量、系统属性或 JVM 参数。
    void inject(LaunchEnvironment environment) throws Exception;
}
