package com.fiwpr06.lanmonitorfx.util;

import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;

/**
 * Nhà máy sản xuất minh họa vector SVG bản địa (Flat Vector Illustrations).
 * Sử dụng hoàn toàn CSS classes (.illus-stroke, .illus-accent, .illus-surface, .illus-subtle)
 * để tự động thay đổi màu sắc hài hòa khi người dùng chuyển đổi giữa Giao diện Sáng và Tối.
 */
public final class SvgIllustrationFactory {

    private SvgIllustrationFactory() {}

    /**
     * Minh họa: Phòng máy đang trống (Chưa có máy sinh viên kết nối).
     */
    public static Node createEmptyClassroom(double width, double height) {
        StackPane root = new StackPane();
        root.setPrefSize(width, height);
        root.setMaxSize(width, height);
        root.setAlignment(Pos.CENTER);

        Group group = new Group();

        // Nền vòng tròn mờ phía sau
        Circle bgCircle = new Circle(0, 0, 48);
        bgCircle.getStyleClass().add("illus-subtle");

        // Bảng đen / Màn hình trình chiếu lớp học
        Rectangle board = new Rectangle(-40, -42, 80, 44);
        board.setArcWidth(8);
        board.setArcHeight(8);
        board.getStyleClass().add("illus-surface");

        // Đường kẻ phấn / vạch nội dung
        Line line1 = new Line(-26, -26, 6, -26);
        line1.getStyleClass().add("illus-stroke");
        line1.setStrokeWidth(2.5);

        Line line2 = new Line(-26, -16, 26, -16);
        line2.getStyleClass().add("illus-subtle");
        line2.setStrokeWidth(2);

        // Bàn giáo viên phía trước
        Rectangle desk = new Rectangle(-32, 10, 64, 18);
        desk.setArcWidth(4);
        desk.setArcHeight(4);
        desk.getStyleClass().add("illus-accent");

        // Chân bàn
        Line leg1 = new Line(-24, 28, -24, 38);
        leg1.getStyleClass().add("illus-stroke");
        leg1.setStrokeWidth(2.5);

        Line leg2 = new Line(24, 28, 24, 38);
        leg2.getStyleClass().add("illus-stroke");
        leg2.setStrokeWidth(2.5);

        group.getChildren().addAll(bgCircle, board, line1, line2, desk, leg1, leg2);
        root.getChildren().add(group);
        return root;
    }

    /**
     * Minh họa: Chưa chọn máy học sinh nào trên Inspector.
     */
    public static Node createNoSelection(double width, double height) {
        StackPane root = new StackPane();
        root.setPrefSize(width, height);
        root.setMaxSize(width, height);
        root.setAlignment(Pos.CENTER);

        Group group = new Group();

        // Nền bo tròn
        Circle bgCircle = new Circle(0, 0, 42);
        bgCircle.getStyleClass().add("illus-subtle");

        // Khung màn hình giám sát
        Rectangle monitor = new Rectangle(-34, -28, 68, 44);
        monitor.setArcWidth(6);
        monitor.setArcHeight(6);
        monitor.getStyleClass().add("illus-surface");

        // Màn hình hiển thị bên trong
        Rectangle innerScreen = new Rectangle(-28, -22, 56, 32);
        innerScreen.setArcWidth(3);
        innerScreen.setArcHeight(3);
        innerScreen.getStyleClass().add("illus-subtle");

        // Chân đế màn hình
        Line stand = new Line(0, 16, 0, 26);
        stand.getStyleClass().add("illus-stroke");
        stand.setStrokeWidth(3);

        Line base = new Line(-16, 26, 16, 26);
        base.getStyleClass().add("illus-stroke");
        base.setStrokeWidth(3);

        // Con trỏ chuột chỉ vào màn hình
        SVGPath cursor = new SVGPath();
        cursor.setContent("M0,0 L6,14 L3,10 L0,16 L-2,15 L1,9 L-4,9 Z");
        cursor.setLayoutX(6);
        cursor.setLayoutY(-6);
        cursor.getStyleClass().add("illus-accent");

        group.getChildren().addAll(bgCircle, monitor, innerScreen, stand, base, cursor);
        root.getChildren().add(group);
        return root;
    }

    /**
     * Minh họa: Máy sinh viên đang trong trạng thái chờ / đang kết nối.
     */
    public static Node createConnectingDesk(double width, double height) {
        StackPane root = new StackPane();
        root.setPrefSize(width, height);
        root.setMaxSize(width, height);
        root.setAlignment(Pos.CENTER);

        Group group = new Group();

        Circle bgCircle = new Circle(0, 0, 45);
        bgCircle.getStyleClass().add("illus-subtle");

        // Tháp tín hiệu / Máy tính
        Rectangle pc = new Rectangle(-20, -22, 40, 44);
        pc.setArcWidth(6);
        pc.setArcHeight(6);
        pc.getStyleClass().add("illus-surface");

        // Vạch tín hiệu
        Circle signalDot = new Circle(0, -6, 5);
        signalDot.getStyleClass().add("illus-accent");

        // Sóng phát tín hiệu
        SVGPath waves = new SVGPath();
        waves.setContent("M-14,-14 A20,20 0 0,1 14,-14 M-20,-20 A30,30 0 0,1 20,-20");
        waves.getStyleClass().add("illus-stroke");
        waves.setStyle("-fx-fill: transparent; -fx-stroke-width: 2px;");

        group.getChildren().addAll(bgCircle, pc, signalDot, waves);
        root.getChildren().add(group);
        return root;
    }

    /**
     * Minh họa: Bàn làm việc ngắt kết nối / Offline.
     */
    public static Node createOfflineDesk(double width, double height) {
        StackPane root = new StackPane();
        root.setPrefSize(width, height);
        root.setMaxSize(width, height);
        root.setAlignment(Pos.CENTER);

        Group group = new Group();

        Circle bgCircle = new Circle(0, 0, 42);
        bgCircle.getStyleClass().add("illus-subtle");

        Rectangle monitor = new Rectangle(-30, -24, 60, 40);
        monitor.setArcWidth(6);
        monitor.setArcHeight(6);
        monitor.getStyleClass().add("illus-surface");

        // Dấu gạch chéo thể hiện ngắt kết nối
        Line slash = new Line(-16, -10, 16, 14);
        slash.getStyleClass().add("illus-stroke");
        slash.setStrokeWidth(2.5);

        Line stand = new Line(0, 16, 0, 24);
        stand.getStyleClass().add("illus-stroke");
        stand.setStrokeWidth(3);

        Line base = new Line(-14, 24, 14, 24);
        base.getStyleClass().add("illus-stroke");
        base.setStrokeWidth(3);

        group.getChildren().addAll(bgCircle, monitor, slash, stand, base);
        root.getChildren().add(group);
        return root;
    }
}
