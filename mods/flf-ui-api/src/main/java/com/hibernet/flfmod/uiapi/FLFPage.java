package com.hibernet.flfmod.uiapi;

import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import org.jackhuang.hmcl.ui.decorator.DecoratorAnimatedPage;
import org.jackhuang.hmcl.ui.decorator.DecoratorPage;

/// 一个可以直接使用的页面容器：把任意 JavaFX 内容包装成 HMCL 能导航的页面。
///
/// <pre>{@code
/// FLFHMCLUIApi.instance().registerPage("demo", () ->
///         new FLFPage("演示页", FLFComponents.card(
///                 FLFComponents.title("你好"),
///                 FLFComponents.button("关闭", () -> {}))));
/// }</pre>
public class FLFPage extends DecoratorAnimatedPage implements DecoratorPage {

    private final ReadOnlyObjectWrapper<State> state;

    /// 创建可返回、内容可滚动的页面。
    public FLFPage(String title, Node content) {
        this(title, content, true, true);
    }

    /// @param title      标题（显示在界面顶部）
    /// @param content    页面主体
    /// @param backable   是否允许返回
    /// @param scrollable 内容超出可视区域时是否滚动
    public FLFPage(String title, Node content, boolean backable, boolean scrollable) {
        this.state = new ReadOnlyObjectWrapper<>(new State(title, null, backable, false, true));
        if (getCenter() instanceof javafx.scene.layout.Pane center) {
            center.getChildren().setAll(scrollable ? scrolling(content) : content);
        }
    }

    public static FLFPage of(String title, Node content) {
        return new FLFPage(title, content);
    }

    @Override
    public ReadOnlyObjectProperty<State> stateProperty() {
        return state.getReadOnlyProperty();
    }

    /// 动态修改标题。
    public void setTitle(String title) {
        // 3.16 的 State 是 record（title()/backable()…），3.14/3.15 是普通类
        // （getTitle()/isBackable()…）；这里不读取旧字段，避免编译期绑定到某一版。
        state.set(new State(title, null, true, false, true));
    }

    private static Node scrolling(Node content) {
        if (content == null) {
            return null;
        }
        ScrollPane pane = new ScrollPane();
        pane.setFitToWidth(true);
        pane.setContent(content);
        return pane;
    }
}
