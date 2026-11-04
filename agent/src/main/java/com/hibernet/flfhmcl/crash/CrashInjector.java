package com.hibernet.flfhmcl.crash;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/// 将 FLFHMCL 的崩溃处理器直接注入 HMCL jar。
///
/// <p>替换 `org/jackhuang/hmcl/util/CrashReporter.class`，使 HMCL
/// 的所有崩溃入口直接进入 {@link CrashBridge}，不依赖运行时字节码拦截。</p>
public final class CrashInjector {

    private static final String TARGET = "org/jackhuang/hmcl/util/CrashReporter.class";

    private CrashInjector() {
    }

    /// 用法：`java -cp FLFHMCL.jar CrashInjector <hmcl.jar>`。
    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            System.err.println("usage: CrashInjector <hmcl.jar>");
            System.exit(2);
        }
        final Path jar = Paths.get(args[0]);
        if (!Files.isRegularFile(jar)) {
            System.err.println("HMCL jar not found: " + jar);
            System.exit(3);
        }
        final byte[] replacement;
        try (InputStream input = CrashInjector.class.getResourceAsStream("/" + TARGET)) {
            if (input == null) {
                System.err.println("replacement class missing from agent jar");
                System.exit(4);
            }
            replacement = input.readAllBytes();
        }

        final Path temp = jar.resolveSibling(jar.getFileName() + ".flf-inject");
        boolean replaced = false;
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(jar));
             ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(temp))) {
            ZipEntry entry;
            final byte[] buffer = new byte[8192];
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.getName().equals(TARGET)) {
                    final ZipEntry replacementEntry = new ZipEntry(TARGET);
                    out.putNextEntry(replacementEntry);
                    out.write(replacement);
                    out.closeEntry();
                    replaced = true;
                    continue;
                }
                if (entry.getName().startsWith("META-INF/")
                        && (entry.getName().endsWith(".SF")
                        || entry.getName().endsWith(".RSA")
                        || entry.getName().endsWith(".DSA"))) {
                    continue;
                }
                out.putNextEntry(new ZipEntry(entry.getName()));
                int read;
                while ((read = zip.read(buffer)) > 0) {
                    out.write(buffer, 0, read);
                }
                out.closeEntry();
            }
        }
        if (!replaced) {
            Files.deleteIfExists(temp);
            System.err.println("CrashReporter class not found in HMCL jar");
            System.exit(5);
        }
        Files.move(temp, jar, StandardCopyOption.REPLACE_EXISTING);
        System.out.println("injected " + TARGET + " into " + jar);
    }
}
