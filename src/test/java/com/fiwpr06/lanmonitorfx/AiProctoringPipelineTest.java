package com.fiwpr06.lanmonitorfx;

import com.fiwpr06.lanmonitorfx.ai.AiConfig;
import com.fiwpr06.lanmonitorfx.ai.AiEvidence;
import com.fiwpr06.lanmonitorfx.ai.AiProctoringService;
import com.fiwpr06.lanmonitorfx.ai.CloudVisionClient;
import com.fiwpr06.lanmonitorfx.ai.FrameFingerprint;
import com.fiwpr06.lanmonitorfx.client.CommandExecutor;
import com.fiwpr06.lanmonitorfx.client.TcpClient;
import com.fiwpr06.lanmonitorfx.event.AiAlertEvent;
import com.fiwpr06.lanmonitorfx.event.EventBus;
import com.fiwpr06.lanmonitorfx.model.ClientSession;
import com.fiwpr06.lanmonitorfx.network.SocketConnection;
import com.fiwpr06.lanmonitorfx.server.ClientRegistry;
import com.fiwpr06.lanmonitorfx.server.TcpServer;
import com.fiwpr06.lanmonitorfx.util.ImageUtil;
import javafx.application.Platform;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Kiểm thử E2E Pipeline AI: Debounce, Cooldown, CAPTURE_HD, Lưu Evidence & Không tự khóa")
public class AiProctoringPipelineTest {

    @TempDir
    Path tempEvidenceDir;

    private TcpServer tcpServer;
    private TcpClient tcpClient;
    private AiProctoringService service;

    @BeforeAll
    public static void initJavaFX() {
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException ignored) {
            // JavaFX toolkit đã được khởi động
        }
    }

    @AfterEach
    public void tearDown() {
        if (service != null) {
            service.stop();
        }
        if (tcpClient != null) {
            tcpClient.disconnect();
        }
        if (tcpServer != null) {
            tcpServer.stop();
        }
        EventBus.getInstance().reset();
    }

    @Test
    @DisplayName("Debounce: máy lệch 1 chu kỳ (Alt+Tab) rồi quay lại bình thường -> 0 lần gọi AI")
    public void testDebounceIgnoresSingleTickAltTab() {
        ClientRegistry registry = new ClientRegistry();
        ClientSession s1 = registerMockOnlineSession(registry, "23DA001", "SV 1", VisualDeviationEngineTest.createIdeScreen(true, 1));
        registerMockOnlineSession(registry, "23DA002", "SV 2", VisualDeviationEngineTest.createIdeScreen(true, 2));
        registerMockOnlineSession(registry, "23DA003", "SV 3", VisualDeviationEngineTest.createIdeScreen(true, 3));
        registerMockOnlineSession(registry, "23DA004", "SV 4", VisualDeviationEngineTest.createIdeScreen(true, 4));

        AiConfig config = new AiConfig();
        config.setDebounceTicks(2);

        AtomicInteger apiCalls = new AtomicInteger(0);
        service = new AiProctoringService(registry, config, bytes -> {
            apiCalls.incrementAndGet();
            return new AiEvidence.Verdict("VIOLATION", "VIDEO", 0.95, "YouTube", "Đang xem video");
        }, tempEvidenceDir.toFile());

        // Chu kỳ 1: sv-1 lướt qua Game/Video
        updateSessionFrame(s1, VisualDeviationEngineTest.createGameOrVideoScreen(1));
        service.runSingleScanCycle();
        assertEquals(0, apiCalls.get(), "Chu kỳ đầu mới đạt 1/2 debounce, chưa được gọi API");

        // Chu kỳ 2: sv-1 quay lại IDE bình thường
        updateSessionFrame(s1, VisualDeviationEngineTest.createIdeScreen(true, 10));
        service.runSingleScanCycle();
        assertEquals(0, apiCalls.get(), "Đã quay lại bình thường nên bộ đếm debounce phải reset, 0 lần gọi API");
    }

    @Test
    @DisplayName("Cooldown: máy lệch liên tục 5 chu kỳ cùng màn hình -> chỉ gọi AI đúng 1 lần")
    public void testCooldownPreventsDuplicateApiCalls() {
        ClientRegistry registry = new ClientRegistry();
        ClientSession s1 = registerMockOnlineSession(registry, "23DA001", "SV 1", VisualDeviationEngineTest.createGameOrVideoScreen(1));
        registerMockOnlineSession(registry, "23DA002", "SV 2", VisualDeviationEngineTest.createIdeScreen(true, 2));
        registerMockOnlineSession(registry, "23DA003", "SV 3", VisualDeviationEngineTest.createIdeScreen(true, 3));
        registerMockOnlineSession(registry, "23DA004", "SV 4", VisualDeviationEngineTest.createIdeScreen(true, 4));

        AiConfig config = new AiConfig();
        config.setDebounceTicks(2);
        config.setCooldownSec(60);

        AtomicInteger apiCalls = new AtomicInteger(0);
        service = new AiProctoringService(registry, config, bytes -> {
            apiCalls.incrementAndGet();
            return new AiEvidence.Verdict("VIOLATION", "GAME", 0.92, "Game", "Màn hình đang chơi game");
        }, tempEvidenceDir.toFile());

        for (int cycle = 0; cycle < 5; cycle++) {
            service.runSingleScanCycle();
        }

        assertEquals(1, apiCalls.get(), "Cùng 1 màn hình vi phạm trong 5 chu kỳ liên tiếp chỉ được gọi API đúng 1 lần");
        assertTrue(s1.isAiAlertActive());
        assertFalse(s1.isWarning(), "Tuyệt đối không tự bật cờ khóa máy (warning)");
    }

    @Test
    @DisplayName("E2E qua TCP thực: CAPTURE_HD -> HD_SNAPSHOT -> Lưu .png & .json -> Chỉ cảnh báo, KHÔNG tự khóa")
    public void testEndToEndHdCaptureEvidenceSavedAndNeverAutoLocks() throws Exception {
        int port = findFreePort();
        ClientRegistry registry = new ClientRegistry();
        CountDownLatch connectedLatch = new CountDownLatch(1);
        AtomicReference<ClientSession> serverSessionRef = new AtomicReference<>();

        tcpServer = new TcpServer(port, registry, session -> {
            serverSessionRef.set(session);
            connectedLatch.countDown();
        });
        tcpServer.start();

        BufferedImage hdGameImage = createHdTestImage(1280, 720);
        String hdBase64 = ImageUtil.toBase64Jpeg(hdGameImage, 0.80f);

        CommandExecutor executor = new CommandExecutor(args -> {}, false);
        tcpClient = new TcpClient(executor::execute);
        executor.setHdCaptureListener(() -> tcpClient.sendHdSnapshot(hdBase64));

        assertTrue(tcpClient.connect("127.0.0.1:" + port, "23DA888", "Nguyen Van Test"), "Client phải kết nối tới TcpServer");
        assertTrue(connectedLatch.await(3, TimeUnit.SECONDS), "Server phải nhận được session LOGIN");

        ClientSession session = serverSessionRef.get();
        assertNotNull(session);

        // Client gửi 1 frame thumbnail lệch chuẩn (Game/Video 480x270) qua TCP thực
        String lowGameBase64 = ImageUtil.toBase64Jpeg(VisualDeviationEngineTest.createGameOrVideoScreen(1), 0.60f);
        tcpClient.sendScreenData(lowGameBase64);

        long deadline = System.currentTimeMillis() + 3000;
        while (session.getLatestFingerprint() == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(30);
        }
        assertNotNull(session.getLatestFingerprint(), "Server phải giải mã xong FrameFingerprint trong RAM");

        AiConfig config = new AiConfig();
        config.setDebounceTicks(2);

        AtomicReference<byte[]> receivedByAi = new AtomicReference<>();
        List<AiAlertEvent> publishedEvents = new CopyOnWriteArrayList<>();
        EventBus.getInstance().subscribe(AiAlertEvent.class, publishedEvents::add);

        service = new AiProctoringService(registry, config, bytes -> {
            receivedByAi.set(bytes);
            return new AiEvidence.Verdict("VIOLATION", "VIDEO", 0.94, "YouTube", "Đang xem video giải trí thay vì làm bài.");
        }, tempEvidenceDir.toFile());

        // Ghim mẫu chuẩn là IDE để kiểm chứng trường hợp ít máy
        service.setGoldenReference(
                FrameFingerprint.fromBufferedImage(VisualDeviationEngineTest.createIdeScreen(true, 1)),
                "Mau chuan IDE"
        );

        service.runSingleScanCycle(); // Tick 1 (debounce)
        service.runSingleScanCycle(); // Tick 2 -> kích hoạt CAPTURE_HD & VisionAnalyzer
        service.awaitPendingTasks(5000);

        byte[] analyzedBytes = receivedByAi.get();
        assertNotNull(analyzedBytes, "VisionAnalyzer phải nhận được ảnh HD từ Client");
        BufferedImage decodedAnalyzed = ImageIO.read(new ByteArrayInputStream(analyzedBytes));
        assertNotNull(decodedAnalyzed);
        assertEquals(1280, decodedAnalyzed.getWidth(), "Ảnh gửi AI phải đúng độ phân giải HD 1280 từ HD_SNAPSHOT");
        assertEquals(720, decodedAnalyzed.getHeight());

        List<AiEvidence> savedList = AiEvidence.loadRecent(tempEvidenceDir.toFile(), 10);
        assertEquals(1, savedList.size(), "Phải lưu đúng 1 hồ sơ bằng chứng .json + .png");
        AiEvidence ev = savedList.get(0);
        assertEquals("VIOLATION", ev.getVerdict());
        assertEquals("VIDEO", ev.getCategory());
        assertEquals("23DA888", ev.getMssv());
        assertTrue(java.nio.file.Files.exists(Path.of(ev.getImagePath())), "File ảnh bằng chứng .png phải tồn tại");
        assertTrue(java.nio.file.Files.exists(Path.of(ev.getJsonPath())), "File metadata .json phải tồn tại");

        assertTrue(session.isAiAlertActive(), "Cờ cảnh báo AI phải được bật");
        assertFalse(session.isWarning(), "Cờ khóa máy warning PHẢI giữ nguyên false (không tự khóa)");
        assertEquals(1, publishedEvents.size(), "Phải phát đúng 1 AiAlertEvent qua EventBus");
    }

    @Test
    @DisplayName("Dương tính giả: AI kết luận NORMAL -> không lưu bằng chứng, không bật cảnh báo")
    public void testNormalVerdictDoesNotAlertOrSaveEvidence() {
        ClientRegistry registry = new ClientRegistry();
        ClientSession s1 = registerMockOnlineSession(registry, "23DA001", "SV 1", VisualDeviationEngineTest.createGameOrVideoScreen(2));
        registerMockOnlineSession(registry, "23DA002", "SV 2", VisualDeviationEngineTest.createIdeScreen(true, 2));
        registerMockOnlineSession(registry, "23DA003", "SV 3", VisualDeviationEngineTest.createIdeScreen(true, 3));
        registerMockOnlineSession(registry, "23DA004", "SV 4", VisualDeviationEngineTest.createIdeScreen(true, 4));

        AiConfig config = new AiConfig();
        config.setDebounceTicks(1);

        service = new AiProctoringService(registry, config,
                bytes -> new AiEvidence.Verdict("NORMAL", "IDE_WORK", 0.96, "IntelliJ IDEA", "Sinh viên đang viết code bình thường."),
                tempEvidenceDir.toFile());

        service.runSingleScanCycle();

        assertTrue(AiEvidence.loadRecent(tempEvidenceDir.toFile(), 10).isEmpty(), "Không được lưu bằng chứng khi AI trả NORMAL");
        assertFalse(s1.isAiAlertActive(), "Không được bật cảnh báo AI khi AI trả NORMAL");
        assertFalse(s1.isWarning());
    }

    @Test
    @DisplayName("Cấu hình Base URL linh hoạt, tự bỏ tiền tố Bearer và giải mã JSON bọc markdown")
    public void testFlexibleEndpointAndConfigHelpers() {
        assertEquals("https://zro.moonmath.ai/v1/chat/completions",
                CloudVisionClient.resolveEndpointUrl("https://zro.moonmath.ai/v1", "deepseek-v4.1-flash"));
        assertEquals("https://zro.moonmath.ai/v1/chat/completions",
                CloudVisionClient.resolveEndpointUrl("https://zro.moonmath.ai/v1/", "mistral-large-4"));
        assertEquals("https://zro.moonmath.ai/v1/responses",
                CloudVisionClient.resolveEndpointUrl("https://zro.moonmath.ai/v1/responses", "mistral-large-4"));
        assertEquals("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-lite:generateContent",
                CloudVisionClient.resolveEndpointUrl("https://generativelanguage.googleapis.com/v1beta", "gemini-2.5-flash-lite"));

        AiConfig cfg = new AiConfig();
        cfg.setApiKey("Bearer sk-test-12345");
        assertEquals("sk-test-12345", cfg.resolveApiKey());

        AiEvidence.Verdict verdict = CloudVisionClient.parseVerdictJson("""
                ```json
                {
                  "verdict": "violation",
                  "category": "ai_chat",
                  "confidence": 0.91,
                  "detectedApp": "Mistral / ChatGPT",
                  "reasonVi": "Mở trình duyệt hỏi đáp AI."
                }
                ```
                """);
        assertEquals("VIOLATION", verdict.verdict());
        assertEquals("AI_CHAT", verdict.category());
        assertEquals(0.91, verdict.confidence(), 0.001);
        assertEquals("Mistral / ChatGPT", verdict.detectedApp());
    }

    private static ClientSession registerMockOnlineSession(ClientRegistry registry, String mssv, String name, BufferedImage img) {
        ClientSession session = new ClientSession("127.0.0.1_" + mssv, mssv, name, "127.0.0.1", (SocketConnection) null);
        updateSessionFrame(session, img);
        registry.register(session);
        return session;
    }

    private static void updateSessionFrame(ClientSession session, BufferedImage img) {
        byte[] jpg = toJpegBytes(img);
        FrameFingerprint fp = FrameFingerprint.fromBufferedImage(img);
        session.updateRamSnapshot(jpg, fp);
    }

    private static byte[] toJpegBytes(BufferedImage img) {
        String base64 = ImageUtil.toBase64Jpeg(img, 0.70f);
        return Base64.getDecoder().decode(base64);
    }

    private static BufferedImage createHdTestImage(int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(220, 40, 60));
        g.fillRect(0, 0, w, h);
        g.setColor(Color.YELLOW);
        g.fillOval(200, 100, 400, 400);
        g.dispose();
        return img;
    }

    private static int findFreePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}
