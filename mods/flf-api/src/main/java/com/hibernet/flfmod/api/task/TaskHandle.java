package com.hibernet.flfmod.api.task;

import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import org.jackhuang.hmcl.task.TaskExecutor;
import org.jackhuang.hmcl.ui.construct.TaskExecutorDialogPane;

import java.util.concurrent.CompletableFuture;

/// 一个通过 {@link FLFTasks#submit} 提交的任务句柄。
///
/// <p>所有涉及 JavaFX 控件的方法都必须在 FX 线程调用；{@link #completion()} 可以在任意线程等待。</p>
public final class TaskHandle {

    private final TaskExecutorDialogPane pane;
    private final TaskExecutor executor;
    private volatile CompletableFuture<Boolean> completion;

    TaskHandle(TaskExecutorDialogPane pane, TaskExecutor executor, CompletableFuture<Boolean> completion) {
        this.pane = pane;
        this.executor = executor;
        this.completion = completion;
    }

    TaskHandle(TaskExecutorDialogPane pane, TaskExecutor executor) {
        this(pane, executor, null);
    }

    /// HMCL 3.17 的 `TaskExecutorDialogPane` 自己启动执行；
    /// 3.16 由 `Controllers.taskDialog` 启动，因此这里只处理新版。
    void start() {
        if (completion == null) {
            completion = pane.startExecutor();
        }
    }

    /// 完成信号：任务执行和清理监听器都结束后完成，值为是否成功。
    public CompletableFuture<Boolean> completion() {
        CompletableFuture<Boolean> result = completion;
        if (result == null) {
            throw new IllegalStateException("任务尚未提交");
        }
        return result;
    }

    /// 进度对话框标题。
    public String title() {
        return pane.getTitle();
    }

    /// 是否还在排队等待执行槽位。
    public boolean isQueued() {
        return pane.queuedProperty().get();
    }

    /// 是否已隐藏到后台执行。
    public boolean isRunningInBackground() {
        return pane.runningInBackgroundProperty().get();
    }

    /// 是否有等待用户激活的完成动作。
    public boolean hasPendingAction() {
        return pane.pendingActionProperty().get() != null;
    }

    /// 当前待处理动作，可能为 `null`。
    public TaskExecutorDialogPane.PendingAction pendingAction() {
        return pane.pendingActionProperty().get();
    }

    /// 排队状态属性。
    public ReadOnlyBooleanProperty queuedProperty() {
        return pane.queuedProperty();
    }

    /// 后台运行状态属性。
    public ReadOnlyBooleanProperty runningInBackgroundProperty() {
        return pane.runningInBackgroundProperty();
    }

    /// 待处理动作属性。
    public ReadOnlyObjectProperty<TaskExecutorDialogPane.PendingAction> pendingActionProperty() {
        return pane.pendingActionProperty();
    }

    /// 恢复被隐藏的进度对话框；未运行或已在显示时无效果。
    public void restore() {
        pane.restore();
    }

    /// 请求取消任务。
    public void cancel() {
        executor.cancel();
    }

    /// 任务成功结束后，在前台立即执行动作，或在后台保留为任务列表中的待处理动作。
    ///
    /// @return `true` 表示已立即执行，`false` 表示已保留为待处理动作
    public boolean runOrDeferCompletionAction(String text, String description, Runnable action) {
        return pane.runOrDeferCompletionAction(text, description, action);
    }

    /// 暴露底层 HMCL 对话框，供需要更细粒度控制的扩展使用。
    public TaskExecutorDialogPane pane() {
        return pane;
    }
}
