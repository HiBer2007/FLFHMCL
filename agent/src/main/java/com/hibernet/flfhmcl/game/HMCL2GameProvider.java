package com.hibernet.flfhmcl.game;

import com.hibernet.flfhmcl.log.Log4jLogHandler;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.metadata.ModEnvironment;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.fabricmc.loader.impl.game.GameProvider;
import net.fabricmc.loader.impl.game.patch.GameTransformer;
import net.fabricmc.loader.impl.launch.FabricLauncher;
import net.fabricmc.loader.impl.metadata.BuiltinModMetadata;
import net.fabricmc.loader.impl.util.Arguments;
import net.fabricmc.loader.impl.util.log.Log;
import net.fabricmc.loader.impl.util.log.LogCategory;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/// HMCL 2.x（Swing 时代）的 Fabric GameProvider 封装器。
///
/// <p>HMCL 2.x 与 3.x 是完全不同的代码库：
/// <ul>
///   <li>2.5.x 主类为 {@code org.jackhuang.hellominecraft.launcher.Main}（旧包名）</li>
///   <li>2.7.x 主类为 {@code org.jackhuang.hmcl.Main}，但没有 3.x 的
///       {@code Launcher}/{@code Metadata}/{@code ui.Controllers} 签名类</li>
///   <li>界面是 Swing/AWT，不是 JavaFX；flf-title 等 JavaFX mod 不适用</li>
/// </ul>
///
/// 本 Provider 只负责把 2.x jar 定位为 Fabric 的“游戏”，让 Fabric Loader
/// 能接管入口、加载 Fabric mod 并提供 Mixin 能力。它不会假装 2.x 是 3.x，
/// 也不会初始化 JavaFX 入口点。</p>
public final class HMCL2GameProvider implements GameProvider {

    private static final String[] LEGACY_MAIN_CLASSES = {
        "org.jackhuang.hmcl.Main",                                // 2.7.x
        "org.jackhuang.hellominecraft.launcher.Main",             // 2.5.x
        "org.jackhuang.hellominecraft.launcher.Launcher"          // 更老的备用
    };

    private static final String[] LEGACY_SIGNATURE_CLASSES = {
        "org/jackhuang/hmcl/Main.class",
        "org/jackhuang/hellominecraft/launcher/Main.class",
        "org/jackhuang/hellominecraft/launcher/Launcher.class"
    };

    /// 3.x 的签名类；只要存在任一，就不应由本 Provider 接管。
    private static final String[] MODERN_SIGNATURE_CLASSES = {
        "org/jackhuang/hmcl/Launcher.class",
        "org/jackhuang/hmcl/Metadata.class",
        "org/jackhuang/hmcl/ui/Controllers.class"
    };

    private Arguments arguments;
    private Path gameDirectory;
    private String mainClass;
    private final List<Path> gameJars = new ArrayList<>(2);
    private final GameTransformer transformer = new HMCLGameTransformer();
    private EnvType envType = EnvType.CLIENT;

    @Override
    public String getGameId() {
        return "hmcl2";
    }

    @Override
    public String getGameName() {
        return "Hello Minecraft! Launcher (2.x)";
    }

    @Override
    public String getRawGameVersion() {
        return detectVersion();
    }

    @Override
    public String getNormalizedGameVersion() {
        String raw = getRawGameVersion();
        String normalized = raw.replaceAll("[-.]SNAPSHOT$", "");
        String[] parts = normalized.split("\\.");
        if (parts.length == 2) {
            normalized += ".0";
        } else if (parts.length < 2) {
            normalized += ".0.0";
        }
        return normalized;
    }

    @Override
    public Collection<BuiltinMod> getBuiltinMods() {
        String version = getNormalizedGameVersion();
        ModMetadata meta = new BuiltinModMetadata.Builder("hmcl", version)
                .setName("Hello Minecraft! Launcher (2.x)")
                .setDescription("HMCL 2.x — legacy Swing launcher")
                .setEnvironment(ModEnvironment.CLIENT)
                .addAuthor("huangyuhui", Collections.emptyMap())
                .addLicense("GPL-3.0")
                .build();
        Log.info(LogCategory.GAME_PROVIDER,
                "HMCL2GameProvider: 注册内置模组 hmcl@%s (legacy)", version);
        return Collections.singletonList(new BuiltinMod(
                Collections.unmodifiableList(gameJars), meta));
    }

    @Override
    public String getEntrypoint() {
        return mainClass != null ? mainClass : LEGACY_MAIN_CLASSES[0];
    }

    @Override
    public Path getLaunchDirectory() {
        return gameDirectory != null
                ? gameDirectory
                : Paths.get(".").toAbsolutePath().normalize();
    }

    @Override
    public boolean requiresUrlClassLoader() {
        return false;
    }

    @Override
    public Set<BuiltinTransform> getBuiltinTransforms(String className) {
        // 2.x 是 Swing；只做环境剥离，不做 3.x 的 CLASS_TWEAKS。
        return EnumSet.of(BuiltinTransform.STRIP_ENVIRONMENT);
    }

    @Override
    public boolean isEnabled() {
        return true;
    }

    @Override
    public boolean locateGame(FabricLauncher launcher, String[] args) {
        this.envType = launcher.getEnvironmentType();
        this.arguments = new Arguments();
        this.arguments.parse(args);

        String gameDirArg = arguments.get("gameDir");
        this.gameDirectory = gameDirArg != null
                ? Paths.get(gameDirArg).toAbsolutePath().normalize()
                : Paths.get(".").toAbsolutePath().normalize();

        String explicitJar = System.getProperty("flf.hmcl.jar");
        if (explicitJar == null || explicitJar.isBlank()) {
            explicitJar = System.getProperty("fabric.gameJarPath");
        }
        if (explicitJar != null && !explicitJar.isBlank()) {
            Path path = Paths.get(explicitJar);
            if (isLegacyContainer(path)) {
                addJar(path);
            }
        }

        for (Path path : launcher.getClassPath()) {
            if (isLegacyContainer(path)) {
                addJar(path);
            }
        }

        if (gameJars.isEmpty()) {
            return false;
        }

        this.mainClass = detectMainClass();
        System.setProperty("flfhmcl.hmclVersion", getRawGameVersion());
        System.setProperty("flfhmcl.hmcl.generation", "2");
        System.setProperty("flfhmcl.ui", "swing");

        Log.info(LogCategory.GAME_PROVIDER,
                "HMCL2GameProvider: located HMCL 2.x, main=%s, jars=%d, version=%s",
                mainClass, gameJars.size(), getRawGameVersion());
        return true;
    }

    private void addJar(Path path) {
        if (!gameJars.contains(path)) {
            gameJars.add(path);
            Log.info(LogCategory.GAME_PROVIDER,
                    "HMCL2GameProvider: found legacy HMCL at %s", path);
        }
    }

    /// 2.x 容器：必须包含 2.x 入口，且不能包含 3.x 的 Launcher/Metadata/Controllers。
    private boolean isLegacyContainer(Path path) {
        if (path == null || !Files.exists(path)) {
            return false;
        }
        if (Files.isDirectory(path)) {
            return hasAny(path, LEGACY_SIGNATURE_CLASSES)
                    && !hasAny(path, MODERN_SIGNATURE_CLASSES);
        }
        if (!path.getFileName().toString().endsWith(".jar")) {
            return false;
        }
        try (ZipFile zf = new ZipFile(path.toFile())) {
            boolean legacy = false;
            for (String sig : LEGACY_SIGNATURE_CLASSES) {
                if (zf.getEntry(sig) != null) {
                    legacy = true;
                    break;
                }
            }
            if (!legacy) {
                return false;
            }
            for (String sig : MODERN_SIGNATURE_CLASSES) {
                if (zf.getEntry(sig) != null) {
                    return false;
                }
            }
            return true;
        } catch (IOException e) {
            Log.warn(LogCategory.GAME_PROVIDER,
                    "HMCL2GameProvider: failed to inspect %s: %s", path, e.getMessage());
            return false;
        }
    }

    private static boolean hasAny(Path root, String[] classes) {
        for (String cls : classes) {
            if (Files.exists(root.resolve(cls))) {
                return true;
            }
        }
        return false;
    }

    private String detectMainClass() {
        for (Path jar : gameJars) {
            try (JarFile jf = new JarFile(jar.toFile())) {
                Manifest manifest = jf.getManifest();
                if (manifest != null) {
                    String mc = manifest.getMainAttributes().getValue("Main-Class");
                    if (mc != null && (mc.startsWith("org.jackhuang.hmcl.")
                            || mc.startsWith("org.jackhuang.hellominecraft."))) {
                        return mc;
                    }
                }
            } catch (IOException ignored) {
            }
        }
        // 2.7.x 有 org.jackhuang.hmcl.Main；2.5.x 用旧包名。
        for (String candidate : LEGACY_MAIN_CLASSES) {
            if (classExists(candidate)) {
                return candidate;
            }
        }
        return LEGACY_MAIN_CLASSES[0];
    }

    private boolean classExists(String className) {
        String resource = className.replace('.', '/') + ".class";
        for (Path jar : gameJars) {
            try (ZipFile zf = new ZipFile(jar.toFile())) {
                if (zf.getEntry(resource) != null) {
                    return true;
                }
            } catch (IOException ignored) {
            }
        }
        return false;
    }

    private String detectVersion() {
        for (Path jar : gameJars) {
            // 2.x 的 jar 文件名就是最可靠的版本来源；旧 jar 里的 pom.properties
            // 可能属于打包进去的第三方库（例如 2.2-cj-1.0），不能优先采用。
            String name = jar.getFileName().toString();
            var matcher = java.util.regex.Pattern
                    .compile("(?i)^HMCL[-_](.+?)\\.jar$")
                    .matcher(name);
            if (matcher.matches()) {
                return matcher.group(1);
            }
            String version = fromPom(jar);
            if (version != null) return version;
            version = fromManifest(jar);
            if (version != null) return version;
        }
        return "unknown";
    }

    private String fromPom(Path jar) {
        try (ZipFile zf = new ZipFile(jar.toFile())) {
            var entries = zf.entries();
            while (entries.hasMoreElements()) {
                ZipEntry e = entries.nextElement();
                String n = e.getName();
                if (n.startsWith("META-INF/maven/") && n.endsWith("/pom.properties")) {
                    try (InputStream in = zf.getInputStream(e)) {
                        Properties p = new Properties();
                        p.load(in);
                        String v = p.getProperty("version");
                        if (v != null && !v.isBlank()) return v;
                    }
                }
            }
        } catch (IOException ignored) {
        }
        return null;
    }

    private String fromManifest(Path jar) {
        try (JarFile jf = new JarFile(jar.toFile())) {
            Manifest mf = jf.getManifest();
            if (mf != null) {
                String v = mf.getMainAttributes().getValue("Implementation-Version");
                if (v != null && !v.isBlank()) return v;
            }
        } catch (IOException ignored) {
        }
        return null;
    }

    @Override
    public void initialize(FabricLauncher launcher) {
        Log.info(LogCategory.GAME_PROVIDER, "HMCL2GameProvider: initializing...");
        transformer.locateEntrypoints(launcher, gameJars);
    }

    @Override
    public GameTransformer getEntrypointTransformer() {
        return transformer;
    }

    @Override
    public void unlockClassPath(FabricLauncher launcher) {
        for (Path jar : gameJars) {
            launcher.addToClassPath(jar);
            Log.debug(LogCategory.GAME_PROVIDER,
                    "HMCL2GameProvider: added to classpath: %s", jar);
        }
    }

    @Override
    public Arguments getArguments() {
        return arguments;
    }

    @Override
    public String[] getLaunchArguments(boolean sanitize) {
        return arguments != null ? arguments.toArray() : new String[0];
    }

    @Override
    public void launch(ClassLoader loader) {
        Log.info(LogCategory.GAME_PROVIDER,
                "HMCL2GameProvider: launching legacy HMCL via %s", loader.getClass().getName());
        Thread.currentThread().setContextClassLoader(loader);

        // 2.x 是 Swing；不调用 JavaFX mod 入口点，避免 flf-title 等 mod 在无 Toolkit 时失败。
        // 需要初始化纯 Java mod 时可显式打开；默认关闭，保证 2.x 先能启动。
        if (Boolean.getBoolean("flfhmcl.legacy.initMods")) {
            Log.warn(LogCategory.GAME_PROVIDER,
                    "HMCL2GameProvider: legacy initMods=true 暂未启用，跳过 mod 入口点");
        }

        startLegacyTitleMarker();

        // 2.x 没有 JavaFX 的 awaitMainWindow；直接关闭 Early Display，交给 Swing。
        try {
            com.hibernet.flfhmcl.ui.EarlyLoader.complete();
            System.out.println("Loading Done! (legacy HMCL 2.x)");
        } catch (Throwable ignored) {
        }

        try {
            Class<?> clazz = loader.loadClass(mainClass);
            Method main = clazz.getMethod("main", String[].class);
            main.invoke(null, (Object) arguments.toArray());
        } catch (Throwable t) {
            Log.error(LogCategory.GAME_PROVIDER,
                    "HMCL2GameProvider: failed to launch legacy HMCL", t);
            throw new RuntimeException("Failed to launch legacy HMCL", t);
        }
    }

    /// 2.x 的窗口标题最终来自 `Main.makeTitle()`（2.7 为 `org.jackhuang.hmcl.Main`，
    /// 2.5 为 `org.jackhuang.hellominecraft.launcher.Main`）。
    /// 这里不修改 HMCL 源码，也不依赖 JavaFX：在 AWT 线程外轮询 Swing 窗口标题，
    /// 补上 FLFHMCL 标记。适合作为 2.x 的轻量标记方案。
    private void startLegacyTitleMarker() {
        if (!Boolean.parseBoolean(System.getProperty("flfhmcl.legacy.title", "true"))) {
            return;
        }
        Thread thread = new Thread(() -> {
            while (true) {
                try {
                    for (java.awt.Window window : java.awt.Window.getWindows()) {
                        String title = null;
                        if (window instanceof java.awt.Frame frame) {
                            title = frame.getTitle();
                        } else if (window instanceof java.awt.Dialog dialog) {
                            title = dialog.getTitle();
                        }
                        if (title != null && title.contains("Hello Minecraft! Launcher")
                                && !title.contains("FLFHMCL")) {
                            String marked = title + " - FLFHMCL已修改";
                            javax.swing.SwingUtilities.invokeLater(() -> {
                                if (window instanceof java.awt.Frame frame) {
                                    frame.setTitle(marked);
                                } else if (window instanceof java.awt.Dialog dialog) {
                                    dialog.setTitle(marked);
                                }
                            });
                            Log.info(LogCategory.GAME_PROVIDER,
                                    "HMCL2GameProvider: title marked: %s", window.getClass().getSimpleName());
                        }
                    }
                } catch (Throwable ignored) {
                    // 窗口销毁/重建期间忽略
                }
                try {
                    Thread.sleep(500L);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }, "FLF-LegacyTitleMarker");
        thread.setDaemon(true);
        thread.start();
    }
}
