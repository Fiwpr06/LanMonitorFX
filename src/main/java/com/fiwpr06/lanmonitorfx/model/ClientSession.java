package com.fiwpr06.lanmonitorfx.model;

import com.fiwpr06.lanmonitorfx.ai.FrameFingerprint;
import com.fiwpr06.lanmonitorfx.network.SocketConnection;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.LongProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.scene.image.Image;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CompletableFuture;

/**
 * Model đại diện cho phiên kết nối của một máy sinh viên tại Server.
 * Sử dụng các JavaFX Property để các thành phần UI (TableView, ImageView, Inspector) tự động liên kết (binding).
 * Hỗ trợ lưu trữ Telemetry giám sát chuyên sâu:
 * - Giờ kết nối (connectTime)
 * - Giờ ngắt kết nối (disconnectTime)
 * - Hoạt động cuối (lastActiveTime)
 * - Thời lượng trực tuyến (duration / uptime)
 * - Tổng số khung hình đã nhận (frameCount)
 */
public class ClientSession {

    public static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

    private String clientId;
    private final StringProperty mssv = new SimpleStringProperty("");
    private final StringProperty hoTen = new SimpleStringProperty("");
    private final StringProperty ipAddress = new SimpleStringProperty("");
    private final StringProperty status = new SimpleStringProperty("Online");
    private final ObjectProperty<ClientState> clientState = new SimpleObjectProperty<>(ClientState.ONLINE);
    private final BooleanProperty warning = new SimpleBooleanProperty(false);
    private final BooleanProperty selected = new SimpleBooleanProperty(false);
    private final ObjectProperty<Image> lastScreen = new SimpleObjectProperty<>(null);

    // --- TELEMETRY GIÁM SÁT ---
    private final StringProperty connectTime = new SimpleStringProperty("--");
    private final StringProperty disconnectTime = new SimpleStringProperty("--");
    private final StringProperty lastActiveTime = new SimpleStringProperty("--");
    private final StringProperty duration = new SimpleStringProperty("0s");
    private final LongProperty frameCount = new SimpleLongProperty(0);

    private LocalDateTime connectTimestamp;
    private LocalDateTime disconnectTimestamp;
    private SocketConnection connection;

    // --- DỮ LIỆU KHUNG HÌNH TRONG RAM PHỤC VỤ AI (ĐỌC TRỰC TIẾP KHÔNG QUA UI) ---
    private volatile byte[] latestJpegBytes;
    private volatile FrameFingerprint latestFingerprint;
    private volatile long latestFrameEpochMs;
    private volatile CompletableFuture<byte[]> pendingHdSnapshot;

    // --- TRẠNG THÁI CẢNH BÁO AI (TÁCH BIỆT HOÀN TOÀN VỚI CỜ KHÓA MÁY warning) ---
    private final BooleanProperty aiAlertActive = new SimpleBooleanProperty(false);
    private final StringProperty aiAlertCategory = new SimpleStringProperty("");
    private final StringProperty aiAlertReason = new SimpleStringProperty("");
    private final DoubleProperty aiDeviationScore = new SimpleDoubleProperty(0.0);

    public ClientSession(String clientId, String mssv, String hoTen, String ipAddress, SocketConnection connection) {
        this.clientId = clientId;
        this.mssv.set(mssv);
        this.hoTen.set(hoTen);
        this.ipAddress.set(ipAddress);
        this.connection = connection;
        recordLogin();
    }

    public String getClientId() {
        return clientId;
    }

    public void setClientId(String clientId) {
        this.clientId = clientId;
    }

    public SocketConnection getConnection() {
        return connection;
    }

    /**
     * Cập nhật Socket kết nối mới khi sinh viên reconnect.
     * Khắc phục triệt để lỗi rớt socket cũ khiến các lệnh NOTIFY, SHUTDOWN không tới được client.
     */
    public synchronized void updateConnection(SocketConnection newConnection, String newIp, String newClientId) {
        this.connection = newConnection;
        this.ipAddress.set(newIp);
        this.clientId = newClientId;
        recordLogin();
    }

    // --- CÁC HÀM XỬ LÝ TELEMETRY GIÁM SÁT ---

    public synchronized void recordLogin() {
        this.connectTimestamp = LocalDateTime.now();
        this.disconnectTimestamp = null;
        String nowStr = this.connectTimestamp.format(TIME_FORMATTER);
        this.connectTime.set(nowStr);
        this.disconnectTime.set("--");
        this.lastActiveTime.set(nowStr);
        this.duration.set("0s");
        this.status.set("Online");
        this.clientState.set(ClientState.ONLINE);
        this.warning.set(false);
    }

    public synchronized void recordScreenReceived() {
        this.frameCount.set(this.frameCount.get() + 1);
        LocalDateTime now = LocalDateTime.now();
        this.lastActiveTime.set(now.format(TIME_FORMATTER));
        updateLiveDuration();
    }

    public synchronized void recordDisconnect() {
        this.disconnectTimestamp = LocalDateTime.now();
        this.disconnectTime.set(this.disconnectTimestamp.format(TIME_FORMATTER));
        this.status.set("Offline");
        this.clientState.set(ClientState.DISCONNECTED);
        this.warning.set(false);
        if (connectTimestamp != null) {
            Duration diff = Duration.between(connectTimestamp, disconnectTimestamp);
            this.duration.set(formatDuration(diff));
        }
    }

    public synchronized void updateLiveDuration() {
        if ("Online".equalsIgnoreCase(getStatus()) && connectTimestamp != null) {
            Duration diff = Duration.between(connectTimestamp, LocalDateTime.now());
            this.duration.set(formatDuration(diff));
        }
    }

    public static String formatDuration(Duration d) {
        long seconds = Math.max(0, d.getSeconds());
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;
        if (hours > 0) {
            return String.format("%dh %02dm %02ds", hours, minutes, secs);
        } else if (minutes > 0) {
            return String.format("%dm %02ds", minutes, secs);
        } else {
            return String.format("%ds", secs);
        }
    }

    /**
     * Trả về mô tả tình trạng chi tiết phục vụ hiển thị trên bảng giám sát và khung Inspector.
     */
    public String getDetailedStatus() {
        if ("Offline".equalsIgnoreCase(getStatus())) {
            return "Đã rời mạng";
        }
        if (isWarning()) {
            return "Đang bị khóa";
        }
        return "Đang hoạt động";
    }

    // --- JavaFX Properties cho TableView & UI Binding ---

    public String getMssv() {
        return mssv.get();
    }

    public void setMssv(String value) {
        this.mssv.set(value);
    }

    public StringProperty mssvProperty() {
        return mssv;
    }

    public String getHoTen() {
        return hoTen.get();
    }

    public void setHoTen(String value) {
        this.hoTen.set(value);
    }

    public StringProperty hoTenProperty() {
        return hoTen;
    }

    public String getIpAddress() {
        return ipAddress.get();
    }

    public void setIpAddress(String value) {
        this.ipAddress.set(value);
    }

    public StringProperty ipAddressProperty() {
        return ipAddress;
    }

    public ClientState getClientState() {
        return clientState.get();
    }

    public void setClientState(ClientState state) {
        if (state == null) state = ClientState.DISCONNECTED;
        this.clientState.set(state);
        this.status.set(state.getVietnameseLabel());
        this.warning.set(state.isWarning());
    }

    public ObjectProperty<ClientState> clientStateProperty() {
        return clientState;
    }

    public String getStatus() {
        return status.get();
    }

    public void setStatus(String value) {
        this.status.set(value);
        this.clientState.set(ClientState.fromString(value));
    }

    public StringProperty statusProperty() {
        return status;
    }

    public boolean isWarning() {
        return warning.get();
    }

    public void setWarning(boolean value) {
        this.warning.set(value);
    }

    public BooleanProperty warningProperty() {
        return warning;
    }

    public boolean isSelected() {
        return selected.get();
    }

    public void setSelected(boolean value) {
        this.selected.set(value);
    }

    public BooleanProperty selectedProperty() {
        return selected;
    }

    public Image getLastScreen() {
        return lastScreen.get();
    }

    public void setLastScreen(Image image) {
        this.lastScreen.set(image);
    }

    public ObjectProperty<Image> lastScreenProperty() {
        return lastScreen;
    }

    public String getConnectTime() {
        return connectTime.get();
    }

    public StringProperty connectTimeProperty() {
        return connectTime;
    }

    public String getDisconnectTime() {
        return disconnectTime.get();
    }

    public StringProperty disconnectTimeProperty() {
        return disconnectTime;
    }

    public String getLastActiveTime() {
        return lastActiveTime.get();
    }

    public StringProperty lastActiveTimeProperty() {
        return lastActiveTime;
    }

    public String getDuration() {
        return duration.get();
    }

    public StringProperty durationProperty() {
        return duration;
    }

    public long getFrameCount() {
        return frameCount.get();
    }

    public LongProperty frameCountProperty() {
        return frameCount;
    }

    public LocalDateTime getConnectTimestamp() {
        return connectTimestamp;
    }

    public LocalDateTime getDisconnectTimestamp() {
        return disconnectTimestamp;
    }

    // --- QUẢN LÝ SNAPSHOT RAM & CẢNH BÁO AI ---

    public void updateRamSnapshot(byte[] jpegBytes, FrameFingerprint fingerprint) {
        this.latestJpegBytes = jpegBytes;
        this.latestFingerprint = fingerprint;
        this.latestFrameEpochMs = System.currentTimeMillis();
    }

    public byte[] getLatestJpegBytes() {
        return latestJpegBytes;
    }

    public FrameFingerprint getLatestFingerprint() {
        return latestFingerprint;
    }

    public long getLatestFrameEpochMs() {
        return latestFrameEpochMs;
    }

    public CompletableFuture<byte[]> prepareHdFuture() {
        CompletableFuture<byte[]> future = new CompletableFuture<>();
        this.pendingHdSnapshot = future;
        return future;
    }

    public void completeHdSnapshot(byte[] hdBytes) {
        CompletableFuture<byte[]> future = this.pendingHdSnapshot;
        if (future != null && !future.isDone()) {
            future.complete(hdBytes);
        }
    }

    public void setAiAlert(String category, String reason, double deviationScore) {
        runOnFxOrNow(() -> {
            this.aiAlertCategory.set(category != null ? category : "");
            this.aiAlertReason.set(reason != null ? reason : "");
            this.aiDeviationScore.set(deviationScore);
            this.aiAlertActive.set(true);
        });
    }

    public void clearAiAlert() {
        runOnFxOrNow(() -> {
            this.aiAlertActive.set(false);
            this.aiAlertCategory.set("");
            this.aiAlertReason.set("");
            this.aiDeviationScore.set(0.0);
        });
    }

    public boolean isAiAlertActive() {
        return aiAlertActive.get();
    }

    public BooleanProperty aiAlertActiveProperty() {
        return aiAlertActive;
    }

    public String getAiAlertCategory() {
        return aiAlertCategory.get();
    }

    public StringProperty aiAlertCategoryProperty() {
        return aiAlertCategory;
    }

    public String getAiAlertReason() {
        return aiAlertReason.get();
    }

    public StringProperty aiAlertReasonProperty() {
        return aiAlertReason;
    }

    public double getAiDeviationScore() {
        return aiDeviationScore.get();
    }

    public DoubleProperty aiDeviationScoreProperty() {
        return aiDeviationScore;
    }

    private static void runOnFxOrNow(Runnable action) {
        try {
            if (Platform.isFxApplicationThread()) {
                action.run();
            } else {
                Platform.runLater(action);
            }
        } catch (IllegalStateException toolkitNotInitialized) {
            action.run();
        }
    }
}
