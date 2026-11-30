package com.fiwpr06.lanmonitorfx.ai;

import com.fiwpr06.lanmonitorfx.model.ClientSession;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Hồ sơ bằng chứng vi phạm do AI xác minh (gồm file ảnh HD .png và metadata .json cùng tên).
 */
public final class AiEvidence {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final DateTimeFormatter DATE_DIR_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME_FILE_FMT = DateTimeFormatter.ofPattern("HHmmss_SSS");
    private static final DateTimeFormatter DISPLAY_TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public record Verdict(
            String verdict,
            String category,
            double confidence,
            String detectedApp,
            String reasonVi
    ) {
        public boolean isAlertable(double minConfidence) {
            if (verdict == null) {
                return false;
            }
            boolean flaggedVerdict = "VIOLATION".equalsIgnoreCase(verdict.trim())
                    || "SUSPICIOUS".equalsIgnoreCase(verdict.trim());
            return flaggedVerdict && confidence >= minConfidence;
        }
    }

    private String id;
    private String timestamp;
    private String clientId;
    private String mssv;
    private String hoTen;
    private String ipAddress;
    private double deviationScore;
    private String verdict;
    private String category;
    private double confidence;
    private String detectedApp;
    private String reasonVi;
    private String imagePath;
    private String jsonPath;
    private boolean reviewed;

    public AiEvidence() {}

    public static AiEvidence save(
            File baseDir,
            ClientSession session,
            double deviationScore,
            Verdict verdict,
            byte[] hdJpegBytes
    ) throws IOException {
        if (baseDir == null || session == null || verdict == null) {
            throw new IllegalArgumentException("Thiếu thông tin để lưu bằng chứng AI.");
        }

        LocalDateTime now = LocalDateTime.now();
        File dayDir = new File(baseDir, now.format(DATE_DIR_FMT));
        if (!dayDir.exists() && !dayDir.mkdirs()) {
            throw new IOException("Không thể tạo thư mục bằng chứng: " + dayDir.getAbsolutePath());
        }

        String safeMssv = sanitizeFileToken(session.getMssv(), "SV");
        String safeCat = sanitizeFileToken(verdict.category(), "ALERT");
        String stem = safeMssv + "_" + now.format(TIME_FILE_FMT) + "_" + safeCat;

        File pngFile = new File(dayDir, stem + ".png");
        File jsonFile = new File(dayDir, stem + ".json");

        writePngOrRaw(hdJpegBytes, pngFile);

        AiEvidence ev = new AiEvidence();
        ev.id = stem;
        ev.timestamp = now.format(DISPLAY_TS_FMT);
        ev.clientId = session.getClientId();
        ev.mssv = session.getMssv();
        ev.hoTen = session.getHoTen();
        ev.ipAddress = session.getIpAddress();
        ev.deviationScore = Math.round(deviationScore * 1000.0) / 1000.0;
        ev.verdict = verdict.verdict() != null ? verdict.verdict().toUpperCase() : "SUSPICIOUS";
        ev.category = safeCat;
        ev.confidence = Math.max(0.0, Math.min(1.0, verdict.confidence()));
        ev.detectedApp = verdict.detectedApp() != null ? verdict.detectedApp() : "Không rõ";
        ev.reasonVi = verdict.reasonVi() != null ? verdict.reasonVi() : "";
        ev.imagePath = pngFile.getAbsolutePath();
        ev.jsonPath = jsonFile.getAbsolutePath();
        ev.reviewed = false;

        Files.writeString(jsonFile.toPath(), GSON.toJson(ev), StandardCharsets.UTF_8);
        return ev;
    }

    public static List<AiEvidence> loadRecent(File baseDir, int maxItems) {
        List<AiEvidence> result = new ArrayList<>();
        if (baseDir == null || !baseDir.exists()) {
            return result;
        }

        List<Path> jsonPaths = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(baseDir.toPath(), 3)) {
            walk.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".json"))
                .forEach(jsonPaths::add);
        } catch (IOException ignored) {
            return result;
        }

        jsonPaths.sort(Comparator.comparing((Path p) -> p.toFile().lastModified()).reversed());
        int limit = maxItems > 0 ? maxItems : 100;
        for (Path p : jsonPaths) {
            if (result.size() >= limit) {
                break;
            }
            try {
                String content = Files.readString(p, StandardCharsets.UTF_8);
                AiEvidence ev = GSON.fromJson(content, AiEvidence.class);
                if (ev != null) {
                    if (ev.jsonPath == null || ev.jsonPath.isBlank()) {
                        ev.jsonPath = p.toAbsolutePath().toString();
                    }
                    result.add(ev);
                }
            } catch (Exception ignored) {
                // Bỏ qua file JSON hỏng để không ảnh hưởng giao diện
            }
        }
        return result;
    }

    public static void markReviewed(AiEvidence evidence) {
        if (evidence == null) {
            return;
        }
        evidence.setReviewed(true);
        if (evidence.jsonPath != null && !evidence.jsonPath.isBlank()) {
            try {
                Files.writeString(Path.of(evidence.jsonPath), GSON.toJson(evidence), StandardCharsets.UTF_8);
            } catch (IOException ignored) {}
        }
    }

    public static File defaultBaseDir() {
        return new File("captures" + File.separator + "evidence" + File.separator + "ai");
    }

    public static File todayDir(File baseDir) {
        return new File(baseDir, LocalDate.now().format(DATE_DIR_FMT));
    }

    private static void writePngOrRaw(byte[] bytes, File targetFile) throws IOException {
        if (bytes == null || bytes.length == 0) {
            throw new IOException("Dữ liệu ảnh bằng chứng trống.");
        }
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
            if (img != null && ImageIO.write(img, "png", targetFile)) {
                return;
            }
        } catch (IOException ignored) {}
        Files.write(targetFile.toPath(), bytes);
    }

    private static String sanitizeFileToken(String raw, String fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String cleaned = raw.trim().replaceAll("[^a-zA-Z0-9_-]", "_");
        return cleaned.isBlank() ? fallback : cleaned;
    }

    public String getId() { return id; }
    public String getTimestamp() { return timestamp; }
    public String getClientId() { return clientId; }
    public String getMssv() { return mssv; }
    public String getHoTen() { return hoTen; }
    public String getIpAddress() { return ipAddress; }
    public double getDeviationScore() { return deviationScore; }
    public String getVerdict() { return verdict; }
    public String getCategory() { return category; }
    public double getConfidence() { return confidence; }
    public String getDetectedApp() { return detectedApp; }
    public String getReasonVi() { return reasonVi; }
    public String getImagePath() { return imagePath; }
    public String getJsonPath() { return jsonPath; }
    public boolean isReviewed() { return reviewed; }
    public void setReviewed(boolean reviewed) { this.reviewed = reviewed; }

    public String getStudentDisplay() {
        return (hoTen != null ? hoTen : "") + " [" + (mssv != null ? mssv : "") + "]";
    }

    public String getConfidencePercent() {
        return Math.round(confidence * 100) + "%";
    }

    public String getDeviationDisplay() {
        return String.format("%.2f", deviationScore);
    }
}
