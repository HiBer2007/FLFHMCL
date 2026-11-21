package com.hibernet.flfmod.test2;

import com.hibernet.flfmod.api.launch.LaunchContext;
import com.hibernet.flfmod.api.launch.LaunchEnvironment;
import com.hibernet.flfmod.api.launch.LaunchStrategy;
import net.fabricmc.loader.impl.util.log.Log;
import net.fabricmc.loader.impl.util.log.LogCategory;
import org.jackhuang.hmcl.util.platform.ManagedProcess;

/// 第二个演示启动策略：`-Dflf.test.launchStrategy2=true` 时接管。
public final class SecondLaunchStrategy implements LaunchStrategy {

    private static final LogCategory LOG = LogCategory.create("FLF-Test2");

    public static final SecondLaunchStrategy INSTANCE = new SecondLaunchStrategy();

    private SecondLaunchStrategy() {
    }

    @Override
    public String name() {
        return "flf-demo-two";
    }

    @Override
    public boolean handles(LaunchContext context) {
        return Boolean.getBoolean("flf.test.launchStrategy2");
    }

    @Override
    public void inject(LaunchEnvironment environment) {
        // 演示用，不注入额外参数
    }

    @Override
    public ManagedProcess launch(LaunchContext context) throws Exception {
        Log.info(LOG, "第二个启动策略接管: %s", context.instanceId());
        return (ManagedProcess) context.launcher().launch();
    }
}
