package com.fiwpr06.lanmonitorfx;

import com.fiwpr06.lanmonitorfx.util.MotionHelper;
import com.fiwpr06.lanmonitorfx.util.SvgIllustrationFactory;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Kiểm thử MotionHelper và SvgIllustrationFactory")
public class MotionAndIllustrationTest {

    @BeforeAll
    public static void initJavaFX() {
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException ignored) {
            // Toolkit đã được khởi tạo
        }
    }

    @Test
    @DisplayName("Kiểm tra khởi tạo các hình minh họa vector SVG")
    public void testSvgIllustrationFactory() {
        Node emptyClassroom = SvgIllustrationFactory.createEmptyClassroom(160, 120);
        assertNotNull(emptyClassroom, "Empty classroom illustration phải khác null");

        Node noSelection = SvgIllustrationFactory.createNoSelection(140, 100);
        assertNotNull(noSelection, "No selection illustration phải khác null");

        Node connecting = SvgIllustrationFactory.createConnectingDesk(120, 90);
        assertNotNull(connecting, "Connecting desk illustration phải khác null");

        Node offline = SvgIllustrationFactory.createOfflineDesk(120, 90);
        assertNotNull(offline, "Offline desk illustration phải khác null");
    }

    @Test
    @DisplayName("Kiểm tra MotionHelper swapViews xử lý mouse transparency và visibility")
    public void testMotionHelperSwapViews() {
        StackPane outgoing = new StackPane();
        StackPane incoming = new StackPane();
        outgoing.setOpacity(1.0);
        outgoing.setVisible(true);
        outgoing.setMouseTransparent(false);

        incoming.setOpacity(0.0);
        incoming.setVisible(false);
        incoming.setMouseTransparent(true);

        MotionHelper.swapViews(outgoing, incoming, Duration.millis(10));

        // Kiểm tra ngay lập tức: outgoing phải bị mouseTransparent=true
        assertTrue(outgoing.isMouseTransparent(), "Outgoing view phải ngay lập tức bị mouseTransparent = true");
        // incoming phải được hiển thị và nhận chuột
        assertTrue(incoming.isVisible(), "Incoming view phải visible = true");
        assertFalse(incoming.isMouseTransparent(), "Incoming view phải mouseTransparent = false");
    }
}
