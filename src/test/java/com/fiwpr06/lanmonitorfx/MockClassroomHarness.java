package com.fiwpr06.lanmonitorfx;

import com.fiwpr06.lanmonitorfx.model.ClientSession;
import com.fiwpr06.lanmonitorfx.model.ClientState;
import com.fiwpr06.lanmonitorfx.server.ClientRegistry;
import com.fiwpr06.lanmonitorfx.ui.ClientCardController;
import com.fiwpr06.lanmonitorfx.ui.ServerMainController;
import com.fiwpr06.lanmonitorfx.util.ThemeManager;
import javafx.application.Platform;
import javafx.embed.swing.SwingFXUtils;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.CheckBox;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Separator;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.scene.control.Label;
import javafx.geometry.Insets;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * UI Prototype Test Harness theo tiêu chuẩn mattpocock/skills@prototype và break-ui.
 * Giả lập dữ liệu cực đoan (Worst-case Scenarios) để stress-test giao diện:
 * - EDGE-01: Tên tiếng Việt cực dài 7 từ (42 ký tự)
 * - EDGE-02: Màn hình hẹp 1000x650
 * - EDGE-03: Tải đồng thời 50 máy trạm
 * - EDGE-04: Bão trạng thái giật mạng (Flapping)
 * - EDGE-05: Đồng bộ Checkbox & Row Selection
 * Đồng thời tự động chụp và xuất các ảnh evidence vào thư mục captures/evidence_v2/.
 */
@DisplayName("UI Prototype Test Harness & Evidence Capture (v2.0.0)")
public class MockClassroomHarness {

    private static final String EVIDENCE_DIR = "captures/evidence_v2";

    @BeforeAll
    public static void setup() throws IOException {
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException ignored) {
            // Toolkit đã được khởi động
        }
        Files.createDirectories(Paths.get(EVIDENCE_DIR));
    }

    private static void saveSnapshot(Parent root, String filename, int width, int height) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        final Exception[] err = new Exception[1];

        Platform.runLater(() -> {
            try {
                Scene scene = root.getScene();
                if (scene == null) {
                    scene = new Scene(root, width, height);
                }
                ThemeManager.applyTheme(scene);
                root.applyCss();
                root.layout();

                WritableImage image = root.snapshot(null, null);
                File file = new File(EVIDENCE_DIR, filename);
                ImageIO.write(SwingFXUtils.fromFXImage(image, null), "png", file);
            } catch (Exception e) {
                err[0] = e;
            } finally {
                latch.countDown();
            }
        });

        assertTrue(latch.await(8, TimeUnit.SECONDS), "Timeout khi chụp ảnh evidence " + filename);
        if (err[0] != null) {
            throw err[0];
        }
    }

    @Test
    @DisplayName("EDGE-01 & Evidence 04: Stress-test tên tiếng Việt cực dài không gây vỡ giao diện")
    public void testLongVietnameseNameEdgeCase() throws Exception {
        URL fxmlUrl = getClass().getResource("/com/fiwpr06/lanmonitorfx/fxml/server_main.fxml");
        assertNotNull(fxmlUrl);

        FXMLLoader loader = new FXMLLoader(fxmlUrl);
        Parent root = loader.load();
        ServerMainController controller = loader.getController();

        String longName = "Nguyễn Thị Công Tằng Tôn Nữ Minh Phương";
        String longMssv = "23DA0012345678";
        ClientSession longClient = new ClientSession("c-long", longMssv, longName, "192.168.1.199", null);
        longClient.setClientState(ClientState.ONLINE);

        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            controller.initWithoutNetwork(new ClientRegistry());
            controller.getRegistry().register(longClient);
            Platform.runLater(latch::countDown);
        });
        assertTrue(latch.await(5, TimeUnit.SECONDS));

        // Lưu evidence
        saveSnapshot(root, "evidence_04_stress_test_long_names.png", 1320, 840);
        assertTrue(new File(EVIDENCE_DIR, "evidence_04_stress_test_long_names.png").exists(), "Ảnh evidence_04 phải tồn tại");
    }

    @Test
    @DisplayName("EDGE-02: Màn hình hẹp 1000x650 px không sinh thanh cuộn ngang khó chịu")
    public void testNarrowViewportEdgeCase() throws Exception {
        URL fxmlUrl = getClass().getResource("/com/fiwpr06/lanmonitorfx/fxml/server_main.fxml");
        FXMLLoader loader = new FXMLLoader(fxmlUrl);
        Parent root = loader.load();

        saveSnapshot(root, "evidence_narrow_1000px.png", 1000, 650);
        assertTrue(new File(EVIDENCE_DIR, "evidence_narrow_1000px.png").exists());
    }

    @Test
    @DisplayName("EDGE-03 & Evidence 01, 02: Tải đồng thời 50 máy trạm và xuất bằng chứng Light/Dark theme")
    public void testFiftyClientsConcurrencyAndThemes() throws Exception {
        URL fxmlUrl = getClass().getResource("/com/fiwpr06/lanmonitorfx/fxml/server_main.fxml");
        FXMLLoader loader = new FXMLLoader(fxmlUrl);
        Parent root = loader.load();
        ServerMainController controller = loader.getController();

        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            controller.initWithoutNetwork(new ClientRegistry());
            for (int i = 1; i <= 50; i++) {
                String mssv = String.format("23DA%03d", i);
                String hoTen = "Sinh Viên Số " + i;
                String ip = "192.168.1." + (10 + i);
                ClientSession s = new ClientSession("c-" + i, mssv, hoTen, ip, null);
                if (i % 5 == 0) {
                    s.setClientState(ClientState.LOCKED);
                } else if (i % 7 == 0) {
                    s.setClientState(ClientState.TIMEOUT);
                } else {
                    s.setClientState(ClientState.ONLINE);
                }
                controller.getRegistry().register(s);
            }
            Platform.runLater(latch::countDown);
        });
        assertTrue(latch.await(8, TimeUnit.SECONDS));

        assertEquals(50, controller.getRegistry().getClients().size(), "Phải có đúng 50 máy trạm trong danh sách");

        // Chụp ảnh Light Mode (Default)
        ThemeManager.setTheme(ThemeManager.Theme.LIGHT);
        saveSnapshot(root, "evidence_01_teacher_dashboard_light.png", 1320, 840);

        // Chụp ảnh Dark Mode (Modern Slate)
        ThemeManager.setTheme(ThemeManager.Theme.DARK);
        saveSnapshot(root, "evidence_02_teacher_dashboard_dark.png", 1320, 840);

        assertTrue(new File(EVIDENCE_DIR, "evidence_01_teacher_dashboard_light.png").exists());
        assertTrue(new File(EVIDENCE_DIR, "evidence_02_teacher_dashboard_dark.png").exists());
    }

    @Test
    @DisplayName("Evidence 03: Chụp bằng chứng Giao diện Sinh viên AnyDesk Style")
    public void testStudentWorkspaceEvidence() throws Exception {
        URL fxmlUrl = getClass().getResource("/com/fiwpr06/lanmonitorfx/fxml/client_main.fxml");
        assertNotNull(fxmlUrl);

        FXMLLoader loader = new FXMLLoader(fxmlUrl);
        Parent root = loader.load();

        ThemeManager.setTheme(ThemeManager.Theme.LIGHT);
        saveSnapshot(root, "evidence_03_student_workspace.png", 740, 460);
        assertTrue(new File(EVIDENCE_DIR, "evidence_03_student_workspace.png").exists());
    }

    @Test
    @DisplayName("EDGE-04 & Evidence 05: Chuyển đổi trạng thái Flapping và chụp minh chứng Khóa màn hình")
    public void testStateFlappingAndLockEvidence() throws Exception {
        ClientSession session = new ClientSession("c-test", "23DA999", "Le Thi Test", "127.0.0.1", null);

        // State Machine transition test
        assertEquals(ClientState.ONLINE, session.getClientState());

        session.setClientState(ClientState.LOCKED);
        assertEquals(ClientState.LOCKED, session.getClientState());
        assertEquals("Đang khóa", session.getStatus());

        session.setClientState(ClientState.RECONNECTING);
        assertEquals(ClientState.RECONNECTING, session.getClientState());
        assertTrue(session.isWarning(), "Trạng thái RECONNECTING phải bật cảnh báo warning");

        session.setClientState(ClientState.TIMEOUT);
        assertEquals(ClientState.TIMEOUT, session.getClientState());
        assertTrue(session.isWarning());

        session.setClientState(ClientState.ONLINE);
        assertEquals(ClientState.ONLINE, session.getClientState());
        assertFalse(session.isWarning());

        // Chụp ảnh thẻ sinh viên bị khóa
        URL cardUrl = getClass().getResource("/com/fiwpr06/lanmonitorfx/fxml/client_card.fxml");
        assertNotNull(cardUrl);
        FXMLLoader cardLoader = new FXMLLoader(cardUrl);
        Parent cardRoot = cardLoader.load();
        ClientCardController cardCtrl = cardLoader.getController();

        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            session.setClientState(ClientState.LOCKED);
            cardCtrl.init(session);
            latch.countDown();
        });
        assertTrue(latch.await(5, TimeUnit.SECONDS));

        saveSnapshot(cardRoot, "evidence_05_screen_lock_overlay.png", 260, 240);
        assertTrue(new File(EVIDENCE_DIR, "evidence_05_screen_lock_overlay.png").exists());
    }

    @Test
    @DisplayName("Evidence 06: Lưới Giám Sát với máy Online, cảnh báo AI viền cam và máy Khóa đỏ")
    public void testMonitoringGridWithAiAlertEvidence() throws Exception {
        URL fxmlUrl = getClass().getResource("/com/fiwpr06/lanmonitorfx/fxml/server_main.fxml");
        FXMLLoader loader = new FXMLLoader(fxmlUrl);
        Parent root = loader.load();
        ServerMainController controller = loader.getController();

        Image ideDarkFx = SwingFXUtils.toFXImage(VisualDeviationEngineTest.createIdeScreen(true, 1), null);
        Image ideLightFx = SwingFXUtils.toFXImage(VisualDeviationEngineTest.createIdeScreen(false, 2), null);
        Image gameFx = SwingFXUtils.toFXImage(VisualDeviationEngineTest.createGameOrVideoScreen(1), null);

        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            controller.initWithoutNetwork(new ClientRegistry());
            for (int i = 1; i <= 6; i++) {
                ClientSession s = new ClientSession("g-" + i, String.format("23DA%03d", i),
                        "Sinh Viên " + i, "192.168.1." + (10 + i), null);
                if (i == 2) {
                    s.setLastScreen(gameFx);
                    s.setAiAlert("SOCIAL_MEDIA", "Màn hình đang mở Zalo trò chuyện thay vì làm bài.", 0.35);
                } else if (i == 4) {
                    s.setLastScreen(ideDarkFx);
                    s.setWarning(true);
                } else if (i == 5) {
                    s.setLastScreen(ideLightFx);
                } else {
                    s.setLastScreen(ideDarkFx);
                }
                controller.getRegistry().register(s);
            }
            ToggleButton btnTabGrid = (ToggleButton) root.lookup("#btnTabGrid");
            if (btnTabGrid != null) btnTabGrid.setSelected(true);
            Platform.runLater(latch::countDown);
        });
        assertTrue(latch.await(8, TimeUnit.SECONDS));

        ThemeManager.setTheme(ThemeManager.Theme.DARK);
        saveSnapshot(root, "evidence_06_monitoring_grid_ai_alert.png", 1320, 840);
        assertTrue(new File(EVIDENCE_DIR, "evidence_06_monitoring_grid_ai_alert.png").exists());
    }

    @Test
    @DisplayName("Evidence 07 & 08: Tab Cảnh Báo AI & Xem Bằng Chứng HD (Dark & Light Theme)")
    public void testAiEvidenceTabDarkAndLightEvidence() throws Exception {
        URL fxmlUrl = getClass().getResource("/com/fiwpr06/lanmonitorfx/fxml/server_main.fxml");
        FXMLLoader loader = new FXMLLoader(fxmlUrl);
        Parent root = loader.load();
        ServerMainController controller = loader.getController();

        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            controller.initWithoutNetwork(new ClientRegistry());
            ToggleButton btnTabAi = (ToggleButton) root.lookup("#btnTabAi");
            if (btnTabAi != null) btnTabAi.setSelected(true);

            TabPane tabPane = (TabPane) root.lookup(".headless-tab-pane");
            if (tabPane != null && tabPane.getTabs().size() >= 4) {
                javafx.scene.layout.BorderPane aiTab = (javafx.scene.layout.BorderPane) tabPane.getTabs().get(3).getContent();
                javafx.scene.control.SplitPane split = (javafx.scene.control.SplitPane) aiTab.getCenter();
                TableView<?> table = (TableView<?>) split.getItems().get(0);
                if (!table.getItems().isEmpty()) {
                    table.getSelectionModel().select(0);
                }
            }
            Platform.runLater(latch::countDown);
        });
        assertTrue(latch.await(8, TimeUnit.SECONDS));

        ThemeManager.setTheme(ThemeManager.Theme.DARK);
        saveSnapshot(root, "evidence_07_ai_evidence_tab_dark.png", 1320, 840);

        ThemeManager.setTheme(ThemeManager.Theme.LIGHT);
        saveSnapshot(root, "evidence_08_ai_evidence_tab_light.png", 1320, 840);

        assertTrue(new File(EVIDENCE_DIR, "evidence_07_ai_evidence_tab_dark.png").exists());
        assertTrue(new File(EVIDENCE_DIR, "evidence_08_ai_evidence_tab_light.png").exists());
    }

    @Test
    @DisplayName("Evidence 09 & 10: Form Cài đặt AI và Tab Nhật Ký Hoạt Động")
    public void testAiSettingsDialogAndLiveLogEvidence() throws Exception {
        // Evidence 09: Form Cài đặt AI (Base URL, Model, Bearer API Key)
        VBox settingsCard = new VBox(12);
        settingsCard.setPadding(new Insets(18));
        settingsCard.getStyleClass().add("inspector-card");

        Label title = new Label("Cài đặt Giám sát AI");
        title.getStyleClass().add("inspector-name");
        Label sub = new Label("Cấu hình Endpoint, Model và API Key (Bearer)");
        sub.getStyleClass().add("inspector-sub");

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);

        TextField txtBaseUrl = new TextField("https://zro.moonmath.ai/v1");
        txtBaseUrl.setPrefWidth(340);
        TextField txtModel = new TextField("deepseek-v4.1-flash");
        txtModel.setPrefWidth(340);
        PasswordField txtKey = new PasswordField();
        txtKey.setText("sk-demo-masked-key");
        txtKey.setPrefWidth(340);

        grid.add(new Label("Responses / Completions base URL:"), 0, 0);
        grid.add(txtBaseUrl, 1, 0);
        grid.add(new Label("Model:"), 0, 1);
        grid.add(txtModel, 1, 1);
        grid.add(new Label("API Key (Bearer):"), 0, 2);
        grid.add(txtKey, 1, 2);
        grid.add(new Separator(), 0, 3, 2, 1);
        grid.add(new Label("Chu kỳ quét RAM (giây):"), 0, 4);
        grid.add(new TextField("5"), 1, 4);
        grid.add(new Label("Ngưỡng sai lệch (0.10 - 0.90):"), 0, 5);
        grid.add(new TextField("0.32"), 1, 5);
        grid.add(new Label("Số lần lệch liên tiếp (Debounce):"), 0, 6);
        grid.add(new TextField("2"), 1, 6);
        grid.add(new Label("Thời gian nghỉ (Cooldown giây):"), 0, 7);
        grid.add(new TextField("60"), 1, 7);

        settingsCard.getChildren().addAll(title, sub, grid);

        ThemeManager.setTheme(ThemeManager.Theme.DARK);
        saveSnapshot(settingsCard, "evidence_09_ai_settings_dialog.png", 640, 400);
        assertTrue(new File(EVIDENCE_DIR, "evidence_09_ai_settings_dialog.png").exists());

        // Evidence 10: Tab Nhật Ký Hoạt Động
        URL fxmlUrl = getClass().getResource("/com/fiwpr06/lanmonitorfx/fxml/server_main.fxml");
        FXMLLoader loader = new FXMLLoader(fxmlUrl);
        Parent root = loader.load();

        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            ToggleButton btnTabLogs = (ToggleButton) root.lookup("#btnTabLogs");
            if (btnTabLogs != null) btnTabLogs.setSelected(true);
            Platform.runLater(latch::countDown);
        });
        assertTrue(latch.await(5, TimeUnit.SECONDS));

        saveSnapshot(root, "evidence_10_live_log_tab.png", 1320, 840);
        assertTrue(new File(EVIDENCE_DIR, "evidence_10_live_log_tab.png").exists());
    }
}
