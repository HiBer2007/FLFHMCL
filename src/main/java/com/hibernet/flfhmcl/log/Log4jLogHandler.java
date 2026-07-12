/*
 * FLFHMCL — Fabric Loader for Hello Minecraft! Launcher
 * Copyright (C) 2026 FLFHMCL Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.hibernet.flfhmcl.log;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.spi.LoggerContext;

import net.fabricmc.loader.impl.util.log.LogCategory;
import net.fabricmc.loader.impl.util.log.LogHandler;
import net.fabricmc.loader.impl.util.log.LogLevel;

/// 将 Fabric Loader 的 {@link LogHandler} 桥接到 Log4j 2。
///
/// <p>当 FLFHMCL 初始化时，通过 {@link net.fabricmc.loader.impl.util.log.Log#init(LogHandler)}
/// 注册此处理器，使 Fabric Loader 内部的所有日志输出都路由到 Log4j。</p>
///
/// <p>此实现参考了 Fabric Loader 原版 minecraft 源集中的 {@code Log4jLogHandler}，
/// 但剔除了 Log4j JNDI 补丁（已由 Log4j 2.17+ 上游修复）和 Minecraft 特定逻辑。</p>
public final class Log4jLogHandler implements LogHandler {

    @Override
    public boolean shouldLog(LogLevel level, LogCategory category) {
        return getLogger(category).isEnabled(translateLogLevel(level));
    }

    @Override
    public void log(long time, LogLevel level, LogCategory category, String msg, Throwable exc,
                    boolean fromReplay, boolean wasSuppressed) {
        if (msg == null && exc == null) return;
        getLogger(category).log(translateLogLevel(level), msg, exc);
    }

    @Override
    public void close() {
        // Log4j 由 JVM 关闭时自动清理
    }

    /// 获取或创建与给定 Fabric LogCategory 对应的 Log4j Logger。
    private static Logger getLogger(LogCategory category) {
        Logger ret = (Logger) category.data;
        if (ret == null) {
            category.data = ret = LogManager.getLogger(category.toString());
        }
        return ret;
    }

    /// 将 Fabric Loader 的日志级别映射到 Log4j 级别。
    private static Level translateLogLevel(LogLevel level) {
        switch (level) {
            case ERROR: return Level.ERROR;
            case WARN:  return Level.WARN;
            case INFO:  return Level.INFO;
            case DEBUG: return Level.DEBUG;
            case TRACE: return Level.TRACE;
            default:    return Level.INFO;
        }
    }
}
