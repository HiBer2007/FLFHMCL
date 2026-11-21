package com.hibernet.flfmod.api.event;

/// 游戏进程相关事件。
///
/// HMCL 3.17 移除了旧的全局 EventBus，事件桥改由 Agent/Mixin 在具体调用点触发。
public interface GameEvents {

    /// JVM 启动失败。
    FLFEvent<JvmFailed> JVM_LAUNCH_FAILED = FLFEvents.create(JvmFailed.class);

    /// 进程异常退出。
    FLFEvent<AbnormalExit> PROCESS_EXITED_ABNORMALLY = FLFEvents.create(AbnormalExit.class);

    /// 进程结束（正常或异常都会触发）。
    FLFEvent<Stopped> PROCESS_STOPPED = FLFEvents.create(Stopped.class);

    interface JvmFailed {
        void onFailed(JvmFailedEvent event);
    }

    interface AbnormalExit {
        void onExited(AbnormalExitEvent event);
    }

    interface Stopped {
        void onStopped(StoppedEvent event);
    }

    record JvmFailedEvent(String instanceId, String message) {
    }

    record AbnormalExitEvent(String instanceId, int exitCode) {
    }

    record StoppedEvent(String instanceId, int exitCode) {
    }
}
