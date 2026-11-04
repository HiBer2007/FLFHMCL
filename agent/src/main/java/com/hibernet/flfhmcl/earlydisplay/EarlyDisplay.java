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
