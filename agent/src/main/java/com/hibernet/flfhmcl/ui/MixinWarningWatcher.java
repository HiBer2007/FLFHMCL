package com.hibernet.flfhmcl.ui;

import com.hibernet.flfhmcl.earlydisplay.EarlyText;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;

/// 捕获 Fabric/Mixin 的非致命注入失败，弹出深黄色警告页。
///
/// <p>警告不会中止启动；用户点击“继续进入 HMCL”后才放行。这样既不会静默漏掉
/// Mixin 版本不匹配，也不会因为一条可选注入失败直接闪退。</p>
public final class MixinWarningWatcher {

    private static final List<String> WARNINGS = new CopyOnWriteArrayList<>();
    private static final CountDownLatch CONTINUE = new CountDownLatch(1);
    private static volatile boolean installed;
    private static volatile boolean shown;

    private MixinWarningWatcher() {
    }

    public static synchronized void install() {
        if (installed) {
            return;
        }
        installed = true;
        try {
            Logger root = (Logger) LogManager.getRootLogger();
            AbstractAppender appender = new AbstractAppender(
                    "FLF-MixinWarningWatcher", null, null, true, Property.EMPTY_ARRAY) {
                @Override
                public void append(LogEvent event) {
                    if (event.getLevel().intLevel() > Level.WARN.intLevel()) {
                        return;
                    }
                    String message = event.getMessage().getFormattedMessage();
                    if (message == null) {
                        return;
                    }
                    if (!message.contains("Mixin apply for mod")
                            && !message.contains("InvalidInjectionException")
                            && !message.contains("Mixin apply failed")
                            && !message.contains("was not found mixins.")
                            && !(message.contains("@Mixin target") && message.contains("was not found"))) {
                        return;
                    }
                    record(message);
                }
            };
            appender.start();
            root.addAppender(appender);
        } catch (Throwable ignored) {
            // 没有 log4j-core 时静默跳过；不能影响启动
        }
    }

    public static boolean hasWarnings() {
        return !WARNINGS.isEmpty();
    }

    private static void record(String raw) {
        String message = raw.length() > 1200 ? raw.substring(0, 1200) + "…" : raw;
        if (WARNINGS.contains(message)) {
            return;
        }
        WARNINGS.add(message);
        if (!shown) {
            shown = true;
            EarlyLoader.showWarning(EarlyText.warningTitle(), WARNINGS,
                    MixinWarningWatcher::continueStartup);
        } else {
            EarlyLoader.showWarning(EarlyText.warningTitle(), WARNINGS,
                    MixinWarningWatcher::continueStartup);
        }
    }

    /// 在 HMCL 主类启动前等待用户确认。
    public static void awaitContinue() {
        if (!hasWarnings()) {
            try {
                // Mixin 解析可能在同一批线程里稍晚于 launch 打印失败信息。
                Thread.sleep(350);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (!hasWarnings()) {
            return;
        }
        try {
            CONTINUE.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public static void continueStartup() {
        EarlyLoader.complete();
        CONTINUE.countDown();
    }
}
