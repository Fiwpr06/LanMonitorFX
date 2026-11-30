package com.fiwpr06.lanmonitorfx.ai;

import com.fiwpr06.lanmonitorfx.event.AiAlertEvent;
import com.fiwpr06.lanmonitorfx.event.EventBus;
import com.fiwpr06.lanmonitorfx.model.ClientSession;
import com.fiwpr06.lanmonitorfx.network.Protocol;
import com.fiwpr06.lanmonitorfx.server.ClientRegistry;
import com.fiwpr06.lanmonitorfx.util.FileLogger;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Bộ điều phối giám sát AI 2 tầng:
 * - Tầng 1: Quét trực tiếp FrameFingerprint trong RAM từ ClientRegistry (0 chi phí API).
 * - Tầng 2: Chỉ khi máy lệch liên tiếp (Debounce) & qua Cooldown mới xin ảnh HD và gọi Cloud Vision API.
 * Cam kết chỉ cảnh báo + lưu bằng chứng cho giáo viên quyết định, tuyệt đối không tự khóa/tắt máy.
 */
public final class AiProctoringService {

    private static final long HD_CAPTURE_TIMEOUT_MS = 2500L;

    private static final class ClientTrackState {
        int consecutiveFlags = 0;
        long lastApiCallEpochMs = 0L;
        FrameFingerprint lastAnalyzedFingerprint = null;
        final AtomicBoolean inFlight = new AtomicBoolean(false);
    }

    private final ClientRegistry registry;
    private final AiConfig config;
    private final CloudVisionClient.VisionAnalyzer analyzer;
    private final File evidenceBaseDir;
    private final DeviationDetector detector = new DeviationDetector();
    private final Map<String, ClientTrackState> trackStates = new ConcurrentHashMap<>();
    private final List<Future<?>> pendingTasks = new CopyOnWriteArrayList<>();

    private volatile boolean running = false;
    private volatile FrameFingerprint goldenReference = null;
    private volatile String goldenReferenceLabel = "";
    private volatile Consumer<String> statusListener;

    private ScheduledExecutorService scannerScheduler;
    private ExecutorService apiWorkerPool;

    public AiProctoringService(ClientRegistry registry, AiConfig config) {
        this(registry, config, new CloudVisionClient(config).asAnalyzer(), AiEvidence.defaultBaseDir());
    }

    public AiProctoringService(
            ClientRegistry registry,
            AiConfig config,
            CloudVisionClient.VisionAnalyzer analyzer,
            File evidenceBaseDir
    ) {
        this.registry = registry;
        this.config = config;
        this.analyzer = analyzer;
        this.evidenceBaseDir = evidenceBaseDir;
    }

    public synchronized void start() {
        if (running) {
            return;
        }
        running = true;
        apiWorkerPool = Executors.newFixedThreadPool(2, r -> {
            Thread t = new Thread(r, "AI-Vision-Worker");
            t.setDaemon(true);
            return t;
        });
        scannerScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "AI-Proctor-Scanner");
            t.setDaemon(true);
            return t;
        });
        int period = Math.max(2, config.getScanIntervalSec());
        scannerScheduler.scheduleAtFixedRate(this::safeScanCycle, period, period, TimeUnit.SECONDS);
        FileLogger.log("[AI-CẢNH BÁO] Đã bật giám sát AI (" + config.getProvider().getDisplayName()
                + " - " + config.getActiveModel() + ", chu kỳ " + period + "s).");
    }

    public synchronized void stop() {
        if (!running) {
            return;
        }
        running = false;
        if (scannerScheduler != null) {
            scannerScheduler.shutdownNow();
            scannerScheduler = null;
        }
        if (apiWorkerPool != null) {
            apiWorkerPool.shutdownNow();
            apiWorkerPool = null;
        }
        trackStates.clear();
        pendingTasks.clear();
        FileLogger.log("[AI-CẢNH BÁO] Đã tắt giám sát AI.");
    }

    public boolean isRunning() {
        return running;
    }

    public void setStatusListener(Consumer<String> listener) {
        this.statusListener = listener;
    }

    public boolean pinGoldenReference(ClientSession session) {
        if (session == null || session.getLatestFingerprint() == null) {
            return false;
        }
        this.goldenReference = session.getLatestFingerprint();
        this.goldenReferenceLabel = session.getHoTen() + " [" + session.getMssv() + "]";
        notifyStatus("Mẫu chuẩn: " + goldenReferenceLabel);
        return true;
    }

    public void setGoldenReference(FrameFingerprint fingerprint, String label) {
        this.goldenReference = fingerprint;
        this.goldenReferenceLabel = label != null ? label : "Mẫu chuẩn";
        notifyStatus("Mẫu chuẩn: " + this.goldenReferenceLabel);
    }

    public void clearGoldenReference() {
        this.goldenReference = null;
        this.goldenReferenceLabel = "";
        notifyStatus("Chế độ: So khớp nhóm đồng đẳng (>= 4 máy)");
    }

    public String getGoldenReferenceLabel() {
        return goldenReferenceLabel;
    }

    public boolean hasGoldenReference() {
        return goldenReference != null;
    }

    private void safeScanCycle() {
        if (!running) {
            return;
        }
        try {
            runSingleScanCycle();
        } catch (Exception e) {
            System.err.println("[AI-Proctor] Lỗi trong chu kỳ quét RAM: " + e.getMessage());
        }
    }

    public void runSingleScanCycle() {
        if (registry == null) {
            return;
        }
        List<ClientSession> onlineSessions = registry.getOnlineSessionsSnapshot();
        List<DeviationDetector.SnapshotInput> inputs = new ArrayList<>();
        Map<String, ClientSession> sessionMap = new HashMap<>();
        Map<String, FrameFingerprint> fpMap = new HashMap<>();

        for (ClientSession session : onlineSessions) {
            FrameFingerprint fp = session.getLatestFingerprint();
            if (fp != null) {
                inputs.add(new DeviationDetector.SnapshotInput(session.getClientId(), fp));
                sessionMap.put(session.getClientId(), session);
                fpMap.put(session.getClientId(), fp);
            }
        }

        DeviationDetector.Report report = detector.evaluate(inputs, goldenReference, config);
        switch (report.mode()) {
            case GOLDEN_REFERENCE -> notifyStatus("Mẫu chuẩn: " + goldenReferenceLabel + " (" + inputs.size() + " máy)");
            case PEER_CONSENSUS -> notifyStatus("So khớp nhóm: " + inputs.size() + " máy (median=" + String.format("%.2f", report.classMedian()) + ")");
            case INSUFFICIENT_PEERS -> notifyStatus("Cần >= 4 máy hoặc Ghim 1 màn hình chuẩn (hiện có " + inputs.size() + ")");
        }

        if (report.mode() == DeviationDetector.Mode.INSUFFICIENT_PEERS) {
            return;
        }

        long now = System.currentTimeMillis();
        long cooldownMs = config.getCooldownSec() * 1000L;

        for (DeviationDetector.ClientScore score : report.scores()) {
            ClientSession session = sessionMap.get(score.clientId());
            FrameFingerprint currentFp = fpMap.get(score.clientId());
            if (session == null || currentFp == null) {
                continue;
            }

            ClientTrackState state = trackStates.computeIfAbsent(score.clientId(), k -> new ClientTrackState());
            if (!score.flagged()) {
                state.consecutiveFlags = 0;
                continue;
            }

            state.consecutiveFlags++;
            if (state.consecutiveFlags < config.getDebounceTicks()) {
                continue;
            }

            boolean inCooldown = state.lastApiCallEpochMs > 0 && (now - state.lastApiCallEpochMs) < cooldownMs;
            boolean changedSignificantly = state.lastAnalyzedFingerprint != null
                    && currentFp.distanceTo(state.lastAnalyzedFingerprint) >= config.getDeltaGateThreshold();
            if (inCooldown && !changedSignificantly) {
                continue;
            }

            if (state.inFlight.compareAndSet(false, true)) {
                submitVerificationTask(session, currentFp, score.deviationScore(), state);
            }
        }
    }

    private void submitVerificationTask(
            ClientSession session,
            FrameFingerprint triggerFp,
            double deviationScore,
            ClientTrackState state
    ) {
        Runnable task = () -> {
            try {
                byte[] imageBytes = acquireHdOrFallbackBytes(session);
                if (imageBytes == null || imageBytes.length == 0) {
                    return;
                }

                AiEvidence.Verdict verdict = analyzer.analyze(imageBytes);
                state.lastApiCallEpochMs = System.currentTimeMillis();
                state.lastAnalyzedFingerprint = triggerFp;
                state.consecutiveFlags = 0;

                if (verdict != null && verdict.isAlertable(config.getMinConfidence())) {
                    AiEvidence evidence = AiEvidence.save(evidenceBaseDir, session, deviationScore, verdict, imageBytes);
                    FileLogger.log("[AI-CẢNH BÁO] Sinh viên " + session.getHoTen()
                            + " (MSSV: " + session.getMssv()
                            + ", IP: " + session.getIpAddress() + ") - "
                            + verdict.category() + " (" + Math.round(verdict.confidence() * 100) + "%): "
                            + verdict.reasonVi());
                    session.setAiAlert(verdict.category(), verdict.reasonVi(), deviationScore);
                    EventBus.getInstance().publish(new AiAlertEvent(session, evidence));
                }
            } catch (Exception e) {
                state.lastApiCallEpochMs = System.currentTimeMillis();
                FileLogger.log("[AI-CẢNH BÁO] Lỗi gọi Cloud Vision API cho " + session.getHoTen() + ": " + e.getMessage());
            } finally {
                state.inFlight.set(false);
            }
        };

        ExecutorService pool = this.apiWorkerPool;
        if (pool != null && !pool.isShutdown()) {
            Future<?> f = pool.submit(task);
            pendingTasks.add(f);
        } else {
            // Cho phép chạy đồng bộ khi gọi runSingleScanCycle() trực tiếp trong unit test mà không cần start()
            task.run();
        }
    }

    private byte[] acquireHdOrFallbackBytes(ClientSession session) {
        CompletableFuture<byte[]> hdFuture = session.prepareHdFuture();
        registry.sendTo(session.getClientId(), Protocol.CMD_CAPTURE_HD);
        try {
            byte[] hdBytes = hdFuture.get(HD_CAPTURE_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            if (hdBytes != null && hdBytes.length > 0) {
                return hdBytes;
            }
        } catch (Exception ignored) {
            // Fallback sang frame RAM gần nhất nếu client chậm hoặc chưa hỗ trợ CAPTURE_HD
        }
        return session.getLatestJpegBytes();
    }

    public void awaitPendingTasks(long timeoutMs) {
        long deadline = System.currentTimeMillis() + Math.max(100L, timeoutMs);
        for (Future<?> f : pendingTasks) {
            long remaining = Math.max(1L, deadline - System.currentTimeMillis());
            try {
                f.get(remaining, TimeUnit.MILLISECONDS);
            } catch (Exception ignored) {}
        }
        pendingTasks.removeIf(Future::isDone);
    }

    private void notifyStatus(String text) {
        Consumer<String> listener = this.statusListener;
        if (listener != null) {
            listener.accept(text);
        }
    }
}
