package dev.heartbound.storage;

/**
 * Результат безопасной инициализации HeartboundWorldData.
 * Содержит состояние и, если данные пригодны к использованию, сам объект.
 */
public final class HeartboundInitResult {
    private final HeartboundInitState state;
    private final HeartboundWorldData data;
    private final String message;

    private HeartboundInitResult(HeartboundInitState state, HeartboundWorldData data, String message) {
        this.state = state;
        this.data = data;
        this.message = message;
    }

    public static HeartboundInitResult usable(HeartboundInitState state, HeartboundWorldData data) {
        return new HeartboundInitResult(state, data, null);
    }

    public static HeartboundInitResult failed(HeartboundInitState state, String message) {
        return new HeartboundInitResult(state, null, message);
    }

    public HeartboundInitState state() {
        return state;
    }

    /** Может быть null, если state.isUsable() == false. */
    public HeartboundWorldData data() {
        return data;
    }

    /** Человекочитаемое описание проблемы, если данные непригодны. */
    public String message() {
        return message;
    }

    public boolean isUsable() {
        return state.isUsable() && data != null;
    }
}