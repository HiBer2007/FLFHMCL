package com.hibernet.flfhmcl.ui;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;
import javafx.util.Duration;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.LinkedHashMap;
import java.util.Map;

/// 启动器 GUI 之前的 Early Loader 窗口（参考 NeoForge FML Early Loader Screen）。
///
/// <p>界面结构：</p>
/// <ul>
///   <li>一条主进度条；</li>
///   <li>多条子进度条，按阶段显示/隐藏（JavaFX、Fabric、mod 入口点、注册表、主界面）；</li>
///   <li>左下角滚动消息（加载了哪个 mod、错误信息等）。</li>
/// </ul>
///
/// <p>GUI 显示完成后由 {@code Launcher#start} 的 Mixin 调用 {@link #complete()}；
/// 如果完成时窗口还没来得及显示，则直接跳过显示。</p>
///
/// <p>可以用 {@code -Dflf.earlyLoader=false} 关闭（CI / 无图形环境）。</p>
public final class EarlyLoader {

    private static final Logger LOG = LogManager.getLogger(EarlyLoader.class);

    private static final boolean ENABLED =
            !"false".equalsIgnoreCase(System.getProperty("flf.earlyLoader"));

    private static final int MAX_MESSAGES = 7;

    private static Stage stage;
    private static ProgressBar mainBar;
    private static Label statusLabel;
    private static VBox subTaskBox;
    private static VBox messageBox;
    private static Timeline watcher;

    private static final Map<String, SubTask> SUB_TASKS = new LinkedHashMap<>();
    private static int plannedTotal;
    private static int completedTasks;

    private static volatile boolean completed;
    private static volatile boolean modsDone;
    private static boolean closed;
    private static boolean closing;
    private static long shownAt;

    private EarlyLoader() {
    }

    public static boolean isEnabled() {
        return ENABLED;
    }

    /// 创建窗口（幂等）；必须早于 {@link #complete()} 调用才会显示。
    public static void begin() {
        if (!ENABLED) {
            return;
        }
        Platform.runLater(EarlyLoader::showNow);
    }

    /// 在 FX 线程上同步创建窗口（调用方必须已经在 FX 线程）。
    public static void beginNow() {
        if (!ENABLED) {
            return;
        }
        showNow();
    }

    /// 从任意线程尽早创建窗口：
    /// 若 JavaFX toolkit 尚未启动，则先启动再显示；已启动则直接排队。
    /// <p>必须在 premain 阶段（而不是 ClassFileTransformer 内）调用，避免类加载器死锁。</p>
    public static void beginFromAnyThread() {
        if (!ENABLED) {
            return;
        }
        try {
            java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
            Platform.startup(() -> {
                try {
                    showNow();
                } finally {
                    latch.countDown();
                }
            });
            latch.await(10, java.util.concurrent.TimeUnit.SECONDS);
        } catch (IllegalStateException alreadyStarted) {
            beginAndWait(3000);
        } catch (Throwable t) {
            LOG.warn("[FLF-EarlyLoader] 启动 JavaFX/显示窗口失败", t);
        }
    }

    /// 在调用 HMCL 主类之前同步创建窗口（用于“GUI 启动前”显示）。
    ///
    /// <p>调用方需要先启动 JavaFX toolkit（{@code Platform.startup}）。</p>
    public static void beginAndWait(long timeoutMs) {
        if (!ENABLED) {
            return;
        }
        try {
            java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
            Platform.runLater(() -> {
                showNow();
                latch.countDown();
            });
            latch.await(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (Throwable t) {
            LOG.warn("[FLF-EarlyLoader] 同步创建窗口失败", t);
        }
    }

    private static void showNow() {
        if (completed || stage != null) {
            return;
        }
        try {
            buildStage();
            LOG.info("[FLF-EarlyLoader] 窗口已显示");
        } catch (Throwable t) {
            LOG.warn("[FLF-EarlyLoader] 创建 Early Loader 失败", t);
        }
    }

    /// 预先声明本次启动一共有多少条子进度（用于主进度条计算）。
    public static void planTasks(int total) {
        if (!ENABLED) {
            return;
        }
        Platform.runLater(() -> {
            plannedTotal = Math.max(plannedTotal, total);
            recomputeMainProgress();
        });
    }

    /// 新增（或显示）一条子进度条。
    public static void subTask(String id, String label) {
        if (!ENABLED) {
            return;
        }
        Platform.runLater(() -> {
            if (closed || subTaskBox == null || SUB_TASKS.containsKey(id)) {
                return;
            }
            ProgressBar bar = new ProgressBar(0);
            bar.setPrefWidth(Double.MAX_VALUE);
            bar.setStyle("-fx-accent: #3b82f6;");
            bar.setPrefHeight(6);

            Label title = new Label(label);
            title.setTextFill(Color.web("#cbd5e1"));
            title.setFont(Font.font("Segoe UI", 12));

            VBox row = new VBox(4, title, bar);
            row.setPadding(new Insets(2, 0, 6, 0));

            subTaskBox.getChildren().add(row);
            SUB_TASKS.put(id, new SubTask(row, bar, title));
            recomputeMainProgress();
        });
    }

    /// 更新子进度（0.0 – 1.0）。
    public static void subProgress(String id, double value) {
        if (!ENABLED) {
            return;
        }
        Platform.runLater(() -> {
            SubTask task = SUB_TASKS.get(id);
            if (task == null || closed) {
                return;
            }
            task.bar.setProgress(clamp(value));
            recomputeMainProgress();
        });
    }

    /// 标记子任务完成并从界面上移除（完成的子进度条不再占位）。
    public static void subDone(String id) {
        if (!ENABLED) {
            return;
        }
        Platform.runLater(() -> {
            SubTask task = SUB_TASKS.remove(id);
            if (task == null || closed) {
                return;
            }
            task.bar.setProgress(1.0);
            subTaskBox.getChildren().remove(task.row());
            completedTasks++;
            recomputeMainProgress();
        });
    }

    /// 左下角追加一条消息。
    public static void message(String text) {
        if (!ENABLED) {
            return;
        }
        LOG.info("[FLF-EarlyLoader] {}", text);
        Platform.runLater(() -> {
            if (messageBox == null || closed) {
                return;
            }
            Label line = new Label(text);
            line.setTextFill(Color.web("#94a3b8"));
            line.setFont(Font.font("Consolas", 11));
            line.setWrapText(true);

            messageBox.getChildren().add(line);
            while (messageBox.getChildren().size() > MAX_MESSAGES) {
                messageBox.getChildren().remove(0);
            }
        });
    }

    /// 标记失败并关闭窗口。
    public static void fail(String message) {
        if (!ENABLED) {
            return;
        }
        message("启动失败: " + message);
        Platform.runLater(() -> {
            if (statusLabel != null) {
                statusLabel.setText("启动失败: " + message);
                statusLabel.setTextFill(Color.web("#f87171"));
            }
        });
        complete();
    }

    /// GUI 显示完成：关闭窗口；如果窗口还没显示，则取消显示。
    public static void complete() {
        if (!ENABLED || completed) {
            return;
        }
        completed = true;
        LOG.info("[FLF-EarlyLoader] GUI 已显示，立即关闭 Early Loader");
        maybeFinish();
    }

    /// mod 初始化 + 注册表冻结完成（与 GUI 显示一起作为关闭条件）。
    public static void modsInitialized() {
        if (!ENABLED) {
            return;
        }
        modsDone = true;
        maybeFinish();
    }

    private static void maybeFinish() {
        Platform.runLater(() -> {
            if (closed || closing) {
                return;
            }
            if (!completed) {
                return;
            }
            if (stage == null) {
                closed = true;
                LOG.info("[FLF-EarlyLoader] 加载完成早于窗口显示，跳过 Early Loader");
                return;
            }
            subDone("gui");
            closeWithDelay(Long.getLong("flf.earlyLoader.hold", 0L));
        });
    }

    private static void closeWithDelay(long delayMs) {
        if (closing) {
            return;
        }
        closing = true;
        if (watcher != null) {
            watcher.stop();
            watcher = null;
        }
        if (delayMs > 0) {
            PauseTransition pause = new PauseTransition(Duration.millis(delayMs));
            pause.setOnFinished(e -> closeNow());
            pause.play();
        } else {
            closeNow();
        }
    }

    private static void closeNow() {
        if (closed) {
            return;
        }
        closed = true;
        if (stage != null) {
            stage.close();
            stage = null;
        }
        LOG.info("[FLF-EarlyLoader] 窗口已关闭（{} ms）", System.currentTimeMillis() - shownAt);
    }

    private static void buildStage() {
        VBox root = new VBox(10);
        root.setPadding(new Insets(22, 24, 18, 24));
        root.setStyle("-fx-background-color: #0f1115;");

        Label title = new Label("FLFHMCL");
        title.setTextFill(Color.web("#f8fafc"));
        title.setFont(Font.font("Segoe UI", FontWeight.BOLD, 28));

        Label subtitle = new Label("Early Loader · Fabric");
        subtitle.setTextFill(Color.web("#94a3b8"));
        subtitle.setFont(Font.font("Segoe UI", 12));

        mainBar = new ProgressBar(0);
        mainBar.setPrefWidth(Double.MAX_VALUE);
        mainBar.setPrefHeight(10);
        mainBar.setStyle("-fx-accent: #22c55e;");

        statusLabel = new Label("正在启动…");
        statusLabel.setTextFill(Color.web("#93c5fd"));
        statusLabel.setFont(Font.font("Segoe UI", 12));

        subTaskBox = new VBox(2);

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        messageBox = new VBox(2);
        messageBox.setAlignment(Pos.BOTTOM_LEFT);

        root.getChildren().addAll(title, subtitle, mainBar, statusLabel, subTaskBox, spacer, messageBox);

        Scene scene = new Scene(root, 560, 440);
        scene.setFill(Color.web("#0f1115"));

        stage = new Stage(StageStyle.UNDECORATED);
        stage.setTitle("FLFHMCL Early Loader");
        stage.setAlwaysOnTop(true);
        stage.setResizable(false);
        stage.setScene(scene);
        stage.centerOnScreen();
        stage.show();

        shownAt = System.currentTimeMillis();
        startWindowWatcher();
    }

    private static void recomputeMainProgress() {
        if (mainBar == null) {
            return;
        }
        int total = Math.max(plannedTotal, completedTasks + SUB_TASKS.size());
        double sum = 0;
        for (SubTask task : SUB_TASKS.values()) {
            sum += task.bar.getProgress();
        }
        if (total > 0) {
            mainBar.setProgress(clamp((completedTasks + sum) / total));
        }

        SubTask last = null;
        for (SubTask task : SUB_TASKS.values()) {
            last = task;
        }
        if (statusLabel != null) {
            statusLabel.setText(last != null ? last.title.getText() : "已完成");
        }
    }

    private static double clamp(double value) {
        return Math.max(0, Math.min(1, value));
    }

    /// 兜底：如果没有 flf-api 的 Launcher 注入，检测到主窗口后也关闭自己。
    private static void startWindowWatcher() {
        watcher = new Timeline(new KeyFrame(Duration.millis(200), event -> {
            if (closed || closing) {
                return;
            }
            for (Window window : Window.getWindows()) {
                if (window == stage || !window.isShowing()) {
                    continue;
                }
                if (window instanceof Stage candidate && candidate.getTitle() != null
                        && !candidate.getTitle().isBlank()) {
                    LOG.info("[FLF-EarlyLoader] 检测到主窗口: {}", candidate.getTitle());
                    complete();
                    return;
                }
            }
            if (System.currentTimeMillis() - shownAt > 120_000) {
                LOG.warn("[FLF-EarlyLoader] 等待主窗口超时，自动关闭");
                complete();
            }
        }));
        watcher.setCycleCount(Animation.INDEFINITE);
        watcher.play();
    }

    private record SubTask(VBox row, ProgressBar bar, Label title) {
    }
}
