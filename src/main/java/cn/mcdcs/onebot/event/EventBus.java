package cn.mcdcs.onebot.event;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

import cn.mcdcs.onebot.internal.Log;

/**
 * 事件分发器。
 *
 * <p>特性：</p>
 * <ul>
 *   <li>按事件类型注册，{@code on(GroupMessageEvent.class, ...)} 只收群消息</li>
 *   <li>可叠加 {@link Filter} 做细粒度匹配</li>
 *   <li>单个处理器抛异常不会影响其它处理器，只记录日志</li>
 *   <li>可选异步执行器；不传则在 IO 线程同步执行</li>
 * </ul>
 */
public final class EventBus {

    private final List<Registration> registrations = new CopyOnWriteArrayList<Registration>();
    private final Executor executor;

    public EventBus() {
        this(null);
    }

    /**
     * @param executor 为 {@code null} 时在调用线程同步分发
     */
    public EventBus(Executor executor) {
        this.executor = executor;
    }

    // ------------------------------------------------------------------
    // 注册
    // ------------------------------------------------------------------

    /** 接收全部事件。 */
    public EventBus on(Consumer<OneBotEvent> handler) {
        return on(null, null, handler);
    }

    /** 接收指定类型的事件。 */
    public <T extends OneBotEvent> EventBus on(Class<T> type, Consumer<T> handler) {
        return on(type, null, handler);
    }

    /** 接收指定类型且通过过滤器的事件。 */
    public <T extends OneBotEvent> EventBus on(Class<T> type, Filter filter, Consumer<T> handler) {
        if (handler == null) {
            throw new IllegalArgumentException("handler 不能为 null");
        }
        registrations.add(new Registration(type, filter, handler));
        return this;
    }

    public int size() {
        return registrations.size();
    }

    public void clear() {
        registrations.clear();
    }

    // ------------------------------------------------------------------
    // 分发
    // ------------------------------------------------------------------

    /**
     * 像同一事件的所有处理器分发。是否异步由构造时的 executor 决定。
     */
    public void dispatch(final OneBotEvent event) {
        if (event == null) {
            return;
        }
        for (final Registration registration : registrations) {
            if (!registration.matches(event)) {
                continue;
            }
            if (executor == null) {
                registration.invokeSafely(event);
            } else {
                try {
                    executor.execute(new Runnable() {
                        @Override
                        public void run() {
                            registration.invokeSafely(event);
                        }
                    });
                } catch (RuntimeException e) {
                    Log.error("提交事件处理任务失败，退化为同步执行: " + event.getEventType(), e);
                    registration.invokeSafely(event);
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // 注册项
    // ------------------------------------------------------------------

    private static final class Registration {

        private final Class<? extends OneBotEvent> type;
        private final Filter filter;
        private final Consumer<Object> handler;

        @SuppressWarnings("unchecked")
        <T extends OneBotEvent> Registration(Class<T> type, Filter filter, Consumer<T> handler) {
            this.type = type;
            this.filter = filter;
            this.handler = (Consumer<Object>) (Consumer<?>) handler;
        }

        boolean matches(OneBotEvent event) {
            if (type != null && !type.isInstance(event)) {
                return false;
            }
            if (filter == null) {
                return true;
            }
            try {
                return filter.test(event);
            } catch (RuntimeException e) {
                Log.error("事件过滤器抛出异常，按不匹配处理", e);
                return false;
            }
        }

        void invokeSafely(OneBotEvent event) {
            try {
                handler.accept(event);
            } catch (Throwable t) {
                Log.error("事件处理器抛出异常，事件类型: " + event.getEventType(), t);
            }
        }
    }
}
