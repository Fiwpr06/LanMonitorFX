package com.fiwpr06.lanmonitorfx.util;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.scene.Node;
import javafx.util.Duration;

/**
 * Thư viện hiệu ứng chuyển động vi mô (Micro-interactions & Transitions).
 * Cung cấp các chuyển động mượt mà 60fps tuân thủ nguyên tắc thiết kế Modern Classroom.
 * Đảm bảo xử lý triệt để bẫy cản trở sự kiện chuột (mouse-transparent) khi hoán đổi giao diện.
 */
public final class MotionHelper {

    private MotionHelper() {}

    /**
     * Hiệu ứng xuất hiện mượt mà kết hợp trượt nhẹ theo trục Y (Fade + Slide In).
     */
    public static void fadeSlideIn(Node node, double fromY, Duration duration) {
        if (node == null) return;

        node.setOpacity(0.0);
        node.setTranslateY(fromY);
        node.setVisible(true);
        node.setMouseTransparent(false);

        FadeTransition fade = new FadeTransition(duration, node);
        fade.setFromValue(0.0);
        fade.setToValue(1.0);
        fade.setInterpolator(Interpolator.EASE_OUT);

        TranslateTransition slide = new TranslateTransition(duration, node);
        slide.setFromY(fromY);
        slide.setToY(0.0);
        slide.setInterpolator(Interpolator.EASE_OUT);

        ParallelTransition parallel = new ParallelTransition(fade, slide);
        parallel.play();
    }

    /**
     * Hoán đổi hai thanh công cụ / chế độ xem (Ví dụ: FilterBar <-> SelectionBar).
     * BẮT BUỘC thiết lập setMouseTransparent(true) và setVisible(false) cho thanh bị ẩn
     * để tránh lỗi node vô hình (opacity=0) cản trở click chuột vào thanh bên dưới.
     */
    public static void swapViews(Node outgoing, Node incoming, Duration duration) {
        if (outgoing != null) {
            outgoing.setMouseTransparent(true);
            FadeTransition fadeOut = new FadeTransition(duration, outgoing);
            fadeOut.setFromValue(outgoing.getOpacity());
            fadeOut.setToValue(0.0);
            fadeOut.setInterpolator(Interpolator.EASE_BOTH);
            fadeOut.setOnFinished(e -> {
                outgoing.setVisible(false);
            });
            fadeOut.play();
        }

        if (incoming != null) {
            incoming.setVisible(true);
            incoming.setMouseTransparent(false);
            FadeTransition fadeIn = new FadeTransition(duration, incoming);
            fadeIn.setFromValue(incoming.getOpacity());
            fadeIn.setToValue(1.0);
            fadeIn.setInterpolator(Interpolator.EASE_BOTH);
            fadeIn.play();
        }
    }

    /**
     * Phản hồi thị giác khi người dùng sao chép thành công IP hoặc thông tin (Copy Feedback).
     */
    public static void copyFeedback(Node node) {
        if (node == null) return;
        ScaleTransition scale = new ScaleTransition(Duration.millis(120), node);
        scale.setFromX(1.0);
        scale.setFromY(1.0);
        scale.setToX(1.15);
        scale.setToY(1.15);
        scale.setAutoReverse(true);
        scale.setCycleCount(2);
        scale.setInterpolator(Interpolator.EASE_OUT);
        scale.play();
    }

    /**
     * Hiệu ứng nhịp đập cảnh báo nhẹ nhàng (Pulse).
     */
    public static void pulse(Node node, double scaleValue, int cycleCount) {
        if (node == null) return;
        ScaleTransition scale = new ScaleTransition(Duration.millis(350), node);
        scale.setFromX(1.0);
        scale.setFromY(1.0);
        scale.setToX(scaleValue);
        scale.setToY(scaleValue);
        scale.setAutoReverse(true);
        scale.setCycleCount(cycleCount * 2);
        scale.setInterpolator(Interpolator.EASE_BOTH);
        scale.play();
    }
}
