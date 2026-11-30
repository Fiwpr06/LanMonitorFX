package com.fiwpr06.lanmonitorfx.ai;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;

/**
 * Client gọi Cloud Vision API (hỗ trợ Google Gemini và DeepSeek) bằng HttpClient sẵn có của JDK 21.
 */
public final class CloudVisionClient {

    @FunctionalInterface
    public interface VisionAnalyzer {
        AiEvidence.Verdict analyze(byte[] jpegBytes) throws Exception;
    }

    private static final Gson GSON = new Gson();
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(20);

    private static final String SYSTEM_PROMPT = """
            Bạn là hệ thống giám sát phòng máy thực hành / phòng thi lập trình.
            Hãy phân tích ảnh chụp màn hình máy tính sinh viên và phân loại chính xác hành vi đang diễn ra:
            - NORMAL: Đang làm bài trong IDE/Code editor (IntelliJ, VS Code, Eclipse, NetBeans), Terminal, trình biên dịch, đọc tài liệu PDF/Word hoặc làm bài trên cổng thi (kể cả giao diện Dark Mode hay Light Mode).
            - VIOLATION: Đang chơi game, xem video/YouTube giải trí, lướt mạng xã hội/chat (Facebook, Messenger, Zalo, Discord, TikTok), hoặc mở công cụ AI giải bài hộ (ChatGPT, Claude, DeepSeek web, Gemini web, Copilot web).
            - SUSPICIOUS: Đang mở trang web ngoài nội dung học tập hoặc cửa sổ mơ hồ nghi vấn làm việc riêng.
            Chỉ trả về duy nhất một đối tượng JSON hợp lệ theo đúng schema sau (không giải thích thêm ngoài JSON):
            {
              "verdict": "NORMAL | SUSPICIOUS | VIOLATION",
              "category": "IDE_WORK | GAME | VIDEO | SOCIAL_MEDIA | AI_CHAT | OTHER",
              "confidence": 0.0,
              "detectedApp": "Tên ứng dụng hoặc trang web chính",
              "reasonVi": "Mô tả ngắn gọn 1 câu bằng tiếng Việt về nội dung trên màn hình"
            }
            """;

    private final AiConfig config;
    private final HttpClient httpClient;

    public CloudVisionClient(AiConfig config) {
        this.config = config;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .build();
    }

    public VisionAnalyzer asAnalyzer() {
        return this::analyze;
    }

    public AiEvidence.Verdict analyze(byte[] jpegBytes) throws Exception {
        if (jpegBytes == null || jpegBytes.length == 0) {
            throw new IllegalArgumentException("Không có dữ liệu ảnh để gửi AI.");
        }
        String apiKey = config.resolveApiKey();
        if (apiKey.isBlank()) {
            throw new IllegalStateException("Chưa cấu hình API Key cho " + config.getProvider().getDisplayName() + ".");
        }

        String model = config.getActiveModel();
        if (config.getProvider() == AiConfig.Provider.DEEPSEEK) {
            return callDeepSeek(jpegBytes, apiKey, model);
        }
        return callGemini(jpegBytes, apiKey, model);
    }

    private AiEvidence.Verdict callGemini(byte[] jpegBytes, String apiKey, String model) throws Exception {
        String base64 = Base64.getEncoder().encodeToString(jpegBytes);
        String url = "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent";

        JsonObject textPart = new JsonObject();
        textPart.addProperty("text", SYSTEM_PROMPT);

        JsonObject inlineData = new JsonObject();
        inlineData.addProperty("mime_type", "image/jpeg");
        inlineData.addProperty("data", base64);

        JsonObject imagePart = new JsonObject();
        imagePart.add("inline_data", inlineData);

        JsonArray parts = new JsonArray();
        parts.add(textPart);
        parts.add(imagePart);

        JsonObject contentObj = new JsonObject();
        contentObj.add("parts", parts);

        JsonArray contents = new JsonArray();
        contents.add(contentObj);

        JsonObject genConfig = new JsonObject();
        genConfig.addProperty("responseMimeType", "application/json");
        genConfig.addProperty("temperature", 0.1);

        JsonObject payload = new JsonObject();
        payload.add("contents", contents);
        payload.add("generationConfig", genConfig);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(payload)))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("Gemini API lỗi HTTP " + response.statusCode() + ": " + truncate(response.body(), 200));
        }

        JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
        String rawText = root.getAsJsonArray("candidates")
                .get(0).getAsJsonObject()
                .getAsJsonObject("content")
                .getAsJsonArray("parts")
                .get(0).getAsJsonObject()
                .get("text").getAsString();

        return parseVerdictJson(rawText);
    }

    private AiEvidence.Verdict callDeepSeek(byte[] jpegBytes, String apiKey, String model) throws Exception {
        String base64 = Base64.getEncoder().encodeToString(jpegBytes);
        String url = "https://api.deepseek.com/v1/chat/completions";

        JsonObject textBlock = new JsonObject();
        textBlock.addProperty("type", "text");
        textBlock.addProperty("text", SYSTEM_PROMPT);

        JsonObject imageUrlObj = new JsonObject();
        imageUrlObj.addProperty("url", "data:image/jpeg;base64," + base64);

        JsonObject imageBlock = new JsonObject();
        imageBlock.addProperty("type", "image_url");
        imageBlock.add("image_url", imageUrlObj);

        JsonArray contentBlocks = new JsonArray();
        contentBlocks.add(textBlock);
        contentBlocks.add(imageBlock);

        JsonObject message = new JsonObject();
        message.addProperty("role", "user");
        message.add("content", contentBlocks);

        JsonArray messages = new JsonArray();
        messages.add(message);

        JsonObject responseFormat = new JsonObject();
        responseFormat.addProperty("type", "json_object");

        JsonObject payload = new JsonObject();
        payload.addProperty("model", model);
        payload.addProperty("temperature", 0.1);
        payload.add("response_format", responseFormat);
        payload.add("messages", messages);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(payload)))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("DeepSeek API lỗi HTTP " + response.statusCode() + ": " + truncate(response.body(), 200));
        }

        JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
        String rawText = root.getAsJsonArray("choices")
                .get(0).getAsJsonObject()
                .getAsJsonObject("message")
                .get("content").getAsString();

        return parseVerdictJson(rawText);
    }

    static AiEvidence.Verdict parseVerdictJson(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return new AiEvidence.Verdict("NORMAL", "OTHER", 0.0, "Không rõ", "Không có phản hồi từ AI.");
        }
        String cleaned = rawText.trim();
        if (cleaned.startsWith("```")) {
            cleaned = cleaned.replaceFirst("^```[a-zA-Z]*\\s*", "").replaceFirst("\\s*```$", "").trim();
        }
        AiEvidence.Verdict parsed = GSON.fromJson(cleaned, AiEvidence.Verdict.class);
        if (parsed == null) {
            return new AiEvidence.Verdict("NORMAL", "OTHER", 0.0, "Không rõ", "Không giải mã được JSON từ AI.");
        }
        String v = parsed.verdict() != null ? parsed.verdict().trim().toUpperCase() : "NORMAL";
        String c = parsed.category() != null ? parsed.category().trim().toUpperCase() : "OTHER";
        double conf = Math.max(0.0, Math.min(1.0, parsed.confidence()));
        String app = parsed.detectedApp() != null ? parsed.detectedApp().trim() : "Không rõ";
        String reason = parsed.reasonVi() != null ? parsed.reasonVi().trim() : "";
        return new AiEvidence.Verdict(v, c, conf, app, reason);
    }

    private static String truncate(String text, int maxLen) {
        if (text == null) return "";
        return text.length() <= maxLen ? text : text.substring(0, maxLen) + "...";
    }
}
