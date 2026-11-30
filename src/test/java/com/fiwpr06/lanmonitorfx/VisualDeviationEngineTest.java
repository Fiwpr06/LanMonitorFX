package com.fiwpr06.lanmonitorfx;

import com.fiwpr06.lanmonitorfx.ai.AiConfig;
import com.fiwpr06.lanmonitorfx.ai.DeviationDetector;
import com.fiwpr06.lanmonitorfx.ai.FrameFingerprint;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Kiểm thử độ chính xác & hiệu năng Tầng 1 (RAM DeviationDetector)")
public class VisualDeviationEngineTest {

    @Test
    @DisplayName("Phát hiện chính xác 2 máy Game/Video trong lớp 40 máy (< 100ms, chịu nhiễu Dark/Light IDE)")
    public void test40ClientAccuracyAndPerformanceBenchmark() {
        List<DeviationDetector.SnapshotInput> inputs = new ArrayList<>(40);

        for (int i = 1; i <= 36; i++) {
            FrameFingerprint fp = FrameFingerprint.fromBufferedImage(createIdeScreen(true, i));
            assertNotNull(fp);
            inputs.add(new DeviationDetector.SnapshotInput("ide-dark-" + i, fp));
        }
        for (int i = 1; i <= 2; i++) {
            FrameFingerprint fp = FrameFingerprint.fromBufferedImage(createIdeScreen(false, 100 + i));
            assertNotNull(fp);
            inputs.add(new DeviationDetector.SnapshotInput("ide-light-" + i, fp));
        }
        for (int i = 1; i <= 2; i++) {
            FrameFingerprint fp = FrameFingerprint.fromBufferedImage(createGameOrVideoScreen(i));
            assertNotNull(fp);
            inputs.add(new DeviationDetector.SnapshotInput("game-video-" + i, fp));
        }

        DeviationDetector detector = new DeviationDetector();
        AiConfig config = new AiConfig();

        // Warm-up JVM JIT trước khi đo thời gian thực
        detector.evaluate(inputs, null, config);

        long startNs = System.nanoTime();
        DeviationDetector.Report report = detector.evaluate(inputs, null, config);
        long elapsedNs = System.nanoTime() - startNs;
        double elapsedMs = elapsedNs / 1_000_000.0;

        assertEquals(DeviationDetector.Mode.PEER_CONSENSUS, report.mode());
        assertEquals(40, report.scores().size());

        Map<String, DeviationDetector.ClientScore> byId = report.scores().stream()
                .collect(Collectors.toMap(DeviationDetector.ClientScore::clientId, s -> s));

        System.out.printf("[BENCHMARK 40 MÁY] Thời gian quét: %.3f ms | classMedian=%.4f | classMad=%.4f%n",
                elapsedMs, report.classMedian(), report.classMad());
        System.out.printf("[MẪU ĐIỂM] ide-dark-1=%.4f (z=%.2f), ide-light-1=%.4f (z=%.2f), game-video-1=%.4f (z=%.2f), game-video-2=%.4f (z=%.2f)%n",
                byId.get("ide-dark-1").deviationScore(), byId.get("ide-dark-1").robustZScore(),
                byId.get("ide-light-1").deviationScore(), byId.get("ide-light-1").robustZScore(),
                byId.get("game-video-1").deviationScore(), byId.get("game-video-1").robustZScore(),
                byId.get("game-video-2").deviationScore(), byId.get("game-video-2").robustZScore());

        assertTrue(elapsedMs < 100.0, "Thời gian quét 40 máy phải < 100ms, thực tế: " + elapsedMs + "ms");

        // Recall 100%: cả 2 máy Game/Video phải bị gắn cờ
        assertTrue(byId.get("game-video-1").flagged(), "game-video-1 phải bị phát hiện");
        assertTrue(byId.get("game-video-2").flagged(), "game-video-2 phải bị phát hiện");

        // False Positive 0%: toàn bộ 38 máy IDE (Dark và Light) không bị báo nhầm
        for (int i = 1; i <= 36; i++) {
            assertFalse(byId.get("ide-dark-" + i).flagged(), "Không được báo nhầm ide-dark-" + i);
        }
        for (int i = 1; i <= 2; i++) {
            assertFalse(byId.get("ide-light-" + i).flagged(), "Không được báo nhầm ide-light-" + i);
        }
    }

    @Test
    @DisplayName("Chế độ ít máy (N=2) với Golden Reference phát hiện đúng 1 máy làm việc riêng")
    public void testTwoClientsWithGoldenReference() {
        FrameFingerprint ideRef = FrameFingerprint.fromBufferedImage(createIdeScreen(true, 1));
        FrameFingerprint ideStudent = FrameFingerprint.fromBufferedImage(createIdeScreen(true, 2));
        FrameFingerprint gameStudent = FrameFingerprint.fromBufferedImage(createGameOrVideoScreen(1));

        List<DeviationDetector.SnapshotInput> inputs = List.of(
                new DeviationDetector.SnapshotInput("sv-1", ideStudent),
                new DeviationDetector.SnapshotInput("sv-2", gameStudent)
        );

        DeviationDetector.Report report = new DeviationDetector().evaluate(inputs, ideRef, new AiConfig());
        assertEquals(DeviationDetector.Mode.GOLDEN_REFERENCE, report.mode());

        Map<String, DeviationDetector.ClientScore> byId = report.scores().stream()
                .collect(Collectors.toMap(DeviationDetector.ClientScore::clientId, s -> s));

        assertFalse(byId.get("sv-1").flagged(), "Máy mở IDE giống mẫu chuẩn không được báo lệch");
        assertTrue(byId.get("sv-2").flagged(), "Máy mở Game/Video so với mẫu chuẩn phải bị báo lệch");
    }

    @Test
    @DisplayName("Chế độ ít máy (N=2) chưa ghim mẫu chuẩn trả INSUFFICIENT_PEERS để tránh báo oan")
    public void testInsufficientPeersWithoutGoldenReference() {
        List<DeviationDetector.SnapshotInput> inputs = List.of(
                new DeviationDetector.SnapshotInput("sv-1", FrameFingerprint.fromBufferedImage(createIdeScreen(true, 1))),
                new DeviationDetector.SnapshotInput("sv-2", FrameFingerprint.fromBufferedImage(createGameOrVideoScreen(1)))
        );

        DeviationDetector.Report report = new DeviationDetector().evaluate(inputs, null, new AiConfig());
        assertEquals(DeviationDetector.Mode.INSUFFICIENT_PEERS, report.mode());
        assertTrue(report.scores().stream().noneMatch(DeviationDetector.ClientScore::flagged));
    }

    static BufferedImage createIdeScreen(boolean darkMode, int seed) {
        BufferedImage img = new BufferedImage(480, 270, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();

        Color bg = darkMode ? new Color(30, 34, 42) : new Color(246, 248, 250);
        Color panel = darkMode ? new Color(38, 43, 54) : new Color(230, 234, 240);
        Color border = darkMode ? new Color(65, 73, 90) : new Color(185, 194, 206);
        Color codeText = darkMode ? new Color(180, 190, 205) : new Color(55, 65, 81);
        Color mutedText = darkMode ? new Color(115, 125, 145) : new Color(100, 112, 128);

        g.setColor(bg);
        g.fillRect(0, 0, 480, 270);

        // Top toolbar
        g.setColor(panel);
        g.fillRect(0, 0, 480, 24);
        // Left project tree
        g.fillRect(0, 24, 96, 246);
        // Bottom terminal
        g.fillRect(96, 210, 384, 60);

        g.setColor(border);
        g.drawLine(0, 24, 480, 24);
        g.drawLine(96, 24, 96, 270);
        g.drawLine(96, 210, 480, 210);

        // File tree lines
        g.setColor(mutedText);
        for (int y = 36; y < 195; y += 14) {
            int w = 42 + ((seed * 7 + y) % 36);
            g.fillRect(12, y, w, 6);
        }

        // Code lines in editor
        g.setColor(codeText);
        for (int row = 0; row < 12; row++) {
            int y = 38 + row * 13;
            int indent = ((row + seed) % 3) * 14;
            int len = 90 + ((seed * 13 + row * 29) % 180);
            g.fillRect(114 + indent, y, len, 6);
        }

        // Terminal output lines
        g.setColor(mutedText);
        g.fillRect(110, 224, 180, 5);
        g.fillRect(110, 236, 130 + (seed % 40), 5);
        g.dispose();
        return img;
    }

    static BufferedImage createGameOrVideoScreen(int seed) {
        BufferedImage img = new BufferedImage(480, 270, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();

        // Vibrant colorful background + scene blocks
        g.setColor(seed % 2 == 0 ? new Color(25, 110, 210) : new Color(185, 35, 70));
        g.fillRect(0, 0, 480, 270);

        g.setColor(new Color(245, 190, 20));
        g.fillOval(120, 35, 220, 150);

        g.setColor(new Color(30, 205, 95));
        g.fillRect(20, 165, 440, 85);

        g.setColor(new Color(235, 40, 180));
        g.fillPolygon(new int[]{40, 240, 420}, new int[]{240, 40, 240}, 3);

        g.setColor(new Color(255, 110, 15));
        g.fillRect(320, 20, 140, 90);
        g.dispose();
        return img;
    }
}
