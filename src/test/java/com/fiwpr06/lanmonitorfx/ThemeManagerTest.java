package com.fiwpr06.lanmonitorfx;

import com.fiwpr06.lanmonitorfx.util.SvgIconFactory;
import com.fiwpr06.lanmonitorfx.util.ThemeManager;
import javafx.scene.shape.SVGPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Kiểm thử Trình quản lý Giao diện (ThemeManager) và SVG Icon")
public class ThemeManagerTest {

    @Test
    @DisplayName("Kiểm tra sự tồn tại của các tệp CSS giao diện Dark và Light")
    public void testCssResourcesExist() {
        assertNotNull(getClass().getResource(ThemeManager.Theme.DARK.getCssPath()), "theme.css phải tồn tại trong resources!");
        assertNotNull(getClass().getResource(ThemeManager.Theme.LIGHT.getCssPath()), "theme-light.css phải tồn tại trong resources!");
    }

    @Test
    @DisplayName("Kiểm tra chuyển đổi trạng thái giao diện (Toggle Theme)")
    public void testThemeToggleAndListeners() {
        // Đặt về DARK ban đầu
        ThemeManager.setTheme(ThemeManager.Theme.DARK);
        assertEquals(ThemeManager.Theme.DARK, ThemeManager.getCurrentTheme());
        assertTrue(ThemeManager.isDark());

        AtomicReference<ThemeManager.Theme> notifiedTheme = new AtomicReference<>();
        ThemeManager.addListener(notifiedTheme::set);

        // Chuyển sang LIGHT
        ThemeManager.Theme next = ThemeManager.toggleTheme(null);
        assertEquals(ThemeManager.Theme.LIGHT, next);
        assertEquals(ThemeManager.Theme.LIGHT, ThemeManager.getCurrentTheme());
        assertFalse(ThemeManager.isDark());
        assertEquals(ThemeManager.Theme.LIGHT, notifiedTheme.get(), "Listener phải nhận được thông báo khi đổi theme sang LIGHT");

        // Chuyển lại về DARK
        ThemeManager.toggleTheme(null);
        assertEquals(ThemeManager.Theme.DARK, ThemeManager.getCurrentTheme());
        assertTrue(ThemeManager.isDark());
        assertEquals(ThemeManager.Theme.DARK, notifiedTheme.get(), "Listener phải nhận được thông báo khi đổi theme sang DARK");

        ThemeManager.removeListener(notifiedTheme::set);
    }

    @Test
    @DisplayName("Kiểm tra tạo biểu tượng Sun và Moon vector SVG")
    public void testSvgSunAndMoonIcons() {
        SVGPath sunIcon = SvgIconFactory.createSunIcon("#F59E0B", 0.65);
        assertNotNull(sunIcon);
        assertEquals(SvgIconFactory.PATH_SUN, sunIcon.getContent());

        SVGPath moonIcon = SvgIconFactory.createMoonIcon("#0284C7", 0.65);
        assertNotNull(moonIcon);
        assertEquals(SvgIconFactory.PATH_MOON, moonIcon.getContent());
    }
}
