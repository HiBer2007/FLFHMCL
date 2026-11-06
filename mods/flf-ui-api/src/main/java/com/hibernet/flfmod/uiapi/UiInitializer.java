package com.hibernet.flfmod.uiapi;

/// 页面初始化器：页面第一次创建时调用，适合写默认值/初始状态。
///
/// <p>只执行一次；页面重建时不会重复覆盖用户已修改的值。需要每次刷新时用
/// {@link UiDataProvider}。</p>
@FunctionalInterface
public interface UiInitializer {
    void initialize(UiContext context);
}
