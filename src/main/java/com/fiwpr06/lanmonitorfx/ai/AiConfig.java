package com.fiwpr06.lanmonitorfx.ai;

import java.util.Locale;
import java.util.prefs.Preferences;

/**
 * Cấu hình cho hệ thống giám sát AI (Cloud API tương thích OpenAI / Responses hoặc Gemini).
 * Cho phép tự cấu hình trực tiếp Base URL, tên Model và Bearer API Key (lưu cục bộ qua Preferences).
 */
public final class AiConfig {

    public static final String DEFAULT_BASE_URL = "https://zro.moonmath.ai/v1";
    public static final String DEFAULT_MODEL = "deepseek-v4.1-flash";

    public enum Provider {
        GEMINI("Google Gemini", "gemini-2.5-flash-lite", "GEMINI_API_KEY"),
        DEEPSEEK("DeepSeek Cloud", DEFAULT_MODEL, "DEEPSEEK_API_KEY");

        private final String displayName;
        private final String defaultModel;
        private final String envVarName;

        Provider(String displayName, String defaultModel, String envVarName) {
            this.displayName = displayName;
            this.defaultModel = defaultModel;
            this.envVarName = envVarName;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDefaultModel() {
            return defaultModel;
        }

        public String getEnvVarName() {
            return envVarName;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }

    private static final Preferences PREFS = Preferences.userNodeForPackage(AiConfig.class);

    private Provider provider = Provider.DEEPSEEK;
    private String baseUrl = DEFAULT_BASE_URL;
    private String model = DEFAULT_MODEL;
    private String apiKey = "";
    private int scanIntervalSec = 5;
    private double deviationThreshold = 0.32;
    private double robustZThreshold = 2.2;
    private int debounceTicks = 2;
    private int cooldownSec = 60;
    private double deltaGateThreshold = 0.25;
    private double minConfidence = 0.65;

    public static AiConfig load() {
        AiConfig cfg = new AiConfig();
        try {
            String provStr = PREFS.get("ai_provider", Provider.DEEPSEEK.name());
            cfg.provider = Provider.valueOf(provStr);
        } catch (Exception ignored) {
            cfg.provider = Provider.DEEPSEEK;
        }

        cfg.baseUrl = cleanOrDefault(PREFS.get("ai_base_url", DEFAULT_BASE_URL), DEFAULT_BASE_URL);

        String savedModel = PREFS.get("ai_model", "");
        if (savedModel.isBlank()) {
            String legacyGemini = PREFS.get("ai_gemini_model", "");
            String legacyDeepseek = PREFS.get("ai_deepseek_model", "");
            if (cfg.isNativeGeminiEndpoint() && !legacyGemini.isBlank()) {
                savedModel = legacyGemini;
            } else if (!legacyDeepseek.isBlank()) {
                savedModel = legacyDeepseek;
            }
        }
        cfg.model = cleanOrDefault(savedModel, DEFAULT_MODEL);

        cfg.apiKey = PREFS.get("ai_api_key", "");
        cfg.scanIntervalSec = clampInt(PREFS.getInt("ai_scan_interval_sec", 5), 2, 60);
        cfg.deviationThreshold = clampDouble(PREFS.getDouble("ai_deviation_threshold", 0.32), 0.10, 0.90);
        cfg.robustZThreshold = clampDouble(PREFS.getDouble("ai_robust_z_threshold", 2.2), 1.0, 6.0);
        cfg.debounceTicks = clampInt(PREFS.getInt("ai_debounce_ticks", 2), 1, 10);
        cfg.cooldownSec = clampInt(PREFS.getInt("ai_cooldown_sec", 60), 10, 600);
        cfg.deltaGateThreshold = clampDouble(PREFS.getDouble("ai_delta_gate", 0.25), 0.05, 0.90);
        cfg.minConfidence = clampDouble(PREFS.getDouble("ai_min_confidence", 0.65), 0.30, 0.99);
        return cfg;
    }

    public void save() {
        try {
            PREFS.put("ai_provider", provider.name());
            PREFS.put("ai_base_url", getBaseUrl());
            PREFS.put("ai_model", getModel());
            PREFS.put("ai_api_key", apiKey != null ? apiKey.trim() : "");
            PREFS.putInt("ai_scan_interval_sec", scanIntervalSec);
            PREFS.putDouble("ai_deviation_threshold", deviationThreshold);
            PREFS.putDouble("ai_robust_z_threshold", robustZThreshold);
            PREFS.putInt("ai_debounce_ticks", debounceTicks);
            PREFS.putInt("ai_cooldown_sec", cooldownSec);
            PREFS.putDouble("ai_delta_gate", deltaGateThreshold);
            PREFS.putDouble("ai_min_confidence", minConfidence);
            PREFS.flush();
        } catch (Exception ignored) {}
    }

    public boolean isNativeGeminiEndpoint() {
        String lower = getBaseUrl().toLowerCase(Locale.ROOT);
        return lower.contains("generativelanguage.googleapis.com") && !lower.contains("/openai");
    }

    public String getBaseUrl() {
        return cleanOrDefault(baseUrl, DEFAULT_BASE_URL);
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = cleanOrDefault(baseUrl, DEFAULT_BASE_URL);
    }

    public String getModel() {
        return cleanOrDefault(model, DEFAULT_MODEL);
    }

    public void setModel(String model) {
        this.model = cleanOrDefault(model, DEFAULT_MODEL);
    }

    public String getActiveModel() {
        return getModel();
    }

    public void setActiveModel(String model) {
        setModel(model);
    }

    public String resolveApiKey() {
        String candidate = apiKey != null ? apiKey.trim() : "";
        if (candidate.isBlank()) {
            candidate = firstNonBlankEnv("AI_API_KEY", "OPENAI_API_KEY", "DEEPSEEK_API_KEY", "GEMINI_API_KEY");
        }
        return stripBearerPrefix(candidate);
    }

    public static String stripBearerPrefix(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.length() >= 7 && trimmed.substring(0, 7).equalsIgnoreCase("Bearer ")) {
            return trimmed.substring(7).trim();
        }
        return trimmed;
    }

    private static String firstNonBlankEnv(String... keys) {
        for (String key : keys) {
            String val = System.getenv(key);
            if (val != null && !val.isBlank()) {
                return val.trim();
            }
        }
        return "";
    }

    public Provider getProvider() {
        return provider;
    }

    public void setProvider(Provider provider) {
        this.provider = provider != null ? provider : Provider.DEEPSEEK;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey != null ? apiKey.trim() : "";
    }

    public int getScanIntervalSec() {
        return scanIntervalSec;
    }

    public void setScanIntervalSec(int scanIntervalSec) {
        this.scanIntervalSec = clampInt(scanIntervalSec, 2, 60);
    }

    public double getDeviationThreshold() {
        return deviationThreshold;
    }

    public void setDeviationThreshold(double deviationThreshold) {
        this.deviationThreshold = clampDouble(deviationThreshold, 0.10, 0.90);
    }

    public double getRobustZThreshold() {
        return robustZThreshold;
    }

    public void setRobustZThreshold(double robustZThreshold) {
        this.robustZThreshold = clampDouble(robustZThreshold, 1.0, 6.0);
    }

    public int getDebounceTicks() {
        return debounceTicks;
    }

    public void setDebounceTicks(int debounceTicks) {
        this.debounceTicks = clampInt(debounceTicks, 1, 10);
    }

    public int getCooldownSec() {
        return cooldownSec;
    }

    public void setCooldownSec(int cooldownSec) {
        this.cooldownSec = clampInt(cooldownSec, 10, 600);
    }

    public double getDeltaGateThreshold() {
        return deltaGateThreshold;
    }

    public void setDeltaGateThreshold(double deltaGateThreshold) {
        this.deltaGateThreshold = clampDouble(deltaGateThreshold, 0.05, 0.90);
    }

    public double getMinConfidence() {
        return minConfidence;
    }

    public void setMinConfidence(double minConfidence) {
        this.minConfidence = clampDouble(minConfidence, 0.30, 0.99);
    }

    private static String cleanOrDefault(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value.trim();
    }

    private static int clampInt(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static double clampDouble(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }
}
