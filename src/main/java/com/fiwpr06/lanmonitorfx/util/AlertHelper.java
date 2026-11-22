package com.fiwpr06.lanmonitorfx.util;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.awt.Toolkit;
import java.util.Optional;

// Tiện ích hiển thị các hộp thoại thông báo, cảnh báo, thông báo nổi AnyDesk đồng bộ theo theme dự án (Dark & Light).
public final class AlertHelper {

    private AlertHelper() {}

    private static Stage activePopupStage = null;

    private static void applyTheme(DialogPane dialogPane) {
        if (dialogPane == null) return;
        try {
            var darkUrl = AlertHelper.class.getResource(ThemeManager.Theme.DARK.getCssPath());
            var lightUrl = AlertHelper.class.getResource(ThemeManager.Theme.LIGHT.getCssPath());
            if (darkUrl != null) dialogPane.getStylesheets().remove(darkUrl.toExternalForm());
            if (lightUrl != null) dialogPane.getStylesheets().remove(lightUrl.toExternalForm());

            String activeCss = ThemeManager.getCurrentThemeStylesheet();
            if (!activeCss.isBlank() && !dialogPane.getStylesheets().contains(activeCss)) {
                dialogPane.getStylesheets().add(activeCss);
            }
        } catch (Exception ignored) {}
    }

    // Hiển thị thông báo thông tin (Information).
    public static void info(String title, String content) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        applyTheme(alert.getDialogPane());
        alert.showAndWait();
    }

    // Hiển thị thông báo cảnh báo (Warning).
    public static void warn(String title, String content) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        applyTheme(alert.getDialogPane());
        alert.showAndWait();
    }

    public static void error(String title, String content) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        applyTheme(alert.getDialogPane());
        alert.showAndWait();
    }

    /**
     * Hiển thị hộp thoại xác nhận Có / Không (Confirmation).
     *
     * @return true nếu người dùng chọn OK, false nếu Cancel hoặc đóng dialog
     */
    public static boolean confirm(String title, String content) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        applyTheme(alert.getDialogPane());

        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == ButtonType.OK;
    }

    /**
     * Hiển thị hộp thoại nhập văn bản (TextInputDialog).
     */
    public static Optional<String> textInput(String title, String prompt) {
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle(title);
        dialog.setHeaderText(null);
        dialog.setContentText(prompt);
        applyTheme(dialog.getDialogPane());
        return dialog.showAndWait();
    }

    /**
     * Cửa sổ thông báo nổi chuyên dụng đè lên tất cả ứng dụng (Always On Top) kèm chuông cảnh báo.
     * Tương thích hoàn hảo với cả Giao diện Tối (Dark) và Giao diện Sáng (Light).
     */
    public static void showNotificationPopup(String title, String message) {
        Platform.runLater(() -> {
            try {
                // Đóng popup cũ nếu đang mở để tránh xếp chồng hàng loạt popup
                if (activePopupStage != null && activePopupStage.isShowing()) {
                    activePopupStage.close();
                }

                // Phát âm thanh cảnh báo hệ thống
                Toolkit.getDefaultToolkit().beep();

                boolean isPrivate = message.startsWith("[GỬI RIÊNG]")
                        || message.contains("[TIN NHẮN RIÊNG]")
                        || message.contains("[GỬI RIÊNG NHÓM")
                        || title.contains("RIÊNG");

                boolean isDark = ThemeManager.isDark();
                String borderColor = isPrivate ? (isDark ? "#F59E0B" : "#D97706") : (isDark ? "#3B82F6" : "#2563EB");
                String titleColor = borderColor;
                String scopeTag = isPrivate ? "TIN NHẮN RIÊNG TỪ GIÁO VIÊN" : "THÔNG BÁO TỪ GIÁO VIÊN";
                String scopeSub = isPrivate ? "(Chỉ gửi riêng cho máy tính của bạn, các bạn khác không nhận được)" : "(Thông báo chung cho cả lớp)";

                String bgRoot = isDark ? "#1E293B" : "#FFFFFF";
                String bgMsg = isDark ? "#0F172A" : "#F8FAFC";
                String textMsg = isDark ? "#F8FAFC" : "#1E293B";
                String textSub = isDark ? "#94A3B8" : "#64748B";
                String borderMsg = isDark ? "#334155" : "#E2E8F0";
                String btnText = "#FFFFFF";

                Stage stage = new Stage(StageStyle.UTILITY);
                activePopupStage = stage;
                stage.setTitle(scopeTag);
                stage.initModality(Modality.NONE);
                stage.setAlwaysOnTop(true);

                VBox root = new VBox(12);
                root.setPadding(new Insets(18));
                root.setStyle("-fx-background-color: " + bgRoot + "; -fx-border-color: " + borderColor + "; -fx-border-width: 1.5px; -fx-border-radius: 10px; -fx-background-radius: 10px; -fx-effect: dropshadow(gaussian, rgba(0, 0, 0, 0.15), 12, 0, 0, 4);");

                HBox header = new HBox(10);
                header.setAlignment(Pos.CENTER_LEFT);

                Label tagBadge = new Label(isPrivate ? "[GỬI RIÊNG]" : "[CẢ LỚP]");
                tagBadge.setStyle("-fx-font-family: 'Consolas', monospace; -fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: " + titleColor + "; -fx-border-color: " + titleColor + "; -fx-border-radius: 4px; -fx-padding: 3 8;");

                VBox headerTexts = new VBox(2);
                Label titleLbl = new Label(scopeTag);
                titleLbl.setStyle("-fx-font-family: 'Segoe UI', Arial; -fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: " + titleColor + ";");
                Label subLbl = new Label(scopeSub);
                subLbl.setStyle("-fx-font-family: 'Segoe UI', Arial; -fx-font-size: 11px; -fx-text-fill: " + textSub + ";");
                headerTexts.getChildren().addAll(titleLbl, subLbl);

                header.getChildren().addAll(tagBadge, headerTexts);

                TextArea msgArea = new TextArea(message);
                msgArea.setWrapText(true);
                msgArea.setEditable(false);
                msgArea.setPrefRowCount(4);
                msgArea.setPrefWidth(450);
                msgArea.setStyle("-fx-control-inner-background: " + bgMsg + "; -fx-background-color: " + bgMsg + "; -fx-border-color: " + borderMsg + "; -fx-border-radius: 6px; -fx-text-fill: " + textMsg + "; -fx-font-size: 14px; -fx-font-family: 'Segoe UI', Arial;");

                Button btnClose = new Button("Đã hiểu (Đóng)");
                btnClose.setDefaultButton(true);
                btnClose.setStyle("-fx-background-color: " + borderColor + "; -fx-text-fill: " + btnText + "; -fx-font-weight: bold; -fx-font-size: 13px; -fx-padding: 8 20; -fx-background-radius: 6; -fx-cursor: hand;");
                btnClose.setOnAction(e -> stage.close());

                HBox btnBox = new HBox(btnClose);
                btnBox.setAlignment(Pos.CENTER_RIGHT);

                root.getChildren().addAll(header, msgArea, btnBox);

                Scene scene = new Scene(root);
                stage.setScene(scene);
                stage.setResizable(false);
                stage.setOnHidden(e -> {
                    if (activePopupStage == stage) activePopupStage = null;
                });
                stage.toFront();
                stage.show();
            } catch (Exception e) {
                System.err.println("Lỗi hiển thị thông báo nổi: " + e.getMessage());
            }
        });
    }

    /**
     * Hiển thị cửa sổ xem nội dung nhật ký với TextArea cuộn được, chỉ đọc.
     */
    public static void showLogViewer(String title, String logContent) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText("Nhật Ký Hoạt Động Phòng Máy");

        boolean isDark = ThemeManager.isDark();
        String textColor = isDark ? "#38BDF8" : "#0284C7";
        String bgColor = isDark ? "#080B10" : "#FFFFFF";
        String borderColor = isDark ? "#1E293B" : "#CBD5E1";

        TextArea textArea = new TextArea(logContent);
        textArea.setEditable(false);
        textArea.setWrapText(true);
        textArea.setPrefWidth(650);
        textArea.setPrefHeight(450);
        textArea.setStyle("-fx-font-family: 'Segoe UI', 'Consolas', monospace; -fx-text-fill: " + textColor + "; -fx-control-inner-background: " + bgColor + "; -fx-background-color: " + bgColor + "; -fx-border-color: " + borderColor + ";");

        alert.getDialogPane().setContent(textArea);
        applyTheme(alert.getDialogPane());
        alert.showAndWait();
    }
}
