package com.fiwpr06.lanmonitorfx.event;

import javafx.application.Platform;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Trung tâm điều phối sự kiện EventBus đa luồng (Observer Pattern).
 * Tách rời hoàn toàn luồng I/O mạng TCP với luồng đồ họa JavaFX Application Thread.
 */
public final class EventBus {

    private static final EventBus INSTANCE = new EventBus();
    private final Map<Class<? extends AppEvent>, List<Consumer<? extends AppEvent>>> subscribers = new ConcurrentHashMap<>();

    private EventBus() {}

    public static EventBus getInstance() {
        return INSTANCE;
    }

    /**
     * Đăng ký lắng nghe sự kiện trên luồng gọi (background thread).
     */
    public <T extends AppEvent> void subscribe(Class<T> eventType, Consumer<T> listener) {
        subscribers.computeIfAbsent(eventType, k -> new CopyOnWriteArrayList<>()).add(listener);
    }

    /**
     * Đăng ký lắng nghe sự kiện và tự động đẩy việc xử lý sang JavaFX UI Thread qua Platform.runLater().
     */
    public <T extends AppEvent> void subscribeOnFx(Class<T> eventType, Consumer<T> listener) {
        subscribe(eventType, event -> {
            if (Platform.isFxApplicationThread()) {
                listener.accept(event);
            } else {
                Platform.runLater(() -> listener.accept(event));
            }
        });
    }

    /**
     * Hủy đăng ký lắng nghe sự kiện.
     */
    @SuppressWarnings("unchecked")
    public <T extends AppEvent> void unsubscribe(Class<T> eventType, Consumer<T> listener) {
        List<Consumer<? extends AppEvent>> list = subscribers.get(eventType);
        if (list != null) {
            list.remove(listener);
        }
    }

    /**
     * Phát sự kiện tới tất cả observers đã đăng ký.
     */
    @SuppressWarnings("unchecked")
    public <T extends AppEvent> void publish(T event) {
        if (event == null) return;
        List<Consumer<? extends AppEvent>> list = subscribers.get(event.getClass());
        if (list != null) {
            for (Consumer<? extends AppEvent> consumer : list) {
                try {
                    ((Consumer<T>) consumer).accept(event);
                } catch (Exception e) {
                    System.err.println("[EventBus] Lỗi khi xử lý sự kiện " + event.getClass().getSimpleName() + ": " + e.getMessage());
                }
            }
        }
    }

    /**
     * Xóa sạch các subscriber (hữu ích cho kiểm thử độc lập).
     */
    public void reset() {
        subscribers.clear();
    }
}
