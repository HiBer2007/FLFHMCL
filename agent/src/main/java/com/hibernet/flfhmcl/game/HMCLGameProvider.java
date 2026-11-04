package com.hibernet.flfhmcl.game;

import com.hibernet.flfhmcl.log.Log4jLogHandler;
import com.hibernet.flfhmcl.ui.EarlyLoader;

import javafx.application.Platform;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import net.fabricmc.loader.api.metadata.ModEnvironment;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.fabricmc.loader.impl.FabricLoaderImpl;
import net.fabricmc.loader.impl.game.GameProvider;
import net.fabricmc.loader.impl.game.patch.GameTransformer;
import net.fabricmc.loader.impl.launch.FabricLauncher;
import net.fabricmc.loader.impl.metadata.BuiltinModMetadata;
import net.fabricmc.loader.impl.util.Arguments;
import net.fabricmc.loader.impl.util.log.Log;
import net.fabricmc.loader.impl.util.log.LogCategory;

import java.io.File;
import java.io.IOException;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.jar.Manifest;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/// 将 HMCL (Hello Minecraft! Launcher) 适配为 Fabric Loader 的 GameProvider。
/// 
/// <p>
/// Fabric Loader 的 GameProvider 机制允许将任意 Java 应用程序托管在
/// Fabric 的 ClassLoader 下运行，从而让 Fabric mod 通过 Mixin 注入应用类。
/// 本实现将 HMCL 封装为 Fabric "游戏"，使得：
/// <ul>
///   <li>HMCL 的 JavaFX 启动器运行在 KnotClassLoader 中</li>
///   <li>mods/ 目录下的 Fabric mod 可以 @Mixin 注入 HMCL 的任何类</li>
///   <li>利用 Fabric Loader 的日志、配置和生命周期管理</li>
/// </ul>
/// </p>
///
/// <p>
/// 使用方式：
/// <pre>{@code
/// java -cp "FLFHMCL.jar;HMCL.jar" \
///      net.fabricmc.loader.impl.launch.knot.KnotClient \
///      --gameDir . --hmclMainClass org.jackhuang.hmcl.Launcher
/// }</pre>
/// </p>
///
/// @see GameProvider
/// @see net.fabricmc.loader.impl.launch.knot.KnotClient
public final class HMCLGameProvider implements GameProvider {

    // ==================== HMCL 主类标识 ====================

    /// HMCL 的可选入口类，按优先级排列。
    /// locateGame() 将按此顺序搜索 classpath。
    private static final String[] HMCL_MAIN_CLASSES = {
        "org.jackhuang.hmcl.Launcher",          ///< JavaFX Application 入口
        "org.jackhuang.hmcl.EntryPoint",        ///< 原始入口（会被 shadow 覆盖）
        "org.jackhuang.hmcl.Main",              ///< 备用入口（HMCLBoot）
    };

    /// 用于识别包含 HMCL 的 jar 文件的特征类名。
    private static final String[] HMCL_SIGNATURE_CLASSES = {
        "org/jackhuang/hmcl/Launcher.class",    ///< JavaFX 主类
        "org/jackhuang/hmcl/Metadata.class",    ///< 版本元数据
        "org/jackhuang/hmcl/ui/Controllers.class", ///< UI 控制器
    };

    // ==================== 实例状态 ====================

    private Arguments arguments;
    private Path gameDirectory;
    private String hmclMainClass;
    private final List<Path> hmclJars = new ArrayList<>(2);
    private final GameTransformer transformer = new HMCLGameTransformer();
    private EnvType envType = EnvType.CLIENT;

    // ==================== GameProvider 标识方法 ====================

    @Override
    public String getGameId() {
        return "hmcl";
    }

    @Override
    public String getGameName() {
        return "Hello Minecraft! Launcher";
    }

    @Override
    public String getRawGameVersion() {
        return HMCLVersionDetector.detectVersion(hmclJars);
    }

    @Override
    public String getNormalizedGameVersion() {
        return HMCLVersionDetector.detectNormalizedVersion(hmclJars);
    }

    @Override
    public Collection<BuiltinMod> getBuiltinMods() {
        List<BuiltinMod> mods = new ArrayList<>();

        // 1) 将 HMCL 注册为 Fabric 内置模组
        String hmclVersion = HMCLVersionDetector.detectVersion(hmclJars);
        String hmclNormalized = HMCLVersionDetector.detectNormalizedVersion(hmclJars);
        List<Path> hmclPaths = Collections.unmodifiableList(hmclJars);

        ModMetadata hmclMeta = new BuiltinModMetadata.Builder("hmcl", hmclNormalized)
                .setName("Hello Minecraft! Launcher")
                .setDescription("HMCL — the game launcher")
                .setEnvironment(ModEnvironment.CLIENT)
                .addAuthor("huangyuhui", Collections.emptyMap())
                .addLicense("GPL-3.0")
                .build();
        mods.add(new BuiltinMod(hmclPaths, hmclMeta));
        Log.info(LogCategory.GAME_PROVIDER, "HMCLGameProvider: 注册内置模组 hmcl@%s", hmclNormalized);

        // 2) 将 FLFHMCL 自身也注册为 Fabric 内置模组
        String flfVersion = detectFLFVersion();
        if (flfVersion != null) {
            try {
                Path flfJar = findOwnJar();
                List<Path> flfPaths = flfJar != null
                        ? Collections.singletonList(flfJar)
                        : Collections.emptyList();

                ModMetadata flfMeta = new BuiltinModMetadata.Builder("flfhmcl", flfVersion)
                        .setName("FLFHMCL")
                        .setDescription("Fabric Loader for Hello Minecraft! Launcher")
                        .setEnvironment(ModEnvironment.CLIENT)
                        .addAuthor("HiBerNET", Collections.emptyMap())
                        .addLicense("LGPL-2.1-only")
                        .build();
                mods.add(new BuiltinMod(flfPaths, flfMeta));
                Log.info(LogCategory.GAME_PROVIDER, "HMCLGameProvider: 注册内置模组 flfhmcl@%s", flfVersion);
            } catch (Exception e) {
                Log.warn(LogCategory.GAME_PROVIDER, "无法注册 FLFHMCL 内置模组: %s", e.getMessage());
            }
        }

        return mods;
    }

    /// 从 manifest 读取 FLFHMCL 自身版本。
    private static String detectFLFVersion() {
        try {
            Package pkg = HMCLGameProvider.class.getPackage();
            String ver = pkg.getImplementationVersion();
            if (ver != null && !ver.isEmpty()) return ver;
        } catch (Exception ignored) {}
        // 回退：从 MANIFEST.MF 读取
        try {
            java.util.jar.Manifest manifest = new java.util.jar.Manifest(
                    HMCLGameProvider.class.getResourceAsStream("/META-INF/MANIFEST.MF"));
            return manifest.getMainAttributes().getValue("Implementation-Version");
        } catch (Exception ignored) {}
        return null;
    }

    /// 定位 FLFHMCL 自身 jar 文件路径。
    private static Path findOwnJar() {
        try {
            java.net.URL url = HMCLGameProvider.class.getProtectionDomain().getCodeSource().getLocation();
            if (url != null) {
                return Paths.get(url.toURI());
            }
        } catch (Exception ignored) {}
        return null;
    }

    @Override
    public String getEntrypoint() {
        return hmclMainClass != null ? hmclMainClass : HMCL_MAIN_CLASSES[0];
    }

    // ==================== 目录与配置 ====================

    @Override
    public Path getLaunchDirectory() {
        if (gameDirectory != null) {
            return gameDirectory;
        }
        return Paths.get(".").toAbsolutePath().normalize();
    }

    @Override
    public boolean requiresUrlClassLoader() {
        // HMCL 使用现代库结构，不需要 URLClassLoader
        return false;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }

    // ==================== 核心：定位 HMCL ====================

    /// 在 classpath 中搜索 HMCL 的主类，识别包含 HMCL 的 jar。
    /// 
    /// <p>
    /// 搜索策略：
    /// <ol>
    ///   <li>遍历 Fabric Launcher 提供的 classpath</li>
    ///   <li>对每个 jar 或目录，检查是否包含 HMCL 的特征类</li>
    ///   <li>尝试解析 jar 的 MANIFEST.MF 获取主类名</li>
    /// </ol>
    /// </p>
    ///
    /// @param launcher Fabric 启动器，提供 classpath 和环境信息
    /// @param args 命令行参数
    /// @return 如果找到 HMCL 返回 true，否则 false
    @Override
    public boolean locateGame(FabricLauncher launcher, String[] args) {
        this.envType = launcher.getEnvironmentType();
        this.arguments = new Arguments();
        arguments.parse(args);

        // 初始化 Log4jLogHandler 桥接，将 Fabric Loader 的日志路由到 Log4j
        Log.init(new Log4jLogHandler());
        Log.info(LogCategory.GAME_PROVIDER, "HMCLGameProvider: Log4jLogHandler 已初始化");
        Log.info(LogCategory.GAME_PROVIDER, "HMCLGameProvider: 开始定位 HMCL...");

        // 从命令行参数中提取 gameDir
        String gameDirArg = arguments.get("gameDir");
        if (gameDirArg != null) {
            this.gameDirectory = Paths.get(gameDirArg).toAbsolutePath().normalize();
        } else {
            this.gameDirectory = Paths.get(".").toAbsolutePath().normalize();
        }

        // 从命令行参数中提取用户指定的主类
        String specifiedMain = arguments.get("hmclMainClass");
        if (specifiedMain != null && !specifiedMain.isEmpty()) {
            this.hmclMainClass = specifiedMain;
        }

        // 遍历 classpath 定位 HMCL
        List<Path> classPath = launcher.getClassPath();
        Log.info(LogCategory.GAME_PROVIDER, "HMCLGameProvider: scanning %d classpath entries...", classPath.size());

        for (Path path : classPath) {
            if (isHMCLContainer(path)) {
                hmclJars.add(path);
                Log.info(LogCategory.GAME_PROVIDER, "HMCLGameProvider: found HMCL at %s", path);
            }
        }

        if (hmclJars.isEmpty()) {
            Log.error(LogCategory.GAME_PROVIDER,
                "HMCLGameProvider: HMCL not found in classpath! "
                + "Please ensure HMCL.jar is in the classpath.");
            return false;
        }

        // 尝试自动检测主类
        if (hmclMainClass == null) {
            hmclMainClass = detectMainClass(hmclJars);
        }

        // 将 HMCL 版本写入系统属性，供 Fabric mod 运行时检测
        String hmclVersion = HMCLVersionDetector.detectVersion(hmclJars);
        System.setProperty("flfhmcl.hmclVersion", hmclVersion);
        Log.info(LogCategory.GAME_PROVIDER, "HMCLGameProvider: 设置 flfhmcl.hmclVersion=%s", hmclVersion);

        Log.info(LogCategory.GAME_PROVIDER,
            "HMCLGameProvider: game located, main class = %s, jars = %d, gameDir = %s",
            hmclMainClass, hmclJars.size(), gameDirectory);

        return true;
    }

    /// 检查指定路径是否包含 HMCL。
    /// 支持 jar 文件和 class 目录两种形式。
    private boolean isHMCLContainer(Path path) {
        if (!Files.exists(path)) {
            return false;
        }

        if (Files.isDirectory(path)) {
            // class 目录形式
            for (String sigClass : HMCL_SIGNATURE_CLASSES) {
                if (Files.exists(path.resolve(sigClass))) {
                    return true;
                }
            }
            return false;
        }

        // jar 文件形式
        if (!path.getFileName().toString().endsWith(".jar")) {
            return false;
        }

        try (ZipFile zf = new ZipFile(path.toFile())) {
            for (String sigClass : HMCL_SIGNATURE_CLASSES) {
                if (zf.getEntry(sigClass) != null) {
                    return true;
                }
            }
        } catch (IOException e) {
            Log.warn(LogCategory.GAME_PROVIDER,
                "HMCLGameProvider: failed to inspect %s: %s", path, e.getMessage());
        }

        return false;
    }

    /// 从 MANIFEST.MF 或已知入口中检测 HMCL 主类。
    private String detectMainClass(List<Path> jars) {
        // 优先从 manifest 中读取
        for (Path jar : jars) {
            try (JarFile jf = new JarFile(jar.toFile())) {
                Manifest manifest = jf.getManifest();
                if (manifest != null) {
                    Attributes attrs = manifest.getMainAttributes();
                    String mainClass = attrs.getValue("Main-Class");
                    if (mainClass != null && mainClass.startsWith("org.jackhuang.hmcl")) {
                        return mainClass;
                    }
                }
            } catch (IOException ignored) {
            }
        }

        // 回退到默认入口
        return HMCL_MAIN_CLASSES[0];
    }

    // ==================== 核心：启动 HMCL ====================

    /// 在 Fabric Loader 初始化完成后启动 HMCL。
    /// 
    /// <p>
    /// 此方法由 Knot 在以下流程之后调用：
    /// <ol>
    ///   <li>FabricLoaderImpl.load() —— 加载所有 mod</li>
    ///   <li>FabricLoaderImpl.freeze() —— 冻结 loader 状态</li>
    ///   <li>Mixin 初始化 —— 处理所有 @Mixin 注解</li>
    ///   <li>unlockClassPath() —— 将 HMCL jar 加入类加载器</li>
    ///   <li>preLaunch 入口点调用</li>
    /// </ol>
    /// </p>
    ///
    /// @param loader Fabric 的 KnotClassLoader，HMCL 必须通过此 loader 启动
    @Override
    public void launch(ClassLoader loader) {
        Log.info(LogCategory.GAME_PROVIDER,
            "HMCLGameProvider: launching HMCL via %s", loader.getClass().getName());

        Thread.currentThread().setContextClassLoader(loader);


        // Fabric 的 main 入口点（ModInitializer#onInitialize）需要 game provider 主动触发：
        // Minecraft 由 MinecraftGameProvider 调用 prepareModInit + invokeEntrypoints，
        // HMCL 没有对应实现，必须在这里补上，否则所有 mod 的 onInitialize 都不会执行。
        invokeModInitializers(loader);

        try {
            Class<?> mainClass;
            try {
                // 首先尝试用 Fabric 的 KnotClassLoader 加载 HMCL 主类
                // 这样可以确保 Mixin 注入到 HMCL 类中
                mainClass = loader.loadClass(hmclMainClass);
                Log.info(LogCategory.GAME_PROVIDER,
                    "HMCLGameProvider: loaded %s via KnotClassLoader", hmclMainClass);
            } catch (ClassNotFoundException | NoClassDefFoundError e) {
                // 如果 KnotClassLoader 仍无法加载，回退到系统 ClassLoader
                Log.warn(LogCategory.GAME_PROVIDER,
                    "HMCLGameProvider: KnotClassLoader can't load %s (%s). "
                    + "Falling back to application ClassLoader.",
                    hmclMainClass, e.getMessage());
                mainClass = Class.forName(hmclMainClass);
            }

            // 提前初始化 HMCL 设置，避免关闭动画等静态初始化时 Configuration 尚未加载
            try {
                Class<?> settings = loader.loadClass("org.jackhuang.hmcl.setting.SettingsManager");
                settings.getMethod("init").invoke(null);
                Log.info(LogCategory.GAME_PROVIDER, "HMCLGameProvider: SettingsManager pre-initialized.");
            } catch (Throwable preInitError) {
                Log.warn(LogCategory.GAME_PROVIDER,
                        "HMCLGameProvider: pre-init SettingsManager failed: %s", preInitError.getMessage());
            }
            Method mainMethod = mainClass.getMethod("main", String[].class);
            mainMethod.invoke(null, (Object) arguments.toArray());

        } catch (Exception e) {
            Log.error(LogCategory.GAME_PROVIDER,
                "HMCLGameProvider: failed to launch HMCL", e);
            throw new RuntimeException("Failed to launch HMCL", e);
        }
    }

    /// 调用所有 mod 的 `main` 入口点（`ModInitializer#onInitialize`）。
    ///
    /// <p>Fabric 的 main 入口点需要 game provider 主动触发；但此刻 JavaFX 还没启动，
    /// mod 初始化里只要碰到 `SVG`、`Controllers` 等 UI 类就会抛
    /// `IllegalStateException: Toolkit not initialized`。因此这里等 JavaFX 就绪后，
    /// 在 FX 线程上再执行入口点 —— 对 mod 来说，初始化时界面环境已经可用。</p>
    private void invokeModInitializers(ClassLoader modLoader) {
        try {
            FabricLoaderImpl.INSTANCE.prepareModInit(getLaunchDirectory(), null);
        } catch (Throwable t) {
            Log.error(LogCategory.GAME_PROVIDER, "HMCLGameProvider: prepareModInit 失败", t);
        }

        Thread thread = new Thread(() -> awaitToolkitThenDispatch(modLoader), "FLF-ModInitializer");
        thread.setDaemon(true);
        thread.start();
    }

    /// 等待 JavaFX toolkit 就绪（最多约 3 分钟），然后在 FX 线程上执行入口点。
    private void awaitToolkitThenDispatch(ClassLoader modLoader) {
        for (int i = 0; i < 1800; i++) {
            try {
                CountDownLatch latch = new CountDownLatch(1);
                Platform.runLater(latch::countDown);
                if (latch.await(5, TimeUnit.SECONDS)) {
                    runModEntrypoints(modLoader);
                    return;
                }
            } catch (IllegalStateException toolkitNotStarted) {
                // JavaFX 还没启动，稍后重试
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        Log.warn(LogCategory.GAME_PROVIDER,
            "HMCLGameProvider: 等待 JavaFX 启动超时，mod 主入口点未执行");
    }

    private void runModEntrypoints(ClassLoader modLoader) {
        int modCount = 0;
        int failures = 0;
        try {
            List<EntrypointContainer<ModInitializer>> containers =
                FabricLoaderImpl.INSTANCE.getEntrypointContainers("main", ModInitializer.class);
            modCount = containers.size();
            com.hibernet.flfhmcl.earlydisplay.ProgressMeter meter =
                    com.hibernet.flfhmcl.ui.EarlyLoader.push("初始化 mod", Math.max(1, modCount));
            com.hibernet.flfhmcl.ui.EarlyLoader.rootLabel("初始化 mod");
            int index = 0;
            java.util.Set<String> loadedModIds = new java.util.HashSet<>();
            for (EntrypointContainer<ModInitializer> container : containers) {
                String modId = container.getProvider().getMetadata().getId();
                if (!loadedModIds.add(modId)) {
                    failures++;
                    Log.error(LogCategory.GAME_PROVIDER,
                        "HMCLGameProvider: 检测到重复 mod id，已跳过: " + modId);
                    EarlyLoader.message("重复 mod id，已跳过: " + modId);
                    continue;
                }
                EarlyLoader.message("加载 mod: " + modId);
                try {
                    pushModIdContext(modLoader, modId);
                    container.getEntrypoint().onInitialize();
                } catch (Throwable t) {
                    failures++;
                    Log.error(LogCategory.GAME_PROVIDER,
                        "HMCLGameProvider: mod 初始化失败: " + modId, t);
                    EarlyLoader.message("mod 初始化失败: " + modId);
                } finally {
                    popModIdContext();
                }
                index++;
                if (meter != null) {
                    meter.setAbsolute(index);
                }
            }
            if (meter != null) {
                meter.complete();
            }
            Log.info(LogCategory.GAME_PROVIDER,
                "HMCLGameProvider: mod 主入口点已执行（%d 个，失败 %d 个）", modCount, failures);
            if (failures > 0) {
                EarlyLoader.message(failures + " 个 mod 初始化失败（详见日志）");
            }
        } catch (Throwable t) {
            Log.error(LogCategory.GAME_PROVIDER,
                "HMCLGameProvider: 执行 mod 主入口点失败", t);
            EarlyLoader.message("mod 入口点执行失败");
        } finally {
            notifyModsInitialized(modLoader);
            EarlyLoader.message("扩展注册表已冻结");

            com.hibernet.flfhmcl.ui.EarlyLoader.rootLabel("启动 HMCL 主界面");
            com.hibernet.flfhmcl.ui.EarlyLoader.awaitMainWindow();
        }
    }

    private static Class<?> modIdsClass;
    private static Method pushModIdMethod;
    private static Method popModIdMethod;
    private static boolean modIdsResolved;

    /// 把当前 mod id 压入 flf-api 的上下文（flf-api 未安装时静默跳过）。
    private static void pushModIdContext(ClassLoader loader, String modId) {
        resolveModIds(loader);
        if (pushModIdMethod == null) {
            return;
        }
        try {
            pushModIdMethod.invoke(null, modId);
        } catch (Throwable ignored) {
            // 上下文失败时 flf-api 会回退到栈回溯
        }
    }

    private static void popModIdContext() {
        if (popModIdMethod == null) {
            return;
        }
        try {
            popModIdMethod.invoke(null);
        } catch (Throwable ignored) {
            // 忽略
        }
    }

    private static void resolveModIds(ClassLoader loader) {
        if (modIdsResolved) {
            return;
        }
        modIdsResolved = true;
        try {
            modIdsClass = Class.forName("com.hibernet.flfmod.api.ModIds", true, loader);
            pushModIdMethod = modIdsClass.getMethod("pushCurrent", String.class);
            popModIdMethod = modIdsClass.getMethod("popCurrent");
        } catch (Throwable ignored) {
            // 没装 flf-api
        }
    }

    /// 已发现的 mod 数量（用于 Early Loader 展示）。
    private static int countMods() {
        try {
            return FabricLoaderImpl.INSTANCE.getAllMods().size();
        } catch (Throwable ignored) {
            return 0;
        }
    }

    /// 反射通知 flf-api 冻结注册表（flf-api 未安装时静默跳过）。
    private static void notifyModsInitialized(ClassLoader modLoader) {
        try {
            Class<?> api = Class.forName("com.hibernet.flfmod.api.FLFApi", true, modLoader);
            api.getMethod("onModsInitialized").invoke(null);
        } catch (ClassNotFoundException ignored) {
            // 没装 flf-api
        } catch (Throwable t) {
            Log.warn(LogCategory.GAME_PROVIDER,
                "HMCLGameProvider: 调用 FLFApi.onModsInitialized 失败", t);
        }
    }

    // ==================== 类路径管理 ====================

    @Override
    public void initialize(FabricLauncher launcher) {
        Log.info(LogCategory.GAME_PROVIDER, "HMCLGameProvider: initializing...");

        // 必须调用 locateEntrypoints 来初始化 GameTransformer 内部状态
        // 即使 HMCL 不需要入口点转换，也需要此调用以避免 NPE
        transformer.locateEntrypoints(launcher, hmclJars);

        Log.info(LogCategory.GAME_PROVIDER, "HMCLGameProvider: initialization complete.");
    }

    @Override
    public GameTransformer getEntrypointTransformer() {
        return transformer;
    }

    @Override
    public void unlockClassPath(FabricLauncher launcher) {
        Log.info(LogCategory.GAME_PROVIDER,
            "HMCLGameProvider: unlocking classpath for %d jars", hmclJars.size());

        for (Path jar : hmclJars) {
            // 将 HMCL 的 jar 全部加入 KnotClassLoader
            // 这样 Mixin 才能注入 HMCL 的类
            launcher.addToClassPath(jar);
            Log.debug(LogCategory.GAME_PROVIDER,
                "HMCLGameProvider: added to classpath: %s", jar);
        }
    }

    // ==================== 参数管理 ====================

    @Override
    public Arguments getArguments() {
        return arguments;
    }

    @Override
    public String[] getLaunchArguments(boolean sanitize) {
        if (arguments == null) {
            return new String[0];
        }
        return arguments.toArray();
    }

    // ==================== 可选覆盖 ====================

    @Override
    public boolean canOpenErrorGui() {
        // HMCL 自带完整的 GUI 错误处理
        return false;
    }

    @Override
    public boolean hasAwtSupport() {
        // HMCL 使用 JavaFX 而非 AWT
        return true;
    }

    // ==================== 内置转换 ====================

    @Override
    public Set<BuiltinTransform> getBuiltinTransforms(String className) {
        // HMCL 类：只进行环境剥离和类调整（不需要包访问扩大）
        if (className.startsWith("org.jackhuang.hmcl.")) {
            return EnumSet.of(
                BuiltinTransform.STRIP_ENVIRONMENT,
                BuiltinTransform.CLASS_TWEAKS
            );
        }
        // 其他类（库等）：只进行环境剥离
        return EnumSet.of(BuiltinTransform.STRIP_ENVIRONMENT);
    }
}
