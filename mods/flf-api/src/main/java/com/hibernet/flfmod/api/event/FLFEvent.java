package com.hibernet.flfmod.api.event;

/// 一个类型化事件。
///
/// <p>{@code T} 是监听器函数式接口，事件定义就是一个 {@code static final FLFEvent<Xxx>} 字段。
/// 注册时把监听器收集成数组快照，触发时只做一次数组遍历（参考 Fabric API 的
/// {@code Event<T>} / {@code ArrayBackedEvent}）。</p>
///
/// <pre>{@code
/// public interface MyEvents {
///     FLFEvent<Hello> HELLO = FLFEvents.create(Hello.class);
///     interface Hello { void onHello(String name); }
/// }
///
/// MyEvents.HELLO.register(name -> System.out.println("hello " + name));
/// MyEvents.HELLO.invoker().onHello("world");
/// }</pre>
public interface FLFEvent<T> {

    /// 以默认优先级注册监听器。
    void register(T listener);

    /// 以指定优先级注册；数值越小越先执行（{@link EventPhase} 提供常用取值）。
    EventHandle register(T listener, int priority);

    /// 以阶段注册。
    default EventHandle register(T listener, EventPhase phase) {
        return register(listener, phase.priority());
    }

    boolean hasListeners();

    /// 聚合后的监听器；同一个事件可以反复调用，内部会缓存。
    T invoker();
}
