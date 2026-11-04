package com.hibernet.flfmod.uiapi;

import com.hibernet.flfmod.api.event.FLFEvent;
import com.hibernet.flfmod.api.event.FLFEvents;
import javafx.scene.Node;

/// UI 页面事件。
///
/// <p>这两个事件用核心的 {@link FLFEvent} 定义和派发，
/// 监听器通过 {@link FLFEvent#register} 注册即可，不再需要写 Mixin。</p>
public interface UiEvents {

    /// 页面实例创建完成（每个页面实例只触发一次）。
    FLFEvent<PageCreated> PAGE_CREATED = FLFEvents.create(PageCreated.class);

    /// 页面即将显示（导航到该页面时触发）。
    FLFEvent<PageNavigated> PAGE_NAVIGATED = FLFEvents.create(PageNavigated.class);

    interface PageCreated {
        void onCreated(Node page);
    }

    interface PageNavigated {
        void onNavigated(Node page);
    }
}
