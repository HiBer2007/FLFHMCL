package com.hibernet.flfmod.api.event;

import org.jackhuang.hmcl.event.LoadedOneVersionEvent;
import org.jackhuang.hmcl.event.RefreshedVersionsEvent;
import org.jackhuang.hmcl.event.RefreshingVersionsEvent;
import org.jackhuang.hmcl.event.RemoveVersionEvent;
import org.jackhuang.hmcl.event.RenameVersionEvent;

/// 实例 / 版本列表相关事件（桥接 HMCL 的 `EventBus`）。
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
        EventResult before(RenameVersionEvent event);
    }

    interface Remove {
        EventResult before(RemoveVersionEvent event);
    }

    interface Loaded {
        void onLoaded(LoadedOneVersionEvent event);
    }

    interface Refreshing {
        EventResult before(RefreshingVersionsEvent event);
    }

    interface Refreshed {
        void onRefreshed(RefreshedVersionsEvent event);
    }
}
