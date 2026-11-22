package com.fiwpr06.lanmonitorfx.model;

/**
 * Trạng thái máy trạm được chuẩn hóa theo State Pattern.
 * Đảm bảo các chuyển đổi trạng thái (FSM) hợp lệ và ánh xạ trực tiếp sang Token màu sắc.
 */
public enum ClientState {
    ONLINE("Trực tuyến", "Online", "status-online", false),
    LOCKED("Đang khóa", "Locked", "status-locked", false),
    RECONNECTING("Đang kết nối lại", "Reconnecting", "status-warning", true),
    TIMEOUT("Mất tín hiệu", "Timeout", "status-danger", true),
    DISCONNECTED("Rời mạng", "Disconnected", "status-offline", false);

    private final String vietnameseLabel;
    private final String englishLabel;
    private final String styleClass;
    private final boolean isWarning;

    ClientState(String vietnameseLabel, String englishLabel, String styleClass, boolean isWarning) {
        this.vietnameseLabel = vietnameseLabel;
        this.englishLabel = englishLabel;
        this.styleClass = styleClass;
        this.isWarning = isWarning;
    }

    public String getVietnameseLabel() {
        return vietnameseLabel;
    }

    public String getEnglishLabel() {
        return englishLabel;
    }

    public String getStyleClass() {
        return styleClass;
    }

    public boolean isWarning() {
        return isWarning;
    }

    public static ClientState fromString(String text) {
        if (text == null || text.isBlank()) return DISCONNECTED;
        String lower = text.toLowerCase();
        if (lower.contains("khóa") || lower.contains("lock")) return LOCKED;
        if (lower.contains("trực tuyến") || lower.contains("online") || lower.contains("hoạt động")) return ONLINE;
        if (lower.contains("lại") || lower.contains("reconnect")) return RECONNECTING;
        if (lower.contains("tín hiệu") || lower.contains("timeout")) return TIMEOUT;
        return DISCONNECTED;
    }
}
