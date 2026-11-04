package com.hibernet.flfmod.api;

import com.hibernet.flfmod.api.registry.Identifier;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

import java.net.URI;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/// 解析“当前正在调用 API 的 mod id”。
///
/// <p>规则：跳过平台自身的栈帧，找到第一个业务类；用它的 code source
/// 与 Fabric 的 mod 根路径匹配，得到 mod id。解析失败时返回 `flf`。</p>
public final class ModIds {

    private static final String[] PLATFORM_PREFIXES = {
            "com.hibernet.flfmod.api.",
            "com.hibernet.flfmod.uiapi.",
            "com.hibernet.flfhmcl."
    };

    private static final Map<String, Optional<String>> CACHE = new ConcurrentHashMap<>();

    /// agent 在执行每个 mod 的入口点前压入 mod id（来自 Fabric 的 EntrypointContainer）。
    /// 子线程会继承一份拷贝，mod 在初始化期间起的线程也能解析到自己的 mod id。
    private static final InheritableThreadLocal<Deque<String>> CURRENT = new InheritableThreadLocal<>() {
        @Override
        protected Deque<String> initialValue() {
            return new ArrayDeque<>();
        }

        @Override
        protected Deque<String> childValue(Deque<String> parentValue) {
            return new ArrayDeque<>(parentValue);
        }
    };

    private ModIds() {
    }

    /// 当前调用方的 mod id（解析失败时为 `flf`）。
    public static String current() {
        return currentOptional().orElse("flf");
    }

    public static String currentOr(String fallback) {
        return currentOptional().orElse(fallback);
    }

    /// 由 agent 调用：进入某个 mod 的初始化上下文。
    public static void pushCurrent(String modId) {
        if (modId != null && !modId.isBlank()) {
            CURRENT.get().push(modId);
        }
    }

    /// 由 agent 调用：离开当前 mod 的初始化上下文。
    public static void popCurrent() {
        Deque<String> stack = CURRENT.get();
        if (!stack.isEmpty()) {
            stack.pop();
        }
        if (stack.isEmpty()) {
            CURRENT.remove();
        }
    }

    /// 当前调用方的 mod id；解析失败返回空。
    public static Optional<String> currentOptional() {
        Deque<String> stack = CURRENT.get();
        if (!stack.isEmpty()) {
            return Optional.of(stack.peek());
        }
        return resolveFromStack();
    }

    private static Optional<String> resolveFromStack() {
        try {
            Class<?> caller = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE)
                    .walk(frames -> frames
                            .map(StackWalker.StackFrame::getDeclaringClass)
                            .filter(type -> !isPlatform(type))
                            .findFirst()
                            .orElse(null));
            if (caller == null) {
                return Optional.empty();
            }
            return resolve(caller);
        } catch (Throwable t) {
            return Optional.empty();
        }
    }

    /// 用当前 mod 的命名空间构造 id。
    public static Identifier id(String path) {
        return Identifier.of(current(), path);
    }

    /// 校验 id 的命名空间：必须等于调用方 mod id。
    ///
    /// <p>调用方无法识别（例如平台内部）时跳过校验。</p>
    public static void requireNamespace(Identifier id) {
        Optional<String> modId = currentOptional();
        if (modId.isPresent() && !modId.get().equals(id.namespace())) {
            throw new IllegalArgumentException(
                    "注册 id 必须使用当前 mod 的命名空间: " + modId.get() + ":" + id.path()
                            + "（收到 " + id + "）");
        }
    }

    private static boolean isPlatform(Class<?> type) {
        String name = type.getName();
        for (String prefix : PLATFORM_PREFIXES) {
            if (name.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private static Optional<String> resolve(Class<?> type) {
        return CACHE.computeIfAbsent(type.getName(), name -> {
            try {
                Path location = codeSource(type);
                if (location == null) {
                    return Optional.empty();
                }
                // 优先用“类文件在哪个 mod 里”来定位，不依赖 rootPaths（HMCL 下可能是 /）
                String resourcePath = type.getName().replace('.', '/') + ".class";
                for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
                    try {
                        if (mod.findPath(resourcePath).isPresent()) {
                            return Optional.of(mod.getMetadata().getId());
                        }
                    } catch (Throwable ignored) {
                        // 继续下一个
                    }
                }
                for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
                    for (Path root : mod.getRootPaths()) {
                        if (samePath(root, location)) {
                            return Optional.of(mod.getMetadata().getId());
                        }
                    }
                }
            } catch (Throwable ignored) {
                // 解析失败按未知处理
            }
            return Optional.empty();
        });
    }

    private static Path codeSource(Class<?> type) {
        // KnotClassLoader 定义的类通常没有 CodeSource，优先用类自身的资源 URL 定位
        Path fromResource = classLocationFromResource(type);
        if (fromResource != null) {
            return fromResource;
        }
        try {
            var source = type.getProtectionDomain().getCodeSource();
            if (source == null) {
                return null;
            }
            URI uri = source.getLocation().toURI();
            return Paths.get(uri).toAbsolutePath().normalize();
        } catch (Throwable t) {
            return null;
        }
    }

    private static Path classLocationFromResource(Class<?> type) {
        try {
            String resource = "/" + type.getName().replace('.', '/') + ".class";
            var url = type.getResource(resource);
            if (url == null) {
                return null;
            }
            String value = url.toString();
            if (value.startsWith("jar:")) {
                int end = value.indexOf("!/");
                if (end < 0) {
                    return null;
                }
                value = value.substring("jar:".length(), end);
            }
            if (value.startsWith("file:")) {
                return Paths.get(URI.create(value)).toAbsolutePath().normalize();
            }
        } catch (Throwable ignored) {
            // 回退到 CodeSource
        }
        return null;
    }

    private static boolean samePath(Path a, Path b) {
        Path na = a.toAbsolutePath().normalize();
        Path nb = b.toAbsolutePath().normalize();
        if (na.equals(nb)) {
            return true;
        }
        String sa = na.toString();
        String sb = nb.toString();
        return sa.equalsIgnoreCase(sb);
    }
}
