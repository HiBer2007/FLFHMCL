package com.hibernet.flfmod.api.bridge;

import com.hibernet.flfmod.api.event.DownloadEvents;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jackhuang.hmcl.task.FetchTask;

/// 把 HMCL 仍保留的下载速度事件转发到 FLF 事件总线。
///
/// HMCL 3.17 移除了旧的全局 EventBus 以及版本/进程事件类；
/// 实例和进程事件改由 Agent/Mixin 在具体调用点触发。
public final class HmclEventBridge {

    private static final Logger LOG = LogManager.getLogger(HmclEventBridge.class);

    private static boolean installed;

    private HmclEventBridge() {
    }

    public static synchronized void install() {
        if (installed) {
            return;
        }
        installed = true;

        FetchTask.SPEED_EVENT.register(event ->
                DownloadEvents.SPEED.invoker().onSpeed(event.getSpeed()));

        LOG.info("[FLF] HMCL 下载事件桥已安装；实例/进程事件由 Mixin 提供");
    }
}
