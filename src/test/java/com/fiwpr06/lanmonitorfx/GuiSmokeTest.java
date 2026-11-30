package com.fiwpr06.lanmonitorfx;

import com.fiwpr06.lanmonitorfx.util.FileLogger;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TabPane;
import javafx.scene.layout.BorderPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URL;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Kiểm thử GUI Smoke Test - Tải và liên kết FXML")
public class GuiSmokeTest {

    @BeforeAll
    public static void initJavaFX() {
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException ignored) {
            // JavaFX toolkit đã được khởi động
        }
    }

    @Test
    @DisplayName("Tải server_main.fxml và kiểm tra khởi tạo controller không phát sinh lỗi")
    public void testServerMainFxmlLoading() throws IOException {
        URL fxmlUrl = getClass().getResource("/com/fiwpr06/lanmonitorfx/fxml/server_main.fxml");
        assertNotNull(fxmlUrl, "server_main.fxml phải tồn tại trong classpath");

        FXMLLoader loader = new FXMLLoader(fxmlUrl);
        Parent root = loader.load();

        assertNotNull(root, "Root node của server_main.fxml phải được tải thành công");
        assertNotNull(loader.getController(), "ServerMainController phải được gắn kết thành công");

        ComboBox<?> statusFilter = (ComboBox<?>) root.lookup("#cboStatusFilter");
        assertNotNull(statusFilter, "cboStatusFilter phải có mặt trong layout");
        assertTrue(statusFilter.getMinWidth() >= 170.0, "cboStatusFilter phải đủ rộng (>= 170px) tránh cắt chữ");

        Label statusBar = (Label) root.lookup("#statusBar");
        assertNotNull(statusBar, "statusBar phải có mặt");
        assertTrue(statusBar.getMaxWidth() >= 1000.0, "statusBar phải có maxWidth lớn để phủ 100% chiều ngang");

        assertNotNull(root.lookup("#btnTabAi"), "Nút tab Cảnh Báo AI (#btnTabAi) phải có mặt");
        TabPane tabPane = (TabPane) root.lookup(".headless-tab-pane");
        assertNotNull(tabPane, "TabPane chính phải có mặt");
        assertEquals(4, tabPane.getTabs().size(), "TabPane phải có đủ 4 tab");
        BorderPane aiTabRoot = (BorderPane) tabPane.getTabs().get(3).getContent();
        assertNotNull(aiTabRoot.lookup("#btnToggleAiMonitor"), "Nút bật/tắt AI (#btnToggleAiMonitor) phải có mặt trong Tab 4");
        SplitPane aiSplit = (SplitPane) aiTabRoot.getCenter();
        assertNotNull(aiSplit, "SplitPane trong Tab 4 phải có mặt");
        assertEquals("aiEvidenceTable", aiSplit.getItems().get(0).getId(),
                "Bảng bằng chứng AI (#aiEvidenceTable) phải nằm ở cột trái Tab 4");
    }

    @Test
    @DisplayName("Tải client_card.fxml và kiểm tra liên kết controller")
    public void testClientCardFxmlLoading() throws IOException {
        URL fxmlUrl = getClass().getResource("/com/fiwpr06/lanmonitorfx/fxml/client_card.fxml");
        assertNotNull(fxmlUrl, "client_card.fxml phải tồn tại trong classpath");

        FXMLLoader loader = new FXMLLoader(fxmlUrl);
        Parent root = loader.load();

        assertNotNull(root, "Root node của client_card.fxml phải được tải thành công");
        assertNotNull(loader.getController(), "ClientCardController phải được gắn kết thành công");
    }

    @Test
    @DisplayName("Tải client_main.fxml và kiểm tra liên kết controller")
    public void testClientMainFxmlLoading() throws IOException {
        URL fxmlUrl = getClass().getResource("/com/fiwpr06/lanmonitorfx/fxml/client_main.fxml");
        assertNotNull(fxmlUrl, "client_main.fxml phải tồn tại trong classpath");

        FXMLLoader loader = new FXMLLoader(fxmlUrl);
        Parent root = loader.load();

        assertNotNull(root, "Root node của client_main.fxml phải được tải thành công");
        assertNotNull(loader.getController(), "ClientMainController phải được gắn kết thành công");

        if (root instanceof BorderPane bp) {
            assertEquals(740.0, bp.getPrefWidth(), "Pref width của client_main phải là 740.0");
            assertEquals(460.0, bp.getPrefHeight(), "Pref height của client_main phải là 460.0");
        }
    }

    @Test
    @DisplayName("Kiểm tra FileLogger không còn chứa ký tự emoji lỗi glyphs")
    public void testFileLoggerZeroEmoji() {
        FileLogger.clearTodayLog();
        String todayLog = FileLogger.readTodayLog();
        assertFalse(todayLog.contains("🧹"), "Nhật ký không được chứa emoji '🧹' gây lỗi ô vuông");
        assertTrue(todayLog.contains("[HỆ THỐNG]"), "Nhật ký phải dùng tiền tố [HỆ THỐNG]");
    }
}
