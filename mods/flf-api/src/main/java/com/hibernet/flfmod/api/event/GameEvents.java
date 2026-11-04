package com.hibernet.flfmod.api.event;

import org.jackhuang.hmcl.event.JVMLaunchFailedEvent;
import org.jackhuang.hmcl.event.ProcessExitedAbnormallyEvent;
import org.jackhuang.hmcl.event.ProcessStoppedEvent;

/// 游戏进程相关事件（桥接 HMCL 的 `EventBus`）。
public interface GameEvents {

    /// JVM 启动失败。
    FLFEvent<JvmFailed> JVM_LAUNCH_FAILED = FLFEvents.create(JvmFailed.class);

    /// 进程异常退出。
    FLFEvent<AbnormalExit> PROCESS_EXITED_ABNORMALLY = FLFEvents.create(AbnormalExit.class);

    /// 进程结束（正常或异常都会触发）。
    FLFEvent<Stopped> PROCESS_STOPPED = FLFEvents.create(Stopped.class);

    interface JvmFailed {
        void onFailed(JVMLaunchFailedEvent event);
    }

    interface AbnormalExit {
        void onExited(ProcessExitedAbnormallyEvent event);
    }

    interface Stopped {
        void onStopped(ProcessStoppedEvent event);
    }
}
