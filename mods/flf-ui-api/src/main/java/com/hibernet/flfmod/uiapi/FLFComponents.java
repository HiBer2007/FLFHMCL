package com.hibernet.flfmod.uiapi;

import com.jfoenix.controls.JFXButton;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.jackhuang.hmcl.ui.SVG;
import org.jackhuang.hmcl.ui.construct.AdvancedListItem;
import org.jackhuang.hmcl.ui.construct.ClassTitle;
import org.jackhuang.hmcl.ui.construct.ComponentList;
import org.jackhuang.hmcl.ui.construct.ComponentSublist;
import org.jackhuang.hmcl.ui.construct.SpinnerPane;
import org.jackhuang.hmcl.ui.decorator.DecoratorAnimatedPage;

import java.lang.reflect.Field;

/// 复用 HMCL 现成组件的构造器。
///
/// <p>这些组件都是 HMCL 自己的样式（{@code ComponentList}、{@code ComponentSublist}、
/// {@code ClassTitle}、{@code AdvancedListItem}…），mod 直接用它们拼界面，
/// 外观、间距、主题色才能和 HMCL 保持一致。</p>
public final class FLFComponents {

    private FLFComponents() {
    }

    /// 找一个页面里“适合追加内容”的容器。
    ///
    /// <p>解析顺序：</p>
    /// <ol>
    ///   <li>{@link ScrollPane} → 它 content（HMCL 的设置页大多是这种结构）；</li>
    ///   <li>含私有字段 {@code rootPane} 的页面（如 {@code GameSettingsPage}）→ 该字段；</li>
    ///   <li>{@link DecoratorAnimatedPage} → 它的 center；</li>
    ///   <li>其它情况 → 页面自身（若本身是 {@link Pane}）。</li>
    /// </ol>
    ///
    /// <p>配合 {@code onPageCreated} 使用，就能往任意已有页面里加东西。</p>
    public static Pane contentContainer(Node page) {
        if (page == null) {
            return null;
        }
        if (page instanceof ScrollPane scrollPane && scrollPane.getContent() instanceof Pane pane) {
            return pane;
        }
        Pane reflected = reflectRootPane(page);
        if (reflected != null) {
            return reflected;
        }
        if (page instanceof SpinnerPane spinnerPane) {
            Node contentNode = spinnerPane.getContent();
            if (contentNode instanceof ScrollPane scrollPane
                    && scrollPane.getContent() instanceof Pane content) {
                return content;
            }
            if (contentNode instanceof Pane content) {
                Pane scrollContent = findScrollContent(content, 0);
                if (scrollContent != null) {
                    return scrollContent;
                }
                VBox vbox = findFirstVBox(content, 0);
                return vbox != null ? vbox : content;
            }
        }
        if (page instanceof DecoratorAnimatedPage animatedPage) {
            return animatedPage.getCenter() instanceof Pane pane ? pane : null;
        }
        if (page instanceof Pane pane) {
            // DownloadSettingsPage / AboutPage 这类页面是 StackPane/SpinnerPane，
            // 真正的滚动内容在内部 ScrollPane 里；优先往里加，避免叠在页面上。
            Pane scrollContent = findScrollContent(pane, 0);
            if (scrollContent != null) {
                return scrollContent;
            }
            VBox vbox = findFirstVBox(pane, 0);
            if (vbox != null) {
                return vbox;
            }
            return pane;
        }
        return null;
    }

    private static Pane findScrollContent(Node node, int depth) {
        if (depth > 6 || node == null) {
            return null;
        }
        if (node instanceof ScrollPane scrollPane) {
            return scrollPane.getContent() instanceof Pane pane ? pane : null;
        }
        if (node instanceof Pane pane) {
            for (Node child : pane.getChildren()) {
                Pane found = findScrollContent(child, depth + 1);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static VBox findFirstVBox(Node node, int depth) {
        if (depth > 6 || node == null) {
            return null;
        }
        if (node instanceof VBox vbox) {
            return vbox;
        }
        if (node instanceof Pane pane) {
            for (Node child : pane.getChildren()) {
                VBox found = findFirstVBox(child, depth + 1);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static Pane reflectRootPane(Node page) {
        for (Class<?> type = page.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField("rootPane");
                field.setAccessible(true);
                if (field.get(page) instanceof Pane pane) {
                    return pane;
                }
            } catch (NoSuchFieldException ignored) {
                // 继续往父类找
            } catch (Throwable ignored) {
                return null;
            }
        }
        return null;
    }

    /// 分区标题（HMCL 设置页里那种小标题）。
    public static Node title(String text) {
        return ComponentList.createComponentListTitle(text);
    }

    /// 带帮助提示的分区标题。
    public static Node title(String text, String help) {
        // 3.16 有 (String, String) 重载，3.14/3.15 只有 (String)；反射避免编译期绑定。
        try {
            var method = ComponentList.class.getMethod("createComponentListTitle", String.class, String.class);
            return (Node) method.invoke(null, text, help);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return ComponentList.createComponentListTitle(text);
        }
    }

    /// 一个卡片容器：把多行内容放进同一个圆角卡片。
    public static ComponentList card(Node... children) {
        ComponentList list = new ComponentList();
        if (children != null) {
            list.getContent().addAll(children);
        }
        return list;
    }

    /// 带标题/副标题的卡片。
    public static ComponentSublist sublist(String title, Node... children) {
        ComponentSublist sublist = new ComponentSublist();
        sublist.setTitle(title);
        if (children != null) {
            sublist.getContent().addAll(children);
        }
        return sublist;
    }

    /// 可带副标题的卡片。
    public static ComponentSublist sublist(String title, String subtitle, Node... children) {
        ComponentSublist sublist = sublist(title, children);
        sublist.setSubtitle(subtitle);
        return sublist;
    }

    /// 侧栏/列表里的一行（带图标和点击动作）。
    public static AdvancedListItem item(String title, SVG icon, Runnable action) {
        AdvancedListItem item = new AdvancedListItem();
        item.getStyleClass().add("navigation-drawer-item");
        item.setTitle(title);
        if (icon != null) {
            item.setLeftIcon(icon);
        }
        if (action != null) {
            item.setOnAction(e -> action.run());
        }
        return item;
    }

    /// 普通文本行。
    public static Label label(String text) {
        return new Label(text);
    }

    /// HMCL 风格的按钮（主操作样式）。
    public static JFXButton button(String text, Runnable action) {
        JFXButton button = new JFXButton(text);
        button.getStyleClass().add("dialog-accept");
        if (action != null) {
            button.setOnAction(e -> action.run());
        }
        return button;
    }

    /// 弱化的链接式按钮。
    public static JFXButton linkButton(String text, Runnable action) {
        JFXButton button = new JFXButton(text);
        button.getStyleClass().add("dialog-cancel");
        if (action != null) {
            button.setOnAction(e -> action.run());
        }
        return button;
    }

    public static Separator separator() {
        return new Separator();
    }

    /// 带内边距的纵向容器，适合作为页面主体。
    public static VBox column(Node... children) {
        VBox box = new VBox(10);
        box.setPadding(new Insets(10));
        if (children != null) {
            box.getChildren().addAll(children);
        }
        return box;
    }

    /// 简单的分组标题（用于自定义布局）。
    public static ClassTitle classTitle(String text) {
        return new ClassTitle(text);
    }

    /// 让节点在 VBox 中占满剩余空间。
    public static <T extends Node> T grow(T node) {
        VBox.setVgrow(node, javafx.scene.layout.Priority.ALWAYS);
        return node;
    }

    /// 让 Region 占满宽度。
    public static <T extends Region> T fillWidth(T region) {
        region.setMaxWidth(Double.MAX_VALUE);
        return region;
    }
}
