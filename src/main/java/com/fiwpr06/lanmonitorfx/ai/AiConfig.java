package com.fiwpr06.lanmonitorfx.ai;

import java.util.prefs.Preferences;

/**
 * Cấu hình cho hệ thống giám sát bất thường 2 tầng (chỉ dùng Cloud Vision API).
 * Tự động lưu trữ cài đặt cục bộ qua java.util.prefs.Preferences (không bao giờ commit API Key lên Git).
 */
public final class AiConfig {

    public enum Provider {
        GEMINI("Google Gemini", "gemini-2.5-flash-lite", "GEMINI_API_KEY"),
        DEEPSEEK("DeepSeek Cloud", "deepseek-flash", "DEEPSEEK_API_KEY");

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

    private Provider provider = Provider.GEMINI;
    private String apiKey = "";
    private String geminiModel = Provider.GEMINI.getDefaultModel();
    private String deepseekModel = Provider.DEEPSEEK.getDefaultModel();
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
            String provStr = PREFS.get("ai_provider", Provider.GEMINI.name());
            cfg.provider = Provider.valueOf(provStr);
        } catch (Exception ignored) {
            cfg.provider = Provider.GEMINI;
        }
        cfg.apiKey = PREFS.get("ai_api_key", "");
        cfg.geminiModel = PREFS.get("ai_gemini_model", Provider.GEMINI.getDefaultModel());
        cfg.deepseekModel = PREFS.get("ai_deepseek_model", Provider.DEEPSEEK.getDefaultModel());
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
            PREFS.put("ai_api_key", apiKey != null ? apiKey.trim() : "");
            PREFS.put("ai_gemini_model", geminiModel != null ? geminiModel.trim() : Provider.GEMINI.getDefaultModel());
            PREFS.put("ai_deepseek_model", deepseekModel != null ? deepseekModel.trim() : Provider.DEEPSEEK.getDefaultModel());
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

    public String getActiveModel() {
        String model = provider == Provider.GEMINI ? geminiModel : deepseekModel;
        return (model == null || model.isBlank()) ? provider.getDefaultModel() : model.trim();
    }

    public void setActiveModel(String model) {
        String clean = (model == null || model.isBlank()) ? provider.getDefaultModel() : model.trim();
        if (provider == Provider.GEMINI) {
            this.geminiModel = clean;
        } else {
            this.deepseekModel = clean;
        }
    }

    public String resolveApiKey() {
        if (apiKey != null && !apiKey.isBlank()) {
            return apiKey.trim();
        }
        String env = System.getenv(provider.getEnvVarName());
        return env != null ? env.trim() : "";
    }

    public Provider getProvider() {
        return provider;
    }

    public void setProvider(Provider provider) {
        this.provider = provider != null ? provider : Provider.GEMINI;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey != null ? apiKey.trim() : "";
    }

    public String getGeminiModel() {
        return geminiModel;
    }

    public void setGeminiModel(String geminiModel) {
        this.geminiModel = geminiModel;
    }

    public String getDeepseekModel() {
        return deepseekModel;
    }

    public void setDeepseekModel(String deepseekModel) {
        this.deepseekModel = deepseekModel;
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

    private static int clampInt(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static double clampDouble(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }
}
