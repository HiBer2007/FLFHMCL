package com.hibernet.flfmod.api.event;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Array;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/// 数组快照实现：注册时重建数组，触发时只遍历一次。
final class ArrayBackedEvent<T> implements FLFEvent<T> {

    private static final Logger LOG = LogManager.getLogger(ArrayBackedEvent.class);

    private final Class<T> type;
    private final Function<T[], T> invokerFactory;

    private final List<Registered<T>> listeners = new ArrayList<>();
    private volatile T invoker;

    ArrayBackedEvent(Class<T> type, Function<T[], T> invokerFactory) {
        this.type = Objects.requireNonNull(type, "type");
        this.invokerFactory = invokerFactory;
    }

    @Override
    public void register(T listener) {
        register(listener, EventPhase.DEFAULT.priority());
    }

    @Override
    public EventHandle register(T listener, int priority) {
        Objects.requireNonNull(listener, "listener");
        Registered<T> registered = new Registered<>(listener, priority);
        synchronized (this) {
            listeners.add(registered);
            listeners.sort(Comparator.comparingInt(Registered::priority));
            invoker = null;
        }
        return () -> {
            synchronized (this) {
                if (listeners.remove(registered)) {
                    invoker = null;
                }
            }
        };
    }

    @Override
    public synchronized boolean hasListeners() {
        return !listeners.isEmpty();
    }

    @Override
    public T invoker() {
        T current = invoker;
        if (current != null) {
            return current;
        }
        synchronized (this) {
            if (invoker == null) {
                invoker = buildInvoker(snapshot());
            }
            return invoker;
        }
    }

    @SuppressWarnings("unchecked")
    private T[] snapshot() {
        List<Registered<T>> copy;
        synchronized (this) {
            copy = new ArrayList<>(listeners);
        }
        T[] array = (T[]) Array.newInstance(type, copy.size());
        for (int i = 0; i < copy.size(); i++) {
            array[i] = copy.get(i).listener();
        }
        return array;
    }

    private T buildInvoker(T[] snapshot) {
        if (invokerFactory != null) {
            return invokerFactory.apply(snapshot);
        }
        return type.cast(Proxy.newProxyInstance(
                type.getClassLoader(),
                new Class<?>[]{type},
                new Handler(type, snapshot)));
    }

    private record Registered<T>(T listener, int priority) {
    }

    private static final class Handler implements InvocationHandler {

        private final Class<?> type;
        private final Object[] listeners;

        Handler(Class<?> type, Object[] listeners) {
            this.type = type;
            this.listeners = listeners;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) {
            if (method.getDeclaringClass() == Object.class) {
                return switch (method.getName()) {
                    case "toString" -> "FLFEvent(" + type.getName() + ", " + listeners.length + " listeners)";
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == (args != null && args.length > 0 ? args[0] : null);
                    default -> null;
                };
            }

            boolean allowed = false;
            for (Object listener : listeners) {
                try {
                    Object result = method.invoke(listener, args);
                    if (result == EventResult.DENY) {
                        return EventResult.DENY;
                    }
                    if (result == EventResult.ALLOW) {
                        allowed = true;
                    }
                } catch (InvocationTargetException e) {
                    LOG.error("[FLF] 事件监听器异常: {} / {}",
                            type.getName(), listener.getClass().getName(), e.getCause());
                } catch (Throwable t) {
                    LOG.error("[FLF] 事件监听器异常: {} / {}",
                            type.getName(), listener.getClass().getName(), t);
                }
            }

            if (method.getReturnType() == EventResult.class) {
                return allowed ? EventResult.ALLOW : EventResult.PASS;
            }
            return defaultValue(method.getReturnType());
        }

        private static Object defaultValue(Class<?> returnType) {
            if (!returnType.isPrimitive() || returnType == void.class) {
                return null;
            }
            if (returnType == boolean.class) return false;
            if (returnType == char.class) return '\0';
            if (returnType == byte.class) return (byte) 0;
            if (returnType == short.class) return (short) 0;
            if (returnType == int.class) return 0;
            if (returnType == long.class) return 0L;
            if (returnType == float.class) return 0f;
            if (returnType == double.class) return 0d;
            return null;
        }
    }
}
