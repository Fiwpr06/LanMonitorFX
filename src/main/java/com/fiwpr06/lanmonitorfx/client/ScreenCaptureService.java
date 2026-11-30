package com.fiwpr06.lanmonitorfx.client;

import com.fiwpr06.lanmonitorfx.util.ImageUtil;

import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.image.BufferedImage;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Dịch vụ chụp ảnh màn hình máy sinh viên định kỳ và gửi về Server.
 * Hỗ trợ 2 chế độ truyền thích ứng theo nhu cầu (Adaptive On-Demand Streaming):
 * - LOW (Mặc định): Thumbnail 480x270, 2s/ảnh, nén 0.60f (tiết kiệm băng thông phòng máy).
 * - HD (Khi Giáo viên Phóng to): 1280x720, 1s/khung hình, nén 0.78f (sắc nét, rõ từng dòng code).
 */
public class ScreenCaptureService {

    private static final int LOW_WIDTH = 480;
    private static final int LOW_HEIGHT = 270;
    private static final int LOW_PERIOD_SECONDS = 2;
    private static final float LOW_JPEG_QUALITY = 0.60f;

    private static final int HD_WIDTH = 1280;
    private static final int HD_HEIGHT = 720;
    private static final int HD_PERIOD_SECONDS = 1;
    private static final float HD_JPEG_QUALITY = 0.78f;

    private final TcpClient tcpClient;
    private ScheduledExecutorService scheduler;
    private Robot robot;
    private Rectangle screenRect;
    private final AtomicLong frameCount = new AtomicLong(0);
    private volatile boolean hdMode = false;

    public ScreenCaptureService(TcpClient tcpClient) {
        this.tcpClient = tcpClient;
        try {
            this.robot = new Robot();
            Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
            this.screenRect = new Rectangle(screenSize);
        } catch (Exception e) {
            System.err.println("Không thể khởi tạo Robot chụp màn hình: " + e.getMessage());
        }
    }

    // Bắt đầu chu kỳ chụp màn hình định kỳ theo chế độ hiện tại.
    public synchronized void start() {
        if (scheduler != null && !scheduler.isShutdown()) return;

        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "ScreenCapture-Thread");
            t.setDaemon(true);
            return t;
        });

        int period = hdMode ? HD_PERIOD_SECONDS : LOW_PERIOD_SECONDS;
        scheduler.scheduleAtFixedRate(this::captureAndSend, 0, period, TimeUnit.SECONDS);
    }

    /**
     * Chuyển đổi linh hoạt giữa chế độ Tiết kiệm và HD theo lệnh điều khiển từ Giáo viên.
     */
    public synchronized void setHdMode(boolean enableHd) {
        if (this.hdMode == enableHd) return;
        this.hdMode = enableHd;

        // Nếu scheduler đang hoạt động, tái khởi động để áp dụng chu kỳ FPS mới tức thì
        if (scheduler != null && !scheduler.isShutdown()) {
            scheduler.shutdownNow();
            scheduler = null;
            start();
        }
    }

    public boolean isHdMode() {
        return hdMode;
    }

    private void captureAndSend() {
        if (robot == null || screenRect == null || !tcpClient.isConnected()) {
            return;
        }

        try {
            int maxW = hdMode ? HD_WIDTH : LOW_WIDTH;
            int maxH = hdMode ? HD_HEIGHT : LOW_HEIGHT;
            float quality = hdMode ? HD_JPEG_QUALITY : LOW_JPEG_QUALITY;

            String base64 = captureScaledBase64(maxW, maxH, quality);
            if (base64 != null && !base64.isBlank()) {
                tcpClient.sendScreenData(base64);
                frameCount.incrementAndGet();
            }
        } catch (Exception e) {
            System.err.println("Lỗi trong chu kỳ chụp và gửi ảnh: " + e.getMessage());
        }
    }

    /**
     * Chụp đúng 1 ảnh HD (1280x720) bất đồng bộ để phục vụ xác minh AI và lưu bằng chứng,
     * không làm thay đổi trạng thái hdMode của luồng phóng to.
     */
    public void captureAndSendHdOnce() {
        if (robot == null || screenRect == null || !tcpClient.isConnected()) {
            return;
        }

        Thread hdThread = new Thread(() -> {
            try {
                String base64 = captureScaledBase64(HD_WIDTH, HD_HEIGHT, 0.80f);
                if (base64 != null && !base64.isBlank()) {
                    tcpClient.sendHdSnapshot(base64);
                }
            } catch (Exception e) {
                System.err.println("Lỗi chụp ảnh HD tức thời: " + e.getMessage());
            }
        }, "ScreenCapture-HD-Once");
        hdThread.setDaemon(true);
        hdThread.start();
    }

    private String captureScaledBase64(int maxW, int maxH, float quality) {
        BufferedImage fullScreen = robot.createScreenCapture(screenRect);
        int origW = fullScreen.getWidth();
        int origH = fullScreen.getHeight();
        double scale = Math.min((double) maxW / origW, (double) maxH / origH);
        int targetW = (int) Math.round(origW * Math.min(1.0, scale));
        int targetH = (int) Math.round(origH * Math.min(1.0, scale));

        BufferedImage scaled = ImageUtil.resize(fullScreen, targetW, targetH);
        return ImageUtil.toBase64Jpeg(scaled, quality);
    }

    public long getFrameCount() {
        return frameCount.get();
    }

    // Dừng chu kỳ chụp màn hình và giải phóng luồng lập lịch.
    public synchronized void stop() {
        if (scheduler != null) {
            scheduler.shutdownNow();
            scheduler = null;
        }
    }
}
