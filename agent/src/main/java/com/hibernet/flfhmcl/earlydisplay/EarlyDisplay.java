package com.hibernet.flfhmcl.earlydisplay;

/** 可替换的 Early Display 提供者（类似 FML 的 ImmediateWindowProvider）。 */
public interface EarlyDisplay extends AutoCloseable {

    /** 启动窗口（幂等）。 */
    void start();

    /** 根进度条的标签（根条始终 indeterminate）。 */
    void rootLabel(String label);

    /** 新增一条子进度条，返回可更新的句柄。 */
    Meter push(String label, int steps);

    /** 左下角消息。 */
    void message(String text);

    /**
     * 显示诊断详情；实现应扩展窗口并在列表区域绘制。
     * 默认实现退化为逐行消息，供无窗口后端使用。
     */
    default void showDetails(String title, java.util.List<String> lines, boolean error) {
        if (title != null && !title.isBlank()) {
            message(title);
        }
        if (lines != null) {
            for (String line : lines) {
                message(line);
            }
        }
    }

    /**
     * 可继续的警告页：默认退化为 showDetails；Swing 实现显示深黄色警告和继续按钮。
     */
    default void showWarning(String title, java.util.List<String> lines, Runnable onContinue) {
        showDetails(title, lines, false);
    }

    /** 关闭窗口。 */
    @Override
    void close();

    /** 子进度条句柄。 */
    interface Meter {
        void setAbsolute(int value);

        void increment();

        void label(String text);

        void complete();
    }
}
