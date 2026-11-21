package com.hibernet.flfmod.test;

import com.hibernet.flfmod.api.launch.LaunchContext;
import com.hibernet.flfmod.api.launch.LaunchEnvironment;
import com.hibernet.flfmod.api.launch.LaunchStrategy;
import net.fabricmc.loader.impl.util.log.Log;
import net.fabricmc.loader.impl.util.log.LogCategory;
import org.jackhuang.hmcl.util.platform.ManagedProcess;

/// 演示启动策略：仅在 `-Dflf.test.launchStrategy=true` 时接管，
/// 接管后打印日志并回退到 HMCL 默认启动逻辑（验证注入链路）。
public final class DemoLaunchStrategy implements LaunchStrategy {

    private static final LogCategory LOG = LogCategory.create("FLF-Test");

    public static final DemoLaunchStrategy INSTANCE = new DemoLaunchStrategy();

    private DemoLaunchStrategy() {
    }

    @Override
    public String name() {
        return "flf-demo";
    }

    @Override
    public boolean handles(LaunchContext context) {
        return Boolean.getBoolean("flf.test.launchStrategy");
    }

    @Override
    public void inject(LaunchEnvironment environment) {
        // 演示用，不注入额外参数
    }

    @Override
    public ManagedProcess launch(LaunchContext context) throws Exception {
        Log.info(LOG, "启动策略接管: %s", context.instanceId());
        return (ManagedProcess) context.launcher().launch();
    }
}
