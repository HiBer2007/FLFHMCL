package com.hibernet.flfhmcl.agent;

import com.hibernet.flfhmcl.util.FLFLogger;


import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Method;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.ProtectionDomain;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarFile;

// ASM imports for bytecode manipulation
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

/// FLFHMCL Java Agent。
/// 
/// <p>
/// 在 premain 阶段将 libraries/ 下的所有 jar 注册到 class loader，
/// 然后拦截 HMCL 入口类的加载，将控制权交给 Fabric Loader 的 KnotClient。
/// </p>
public final class FLFAgent {

    private static final FLFLogger LOG = FLFLogger.forClass(FLFAgent.class);

    public static final String BOOTSTRAPPED_PROP = "flfhmcl.bootstrapped";
    public static final String MAIN_CLASS_PROP = "flfhmcl.hmclMainClass";
    public static final String GAME_DIR_PROP = "flfhmcl.gameDir";

    static final String KNOT_CLIENT_CLASS = "net.fabricmc.loader.impl.launch.knot.KnotClient";

    /// 需要拦截的 HMCL 入口类名（内部 '/' 格式）
    /// Main 是 HMCLBoot/Main.java 的入口；EntryPoint 在 shadow jar 前被替换
    static final String[] INTERCEPT_POINTS = {
        "org/jackhuang/hmcl/Main",
        "org/jackhuang/hmcl/EntryPoint"
    };

    static final String LIBRARIES_DIR = "libraries";
    private static volatile boolean initialized;

    private FLFAgent() {}

    public static void premain(String agentArgs, Instrumentation inst) {
        LOG.info("premain() invoked, args=%s", agentArgs);
        if (initialized) { LOG.warning("Already initialized."); return; }
        initialized = true;

        try {
            // ---- 1. 注册 LWJGL 依赖，启动 Early Display（先于 mclhr） ----
            registerEarlyDisplayLibraries(inst);
            com.hibernet.flfhmcl.ui.EarlyLoader.start();

            // ---- 2. 由 mclhr 加载 Fabric Loader 依赖 ----
            registerFabricLibraries(inst);

            // ---- 1b. 注册 JavaFX jar（优先 mclhr，回退 HMCL 缓存） ----
            // mclhr 从共享库仓解析 JavaFX；未安装 mclhr 时回退到旧版 HMCL 缓存扫描。
            int fxCount = 0;
            java.util.List<Path> mclhrJars = MclhrBridge.resolveJavaFx();
            if (!mclhrJars.isEmpty()) {
                for (Path jar : mclhrJars) {
                    try {
                        inst.appendToSystemClassLoaderSearch(new JarFile(jar.toFile()));
                        fxCount++;
                    } catch (IOException ex) {
                        LOG.error("skip javafx %s: %s", jar.getFileName(), ex.getMessage());
                    }
                }
                LOG.info("Registered %d JavaFX jars via mclhr.", fxCount);
            } else {
                fxCount = registerJavaFxFromHmclCache(inst);
            }


            // ---- 2. 设置系统属性 ----
            String gd = System.getProperty(GAME_DIR_PROP);
            if (gd == null) System.setProperty(GAME_DIR_PROP, Paths.get(".").toAbsolutePath().toString());
            System.setProperty("fabric.side", "client");
            System.setProperty(BOOTSTRAPPED_PROP, "true");

            // ---- 3. 注册 ClassFileTransformer 拦截入口类 ----
            inst.addTransformer(new Interceptor(), true);

            LOG.info("premain() done. Awaiting class load...");

        } catch (Exception e) {
            LOG.error("premain failed: %s", e.getMessage());
        }
    }

    /// 通过 mclhr 清单加载 Fabric Loader 依赖；失败时回退到目录扫描。
    private static void registerEarlyDisplayLibraries(Instrumentation inst) {
        Path libDir = findLibrariesDir();
        if (!Files.isDirectory(libDir)) {
            return;
        }
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(libDir, "*.jar")) {
            for (Path jar : ds) {
                String name = jar.getFileName().toString();
                if (!name.startsWith("lwjgl-") && !name.startsWith("org_lwjgl_")) {
                    continue;
                }
                try {
                    inst.appendToSystemClassLoaderSearch(new JarFile(jar.toFile()));
                } catch (IOException ex) {
                    LOG.warning("skip lwjgl %s: %s", jar.getFileName(), ex.getMessage());
                }
            }
        } catch (IOException ex) {
            LOG.warning("scan lwjgl jars failed: %s", ex.getMessage());
        }
    }

    private static void registerFabricLibraries(Instrumentation inst) {
        com.hibernet.flfhmcl.earlydisplay.ProgressMeter meter =
                com.hibernet.flfhmcl.ui.EarlyLoader.push("加载 Fabric Loader", 100);
        List<Path> stores = libraryStores();
        Path manifest = instanceManifest();
        if (manifest != null && Files.isRegularFile(manifest)) {
            try {
                int count = MclhrBridge.loadManifest(manifest, stores,
                        jar -> inst.appendToSystemClassLoaderSearch(new JarFile(jar.toFile())),
                        (message, percent) -> {
                            if (meter != null) {
                                meter.setAbsolute(percent);
                            }
                        });
                LOG.info("mclhr loaded %d Fabric libraries from %s", count, manifest);
                if (meter != null) {
                    meter.complete();
                }
                return;
            } catch (Throwable t) {
                LOG.warning("mclhr 加载 Fabric 库失败，回退目录扫描: %s", t);
            }
        }

        Path libDir = findLibrariesDir();
        LOG.info("libraries dir: %s", libDir);
        if (Files.isDirectory(libDir)) {
            int n = 0;
            try (DirectoryStream<Path> ds = Files.newDirectoryStream(libDir, "*.jar")) {
                final String loaderVersion = System.getProperty("flf.loader.version", "");
                for (Path j : ds) {
                    final String jarName = j.getFileName().toString();
                    if (!loaderVersion.isBlank() && jarName.startsWith("net_fabricmc_fabric-loader_")
                            && !jarName.equals("net_fabricmc_fabric-loader_" + loaderVersion + ".jar")) {
                        LOG.info("skip other fabric-loader: %s", jarName);
                        continue;
                    }
                    try {
                        inst.appendToSystemClassLoaderSearch(new JarFile(j.toFile()));
                        n++;
                    } catch (IOException ex) {
                        LOG.error("skip %s: %s", j.getFileName(), ex.getMessage());
                    }
                }
            } catch (IOException ex) {
                LOG.error("scan libraries failed: %s", ex.getMessage());
            }
            LOG.info("Registered %d jars from libraries/.", n);
        } else {
            LOG.error("libraries/ NOT FOUND at %s — Fabric Loader won't be available!", libDir);
        }
        if (meter != null) {
            meter.complete();
        }
    }

    private static List<Path> libraryStores() {
        List<Path> stores = new ArrayList<>();
        String explicit = System.getProperty("flf.libraries.dir");
        if (explicit != null && !explicit.isBlank()) {
            for (String part : explicit.split(";")) {
                if (!part.isBlank()) {
                    stores.add(Paths.get(part));
                }
            }
        }
        stores.add(flfHome().resolve("libraries"));
        stores.add(gameDir().resolve("libraries"));
        return stores.stream().filter(Files::isDirectory).distinct().toList();
    }

    private static Path instanceManifest() {
        String profileDir = System.getProperty("flf.profile");
        if (profileDir != null && !profileDir.isBlank()) {
            Path manifest = Paths.get(profileDir).resolve("mclhr.json");
            if (Files.isRegularFile(manifest)) {
                return manifest;
            }
        }
        String explicit = System.getProperty("flf.mclhr.manifest");
        if (explicit != null && !explicit.isBlank()) {
            return Paths.get(explicit);
        }
        String id = System.getProperty("flf.instance");
        if (id != null && !id.isBlank()) {
            Path profile = flfHome().resolve("profile").resolve(id).resolve("mclhr.json");
            if (Files.isRegularFile(profile)) {
                return profile;
            }
            // 兼容旧位置
            return flfHome().resolve("instances").resolve(id).resolve("mclhr.json");
        }
        return flfHome().resolve("mclhr.json");
    }

    private static Path flfHome() {
        String home = System.getProperty("flf.home");
        return home != null && !home.isBlank()
                ? Paths.get(home)
                : gameDir().resolve(".flfhmcl");
    }

    private static Path gameDir() {
        String dir = System.getProperty("flfhmcl.gameDir");
        return dir != null && !dir.isBlank()
                ? Paths.get(dir)
                : Paths.get(".").toAbsolutePath();
    }

    /// 回退路径：扫描 HMCL 缓存目录下的 JavaFX jar。
    private static int registerJavaFxFromHmclCache(Instrumentation inst) {
        String appData = System.getenv("APPDATA");
        if (appData == null) {
            return 0;
        }
        Path hmclDepsDir = Paths.get(appData, ".hmcl", "dependencies");
        if (!Files.isDirectory(hmclDepsDir)) {
            return 0;
        }

        int fxCount = 0;
        try (DirectoryStream<Path> platformDirs = Files.newDirectoryStream(hmclDepsDir)) {
            for (Path platformDir : platformDirs) {
                if (!Files.isDirectory(platformDir)) continue;
                Path fxDir = platformDir.resolve("openjfx");
                if (!Files.isDirectory(fxDir)) continue;
                try (DirectoryStream<Path> stream = Files.newDirectoryStream(fxDir, "javafx-*.jar")) {
                    for (Path jar : stream) {
                        try {
                            inst.appendToSystemClassLoaderSearch(new JarFile(jar.toFile()));
                            fxCount++;
                        } catch (IOException ex) {
                            LOG.error("skip javafx %s: %s", jar.getFileName(), ex.getMessage());
                        }
                    }
                } catch (IOException ignored) {}
            }
        } catch (IOException ignored) {}

        if (fxCount > 0) LOG.info("Registered %d JavaFX jars from HMCL cache.", fxCount);
        else LOG.warning("No JavaFX jars found in HMCL cache under %s", hmclDepsDir);
        return fxCount;
    }

    public static void agentmain(String agentArgs, Instrumentation inst) { premain(agentArgs, inst); }

    // ========== 目录定位 ==========

    static Path findLibrariesDir() {
        // 启动器/共享库仓显式指定的库目录优先
        String explicit = System.getProperty("flf.libraries.dir");
        if (explicit != null && !explicit.isBlank()) {
            Path p = Paths.get(explicit);
            if (Files.isDirectory(p)) return p;
        }
        try {
            URL u = FLFAgent.class.getProtectionDomain().getCodeSource().getLocation();
            if (u != null) {
                Path p = Paths.get(u.toURI()).getParent().resolve(LIBRARIES_DIR);
                if (Files.isDirectory(p)) return p;
            }
        } catch (Exception ignored) {}
        Path c = Paths.get(LIBRARIES_DIR).toAbsolutePath();
        if (Files.isDirectory(c)) return c;
        Path b = Paths.get("build", LIBRARIES_DIR).toAbsolutePath();
        if (Files.isDirectory(b)) return b;
        return c;
    }

    // ========== ClassFileTransformer ==========

    /// ClassFileTransformer 同步启动 Fabric Loader 后，
    /// 将入口类的 main() 替换为空方法，防止原始流程二次触发。
    static final class Interceptor implements ClassFileTransformer {
        private volatile boolean done;

        @Override
        public byte[] transform(ClassLoader loader, String clsName,
                Class<?> being, ProtectionDomain pd, byte[] originalBytes) {
            if (Boolean.getBoolean("flf.knot.direct")) {
                return null;
            }
            for (String target : INTERCEPT_POINTS) {
                if (target.equals(clsName) && !done) {
                    done = true;
                    LOG.info("Intercepted %s — bootstrapping Fabric Loader...", clsName);
                    try {
                        Class<?> kc = Class.forName(KNOT_CLIENT_CLASS);
                        Method m = kc.getMethod("main", String[].class);
                        String gd = System.getProperty(GAME_DIR_PROP, ".");
                        // Fabric 的 GameDir 是 HMCL 这个被托管程序的工作目录，不是
                        // Minecraft 实例目录。优先使用 hmcl.home / hmcl.dir；缺失时
                        // 从实例 .minecraft 的兄弟目录推导 .hmcl。
                        String hmclHome = System.getProperty("hmcl.home");
                        if (hmclHome == null || hmclHome.isBlank()) {
                            hmclHome = System.getProperty("hmcl.dir");
                        }
                        if (hmclHome == null || hmclHome.isBlank()) {
                            Path minecraft = Paths.get(gd).toAbsolutePath().normalize();
                            Path parent = minecraft.getParent();
                            hmclHome = (parent != null ? parent.resolve(".hmcl") : Paths.get(".hmcl"))
                                    .toString();
                        }
                        String mc = System.getProperty(MAIN_CLASS_PROP, "org.jackhuang.hmcl.Launcher");
                        m.invoke(null, (Object) new String[]{"--gameDir", hmclHome, "--hmclMainClass", mc});
                        LOG.info("Fabric Loader returned.");
                    } catch (Exception e) {
                        LOG.error("Bootstrap failed: %s", messageWithCause(e));
                        // 显示原生错误对话框（避免 JavaFX 未初始化时无反馈）
                        showErrorDialog("FLFHMCL 启动失败",
                                "Fabric Loader 引导时发生错误，HMCL 无法启动。",
                                e);
                        com.hibernet.flfhmcl.ui.EarlyLoader.holdForDiagnostics();
                        System.exit(1);
                    }

                    // 构造替换后的字节码：将 main() 改为只 return
                    byte[] patched = replaceMainWithEmpty(originalBytes, clsName);
                    if (patched != null) {
                        LOG.debug("Replaced %s main() with no-op stub.", clsName);
                        return patched;
                    }
                }
            }
            return null; // 未拦截的类不修改
        }

        /// 使用 ASM 将目标类的 main(String[]) 方法替换为只 return。
        private byte[] replaceMainWithEmpty(byte[] original, String clsName) {
            try {
                ClassReader cr = new ClassReader(original);
                ClassNode cn = new ClassNode();
                cr.accept(cn, 0);

                for (int i = 0; i < cn.methods.size(); i++) {
                    MethodNode mn = cn.methods.get(i);
                    if ("main".equals(mn.name) && "([Ljava/lang/String;)V".equals(mn.desc)) {
                        // 清空方法体，只保留 return
                        mn.instructions.clear();
                        mn.instructions.add(new InsnNode(Opcodes.RETURN));
                        mn.tryCatchBlocks.clear();
                        mn.localVariables.clear();
                        mn.maxStack = 0;
                        mn.maxLocals = 1;

                        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
                        cn.accept(cw);
                        return cw.toByteArray();
                    }
                }

                LOG.warning("No main([Ljava/lang/String;)V found in %s", clsName);
                return null;
            } catch (Exception e) {
                LOG.error("ASM patch failed for %s: %s", clsName, e.getMessage());
                return null;
            }
        }

        static String messageWithCause(Throwable t) {
            StringBuilder sb = new StringBuilder(t.toString());
            for (Throwable c = t.getCause(); c != null; c = c.getCause())
                sb.append("\n  caused by: ").append(c);
            return sb.toString();
        }
    }

    /// 使用 Swing 显示原生错误对话框（不依赖 JavaFX）。
    private static void showErrorDialog(String title, String message, Throwable cause) {
        try {
            java.util.List<String> details = new java.util.ArrayList<>();
            details.add(message == null ? "未知错误" : message);
            if (cause != null) {
                details.add(Interceptor.messageWithCause(cause));
                for (StackTraceElement element : cause.getStackTrace()) {
                    details.add("  at " + element);
                }
            }
            com.hibernet.flfhmcl.ui.EarlyLoader.fail(title, details);
        } catch (Throwable ignored) {
            // Early Display 不可用时继续走下面的 Swing 兜底
        }
        try {
            // 使用反射加载 javax.swing 以避免编译时依赖
            Class<?> jopClass = Class.forName("javax.swing.JOptionPane");
            Class<?> frameClass = Class.forName("javax.swing.JFrame");

            Object frame = frameClass.getDeclaredConstructor().newInstance();
            frameClass.getMethod("setTitle", String.class).invoke(frame, "FLFHMCL - " + title);
            frameClass.getMethod("setSize", int.class, int.class).invoke(frame, 600, 400);
            frameClass.getMethod("setLocationRelativeTo", Object.class).invoke(frame, java.awt.Component.class.cast(null));
            frameClass.getMethod("setDefaultCloseOperation", int.class).invoke(frame, 3); // EXIT_ON_CLOSE

            // 构建错误详情
            StringBuilder fullMsg = new StringBuilder(message);
            fullMsg.append("\n\n").append(Interceptor.messageWithCause(cause));

            javax.swing.JTextArea textArea = new javax.swing.JTextArea(fullMsg.toString());
            textArea.setEditable(false);
            textArea.setFont(new java.awt.Font("Monospaced", java.awt.Font.PLAIN, 12));

            javax.swing.JScrollPane scrollPane = new javax.swing.JScrollPane(textArea);
            frameClass.getMethod("add", java.awt.Component.class).invoke(frame, scrollPane);

            frameClass.getMethod("setVisible", boolean.class).invoke(frame, true);
            frameClass.getMethod("toFront", Object.class).invoke(frame);

            // 已在显示窗口，不必显示额外弹窗 — 但留一个以防窗口关闭过快
        } catch (Exception ignored) {
            // Swing 都不可用？那就 fallback 到控制台，已经由 LOG.error 打印过了
        }
    }
}
