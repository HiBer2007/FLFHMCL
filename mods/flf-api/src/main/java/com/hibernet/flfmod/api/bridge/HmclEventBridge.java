package com.hibernet.flfmod.api.bridge;

import com.hibernet.flfmod.api.event.DownloadEvents;
import com.hibernet.flfmod.api.event.EventResult;
import com.hibernet.flfmod.api.event.GameEvents;
import com.hibernet.flfmod.api.event.InstanceEvents;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jackhuang.hmcl.event.Event;
import org.jackhuang.hmcl.event.EventBus;
import org.jackhuang.hmcl.event.JVMLaunchFailedEvent;
import org.jackhuang.hmcl.event.LoadedOneVersionEvent;
import org.jackhuang.hmcl.event.ProcessExitedAbnormallyEvent;
import org.jackhuang.hmcl.event.ProcessStoppedEvent;
import org.jackhuang.hmcl.event.RefreshedVersionsEvent;
import org.jackhuang.hmcl.event.RefreshingVersionsEvent;
import org.jackhuang.hmcl.event.RemoveVersionEvent;
import org.jackhuang.hmcl.event.RenameVersionEvent;
import org.jackhuang.hmcl.task.FetchTask;

/// 把 HMCL 自带的 `EventBus` 事件转发到 FLF 事件总线。
///
/// <p>这是零侵入的桥：只订阅，不修改 HMCL 代码。可选取消的事件会把
/// {@link EventResult#DENY} 写回 HMCL 的 {@link Event.Result}。</p>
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

        EventBus bus = EventBus.EVENT_BUS;

        bus.channel(RenameVersionEvent.class).register(event -> {
            if (InstanceEvents.RENAMED.invoker().before(event) == EventResult.DENY) {
                deny(event);
            }
        });
        bus.channel(RemoveVersionEvent.class).register(event -> {
            if (InstanceEvents.REMOVED.invoker().before(event) == EventResult.DENY) {
                deny(event);
            }
        });
        bus.channel(LoadedOneVersionEvent.class).register(event ->
                InstanceEvents.LOADED.invoker().onLoaded(event));
        bus.channel(RefreshingVersionsEvent.class).register(event -> {
            if (InstanceEvents.REFRESHING.invoker().before(event) == EventResult.DENY) {
                deny(event);
            }
        });
        bus.channel(RefreshedVersionsEvent.class).register(event ->
                InstanceEvents.REFRESHED.invoker().onRefreshed(event));

        bus.channel(JVMLaunchFailedEvent.class).register(event ->
                GameEvents.JVM_LAUNCH_FAILED.invoker().onFailed(event));
        bus.channel(ProcessExitedAbnormallyEvent.class).register(event ->
                GameEvents.PROCESS_EXITED_ABNORMALLY.invoker().onExited(event));
        bus.channel(ProcessStoppedEvent.class).register(event ->
                GameEvents.PROCESS_STOPPED.invoker().onStopped(event));

        bus.channel(FetchTask.SpeedEvent.class).register(event ->
                DownloadEvents.SPEED.invoker().onSpeed(event.getSpeed()));

        LOG.info("[FLF] HMCL EventBus 桥已安装");
    }

    private static void deny(Event event) {
        try {
            if (event.hasResult()) {
                event.setResult(Event.Result.DENY);
            }
        } catch (Throwable ignored) {
            // 事件不支持结果时忽略
        }
    }
}
