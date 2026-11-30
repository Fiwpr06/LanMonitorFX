package com.fiwpr06.lanmonitorfx.ai;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.Locale;

/**
 * Client gọi Cloud Vision API qua Base URL, tên Model và Bearer API Key do người dùng tự cấu hình.
 * Hỗ trợ chuẩn OpenAI Chat Completions (/v1 -> /v1/chat/completions), Responses (/responses) và Google Gemini native.
 */
public final class CloudVisionClient {

    @FunctionalInterface
    public interface VisionAnalyzer {
        AiEvidence.Verdict analyze(byte[] jpegBytes) throws Exception;
    }

    private static final Gson GSON = new Gson();
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(25);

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
            throw new IllegalStateException("Chưa cấu hình API Key.");
        }

        String model = config.getActiveModel();
        String endpoint = resolveEndpointUrl(config.getBaseUrl(), model);

        if (config.isNativeGeminiEndpoint()) {
            return callGemini(jpegBytes, apiKey, endpoint);
        }
        if (endpoint.toLowerCase(Locale.ROOT).endsWith("/responses")) {
            return callOpenAiResponses(jpegBytes, apiKey, model, endpoint);
        }
        return callOpenAiChatCompletions(jpegBytes, apiKey, model, endpoint);
    }

    public static String resolveEndpointUrl(String baseUrl, String model) {
        String trimmed = (baseUrl == null || baseUrl.isBlank())
                ? AiConfig.DEFAULT_BASE_URL
                : baseUrl.trim().replaceAll("/+$", "");
        String cleanModel = (model == null || model.isBlank()) ? AiConfig.DEFAULT_MODEL : model.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);

        if (lower.contains("generativelanguage.googleapis.com") && !lower.contains("/openai")) {
            if (lower.contains(":generatecontent")) {
                return trimmed;
            }
            return trimmed + "/models/" + cleanModel + ":generateContent";
        }
        if (lower.endsWith("/chat/completions") || lower.endsWith("/responses")) {
            return trimmed;
        }
        return trimmed + "/chat/completions";
    }

    private AiEvidence.Verdict callOpenAiChatCompletions(byte[] jpegBytes, String apiKey, String model, String endpoint) throws Exception {
        String base64 = Base64.getEncoder().encodeToString(jpegBytes);
        HttpResponse<String> response = sendChatCompletionsRequest(base64, apiKey, model, endpoint, true);

        // Một số model/proxy không hỗ trợ response_format: json_object -> tự thử lại không kèm field này
        if (response.statusCode() == 400) {
            response = sendChatCompletionsRequest(base64, apiKey, model, endpoint, false);
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("AI API lỗi HTTP " + response.statusCode() + ": " + truncate(response.body(), 240));
        }

        JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
        String rawText = root.getAsJsonArray("choices")
                .get(0).getAsJsonObject()
                .getAsJsonObject("message")
                .get("content").getAsString();

        return parseVerdictJson(rawText);
    }

    private HttpResponse<String> sendChatCompletionsRequest(
            String base64,
            String apiKey,
            String model,
            String endpoint,
            boolean includeResponseFormat
    ) throws Exception {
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

        JsonObject payload = new JsonObject();
        payload.addProperty("model", model);
        payload.addProperty("temperature", 0.1);
        if (includeResponseFormat) {
            JsonObject responseFormat = new JsonObject();
            responseFormat.addProperty("type", "json_object");
            payload.add("response_format", responseFormat);
        }
        payload.add("messages", messages);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(payload)))
                .build();

        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private AiEvidence.Verdict callOpenAiResponses(byte[] jpegBytes, String apiKey, String model, String endpoint) throws Exception {
        String base64 = Base64.getEncoder().encodeToString(jpegBytes);

        JsonObject textPart = new JsonObject();
        textPart.addProperty("type", "input_text");
        textPart.addProperty("text", SYSTEM_PROMPT);

        JsonObject imagePart = new JsonObject();
        imagePart.addProperty("type", "input_image");
        imagePart.addProperty("image_url", "data:image/jpeg;base64," + base64);

        JsonArray content = new JsonArray();
        content.add(textPart);
        content.add(imagePart);

        JsonObject userInput = new JsonObject();
        userInput.addProperty("role", "user");
        userInput.add("content", content);

        JsonArray inputArr = new JsonArray();
        inputArr.add(userInput);

        JsonObject payload = new JsonObject();
        payload.addProperty("model", model);
        payload.add("input", inputArr);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(payload)))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("Responses API lỗi HTTP " + response.statusCode() + ": " + truncate(response.body(), 240));
        }

        JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
        String rawText = extractResponsesText(root);
        return parseVerdictJson(rawText);
    }

    private static String extractResponsesText(JsonObject root) {
        if (root.has("output_text") && !root.get("output_text").isJsonNull()) {
            return root.get("output_text").getAsString();
        }
        if (root.has("output") && root.get("output").isJsonArray()) {
            for (JsonElement itemEl : root.getAsJsonArray("output")) {
                JsonObject item = itemEl.getAsJsonObject();
                if (item.has("content") && item.get("content").isJsonArray()) {
                    for (JsonElement partEl : item.getAsJsonArray("content")) {
                        JsonObject part = partEl.getAsJsonObject();
                        if (part.has("text") && !part.get("text").isJsonNull()) {
                            return part.get("text").getAsString();
                        }
                    }
                }
            }
        }
        return "";
    }

    private AiEvidence.Verdict callGemini(byte[] jpegBytes, String apiKey, String endpoint) throws Exception {
        String base64 = Base64.getEncoder().encodeToString(jpegBytes);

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
                .uri(URI.create(endpoint))
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(payload)))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("Gemini API lỗi HTTP " + response.statusCode() + ": " + truncate(response.body(), 240));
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

    public static AiEvidence.Verdict parseVerdictJson(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return new AiEvidence.Verdict("NORMAL", "OTHER", 0.0, "Không rõ", "Không có phản hồi từ AI.");
        }
        String cleaned = rawText.trim();
        if (cleaned.startsWith("```")) {
            cleaned = cleaned.replaceFirst("^```[a-zA-Z]*\\s*", "").replaceFirst("\\s*```$", "").trim();
        }
        int firstBrace = cleaned.indexOf('{');
        int lastBrace = cleaned.lastIndexOf('}');
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            cleaned = cleaned.substring(firstBrace, lastBrace + 1);
        }

        AiEvidence.Verdict parsed = GSON.fromJson(cleaned, AiEvidence.Verdict.class);
        if (parsed == null) {
            return new AiEvidence.Verdict("NORMAL", "OTHER", 0.0, "Không rõ", "Không giải mã được JSON từ AI.");
        }
        String v = parsed.verdict() != null ? parsed.verdict().trim().toUpperCase(Locale.ROOT) : "NORMAL";
        String c = parsed.category() != null ? parsed.category().trim().toUpperCase(Locale.ROOT) : "OTHER";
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
