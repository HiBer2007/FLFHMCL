# HMCL 3.17 任务列表与 FLF 任务 API

## HMCL 3.17.2 的任务列表是什么

HMCL 3.17 新增了全局 `TaskManager`：

- 独立任务按提交顺序**串行**执行，避免多个安装/下载任务同时写同一个 `.minecraft`；
- 一个任务显式声明的子任务可以共享父任务的执行槽；
- 进度对话框可以「转入后台」，不会取消任务；
- 隐藏/完成的任务保留在**任务列表**中，可以恢复进度对话框，或执行任务完成后保留的待处理动作；
- 标题栏右上角的任务按钮显示：
  - `IDLE`：空心列表图标；
  - `PENDING`：有待处理动作或排队任务；
  - `RUNNING`：旋转进度指示器；
- 任务列表页由 `TaskManagerPage` / `TaskListPage` 展示，点击条目会恢复任务或执行待处理动作。

相关类：

```text
org.jackhuang.hmcl.util.TaskManager
org.jackhuang.hmcl.ui.TaskManagerPage
org.jackhuang.hmcl.ui.TaskListPage
org.jackhuang.hmcl.ui.construct.TaskExecutorDialogPane
org.jackhuang.hmcl.ui.construct.TaskListPane
```

## FLF 任务 API

`flf-api` 新增 `com.hibernet.flfmod.api.task`：

```java
TaskHandle handle = FLFTasks.submit(task, "安装 NSUM Runtime");
```

必须在 JavaFX Application Thread 调用。它会：

1. 创建 HMCL 标准进度对话框；
2. 把任务提交到 HMCL 全局任务队列；
3. 自动进入任务列表；
4. 支持隐藏到后台、恢复、取消；
5. 返回可等待的 `TaskHandle`。

### API 一览

```java
FLFTasks.submit(Task<?> task, String title)
FLFTasks.submit(Task<?> task, String title, TaskListener listener)
FLFTasks.tasks()             // ObservableList<TaskExecutorDialogPane>
FLFTasks.status()            // IDLE / RUNNING / PENDING
FLFTasks.statusProperty()    // 可绑定到自定义标题栏
FLFTasks.openTaskList()      // 打开 HMCL 任务列表页
FLFTasks.isFxThread()
```

`TaskHandle`：

```java
handle.completion();                 // CompletableFuture<Boolean>
handle.isQueued();
handle.isRunningInBackground();
handle.hasPendingAction();
handle.pendingAction();
handle.restore();
handle.cancel();
handle.runOrDeferCompletionAction(text, description, action);
handle.pane();                       // 底层 TaskExecutorDialogPane
```

### 典型用法：安装任务失败时弹错误

```java
TaskListener listener = new TaskListener() {
    @Override
    public void onStop(boolean success, TaskExecutor executor) {
        if (success) return;
        Throwable error = executor.getException();
        Platform.runLater(() -> Controllers.dialog(
                "安装失败：" + (error == null ? "未知错误" : error.getMessage())));
    }
};

FLFTasks.submit(task, "安装 NSUM Runtime", listener);
```

这同时修复了 HMCL 3.17 中 `Controllers.taskDialog(TaskExecutor, ...)`
已不存在导致的 `NoSuchMethodError`。
