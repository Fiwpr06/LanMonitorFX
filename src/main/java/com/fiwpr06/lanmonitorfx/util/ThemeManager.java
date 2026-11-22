package com.fiwpr06.lanmonitorfx.util;

import javafx.scene.Scene;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.prefs.Preferences;

/**
 * Trình quản lý giao diện (ThemeManager) cho toàn bộ ứng dụng LanMonitorFX.
 * Hỗ trợ chuyển đổi tức thời giữa Chế độ Tối (Dark) và Chế độ Sáng (Light).
 * Tự động ghi nhớ tùy chọn giao diện của người dùng vào Preferences hệ thống.
 */
public final class ThemeManager {

    public enum Theme {
        DARK("theme.css", "Giao diện tối"),
        LIGHT("theme-light.css", "Giao diện sáng");

        private final String cssFile;
        private final String displayName;

        Theme(String cssFile, String displayName) {
            this.cssFile = cssFile;
            this.displayName = displayName;
        }

        public String getCssPath() {
            return "/com/fiwpr06/lanmonitorfx/css/" + cssFile;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    private static final String PREF_KEY_THEME = "app_theme_mode";
    private static final Preferences PREFS = Preferences.userNodeForPackage(ThemeManager.class);
    private static Theme currentTheme = loadPersistedTheme();
    private static final List<Consumer<Theme>> listeners = new ArrayList<>();

    private ThemeManager() {}

    private static Theme loadPersistedTheme() {
        try {
            String saved = PREFS.get(PREF_KEY_THEME, Theme.LIGHT.name());
            return Theme.valueOf(saved.toUpperCase());
        } catch (Exception e) {
            return Theme.LIGHT;
        }
    }

    public static Theme getCurrentTheme() {
        return currentTheme;
    }

    public static boolean isDark() {
        return currentTheme == Theme.DARK;
    }

    public static String getCurrentThemeStylesheet() {
        var url = ThemeManager.class.getResource(currentTheme.getCssPath());
        return url != null ? url.toExternalForm() : "";
    }

    /**
     * Áp dụng stylesheet của theme hiện tại cho một Scene (hoặc thay thế stylesheet cũ).
     */
    public static void applyTheme(Scene scene) {
        if (scene == null) return;

        var tokensUrl = ThemeManager.class.getResource("/com/fiwpr06/lanmonitorfx/css/tokens.css");
        if (tokensUrl != null) {
            String tokensForm = tokensUrl.toExternalForm();
            if (!scene.getStylesheets().contains(tokensForm)) {
                scene.getStylesheets().add(0, tokensForm);
            }
        }

        var darkUrl = ThemeManager.class.getResource(Theme.DARK.getCssPath());
        var lightUrl = ThemeManager.class.getResource(Theme.LIGHT.getCssPath());

        String darkForm = darkUrl != null ? darkUrl.toExternalForm() : "";
        String lightForm = lightUrl != null ? lightUrl.toExternalForm() : "";

        scene.getStylesheets().remove(darkForm);
        scene.getStylesheets().remove(lightForm);

        String activeCss = getCurrentThemeStylesheet();
        if (!activeCss.isBlank() && !scene.getStylesheets().contains(activeCss)) {
            scene.getStylesheets().add(activeCss);
        }
    }

    /**
     * Bật / tắt chuyển đổi qua lại giữa Sáng và Tối, áp dụng cho Scene và thông báo listeners.
     */
    public static Theme toggleTheme(Scene scene) {
        Theme next = (currentTheme == Theme.DARK) ? Theme.LIGHT : Theme.DARK;
        setTheme(next);
        if (scene != null) {
            applyTheme(scene);
        }
        return currentTheme;
    }

    public static void setTheme(Theme theme) {
        if (theme == null || currentTheme == theme) return;
        currentTheme = theme;
        try {
            PREFS.put(PREF_KEY_THEME, theme.name());
        } catch (Exception ignored) {}

        // Thông báo cho tất cả observers
        for (Consumer<Theme> listener : new ArrayList<>(listeners)) {
            try {
                listener.accept(currentTheme);
            } catch (Exception e) {
                System.err.println("Lỗi gọi ThemeChangeListener: " + e.getMessage());
            }
        }
    }

    public static void addListener(Consumer<Theme> listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public static void removeListener(Consumer<Theme> listener) {
        listeners.remove(listener);
    }
}
