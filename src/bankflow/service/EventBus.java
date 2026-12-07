package bankflow.service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * A small type-safe publish/subscribe bus (Observer pattern). Subscribers register for an event type and are called for
 * that type and its sub-types. The collections are thread-safe, so events may be published from background threads.
 */
public final class EventBus {
    private final Map<Class<?>, List<Consumer<Object>>> handlers = new ConcurrentHashMap<>();

    /** Registers a handler; the returned Runnable removes it again. */
    public <E> Runnable subscribe(Class<E> type, Consumer<? super E> handler) {
        Consumer<Object> wrapper = e -> handler.accept(type.cast(e));
        handlers.computeIfAbsent(type, k -> new CopyOnWriteArrayList<>()).add(wrapper);
        return () -> handlers.getOrDefault(type, List.of()).remove(wrapper);
    }

    public void publish(Object event) {
        handlers.forEach((type, list) -> {
            if (type.isInstance(event)) for (Consumer<Object> h : list) {
                try { h.accept(event); } catch (RuntimeException ex) { /* one faulty listener must not break the others */ }
            }
        });
    }
}
