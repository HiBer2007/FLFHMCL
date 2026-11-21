package com.hibernet.flfmod.api.task;

import javafx.application.Platform;
import javafx.collections.ObservableList;
import org.jackhuang.hmcl.task.Task;
import org.jackhuang.hmcl.task.TaskExecutor;
import org.jackhuang.hmcl.task.TaskListener;
import org.jackhuang.hmcl.ui.Controllers;
import org.jackhuang.hmcl.ui.TaskManagerPage;
import org.jackhuang.hmcl.ui.construct.TaskExecutorDialogPane;
import org.jackhuang.hmcl.util.TaskCancellationAction;
import org.jackhuang.hmcl.util.TaskManager;

import java.util.Objects;

/// HMCL 3.17 任务列表 / 任务管理器的 FLF 封装。
///
/// <p>HMCL 3.17 新增了全局任务队列和任务列表：
/// 独立任务串行执行，进度对话框可以隐藏到后台，完成后可保留待处理动作；
/// 标题栏的任务按钮显示 IDLE/PENDING/RUNNING 状态。</p>
///
/// <p>本类让 FLF 模组用统一的入口提交任务，自动获得进度对话框、
/// 任务列表、排队和后台恢复能力，而不用复制 HMCL 内部调用。</p>
public final class FLFTasks {

    private FLFTasks() {
    }

    /// 用 HMCL 标准进度对话框提交任务。
    ///
    /// <p>必须在 JavaFX Application Thread 调用。任务会进入 HMCL 的全局串行队列；
    /// 返回的句柄可用于取消、恢复对话框或等待完成。</p>
    ///
    /// @param task 要执行的任务
    /// @param title 对话框标题；`null` 时使用 `task.getName()`
    /// @return 任务句柄
    public static TaskHandle submit(Task<?> task, String title) {
        return submit(task, title, null);
    }

    /// 提交任务，并在启动前安装额外的 `TaskListener`。
    ///
    /// <p>监听器会在任务开始前安装，因此可以收到 `onStart`/`onStop`；
    /// HMCL 的进度对话框监听器与本监听器互不覆盖。</p>
    public static TaskHandle submit(Task<?> task, String title, TaskListener listener) {
        Objects.requireNonNull(task, "task");
        requireFxThread();

        TaskExecutor executor = task.executor();
        TaskExecutorDialogPane pane = new TaskExecutorDialogPane(TaskCancellationAction.NORMAL);
        pane.setTitle(title != null ? title : task.getName());
        pane.setExecutor(executor);
        if (listener != null) {
            executor.addTaskListener(listener);
        }

        TaskHandle handle = new TaskHandle(pane, executor);
        Controllers.dialog(pane);
        handle.start();
        return handle;
    }

    /// 当前任务列表的只读视图（运行中、排队中、等待用户操作的任务）。
    ///
    /// <p>必须在 JavaFX Application Thread 调用。</p>
    public static ObservableList<TaskExecutorDialogPane> tasks() {
        requireFxThread();
        return TaskManager.getInstance().getTasks();
    }

    /// 当前聚合状态：IDLE / RUNNING / PENDING。
    ///
    /// <p>后台运行优先于排队/等待操作；只有前台任务时仍是 IDLE。</p>
    public static TaskManager.Status status() {
        requireFxThread();
        return TaskManager.getInstance().statusProperty().get();
    }

    /// 当前状态的可观察属性，用于在标题栏或自定义 UI 中显示任务指示器。
    public static javafx.beans.property.ReadOnlyObjectProperty<TaskManager.Status> statusProperty() {
        requireFxThread();
        return TaskManager.getInstance().statusProperty();
    }

    /// 打开 HMCL 的任务列表页。
    public static void openTaskList() {
        requireFxThread();
        Controllers.navigate(new TaskManagerPage());
    }

    /// 当前是否在 JavaFX Application Thread。
    public static boolean isFxThread() {
        return Platform.isFxApplicationThread();
    }

    private static void requireFxThread() {
        if (!Platform.isFxApplicationThread()) {
            throw new IllegalStateException("FLFTasks 必须在 JavaFX Application Thread 调用");
        }
    }
}
