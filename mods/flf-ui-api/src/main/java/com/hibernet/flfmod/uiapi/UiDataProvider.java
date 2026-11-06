package com.hibernet.flfmod.uiapi;

/// 页面数据提供器：在页面内容容器就绪后、Hook 执行前调用。
///
/// <p>用它把真实数据写进 {@link UiContext}，或直接向页面槽位添加已绑定数据的节点。
/// 与 {@link UiInitializer} 的分工：</p>
/// <ul>
///   <li>DataProvider 每次页面出现都提供“当前值”；</li>
///   <li>Initializer 只在页面第一次创建时提供“初始值/默认值”。</li>
/// </ul>
@FunctionalInterface
public interface UiDataProvider {
    void provide(UiContext context);
}
