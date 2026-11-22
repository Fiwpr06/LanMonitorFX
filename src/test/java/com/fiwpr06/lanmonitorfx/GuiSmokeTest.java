package com.fiwpr06.lanmonitorfx;

import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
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
    }
}
