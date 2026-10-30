package com.fiwpr06.lanmonitorfx.util;

import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;

/**
 * Nhà máy sản xuất biểu tượng vector SVG bản địa của JavaFX.
 * Hoàn toàn độc lập với font hệ thống, miễn nhiễm 100% với lỗi ô vuông glyph,
 * sắc nét trên mọi độ phân giải High-DPI và đổi màu theo trạng thái dễ dàng.
 */
public class SvgIconFactory {

    // --- TỌA ĐỘ VECTOR SVG NGUYÊN BẢN (VIEWBOX 24x24) ---
    public static final String PATH_LOCK = "M18 8h-1V6c0-2.76-2.24-5-5-5S7 3.24 7 6v2H6c-1.1 0-2 .9-2 2v10c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V10c0-1.1-.9-2-2-2zm-6 9c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2zm3.1-9H8.9V6c0-1.71 1.39-3.1 3.1-3.1 1.71 0 3.1 1.39 3.1 3.1v2z";
    public static final String PATH_UNLOCK = "M18 8h-1V6c0-2.76-2.24-5-5-5-2.28 0-4.27 1.54-4.84 3.75l1.94.52C10.43 3.86 11.62 3 13 3c1.66 0 3 1.34 3 3v2H6c-1.1 0-2 .9-2 2v10c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V10c0-1.1-.9-2-2-2zm0 12H6V10h12v10zm-6-3c1.1 0 2-.9 2-2s-.9-2-2-2-2 .9-2 2 .9 2 2 2z";
    public static final String PATH_CHAT = "M20 2H4c-1.1 0-2 .9-2 2v18l4-4h14c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zm-2 12H6v-2h12v2zm0-3H6V9h12v2zm0-3H6V6h12v2z";
    public static final String PATH_RESTART = "M12 4V1L8 5l4 4V6c3.31 0 6 2.69 6 6 0 1.01-.25 1.97-.7 2.8l1.46 1.46C19.54 15.03 20 13.57 20 12c0-4.42-3.58-8-8-8zm0 14c-3.31 0-6-2.69-6-6 0-1.01.25-1.97.7-2.8L5.24 7.74C4.46 8.97 4 10.43 4 12c0 4.42 3.58 8 8 8v3l4-4-4-4v3z";
    public static final String PATH_POWER = "M16.56 5.44l-1.45 1.45C16.84 8.05 17.75 9.91 17.75 12c0 3.18-2.57 5.75-5.75 5.75S6.25 15.18 6.25 12c0-2.09.91-3.95 2.64-5.11L7.44 5.44C5.36 6.88 4 9.28 4 12c0 4.42 3.58 8 8 8s8-3.58 8-8c0-2.72-1.36-5.12-3.44-6.56zM13 3h-2v10h2V3z";
    public static final String PATH_CAMERA = "M9 2L7.17 4H4c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2h-3.17L15 2H9zm3 15c-2.76 0-5-2.24-5-5s2.24-5 5-5 5 2.24 5 5-2.24 5-5 5zm0-8c-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3-1.34-3-3-3z";
    public static final String PATH_ZOOM = "M7 14H5v5h5v-2H7v-3zm-2-4h2V7h3V5H5v5zm12 7h-3v2h5v-5h-2v3zM14 5v2h3v3h2V5h-5z";
    public static final String PATH_SIDEBAR_HIDE = "M4 18h16c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2H4c-1.1 0-2 .9-2 2v8c0 1.1.9 2 2 2zm10-10h6v8h-6V8zM4 8h8v8H4V8z";
    public static final String PATH_SIDEBAR_SHOW = "M19 4H5c-1.11 0-2 .9-2 2v12c0 1.1.89 2 2 2h14c1.1 0 2-.9 2-2V6c0-1.1-.89-2-2-2zm0 14H5V8h14v10z";
    public static final String PATH_REFRESH = "M17.65 6.35C16.2 4.9 14.21 4 12 4c-4.42 0-7.99 3.58-7.99 8s3.57 8 7.99 8c3.73 0 6.84-2.55 7.73-6h-2.08c-.82 2.33-3.04 4-5.65 4-3.31 0-6-2.69-6-6s2.69-6 6-6c1.66 0 3.14.69 4.22 1.78L13 11h7V4l-2.35 2.35z";
    public static final String PATH_COPY = "M16 1H4c-1.1 0-2 .9-2 2v14h2V3h12V1zm3 4H8c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h11c1.1 0 2-.9 2-2V7c0-1.1-.9-2-2-2zm0 16H8V7h11v14z";
    public static final String PATH_LOGOUT = "M17 7l-1.41 1.41L18.17 11H8v2h10.17l-2.58 2.58L17 17l5-5zM4 5h8V3H4c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h8v-2H4V5z";
    public static final String PATH_TRASH = "M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z";
    public static final String PATH_SIGNAL = "M12 3c-4.97 0-9 4.03-9 9 0 2.12.74 4.07 1.97 5.61L4.35 19H7.6l-.75-1.02C5.69 16.5 5 14.84 5 13c0-3.86 3.14-7 7-7s7 3.14 7 7c0 1.84-.69 3.5-1.85 4.98L16.4 19h3.25l-.62-1.39C20.26 16.07 21 14.12 21 12c0-4.97-4.03-9-9-9zm0 5c-2.21 0-4 1.79-4 4 0 1.05.41 2.01 1.08 2.73L8.3 16h2.47l-.27-.37C10.19 15.15 10 14.6 10 14c0-1.1.9-2 2-2s2 .9 2 2c0 .6-.19 1.15-.5 1.63l-.27.37h2.47l-.78-1.27C15.59 14.01 16 13.05 16 12c0-2.21-1.79-4-4-4z";
    public static final String PATH_SUN = "M12 7c-2.76 0-5 2.24-5 5s2.24 5 5 5 5-2.24 5-5-2.24-5-5-5zM2 13h2c.55 0 1-.45 1-1s-.45-1-1-1H2c-.55 0-1 .45-1 1s.45 1 1 1zm18 0h2c.55 0 1-.45 1-1s-.45-1-1-1h-2c-.55 0-1 .45-1 1s.45 1 1 1zM11 2v2c0 .55.45 1 1 1s1-.45 1-1V2c0-.55-.45-1-1-1s-1 .45-1 1zm0 18v2c0 .55.45 1 1 1s1-.45 1-1v-2c0-.55-.45-1-1-1s-1 .45-1 1zM5.99 4.58c-.39-.39-1.03-.39-1.41 0s-.39 1.03 0 1.41l1.06 1.06c.39.39 1.03.39 1.41 0s.39-1.03 0-1.41L5.99 4.58zm12.37 12.37c-.39-.39-1.03-.39-1.41 0s-.39 1.03 0 1.41l1.06 1.06c.39.39 1.03.39 1.41 0s.39-1.03 0-1.41l-1.06-1.06zm1.06-10.96c.39-.39.39-1.03 0-1.41s-1.03-.39-1.41 0l-1.06 1.06c-.39.39-.39 1.03 0 1.41s1.03.39 1.41 0l1.06-1.06zM7.05 18.36c.39-.39.39-1.03 0-1.41s-1.03-.39-1.41 0l-1.06 1.06c-.39.39-.39 1.03 0 1.41s1.03.39 1.41 0l1.06-1.06z";
    public static final String PATH_MOON = "M12.3 2a10 10 0 0 0-1.9 19.8 10 10 0 0 0 11.4-11.4A10 10 0 0 0 12.3 2zm-1.1 17.8A8 8 0 1 1 15 3.8a9.8 9.8 0 0 0-3.8 16z";

    public static SVGPath createIcon(String pathData, String hexColor, double scale) {
        SVGPath svg = new SVGPath();
        svg.setContent(pathData);
        svg.setFill(Color.web(hexColor));
        if (scale > 0 && scale != 1.0) {
            svg.setScaleX(scale);
            svg.setScaleY(scale);
        }
        return svg;
    }

    public static SVGPath createLockIcon(String hexColor, double scale) {
        return createIcon(PATH_LOCK, hexColor, scale);
    }

    public static SVGPath createUnlockIcon(String hexColor, double scale) {
        return createIcon(PATH_UNLOCK, hexColor, scale);
    }

    public static SVGPath createChatIcon(String hexColor, double scale) {
        return createIcon(PATH_CHAT, hexColor, scale);
    }

    public static SVGPath createRestartIcon(String hexColor, double scale) {
        return createIcon(PATH_RESTART, hexColor, scale);
    }

    public static SVGPath createPowerIcon(String hexColor, double scale) {
        return createIcon(PATH_POWER, hexColor, scale);
    }

    public static SVGPath createCameraIcon(String hexColor, double scale) {
        return createIcon(PATH_CAMERA, hexColor, scale);
    }

    public static SVGPath createZoomIcon(String hexColor, double scale) {
        return createIcon(PATH_ZOOM, hexColor, scale);
    }

    public static SVGPath createSidebarHideIcon(String hexColor, double scale) {
        return createIcon(PATH_SIDEBAR_HIDE, hexColor, scale);
    }

    public static SVGPath createSidebarShowIcon(String hexColor, double scale) {
        return createIcon(PATH_SIDEBAR_SHOW, hexColor, scale);
    }

    public static SVGPath createRefreshIcon(String hexColor, double scale) {
        return createIcon(PATH_REFRESH, hexColor, scale);
    }

    public static SVGPath createCopyIcon(String hexColor, double scale) {
        return createIcon(PATH_COPY, hexColor, scale);
    }

    public static SVGPath createLogoutIcon(String hexColor, double scale) {
        return createIcon(PATH_LOGOUT, hexColor, scale);
    }

    public static SVGPath createTrashIcon(String hexColor, double scale) {
        return createIcon(PATH_TRASH, hexColor, scale);
    }

    public static SVGPath createSignalIcon(String hexColor, double scale) {
        return createIcon(PATH_SIGNAL, hexColor, scale);
    }

    public static SVGPath createSunIcon(String hexColor, double scale) {
        return createIcon(PATH_SUN, hexColor, scale);
    }

    public static SVGPath createMoonIcon(String hexColor, double scale) {
        return createIcon(PATH_MOON, hexColor, scale);
    }
}
