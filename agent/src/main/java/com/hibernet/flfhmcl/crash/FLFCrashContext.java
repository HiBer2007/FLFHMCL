package com.hibernet.flfhmcl.crash;

import java.nio.file.Path;

/// 传给崩溃处理器的上下文。
public record FLFCrashContext(
        Thread thread,
        Throwable error,
        String flfVersion,
        String instance,
        Path profileDir,
        Path crashReportFile,
        String reportText
) {
}
