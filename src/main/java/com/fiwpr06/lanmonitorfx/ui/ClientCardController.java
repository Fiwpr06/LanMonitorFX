package com.fiwpr06.lanmonitorfx.ui;

import com.fiwpr06.lanmonitorfx.model.ClientSession;
import com.fiwpr06.lanmonitorfx.network.Protocol;
import com.fiwpr06.lanmonitorfx.util.FileLogger;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.scene.Cursor;
import javafx.scene.Scene;
import javafx.scene.control.Tooltip;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Điều khiển một ô thẻ hiển thị ảnh chụp màn hình thu nhỏ (thumbnail) của sinh viên trong lưới giám sát.
 * Tự động cập nhật viền, huy hiệu trạng thái (Online / Offline / Cảnh báo), thời gian kết nối/ngắt kết nối.
 * Tuân thủ quy chuẩn Zero-Emoji để loại bỏ lỗi font hiển thị trên mọi môi trường.
 */
public class ClientCardController {

    @FXML private VBox cardRoot;
    @FXML private CheckBox chkSelect;
    @FXML private Label statusBadge;
    @FXML private Label aiAlertBadge;
    @FXML private Label ipLabel;
    @FXML private ImageView screenImage;
    @FXML private Label nameLabel;
    @FXML private Label timeLabel;

    private ClientSession session;
    private ServerMainController mainController;

    public void init(ClientSession session) {
        init(session, null);
    }

    // Khởi tạo liên kết dữ liệu giữa thẻ và phiên ClientSession.
    public void init(ClientSession session, ServerMainController mainController) {
        this.session = session;
        this.mainController = mainController;

        // Hiển thị IP trên góc phải
        ipLabel.textProperty().bind(session.ipAddressProperty());

        // Hiển thị Tên và MSSV
        nameLabel.textProperty().bind(Bindings.createStringBinding(
                () -> session.getHoTen() + " [" + session.getMssv() + "]",
                session.hoTenProperty(),
                session.mssvProperty()
        ));

        // Tự động cập nhật ảnh khi ClientSession nhận được ảnh mới
        screenImage.imageProperty().bind(session.lastScreenProperty());

        // Lắng nghe thay đổi trạng thái, cảnh báo và chọn lựa để cập nhật giao diện
        if (chkSelect != null) {
            chkSelect.selectedProperty().bindBidirectional(session.selectedProperty());
            chkSelect.setOnMouseClicked(event -> event.consume());
        }
        session.statusProperty().addListener((obs, oldVal, newVal) -> Platform.runLater(this::updateVisualState));
        session.warningProperty().addListener((obs, oldVal, newVal) -> Platform.runLater(this::updateVisualState));
        session.selectedProperty().addListener((obs, oldVal, newVal) -> Platform.runLater(this::updateVisualState));
        session.connectTimeProperty().addListener((obs, oldVal, newVal) -> Platform.runLater(this::updateVisualState));
        session.disconnectTimeProperty().addListener((obs, oldVal, newVal) -> Platform.runLater(this::updateVisualState));
        session.aiAlertActiveProperty().addListener((obs, oldVal, newVal) -> Platform.runLater(this::updateVisualState));
        session.aiAlertCategoryProperty().addListener((obs, oldVal, newVal) -> Platform.runLater(this::updateVisualState));
        session.aiAlertReasonProperty().addListener((obs, oldVal, newVal) -> Platform.runLater(this::updateVisualState));

        // Cập nhật trạng thái hiển thị ban đầu
        updateVisualState();

        // Click vào nhãn IP để sao chép nhanh
        ipLabel.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY) {
                event.consume();
                ServerMainController.copyToClipboard(session.getIpAddress());
                if (mainController != null) {
                    mainController.setStatus("Đã sao chép IP (" + session.getIpAddress() + ") của sinh viên " + session.getHoTen());
                }
            }
        });

        // Thiết lập menu ngữ cảnh (Right-click) cho thẻ
        setupCardContextMenu();

        // Bấm trực tiếp vào ảnh màn hình trong Lưới Giám Sát để phóng to chế độ HD
        if (screenImage != null) {
            screenImage.setCursor(Cursor.HAND);
            Tooltip.install(screenImage, new Tooltip("Nhấp chuột để phóng to và theo dõi màn hình HD"));
            screenImage.setOnMouseClicked(event -> {
                if (event.getButton() == MouseButton.PRIMARY) {
                    event.consume();
                    openZoomWindow();
                }
            });
        }

        // Nhấn đúp vào thẻ để phóng to màn hình, hoặc Ctrl+Click để chọn nhanh thẻ
        cardRoot.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY) {
                if (event.getClickCount() == 2) {
                    openZoomWindow();
                } else if (event.isControlDown() || event.isShiftDown()) {
                    session.setSelected(!session.isSelected());
                }
            }
        });
    }

    private void setupCardContextMenu() {
        ContextMenu contextMenu = new ContextMenu();

        MenuItem zoomItem = new MenuItem("Phóng to màn hình");
        zoomItem.setOnAction(e -> openZoomWindow());

        MenuItem copyIpItem = new MenuItem("Sao chép IP");
        copyIpItem.setOnAction(e -> {
            ServerMainController.copyToClipboard(session.getIpAddress());
            if (mainController != null) {
                mainController.setStatus("Đã sao chép IP (" + session.getIpAddress() + ") của sinh viên " + session.getHoTen());
            }
        });

        MenuItem sendNotifyItem = new MenuItem("Gửi thông báo riêng");
        sendNotifyItem.setOnAction(e -> {
            if (mainController != null) {
                mainController.sendNotifyToClient(session);
            }
        });

        MenuItem lockItem = new MenuItem("Khóa máy này");
        lockItem.setOnAction(e -> {
            if (mainController != null && mainController.getRegistry() != null) {
                mainController.getRegistry().sendTo(session.getClientId(), Protocol.CMD_LOCK);
                session.setWarning(true);
                FileLogger.log("[GIÁM SÁT] [KHÓA MÁY] Giáo viên đã phát lệnh KHÓA máy sinh viên: " + session.getHoTen());
            }
        });

        MenuItem unlockItem = new MenuItem("Mở khóa máy này");
        unlockItem.setOnAction(e -> {
            if (mainController != null && mainController.getRegistry() != null) {
                mainController.getRegistry().sendTo(session.getClientId(), Protocol.CMD_UNLOCK);
                session.setWarning(false);
                FileLogger.log("[GIÁM SÁT] [MỞ KHÓA] Giáo viên đã phát lệnh MỞ KHÓA máy sinh viên: " + session.getHoTen());
            }
        });

        MenuItem shutdownItem = new MenuItem("Tắt nguồn máy này");
        shutdownItem.setOnAction(e -> {
            if (mainController != null) {
                mainController.shutdownSingleClient(session);
            }
        });

        MenuItem restartItem = new MenuItem("Khởi động lại máy này");
        restartItem.setOnAction(e -> {
            if (mainController != null) {
                mainController.restartSingleClient(session);
            }
        });

        MenuItem pinGoldenRefItem = new MenuItem("Ghim làm màn hình chuẩn (AI)");
        pinGoldenRefItem.setOnAction(e -> {
            if (mainController != null) {
                mainController.pinGoldenReference(session);
            }
        });

        MenuItem clearAiAlertItem = new MenuItem("Xóa cảnh báo AI");
        clearAiAlertItem.setOnAction(e -> session.clearAiAlert());

        contextMenu.getItems().addAll(
                zoomItem,
                copyIpItem,
                new SeparatorMenuItem(),
                sendNotifyItem,
                lockItem,
                unlockItem,
                new SeparatorMenuItem(),
                pinGoldenRefItem,
                clearAiAlertItem,
                new SeparatorMenuItem(),
                shutdownItem,
                restartItem
        );

        cardRoot.setOnContextMenuRequested(event -> {
            contextMenu.show(cardRoot, event.getScreenX(), event.getScreenY());
            event.consume();
        });
    }

    private void updateVisualState() {
        boolean isOnline = "Online".equalsIgnoreCase(session.getStatus());
        boolean isWarning = session.isWarning();
        boolean isSelected = session.isSelected();
        boolean isAiAlert = session.isAiAlertActive();

        cardRoot.getStyleClass().removeAll("card-online", "card-offline", "card-warning", "card-ai-alert", "card-selected");

        if (isSelected) {
            cardRoot.getStyleClass().add("card-selected");
        }

        if (isWarning) {
            cardRoot.getStyleClass().add("card-warning");
            statusBadge.setText("Khóa");
            statusBadge.setStyle("-fx-text-fill: -color-danger; -fx-font-weight: bold;");
            screenImage.setOpacity(1.0);
        } else if (isOnline) {
            cardRoot.getStyleClass().add(isAiAlert ? "card-ai-alert" : "card-online");
            statusBadge.setText("Online");
            statusBadge.setStyle("-fx-text-fill: -color-success; -fx-font-weight: bold;");
            screenImage.setOpacity(1.0);
        } else {
            cardRoot.getStyleClass().add("card-offline");
            statusBadge.setText("Offline");
            statusBadge.setStyle("-fx-text-fill: -text-muted; -fx-font-weight: bold;");
            screenImage.setOpacity(0.40);
        }

        if (aiAlertBadge != null) {
            boolean showAiBadge = isOnline && isAiAlert;
            aiAlertBadge.setVisible(showAiBadge);
            aiAlertBadge.setManaged(showAiBadge);
            if (showAiBadge) {
                String cat = session.getAiAlertCategory();
                aiAlertBadge.setText((cat != null && !cat.isBlank()) ? "AI: " + cat : "AI: CẢNH BÁO");
                String reason = session.getAiAlertReason();
                Tooltip.install(aiAlertBadge, new Tooltip((reason != null && !reason.isBlank()) ? reason : "AI phát hiện màn hình bất thường"));
            }
        }

        if (timeLabel != null) {
            if (isOnline) {
                timeLabel.setText(session.getDuration());
                timeLabel.setStyle("-fx-text-fill: -text-secondary;");
            } else {
                timeLabel.setText("Rời mạng: " + session.getDisconnectTime());
                timeLabel.setStyle("-fx-text-fill: -color-danger;");
            }
        }
    }

    // Mở cửa sổ phóng to chất lượng cao HD và kích hoạt luồng truyền HD On-Demand thông qua ServerMainController
    private void openZoomWindow() {
        if (mainController != null && session != null) {
            mainController.openZoomWindow(session);
        }
    }
}
