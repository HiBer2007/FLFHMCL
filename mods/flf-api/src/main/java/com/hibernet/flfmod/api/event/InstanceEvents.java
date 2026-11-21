package com.hibernet.flfmod.api.event;

/// 实例 / 版本列表相关事件。
///
/// HMCL 3.17 移除了旧的全局 EventBus；事件由 Agent/Mixin 在
/// GameRepository 的 refresh/rename/remove 等具体入口触发。
public interface InstanceEvents {

    /// 重命名实例之前；返回 {@link EventResult#DENY} 可阻止。
    FLFEvent<Rename> RENAMED = FLFEvents.create(Rename.class);

    /// 删除实例之前；返回 {@link EventResult#DENY} 可阻止。
    FLFEvent<Remove> REMOVED = FLFEvents.create(Remove.class);

    /// 单个实例加载完成。
    FLFEvent<Loaded> LOADED = FLFEvents.create(Loaded.class);

    /// 实例列表开始刷新；返回 {@link EventResult#DENY} 可阻止。
    FLFEvent<Refreshing> REFRESHING = FLFEvents.create(Refreshing.class);

    /// 实例列表刷新完成。
    FLFEvent<Refreshed> REFRESHED = FLFEvents.create(Refreshed.class);

    interface Rename {
        EventResult before(RenameEvent event);
    }

    interface Remove {
        EventResult before(RemoveEvent event);
    }

    interface Loaded {
        void onLoaded(LoadedEvent event);
    }

    interface Refreshing {
        EventResult before(RefreshingEvent event);
    }

    interface Refreshed {
        void onRefreshed(RefreshedEvent event);
    }

    /// 保持旧调用点可用的 getter 名称。
    record RenameEvent(String fromVersion, String toVersion) {
        public String getFromVersion() {
            return fromVersion;
        }

        public String getToVersion() {
            return toVersion;
        }
    }

    record RemoveEvent(String version) {
    }

    record LoadedEvent(String version) {
    }

    record RefreshingEvent() {
    }

    record RefreshedEvent() {
    }
}
