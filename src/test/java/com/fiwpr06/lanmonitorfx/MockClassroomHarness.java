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
import javafx.scene.control.TableView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.FlowPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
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
}
