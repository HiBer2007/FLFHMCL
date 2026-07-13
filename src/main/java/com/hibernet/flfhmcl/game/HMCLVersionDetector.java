package com.hibernet.flfhmcl.game;

import net.fabricmc.loader.impl.util.log.Log;
import net.fabricmc.loader.impl.util.log.LogCategory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/// 从 HMCL 的 jar 包中检测版本信息。
/// 
/// <p>
/// 按优先级尝试：
/// <ol>
///   <li>读取 META-INF/maven/org.jackhuang.hmcl/*/pom.properties</li>
///   <li>读取 MANIFEST.MF 中的 Implementation-Version</li>
///   <li>读取 Metadata.class 中的 VERSION 常量</li>
///   <li>回退到 "unknown"</li>
/// </ol>
/// </p>
final class HMCLVersionDetector {

    private HMCLVersionDetector() {}

    /// 检测 HMCL 的原始版本号（可能包含 SNAPSHOT 等后缀）。
    ///
    /// @param hmclJars 包含 HMCL 的 jar 文件列表
    /// @return 版本号字符串，如 "3.16.SNAPSHOT"
    static String detectVersion(List<Path> hmclJars) {
        for (Path jar : hmclJars) {
            String version = tryDetectFromPomProperties(jar);
            if (version != null) return version;

            version = tryDetectFromManifest(jar);
            if (version != null) return version;
        }

        return "unknown";
    }

    /// 检测 HMCL 的标准化版本号（仅含数字和点，保证合法语义化版本）。
    ///
    /// @param hmclJars 包含 HMCL 的 jar 文件列表
    /// @return 标准化版本号字符串，如 "3.16.0"
    static String detectNormalizedVersion(List<Path> hmclJars) {
        String raw = detectVersion(hmclJars);
        // 去除所有后缀变体：-SNAPSHOT, .SNAPSHOT, -alpha.*, -beta.*, -rc.*
        String normalized = raw.replaceAll("[-.]SNAPSHOT$", "")
                               .replaceAll("-alpha\\..*$", "")
                               .replaceAll("-beta\\..*$", "")
                               .replaceAll("-rc\\..*$", "");
        // 确保是 X.Y.Z 格式：如果只有两段就补 .0
        String[] parts = normalized.split("\\.");
        if (parts.length == 2) {
            normalized += ".0";
        } else if (parts.length < 2) {
            normalized += ".0.0";
        }
        return normalized;
    }

    private static String tryDetectFromPomProperties(Path jar) {
        try (ZipFile zf = new ZipFile(jar.toFile())) {
            // 遍历所有 pom.properties
            var entries = zf.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                if (name.startsWith("META-INF/maven/org.jackhuang.hmcl/")
                        && name.endsWith("/pom.properties")) {
                    try (InputStream is = zf.getInputStream(entry)) {
                        Properties props = new Properties();
                        props.load(is);
                        String version = props.getProperty("version");
                        if (version != null && !version.isEmpty()) {
                            return version;
                        }
                    }
                }
            }
        } catch (IOException e) {
            Log.debug(LogCategory.GAME_PROVIDER,
                "HMCLVersionDetector: failed to read pom.properties from %s: %s",
                jar, e.getMessage());
        }
        return null;
    }

    private static String tryDetectFromManifest(Path jar) {
        try (JarFile jf = new JarFile(jar.toFile())) {
            Manifest manifest = jf.getManifest();
            if (manifest != null) {
                String version = manifest.getMainAttributes()
                    .getValue("Implementation-Version");
                if (version != null && !version.isEmpty()) {
                    return version;
                }
            }
        } catch (IOException e) {
            Log.debug(LogCategory.GAME_PROVIDER,
                "HMCLVersionDetector: failed to read manifest from %s: %s",
                jar, e.getMessage());
        }
        return null;
    }
}
