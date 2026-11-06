package com.hibernet.flfmod.uiapi;

import com.hibernet.flfmod.api.registry.Identifier;
import javafx.scene.Node;
import javafx.scene.layout.Pane;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/// 一次页面注入的上下文：位置 ID、槽位、容器，以及数据提供器写入的值。
///
/// <p>mod 不再“只塞一个 Node 就完事”：</p>
/// <ul>
///   <li>{@link #provide(String, Object)} 写入运行时值；</li>
///   <li>{@link #initial(String, Object)} 写入只读初始值；</li>
///   <li>{@link #value(String)} 读取两者；</li>
///   <li>{@link #add(Node)} / {@link #addTop(Node)} / {@link #addBottom(Node)} 往当前槽位加节点。</li>
/// </ul>
public final class UiContext {

    private final Node page;
    private final Identifier pageId;
    private final String slot;
    private final Pane container;
    private final Map<String, Object> values = new LinkedHashMap<>();
    private final Map<String, Object> initialValues = new LinkedHashMap<>();

    UiContext(Node page, Identifier pageId, String slot, Pane container) {
        this.page = page;
        this.pageId = pageId;
        this.slot = slot;
        this.container = container;
    }

    public Node page() {
        return page;
    }

    public Identifier pageId() {
        return pageId;
    }

    public String slot() {
        return slot;
    }

    public Identifier slotId() {
        return UiLocations.slotId(pageId, slot);
    }

    /// 当前可写的容器；页面内容尚未就绪时可能为 null。
    public Pane container() {
        return container;
    }

    @SuppressWarnings("unchecked")
    public <T> T value(String key) {
        if (values.containsKey(key)) {
            return (T) values.get(key);
        }
        return (T) initialValues.get(key);
    }

    @SuppressWarnings("unchecked")
    public <T> T initial(String key) {
        return (T) initialValues.get(key);
    }

    public <T> void initial(String key, T value) {
        initialValues.put(key, value);
    }

    public <T> void provide(String key, T value) {
        values.put(key, value);
    }

    public boolean has(String key) {
        return values.containsKey(key) || initialValues.containsKey(key);
    }

    public Map<String, Object> values() {
        return Collections.unmodifiableMap(values);
    }

    public Map<String, Object> initialValues() {
        return Collections.unmodifiableMap(initialValues);
    }

    /// 往槽位末尾追加节点。非 FX 线程会被忽略（调用方应通过 API 的 FX 队列进入）。
    public void add(Node node) {
        add(node, UiPlacement.BOTTOM);
    }

    public void addTop(Node node) {
        add(node, UiPlacement.TOP);
    }

    public void addBottom(Node node) {
        add(node, UiPlacement.BOTTOM);
    }

    public void add(Node node, UiPlacement placement) {
        if (node == null || container == null) {
            return;
        }
        if (placement == UiPlacement.TOP) {
            container.getChildren().add(0, node);
        } else {
            container.getChildren().add(node);
        }
    }
}
