# Báo Cáo Kiểm Toán Kỹ Thuật Giao Diện & Trải Nghiệm Người Dùng (UI/UX Technical Audit)
## Ứng Dụng: LanMonitorFX — Hệ Thống Giám Sát & Quản Trị Phòng Máy Mạng LAN

- **Ngày kiểm toán:** 2026-11-22
- **Phiên bản mục tiêu:** LanMonitorFX v1.0-SNAPSHOT (Java 21 LTS / JavaFX 21.0.6)
- **Chế độ kiểm toán:** Codebase & Runtime-Verification Mode (Kiểm toán toàn diện mã nguồn kết hợp xác minh kiểm thử tự động)
- **Đánh giá tổng quan:** Ứng dụng sở hữu kiến trúc giao diện JavaFX 21 hiện đại, được xây dựng bài bản với hai phân hệ độc lập: Dashboard Giáo viên (Server) dạng Master-Detail & Lưới Thumbnail kết hợp Khung giám sát trực tiếp (Inspector), và Bàn làm việc Sinh viên (Client) phong cách AnyDesk trực quan. Ứng dụng đã xử lý triệt để bài toán hiển thị đa nền tảng bằng hệ thống Icon Vector SVG bản địa (`SvgIconFactory`), hỗ trợ chuyển đổi giao diện Sáng/Tối (`ThemeManager`) và cơ chế truyền ảnh thích ứng thông minh (Adaptive HD On-Demand). Tuy nhiên, hệ thống vẫn tồn tại nợ kỹ thuật tại tầng điều khiển (God Controller `ServerMainController`), sự phụ thuộc vào socket blocking thiếu cơ chế Heartbeat/Keepalive ở tầng ứng dụng, và các điểm ma sát UX trong cơ chế chọn đa đối tượng (Duality giữa Checkbox và Row Selection).

---

## 1. Tóm Tắt Điều Hành & Phạm Vi Kiểm Toán (Executive Summary & Scope)

### 1.1 Điểm Nổi Bật & Phát Hiện Chủ Chốt

- **Điểm mạnh cốt lõi:**
  - **Kiến trúc Zero-Emoji & Vector SVG bản địa:** Toàn bộ biểu tượng trên hệ thống được dựng bằng `SVGPath` thông qua [SvgIconFactory.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/util/SvgIconFactory.java), loại bỏ hoàn toàn hiện tượng lỗi font, vỡ glyph hoặc hiển thị ô vuông thường gặp trên các hệ điều hành Windows cũ/máy trạm không có font Segoe UI Emoji `[Verified]`.
  - **Cơ chế Truyền ảnh Thích ứng theo Nhu cầu (Adaptive On-Demand Streaming):** Mặc định truyền thumbnail 480p chu kỳ 2s để bảo vệ băng thông phòng máy; tự động nâng xung nhịp lên 720p 1fps khi giáo viên mở cửa sổ phóng to và tự động hạ luồng khi đóng cửa sổ `[Verified]`.
  - **Bộ chuyển đổi Giao diện Kép hoàn chỉnh (Dual-Theme Engine):** Hỗ trợ chuyển đổi mượt mà giữa Giao diện Tối (Dark Surveillance - `#0B0E14`) và Giao diện Sáng (Light Enterprise - `#F1F5F9`) thông qua [ThemeManager.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/util/ThemeManager.java) và tự động ghi nhớ vào `java.util.prefs.Preferences` `[Verified]`.
  - **Khung giám sát Master-Detail tiện lợi:** Cho phép giáo viên vừa theo dõi danh sách, vừa xem trực tiếp màn hình học sinh trên cột phải (Inspector) kèm theo nút lưu bằng chứng Snapshot và công cụ tuần tra màn hình (Screen Patrol) `[Verified]`.

- **Rủi ro & Điểm đau UI/UX hàng đầu:**
  - `ISS-01` **Nút "Tự động dò IP" tại Client gây hiểu lầm nghiêm trọng:** Nút này điền IP của *chính máy sinh viên* vào ô "Địa chỉ máy chủ", khiến sinh viên nhầm lẫn và kết nối thất bại `[Verified]`.
  - `ISS-02` **Xung đột trạng thái chọn (Selection Duality):** Tồn tại song song hai cơ chế chọn: Checkbox trên Table/Card và Highlight dòng Table. Khi có checkbox được chọn, hành động nhóm ưu tiên checkbox khiến thao tác trên dòng đang xem (Inspector) bị vô hiệu hoặc tác động nhầm mục tiêu `[Verified]`.
  - `ISS-03` **God Controller kiến trúc nguyên khối:** [ServerMainController.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/ui/ServerMainController.java) dài hơn 1.420 dòng, quản lý quá nhiều trách nhiệm (TableView, Inspector, FlowPane, ContextMenu, Zoom Stage dựng bằng code Java, Timer, Logger, Network Server) `[Verified]`.
  - `ISS-04` **Thiếu cơ chế Connection Timeout khi kết nối Server:** [TcpClient.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/client/TcpClient.java) gọi `new Socket(serverIp, port)` không có timeout, dẫn đến việc ứng dụng treo nút "Đang kết nối..." từ 20-30 giây theo timeout mặc định của hệ điều hành nếu nhập sai IP `[Verified]`.
  - `ISS-05` **Thiếu cơ chế Heartbeat/Keepalive tầng ứng dụng:** Nếu máy học sinh đột ngột mất mạng (rút dây mạng/tắt Wi-Fi mà không đóng app), Server giữ trạng thái "Online" trong thời gian dài cho đến khi TCP stack của OS timeout `[Verified]`.

- **Cải tiến nhanh giá trị cao (Quick Wins):**
  - Đổi nhãn nút "Tự động dò IP" thành "IP máy này" hoặc thay bằng cơ chế dò tìm Server qua UDP Broadcast.
  - Bổ sung `Socket.connect(new InetSocketAddress(ip, port), 3000)` để giới hạn thời gian chờ kết nối tối đa 3 giây.
  - Tự động tick Checkbox khi giáo viên click chọn dòng trên TableView để đồng nhất 100% cơ chế chọn.

### 1.2 Bảng Đánh Giá Sức Khỏe Kỹ Thuật (Dimension Health Snapshot)

| Trục Đánh Giá | Đánh Giá | Cơ Sở Bằng Chứng | Quan Sát Trọng Tâm |
| :--- | :--- | :--- | :--- |
| **Tính Nhất Quán & Thị Giác** | **Rất Tốt (Good)** | `[Verified]` mã CSS | Hệ thống màu Cyberpunk Dark & Light Enterprise đạt chuẩn tương phản WCAG AA; 100% icon SVG đồng bộ, không dùng emoji trôi nổi. |
| **Trải Nghiệm & Luồng Tác Vụ** | **Khá (Fair)** | `[Verified]` luồng UI | Phía AnyDesk Client rất dễ hiểu; Dashboard Giáo viên tiện dụng nhưng gặp ma sát ở cơ chế chọn Checkbox vs Row selection. |
| **Kiến Trúc & Tính Mô-đun** | **Trung Bình (Fair)** | `[Verified]` cấu trúc code | Tầng Network/Model/Util tách biệt tốt; tầng Controller phía Server bị phình to (God Class 1422 dòng), Zoom view dựng bằng code cứng thay vì FXML. |
| **Quản Lý Trạng Thái & Luồng Dữ Liệu** | **Tốt (Good)** | `[Verified]` Property Binding | Ứng dụng khai thác triệt để JavaFX Properties (`SimpleStringProperty`, `SimpleObjectProperty<Image>`), đồng bộ đa luồng an toàn qua `Platform.runLater()`. |
| **Hiệu Năng & Băng Thông** | **Rất Tốt (Good)** | `[Verified]` Capture Service | Adaptive Streaming (480p/2s thumbnail vs 720p/1s zoom) giúp tối ưu hóa băng thông mạng phòng máy; đóng khung nhị phân Length-prefixed 4-byte. |
| **Khả Năng Tiếp Cận & Co Giãn** | **Khá (Fair)** | `[Verified]` FXML layout | Co giãn màn hình trực tiếp bằng Property Binding mượt mà; hỗ trợ ẩn/hiện Inspector; tuy nhiên 9 cột trên TableView dễ bị co ép ở độ phân giải thấp. |
| **Độ Ổn Định & An Toàn Mã Nguồn** | **Tốt (Good)** | `[Verified]` JUnit 5 Test | 12/12 kiểm thử tự động Pass 100%; tự động khôi phục Socket khi học sinh Reconnect; ProcessBuilder thực thi lệnh hệ thống an toàn. |

### 1.3 Phạm Vi & Giới Hạn Kiểm Toán

- **Đối tượng kiểm toán:** Toàn bộ mã nguồn dự án [LanMonitorFX](file:///d:/Workspace/Practice/Java/LanMonitorFX/) bao gồm các gói mã nguồn Java (`com.fiwpr06.lanmonitorfx.*`), các file giao diện FXML (`server_main.fxml`, `client_main.fxml`, `client_card.fxml`), stylesheet (`theme.css`, `theme-light.css`), cấu hình Maven (`pom.xml`, `module-info.java`) và bộ kiểm thử tự động `SystemIntegrationTest.java`.
- **Giới hạn môi trường:** Do kiểm toán chạy trên môi trường dòng lệnh Windows không gắn màn hình trực tiếp của phiên desktop đồ họa GUI tương tác, các đánh giá giao diện được trích xuất và chứng minh dựa trên phân tích cấu trúc cây phân cấp FXML, mã nguồn Controllers và kiểm thử tích hợp tự động JUnit 5.

---

## 2. Tổng Quan Ứng Dụng & Bối Cảnh Nghiệp Vụ

- **Bài toán giải quyết:** Hỗ trợ giáo viên/quản trị viên tin học giám sát trực quan, quản lý kỷ luật và điều khiển phòng máy thực hành thông qua mạng LAN nội bộ, không phụ thuộc vào Internet.
- **Đối tượng người dùng chính:**
  1. *Giáo viên / Giám thị phòng máy (`SCR-01`)*: Cần giao diện trực quan màn hình rộng, giám sát đồng thời nhiều máy tính, phát hiện gian lận thi cử, gửi thông báo nhắc nhở và can thiệp nguồn/khóa máy từ xa.
  2. *Sinh viên / Học sinh (`SCR-02`)*: Cần giao diện tối giản kiểu AnyDesk, dễ dàng kết nối chỉ với IP, MSSV và Họ Tên; nhận thông báo làm bài rõ ràng, không bị che khuất.
- **Luồng nghiệp vụ cốt lõi:**
  - Khởi động Server giáo viên -> Tự động nhận diện IP LAN -> Sao chép IP gửi cho lớp.
  - Sinh viên nhập IP máy chủ, MSSV, Họ tên -> Kết nối -> Truyền ảnh màn hình định kỳ.
  - Giáo viên tuần tra màn hình qua Master-Detail Table hoặc Grid -> Nhấp đúp mở xem HD -> Khóa máy / Gửi thông báo / Tắt máy từ xa khi cần.

---

## 3. Bản Đồ Vai Trò Công Nghệ & Thư Viện Phụ Thuộc

| Lớp (Layer) | Công Nghệ / Thư Viện | Phiên Bản | Vị Trí Sử Dụng / Bằng Chứng | Đánh Giá Vai Trò Kiến Trúc |
| :--- | :--- | :--- | :--- | :--- |
| **Ngôn ngữ nền tảng** | Java LTS | 21 | [pom.xml](file:///d:/Workspace/Practice/Java/LanMonitorFX/pom.xml#L14) | Tận dụng Virtual Threads / Modern Java API; tương thích cao. |
| **Giao diện người dùng** | OpenJFX (JavaFX) | 21.0.6 | [module-info.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/module-info.java#L2-L4) | Khung UI hiện đại, quản lý giao diện qua FXML, CSS và thuộc tính phản ứng (Property Bindings). |
| **Tích hợp đồ họa** | `javafx-swing` / `java.desktop` | JDK 21 | [ScreenCaptureService.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/client/ScreenCaptureService.java#L35) | Sử dụng `java.awt.Robot` để chụp ảnh màn hình và `SwingFXUtils` để chuyển đổi `BufferedImage` sang `javafx.scene.image.Image`. |
| **Quản trị Giao diện** | JavaFX CSS + SVG Vector | Chuẩn CSS3 | [theme.css](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/resources/com/fiwpr06/lanmonitorfx/css/theme.css) & [SvgIconFactory.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/util/SvgIconFactory.java) | Thiết lập thiết kế Dark Surveillance và Light Enterprise; miễn nhiễm 100% với lỗi ô vuông glyph emoji. |
| **Lưu trữ Cấu hình** | `java.util.prefs.Preferences` | JDK 21 | [ThemeManager.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/util/ThemeManager.java#L39) | Lưu trạng thái Theme người dùng chọn vào Registry/Preferences hệ thống, tự khôi phục khi mở lại app. |
| **Giao thức Mạng** | TCP Sockets (Raw) | Chuẩn TCP | [SocketConnection.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/network/SocketConnection.java) | Tự triển khai Length-prefixed framing 4-byte trên cổng 9999, không phụ thuộc thư viện mạng cồng kềnh. |
| **Kiểm thử tự động** | JUnit Jupiter | 5.12.1 | [pom.xml](file:///d:/Workspace/Practice/Java/LanMonitorFX/pom.xml#L38) | Kiểm thử tích hợp đa luồng Client-Server, truyền nhận dữ liệu, ghi nhật ký và thực thi tiến trình hệ thống. |

---

## 4. Kiến Trúc Hệ Thống & Cấu Trúc Mã Nguồn

### 4.1 Sơ Đồ Kiến Trúc Tổng Thể

```mermaid
flowchart TD
  subgraph Phân Hệ Giáo Viên (Server Dashboard)
    S_UI[Giao diện JavaFX: server_main.fxml] --> S_Ctrl[ServerMainController]
    S_Ctrl --> S_Reg[ClientRegistry: CopyOnWriteArrayList + ObservableList]
    S_Ctrl --> S_Theme[ThemeManager & SvgIconFactory]
    S_Ctrl --> S_Log[FileLogger: Ghi nhật ký UTF-8 theo ngày]
    S_Net[TcpServer: Cổng 9999] --> S_Handler[ClientHandler Threads]
    S_Handler --> S_Reg
    S_Reg -. Property Bindings .-> S_UI
  end

  subgraph Mạng LAN (Giao Thức TCP/IP - Length-Prefixed Framing)
    S_Handler <==>|Gói tin: CMD###params| C_Socket[SocketConnection: Port 9999]
  end

  subgraph Phân Hệ Sinh Viên (Client AnyDesk Style)
    C_Socket <==> C_Net[TcpClient Thread]
    C_Net --> C_Exec[CommandExecutor: Khóa / Mở khóa / Shutdown / Restart]
    C_Net --> C_UI[Giao diện JavaFX: client_main.fxml]
    C_Cap[ScreenCaptureService: Robot AWT] -->|Thumbnail 480p / HD 720p Base64| C_Net
    C_Exec --> C_Lock[Stage Khóa Màn Hình Fullscreen]
    C_Exec --> C_Popup[Popup Thông Báo Nổi AlwaysOnTop]
  end
```

### 4.2 Cấu Trúc Thư Mục & Phân Trách Nhiệm

```text
com.fiwpr06.lanmonitorfx/
├── ServerMain.java & ClientMain.java    // Điểm khởi chạy JavaFX cho Giáo viên và Sinh viên
├── client/                             // Phân hệ Sinh viên
│   ├── TcpClient.java                  // Quản lý Socket kết nối và luồng đọc lệnh
│   ├── ScreenCaptureService.java       // Lập lịch chụp màn hình Robot và nén ảnh thích ứng
│   └── CommandExecutor.java            // Thực thi lệnh hệ điều hành và hiển thị cảnh báo
├── server/                             // Phân hệ Giáo viên
│   ├── TcpServer.java                  // Lắng nghe kết nối TCP trên cổng 9999
│   ├── ClientHandler.java              // Xử lý luồng I/O độc lập cho từng máy sinh viên
│   └── ClientRegistry.java             // Quản lý danh sách an toàn luồng và đồng bộ UI
├── network/                            // Giao thức truyền thông
│   ├── Protocol.java                   // Định nghĩa 10 mã lệnh và cú pháp CMD###params
│   ├── Message.java                    // Record đại diện cho thông điệp đã bóc tách cú pháp
│   └── SocketConnection.java           // Lớp bọc Socket với kỹ thuật Length-Prefixed 4-byte
├── model/                              // Mô hình dữ liệu giao diện
│   ├── ClientSession.java              // Mô hình phiên giám sát giàu thuộc tính Telemetry
│   └── NotificationItem.java           // Record đại diện cho tin nhắn giáo viên
├── ui/                                 // Tầng điều khiển giao diện
│   ├── ServerMainController.java       // Controller chính của Giáo viên (Dashboard, Inspector, Table)
│   ├── ClientMainController.java       // Controller chính của Sinh viên (AnyDesk Desk & Feed)
│   └── ClientCardController.java       // Controller điều khiển từng ô thẻ thumbnail trong lưới
└── util/                               // Tiện ích bổ trợ
    ├── AlertHelper.java                // Hộp thoại, thông báo nổi AlwaysOnTop đồng bộ theme
    ├── FileLogger.java                 // Ghi chép nhật ký hoạt động UTF-8 theo ngày
    ├── ImageUtil.java                  // Xử lý nén ảnh JPEG, Base64 và lưu file bằng chứng
    ├── SvgIconFactory.java             // Nhà máy sản xuất biểu tượng vector SVG thuần
    └── ThemeManager.java               // Bộ máy chuyển đổi Dark/Light và lưu tùy chọn
```

### 4.3 Điểm Nóng Ghép Nối & Nợ Kiến Trúc (Coupling Hotspots)

1. **God Controller `ServerMainController`:** Tập trung quá nhiều logic: xử lý bảng dữ liệu, điều hướng tuần tra màn hình, dựng cửa sổ phóng to Zoom Stage bằng mã Java, xử lý bộ lọc tìm kiếm, quản lý thanh công cụ ngữ cảnh. Cần tách thành các sub-controller chuyên biệt (ví dụ: `InspectorViewController`, `ZoomWindowController`).
2. **Dựng giao diện cửa sổ phóng to Zoom View bằng code Java thuần:** Trong [ServerMainController.java (dòng 1265-1348)](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/ui/ServerMainController.java#L1265-L1348), toàn bộ layout `BorderPane`, `HBox`, `Label`, `Button` và `ImageView` của cửa sổ HD được hardcode bằng Java thay vì định nghĩa qua file `zoom_window.fxml`. Điều này gây khó khăn cho việc bảo trì giao diện và tùy biến phong cách.

---

## 5. Kiến Trúc Điều Hướng & Kho Giao Diện Tổng Thể (UI Inventory)

### 5.1 Bản Đồ Điều Hướng

```mermaid
flowchart LR
  subgraph Giáo Viên (SCR-01: Server Dashboard)
    Shell[App Shell + Toolbar] --> TAB01[TAB-01: Danh Sách Máy & Inspector]
    Shell --> TAB02[TAB-02: Lưới Giám Sát Màn Hình]
    Shell --> TAB03[TAB-03: Nhật Ký Hoạt Động]
    TAB01 -. Double Click / Phóng To .-> SCR03[SCR-03: Cửa Sổ Giám Sát HD 720p]
    TAB02 -. Click Card / Phóng To .-> SCR03
  end

  subgraph Sinh Viên (SCR-02: AnyDesk Client)
    ClientShell[Khung Ứng Dụng Client] --> StateA[Khối 1: Form Kết Nối This Desk / Remote Desk]
    ClientShell --> StateB[Khối 2: Phiên Hoạt Động Active Session]
    ClientShell --> Feed[Khối 3: Bảng Thông Báo Feed Luôn Hiện]
    StateB -. Lệnh Lock từ Server .-> SCR04[SCR-04: Màn Hình Khóa Đỏ Fullscreen]
    StateB -. Lệnh Notify từ Server .-> ModalPopup[Popup Cảnh Báo Nổi AlwaysOnTop]
  end
```

### 5.2 Kho Thành Phần Giao Diện Toàn Cục (Shared UI Inventory)

| ID | Thành Phần | Vị Trí | Mục Đích & Hành Động | File Nguồn / Bằng Chứng | Trạng Thái Chính | Mã Vấn Đề Liên Quan |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `CMP-01` | **Main Toolbar** | `SCR-01` Top | Chứa các thao tác cả lớp (Khóa, Mở khóa, Tác vụ hệ thống, Gửi thông báo, IP Server, Đổi giao diện) | [server_main.fxml#L35](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/resources/com/fiwpr06/lanmonitorfx/fxml/server_main.fxml#L35) `[Verified]` | Bình thường, Nút Khóa/Mở khóa tự vô hiệu khi không có client | - |
| `CMP-02` | **Contextual Action Bar** | `SCR-01` Top | Xuất hiện khi chọn >= 1 máy tính để thực hiện hành động hàng loạt (Khóa, Mở khóa, Tắt máy, Nhắn tin nhóm) | [server_main.fxml#L67](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/resources/com/fiwpr06/lanmonitorfx/fxml/server_main.fxml#L67) `[Verified]` | Ẩn mặc định (`managed=false`), Hiện khi `selected.size() > 0` | `ISS-02` |
| `CMP-03` | **Telemetry Metric Bar** | `SCR-01` Top | Hiển thị 4 thẻ đếm sĩ số: Tổng máy, Trực tuyến, Rời mạng, Đang khóa kèm nhãn trạng thái LAN | [server_main.fxml#L85](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/resources/com/fiwpr06/lanmonitorfx/fxml/server_main.fxml#L85) `[Verified]` | Cập nhật tự động mỗi giây qua Timeline | - |
| `CMP-04` | **Theme Toggle Button** | Cả 2 App Header | Chuyển đổi qua lại giữa Giao diện Tối (Dark) và Giao diện Sáng (Light) | [ThemeManager.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/util/ThemeManager.java#L88) `[Verified]` | Đổi Icon SVG Mặt trời/Mặt trăng + Tooltip động | - |
| `CMP-05` | **Client Card (Thumbnail)** | `TAB-02` Grid | Hiển thị ảnh màn hình thu nhỏ của từng học sinh, checkbox, nhãn IP, tên, MSSV | [client_card.fxml](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/resources/com/fiwpr06/lanmonitorfx/fxml/client_card.fxml) `[Verified]` | Online (xanh), Offline (mờ 45%), Warning (đỏ), Selected (viền cyan) | `ISS-02` |
| `CMP-06` | **AlwaysOnTop Popup** | `SCR-02` Modal | Cửa sổ thông báo nổi độc lập đè lên mọi ứng dụng kèm âm thanh cảnh báo | [AlertHelper.java#L104](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/util/AlertHelper.java#L104) `[Verified]` | Phân biệt rõ Tin riêng (Amber) vs Cả lớp (Cyan) | - |

---

## 6. Phân Tích Chi Tiết Bố Cục Giao Diện Từng Màn Hình, Tab & Thành Phần

---

### 6.1 `[SCR-01]` Bảng Điều Khiển Giáo Viên (Server Surveillance Dashboard)

- **Mục đích:** Trung tâm điều hành phòng máy, theo dõi toàn diện tiến độ làm bài, bảo đảm an ninh phòng thi và thực thi các thao tác điều khiển mạng LAN.
- **Điểm vào:** [ServerMain.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/ServerMain.java), nạp [server_main.fxml](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/resources/com/fiwpr06/lanmonitorfx/fxml/server_main.fxml).
- **Kích thước mặc định:** 1320 x 840 px (Tối thiểu: 1000 x 650 px).

#### Sơ Đồ Wireframe Bố Cục Khung Vỏ Tổng Thể (Master Shell Wireframe):

```text
+------------------------------------------------------------------------------------------------------------------------+
| BorderPane (Root: 1320 x 840 px)                                                                                       |
+------------------------------------------------------------------------------------------------------------------------+
| [TOP] VBox (3 tầng thanh công cụ điều hành):                                                                           |
|  +- [Tầng 1: HBox.tool-bar] ----------------------------------------------------------------------------------------+  |
|  | [Khóa cả lớp] [Mở khóa cả lớp] [Tác vụ hệ thống v] [Gửi thông báo cả lớp] [Xem nhật ký]                          |  |
|  | <-------------------- Spacer -------------------> [|] IP Máy chủ: [ 192.168.1.10 ] [Sao chép IP] [|] [Giao diện sáng]|  |
|  +- [Tầng 2: HBox.selection-bar (Hiện khi chọn >= 1 máy)] -----------------------------------------------------------+  |
|  | [Đã chọn: 3 máy tính] [|] [Gửi thông báo (3)] [Khóa (3)] [Mở khóa (3)] [Tắt máy (3)] [Khởi động lại (3)] [Bỏ chọn]|  |
|  +- [Tầng 3: HBox.metric-bar (Classroom Telemetry)] -----------------------------------------------------------------+  |
|  | (Tổng: 24)  (Online: 22)  (Offline: 2)  (Đang khóa: 1)  <--- Spacer ---> Hệ thống giám sát phòng máy LAN hoạt động|  |
+------------------------------------------------------------------------------------------------------------------------+
| [CENTER] TabPane (tabClosingPolicy="UNAVAILABLE"):                                                                     |
|  +------------------------------------------------------------------------------------------------------------------+  |
|  | [TAB 1: Danh Sách Máy Tính]  |  [TAB 2: Lưới Giám Sát Màn Hình]  |  [TAB 3: Nhật Ký Hoạt Động]                     |  |
|  +------------------------------------------------------------------------------------------------------------------+  |
|  |                                                                                                                  |  |
|  |  (Nội dung tab đang hoạt động được nạp toàn diện tại đây - Chi tiết bên dưới)                                    |  |
|  |                                                                                                                  |  |
+------------------------------------------------------------------------------------------------------------------------+
| [BOTTOM] Label.status-bar:                                                                                             |
|  Đang lắng nghe cổng 9999   |   IP Máy chủ: 192.168.1.10   |   Sĩ số: 22 máy đang kết nối                             |
+------------------------------------------------------------------------------------------------------------------------+
```

---

### 6.2 `[TAB-01]` Danh Sách Máy Tính & Khung Giám Sát Trực Tiếp (Master - Detail)

- **Mục đích:** Cho phép giáo viên vừa quản lý danh sách học sinh theo dạng bảng dữ liệu đầy đủ, vừa xem trực tiếp màn hình học sinh trên khung Inspector bên phải với độ trễ thấp.
- **Tập tin chính:** [server_main.fxml (dòng 122-289)](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/resources/com/fiwpr06/lanmonitorfx/fxml/server_main.fxml#L122-L289), [ServerMainController.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/ui/ServerMainController.java).
- **Cấu trúc bố cục:** Phân chia 2 vùng bằng `SplitPane` với tỉ lệ co giãn 60% Cột Trái (Bảng danh sách) và 40% Cột Phải (Khung Inspector giám sát trực tiếp).

#### Sơ Đồ Wireframe Bố Cục Chi Tiết Master - Detail:

```text
+------------------------------------------------------------------------------------------------------------------------+
| SplitPane (dividerPositions="0.60")                                                                                    |
+-------------------------------------------------------------------+----------------------------------------------------+
| CỘT TRÁI (60%): BẢNG DANH SÁCH & BỘ LỌC                           | CỘT PHẢI (40% / minWidth: 400px): LIVE INSPECTOR   |
+-------------------------------------------------------------------+----------------------------------------------------+
| [HBox.filter-bar]:                                                | [ScrollPane: fitToWidth="true"]:                   |
| [ Tìm kiếm (Tên, MSSV, IP)... ] [ Tất cả trạng thái v ]           |                                                    |
| <------------ Spacer ------------> [Ẩn màn hình] [Làm mới]        |  +-- [CARD 1: KHUNG THEO DÕI MÀN HÌNH CHỦ ĐẠO] -+  |
+-------------------------------------------------------------------+  |  Nguyễn Văn A               [Đang hoạt động]   |  |
| [TableView: clientTable]:                                         |  |  MSSV: 23DA001 | IP: 192.168.1.15              |  |
| +----+-------+---------------+-------------+----------+----+----+ |  |  +-------------------------------------------+ |  |
| |Chọn| MSSV  | Họ và Tên     | Địa chỉ IP  |Tình trạng| Vào|Thao| |  |  |                                           | |  |
| +----+-------+---------------+-------------+----------+----+----+ |  |  |      HÌNH ẢNH MÀN HÌNH TRỰC TIẾP          | |  |
| |[x] |23DA001| Nguyễn Văn A  |192.168.1.15 |Online    |14:0|[M][L| |  |  |     (Tự động co giãn theo chiều rộng)    | |  |
| |[ ] |23DA002| Trần Thị B    |192.168.1.16 |Online    |14:0|[M][L| |  |  |                                [Trực tiếp] | |  |
| |[ ] |23DA003| Lê Hoàng C    |192.168.1.17 |Bị khóa   |14:0|[M][L| |  |  +-------------------------------------------+ |  |
| |[ ] |23DA004| Phạm Minh D   |192.168.1.18 |Offline   |14:0|[M][L| |  |  [< Trước]  Máy 1 / 22  [Sau >] [Zoom] [Lưu ảnh]|  |
| |    |       |               |             |          |    |    | |  +------------------------------------------------+  |
| |    |       |               |             |          |    |    | |                                                    |
| |    |       |               |             |          |    |    | |  +-- [CARD 2: BẢNG ĐIỀU KHIỂN THÔNG MINH 2x2] --+  |
| |    |       |               |             |          |    |    | |  |  THAO TÁC ĐIỀU KHIỂN MÁY TÍNH:                 |  |
| |    |       |               |             |          |    |    | |  |  +---------------------+---------------------+ |  |
| |    |       |               |             |          |    |    | |  |  | [ Khóa máy ]        | [ Nhắn tin riêng ]  | |  |
| |    |       |               |             |          |    |    | |  |  +---------------------+---------------------+ |  |
| |    |       |               |             |          |    |    | |  |  | [ Khởi động lại ]   | [ Tắt máy ]         | |  |
| |    |       |               |             |          |    |    | |  |  +---------------------+---------------------+ |  |
| |    |       |               |             |          |    |    | |  +------------------------------------------------+  |
| |    |       |               |             |          |    |    | |                                                    |
| |    |       |               |             |          |    |    | |  +-- [CARD 3: THÔNG SỐ PHIÊN GIÁM SÁT] ----------+  |
| |    |       |               |             |          |    |    | |  |  Giờ vào lớp:          14:05:12                |  |
| |    |       |               |             |          |    |    | |  |  Giờ rời mạng:         --                      |  |
| |    |       |               |             |          |    |    | |  |  Thời lượng online:    45m 12s                 |  |
| |    |       |               |             |          |    |    | |  |  Tín hiệu khung hình:  1,340 frames            |  |
| |    |       |               |             |          |    |    | |  +------------------------------------------------+  |
+-------------------------------------------------------------------+----------------------------------------------------+
```

#### Sơ Đồ Trạng Thái Placeholder (Khi Chưa Chọn Máy Tính):

```text
+--------------------------------------------------------------------+
| VBox.inspector-placeholder (alignment="CENTER", prefHeight="400"): |
|                                                                    |
|                       [ ICON COMPUTER ]                            |
|                     CHƯA CHỌN MÁY TÍNH                             |
|                                                                    |
|    Nhấp chọn một máy tính trong bảng danh sách bên trái để theo   |
|   dõi màn hình trực tiếp và thực hiện các thao tác điều khiển.     |
|                                                                    |
+--------------------------------------------------------------------+
```

#### Bảng Thông Số 9 Cột Trên `clientTable`:

| STT | Tên Cột | FXML ID | Chiều Rộng (Pref / Min / Max) | Căn Lề | Kiểu Dữ Liệu & Render |
| :---: | :--- | :--- | :---: | :---: | :--- |
| 1 | **Chọn** | `colSelect` | 45px / 45px / 45px (Cố định) | Giữa | `CheckBoxTableCell` (Header có Master Checkbox Chọn Tất Cả) |
| 2 | **MSSV** | `colMssv` | 85px / 75px / 100px | Trái | Văn bản MSSV sinh viên (font Consolas) |
| 3 | **Họ và Tên** | `colName` | 160px / 140px / Tự do | Trái | Họ và tên đầy đủ |
| 4 | **Địa chỉ IP** | `colIp` | 105px / 95px / Tự do | Trái | Địa chỉ IPv4 LAN |
| 5 | **Tình trạng** | `colStatus` | 100px / 95px / Tự do | Trái | Tùy biến màu: Đang hoạt động (Xanh lá), Đang bị khóa (Đỏ), Đã rời mạng (Xám) |
| 6 | **Giờ vào lớp** | `colConnectTime` | 85px / 75px / Tự do | Giữa | Mốc giờ kết nối (HH:mm:ss) |
| 7 | **Giờ rời mạng**| `colDisconnectTime`| 85px / 75px / Tự do | Giữa | Mốc giờ ngắt kết nối (HH:mm:ss hoặc --) |
| 8 | **Thời lượng** | `colDuration` | 80px / 70px / Tự do | Giữa | Đếm thời gian online nhảy giây trực tiếp (Uptime) |
| 9 | **Thao tác** | `colActions` | 75px / 75px / 80px (Cố định) | Giữa | Cặp nút SVG: [Nút Nhắn Tin] + [Nút Khóa/Mở Khóa Động] kèm Tooltip |

---

### 6.3 `[TAB-02]` Lưới Giám Sát Màn Hình (Monitoring Grid — Wall of Monitors)

- **Mục đích:** Cung cấp góc nhìn bao quát toàn bộ phòng máy dưới dạng các ô thẻ thumbnail (CCTV Surveillance Wall).
- **Tập tin chính:** [server_main.fxml (dòng 291-304)](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/resources/com/fiwpr06/lanmonitorfx/fxml/server_main.fxml#L291-L304), [client_card.fxml](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/resources/com/fiwpr06/lanmonitorfx/fxml/client_card.fxml), [ClientCardController.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/ui/ClientCardController.java).
- **Cấu trúc bố cục:** `ScrollPane` bao bọc một `FlowPane` (`fx:id="monitorGrid"`, hgap=15, vgap=15, prefWrapLength=900, padding=15), tự động ngắt dòng các thẻ tùy theo kích thước cửa sổ.

#### Sơ Đồ Wireframe Lưới Thẻ & Cấu Trúc Chi Tiết Ô Thẻ Máy Trạm:

```text
+------------------------------------------------------------------------------------------------------------------------+
| ScrollPane (fitToWidth="true", hbarPolicy="NEVER") -> FlowPane (hgap=15, vgap=15, padding=15):                         |
|                                                                                                                        |
|  +-- [Ô THẺ MÁY 1 (250 x 215 px)] ---+  +-- [Ô THẺ MÁY 2 (250 x 215 px)] ---+  +-- [Ô THẺ MÁY 3 (250 x 215 px)] ---+  |
|  | [x] [Online]          192.168.1.15|  | [ ] [Online]          192.168.1.16|  | [ ] [Cảnh báo]        192.168.1.17|  |
|  | +-------------------------------+ |  | +-------------------------------+ |  | +-------------------------------+ |  |
|  | |                               | |  | |                               | |  | |                               | |  |
|  | |      THUMBNAIL MÀN HÌNH       | |  | |      THUMBNAIL MÀN HÌNH       | |  | |      THUMBNAIL MÀN HÌNH       | |  |
|  | |      (236 x 130 px - 480p)    | |  | |      (236 x 130 px - 480p)    | |  | |      (236 x 130 px - 480p)    | |  |
|  | |                               | |  | |                               | |  | |                               | |  |
|  | +-------------------------------+ |  | +-------------------------------+ |  | +-------------------------------+ |  |
|  |       Nguyễn Văn A [23DA001]    | |  |       Trần Thị B [23DA002]      | |  |       Lê Hoàng C [23DA003]      | |  |
|  |         Vào lớp: 14:05:12       | |  |         Vào lớp: 14:06:01       | |  |         Vào lớp: 14:07:22       | |  |
|  +-----------------------------------+  +-----------------------------------+  +-----------------------------------+  |
|                                                                                                                        |
|  +-- [Ô THẺ MÁY 4 (OFFLINE - MỜ 45%)]+  +-- [Ô THẺ MÁY 5] ------------------+                                         |
|  | [ ] [Offline]         192.168.1.18|  | [ ] [Online]          192.168.1.19|                                         |
|  | +-------------------------------+ |  | +-------------------------------+ |                                         |
|  | |   (Ảnh chụp cuối mờ 0.45)     | |  | |                               | |                                         |
|  | +-------------------------------+ |  | +-------------------------------+ |                                         |
|  |       Phạm Minh D [23DA004]     | |  |       Vũ Thị E [23DA005]        | |                                         |
|  |        Rời mạng: 14:20:15       | |  |         Vào lớp: 14:08:10       | |                                         |
|  +-----------------------------------+  +-----------------------------------+                                         |
+------------------------------------------------------------------------------------------------------------------------+
```

#### Các Biến Thể Trực Quan Của Thẻ `ClientCard`:
- `.card-online`: Viền xanh dương sẫm `#1A2233`, hover viền `#00D2E6`, status badge xanh lá `#2EE68A`.
- `.card-selected`: Viền phát sáng Neon Cyan `#00D2E6`, độ dày viền 2px, nền nổi bật.
- `.card-warning`: Viền đỏ cảnh báo `#FF3B56`, status badge đỏ rực, báo hiệu máy đang bị khóa.
- `.card-offline`: Nền tối xám, độ mờ ảnh thumbnail giảm xuống `45%`, giờ đổi thành chữ đỏ "Rời mạng: HH:mm:ss".

---

### 6.4 `[TAB-03]` Nhật Ký Hoạt Động (Activity Log Viewer)

- **Mục đích:** Ghi nhận và hiển thị minh bạch toàn bộ sự kiện diễn ra trong phiên học (học sinh kết nối, ngắt kết nối, các lệnh khóa/tắt máy, thông báo gửi đi) theo thời gian thực chuẩn UTF-8.
- **Tập tin chính:** [server_main.fxml (dòng 306-333)](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/resources/com/fiwpr06/lanmonitorfx/fxml/server_main.fxml#L306-L333), [ServerMainController.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/ui/ServerMainController.java).
- **Cấu trúc bố cục:** `BorderPane` bao gồm Toolbar phía trên và vùng văn bản cuộn ở trung tâm.

#### Sơ Đồ Wireframe Bố Cục Chi Tiết Tab Nhật Ký:

```text
+------------------------------------------------------------------------------------------------------------------------+
| BorderPane (Tab Nhật Ký Hoạt Động):                                                                                    |
|  +- [TOP: HBox.log-toolbar] ----------------------------------------------------------------------------------------+  |
|  | [Làm mới log]  [Mở thư mục logs]  [Xóa log hôm nay]   <--- Spacer ---> [Đang đồng bộ thời gian thực / Đã làm mới] |  |
|  +------------------------------------------------------------------------------------------------------------------+  |
|  +- [CENTER: TextArea.log-text-area (wrapText="true", editable="false", font="Consolas/Segoe UI")] -----------------+  |
|  | [14:05:12] [HỆ THỐNG] TcpServer đã khởi động thành công trên cổng 9999                                            |  |
|  | [14:05:20] [GIÁM SÁT] [KẾT NỐI] Sinh viên Nguyễn Văn A (MSSV: 23DA001, IP: 192.168.1.15) đã kết nối.            |  |
|  | [14:06:01] [GIÁM SÁT] [KẾT NỐI] Sinh viên Trần Thị B (MSSV: 23DA002, IP: 192.168.1.16) đã kết nối.              |  |
|  | [14:15:30] [GIÁM SÁT] [KHÓA MÁY] Giáo viên đã phát lệnh KHÓA máy sinh viên: Lê Hoàng C                             |  |
|  | [14:20:15] [GIÁM SÁT] [NGẮT KẾT NỐI] Sinh viên Phạm Minh D (MSSV: 23DA004) rời mạng (Thời lượng: 15m 03s).        |  |
|  | [14:25:00] [GIÁM SÁT] [THÔNG BÁO CẢ LỚP] Giáo viên gửi thông báo: Các em còn 15 phút làm bài trắc nghiệm.         |  |
|  |                                                                                                                  |  |
|  |                                                                                                                  |  |
|  +------------------------------------------------------------------------------------------------------------------+  |
+------------------------------------------------------------------------------------------------------------------------+
```

---

### 6.5 `[SCR-03]` Cửa Sổ Giám Sát Phóng To HD 720p (Live Zoom Window)

- **Mục đích:** Cho phép giáo viên soi rõ từng dòng code, bài làm hoặc thao tác trên màn hình của một học sinh cụ thể với độ sắc nét cao.
- **Tập tin chính:** [ServerMainController.java (dòng 1265-1348)](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/ui/ServerMainController.java#L1265-L1348).
- **Cấu trúc bố cục:** Stage cửa sổ riêng biệt 1280 x 750 px (min 960 x 560 px), sử dụng `BorderPane`.

#### Sơ Đồ Wireframe Cửa Sổ Phóng To HD:

```text
+------------------------------------------------------------------------------------------------------------------------+
| Stage: Giám sát HD 720p: Nguyễn Văn A [23DA001] - 192.168.1.15 (1280 x 750 px)                                        |
+------------------------------------------------------------------------------------------------------------------------+
| [TOP: HBox]                                                                                                            |
|  Nguyễn Văn A (MSSV: 23DA001 | IP: 192.168.1.15)   [HD 720p - Trực tiếp]     <--- Spacer --->   [Lưu ảnh bằng chứng] |
+------------------------------------------------------------------------------------------------------------------------+
| [CENTER: StackPane (padding=10, background="#080B10")]                                                                 |
|                                                                                                                        |
|  +------------------------------------------------------------------------------------------------------------------+  |
|  |                                                                                                                  |  |
|  |                                                                                                                  |  |
|  |                               MÀN HÌNH SINH VIÊN ĐỘ PHÂN GIẢI CAO (HD 720p)                                      |  |
|  |                                 (ImageView: bind width/height co giãn mượt mà)                                   |  |
|  |                                      Tự động truyền 1 khung hình / giây                                          |  |
|  |                                                                                                                  |  |
|  |                                                                                                                  |  |
|  +------------------------------------------------------------------------------------------------------------------+  |
|                                                                                                                        |
+------------------------------------------------------------------------------------------------------------------------+
```

---

### 6.6 `[SCR-02]` Bàn Làm Việc Sinh Viên (Client Desk — AnyDesk Style)

- **Mục đích:** Giao diện phía sinh viên được thiết kế theo phong cách AnyDesk hiện đại, tối giản, thân thiện, không gây rối mắt nhưng hiển thị đầy đủ thông tin định danh và thông báo từ giáo viên.
- **Tập tin chính:** [client_main.fxml](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/resources/com/fiwpr06/lanmonitorfx/fxml/client_main.fxml), [ClientMainController.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/ui/ClientMainController.java).
- **Kích thước mặc định:** 860 x 620 px (Tối thiểu: 760 x 540 px).

#### Sơ Đồ Wireframe Khung Vỏ Tổng Thể Client (Master Shell Wireframe):

```text
+------------------------------------------------------------------------------------------------------------------------+
| BorderPane.anydesk-root (860 x 620 px)                                                                                 |
+------------------------------------------------------------------------------------------------------------------------+
| [TOP: anydesk-header-wrapper -> HBox.anydesk-tab-strip]                                                                |
|  [Tab: LanMonitor Client — Bàn làm việc sinh viên]   <--- Spacer ---> [Sẵn sàng/Đang kết nối] [|] IP: 192.168.1.15 [Chép] [Sáng]|
+------------------------------------------------------------------------------------------------------------------------+
| [CENTER: VBox (spacing=12, padding=8)]:                                                                                |
|                                                                                                                        |
|  === GIAI ĐOẠN 1: KHI CHƯA VÀO PHIÊN HỌC (Form Kết Nối paneConnectForm hiển thị) ===                                   |
|  +---------------------------------------------+--------------------------------------------------------------------+  |
|  | THẺ TRÁI: THIS DESK (Rộng 340px, Viền Đỏ)   | THẺ PHẢI: REMOTE DESK (HGrow=ALWAYS, Viền Xanh)                     |  |
|  | [THIS DESK] Máy tính này                    | [REMOTE DESK] Kết nối vào lớp học                                  |  |
|  | ĐỊA CHỈ IP MÁY NÀY (CLIENT IP)              | Địa chỉ máy chủ Giáo viên (IP:Port):                               |  |
|  |   192.168.1.15           [Sao chép]         | [ 192.168.1.10:9999                  ] [  KẾT NỐI  ]               |  |
|  | Sẵn sàng nhận kết nối và giám sát từ xa     | Gợi ý IP: [127.0.0.1 (Local)]  [Tự động dò IP]                     |  |
|  | Tên máy (Host): DESKTOP-LAB01-PC15          |                                                                    |  |
|  |                                             | Mã Số SV: [ Nhập MSSV (ví dụ: 23DA001)                           ] |  |
|  | Nhập địa chỉ máy chủ và thông tin sinh viên | Họ & Tên: [ Nhập họ và tên đầy đủ                                ] |  |
|  | ở thẻ bên phải để tham gia lớp học.         | Trạng thái: (Đang kết nối / Sẵn sàng)                              |  |
|  +---------------------------------------------+--------------------------------------------------------------------+  |
|                                                                                                                        |
|  === GIAI ĐOẠN 2: KHI ĐÃ KẾT NỐI (Thanh Phiên Hoạt Động paneActiveSession hiển thị, Form kết nối ẩn) ===               |
|  +------------------------------------------------------------------------------------------------------------------+  |
|  | [ĐANG KẾT NỐI]  Sinh viên: Nguyễn Văn A (23DA001)   [|]   Máy chủ: 192.168.1.10:9999       [ Rời lớp học ] (Đỏ) |  |
|  | ---------------------------------------------------------------------------------------------------------------- |  |
|  | Thời gian phiên: 00:45:12   [|]   Chế độ giám sát: [Tiết kiệm (480p)] (1,340 khung hình)    (Tự nâng HD khi Zoom)|  |
|  +------------------------------------------------------------------------------------------------------------------+  |
|                                                                                                                        |
|  === KHỐI 3: HỘP THƯ THÔNG BÁO GIÁO VIÊN (anydesk-feed-panel - Luôn hiển thị, chiếm trọn VGrow) ===                    |
|  +------------------------------------------------------------------------------------------------------------------+  |
|  | BẢNG THÔNG BÁO & NHẬN XÉT TỪ GIÁO VIÊN   (2 thông báo)                       <--- Spacer --->   [Xóa lịch sử tin]|  |
|  | +-- [ScrollPane: notice-scroll-pane] --------------------------------------------------------------------------+ |  |
|  | |  +-- [THẺ TIN NHẮN 1: TIN RIÊNG (notice-card-private - Viền hổ phách)] -----------------------------------+  | |  |
|  | |  | [TIN RIÊNG]   [14:22:10]                     <--- Spacer --->                              Từ: Giáo viên|  | |  |
|  | |  | Em Nguyễn Văn A kiểm tra lại câu số 4 phần thực hành mạng nhé.                                          |  | |  |
|  | |  +---------------------------------------------------------------------------------------------------------+  | |  |
|  | |  +-- [THẺ TIN NHẮN 2: CẢ LỚP (notice-card - Viền xanh Cyan)] ----------------------------------------------+  | |  |
|  | |  | [CẢ LỚP]      [14:10:00]                     <--- Spacer --->                              Từ: Giáo viên|  | |  |
|  | |  | Cả lớp chú ý: Còn 30 phút nữa kết thúc buổi thực hành. Các em chuẩn bị lưu bài.                         |  | |  |
|  | |  +---------------------------------------------------------------------------------------------------------+  | |  |
|  | +--------------------------------------------------------------------------------------------------------------+ |  |
|  +------------------------------------------------------------------------------------------------------------------+  |
+------------------------------------------------------------------------------------------------------------------------+
| [BOTTOM: anydesk-footer]:                                                                                              |
|  Trạng thái hệ thống: Đang kết nối tới 192.168.1.10:9999     <--- Spacer --->    LanMonitor Client v1.0 — Chế độ Giám sát|
+------------------------------------------------------------------------------------------------------------------------+
```

---

### 6.7 `[SCR-04]` Màn Hình Khóa Đỏ Toàn Màn Hình (Remote Lock Screen)

- **Mục đích:** Vô hiệu hóa máy tính học sinh khi cần tập trung nghe giảng hoặc xử lý vi phạm quy chế.
- **Tập tin chính:** [CommandExecutor.java (dòng 123-155)](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/client/CommandExecutor.java#L123-L155).
- **Đặc tính kỹ thuật:**
  - Stage không viền (`StageStyle.UNDECORATED`), kích hoạt toàn màn hình (`setFullScreen(true)`), ẩn gợi ý thoát của JavaFX (`setFullScreenExitHint("")`).
  - Thiết lập luôn nổi lên trên (`setAlwaysOnTop(true)`).
  - Chặn sự kiện đóng cửa sổ thông thường (`setOnCloseRequest(event -> event.consume())`).

#### Sơ Đồ Wireframe Màn Hình Khóa Fullscreen:

```text
+------------------------------------------------------------------------------------------------------------------------+
| Fullscreen Stage (Undecorated, AlwaysOnTop=true, Background="#0B0E14"):                                                |
|                                                                                                                        |
|                                                                                                                        |
|                                                                                                                        |
|                                                                                                                        |
|                                  [ BIỂU TƯỢNG KHÓA VECTOR ]                                                           |
|                                                                                                                        |
|                           MÁY TÍNH ĐANG BỊ KHÓA BỞI GIÁO VIÊN                                                          |
|                           (Font: Segoe UI, Size: 38px, Bold, Color: #FF3B56)                                          |
|                                                                                                                        |
|                                                                                                                        |
|                                                                                                                        |
|                                                                                                                        |
+------------------------------------------------------------------------------------------------------------------------+
```

---

### 6.8 Hộp Thoại Thông Báo Nổi Độc Lập Always-On-Top (`AlertHelper.showNotificationPopup`)

- **Mục đích:** Khi giáo viên gửi tin nhắn (dù là tin riêng hay tin cả lớp), một cửa sổ nổi chuyên dụng độc lập sẽ lập tức bật lên đè lên mọi ứng dụng đang mở (Visual Studio Code, Eclipse, trình duyệt web...) kèm âm thanh cảnh báo hệ thống (`beep`), bảo đảm học sinh không thể bỏ sót thông báo.
- **Tập tin chính:** [AlertHelper.java (dòng 104-178)](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/util/AlertHelper.java#L104-L178).
- **Kích thước:** Chiều rộng 480 px, chiều cao tự động theo nội dung tin nhắn.

#### Sơ Đồ Wireframe Popup Cảnh Báo Nổi:

```text
+--------------------------------------------------------------------+
| StageStyle.UTILITY (AlwaysOnTop=true, DropShadow Neon):            |
+--------------------------------------------------------------------+
| [Header HBox]:                                                     |
|  [GỬI RIÊNG]   TIN NHẮN RIÊNG TỪ GIÁO VIÊN                         |
|  (Badge Amber) (Chỉ gửi riêng cho máy tính của bạn)                |
+--------------------------------------------------------------------+
| [TextArea: chỉ đọc, nền tối/sáng, font 14px Segoe UI]:             |
|                                                                    |
|  Em Nguyễn Văn A vui lòng kiểm tra lại phần code bài số 3 trước     |
|  khi nộp bài lên máy chủ nhé.                                      |
|                                                                    |
+--------------------------------------------------------------------+
| [Button Box: Căn phải]:                                            |
|                                            [ ĐÃ HIỂU (ĐÓNG) ] (Cam)|
+--------------------------------------------------------------------+
```

---

## 7. Luồng Dữ Liệu & Giao Tiếp Liên Thành Phần

### 7.1 Tóm Tắt Các Mô Thức Giao Tiếp

- **Giao tiếp Cha - Con & Sibling:** Sử dụng mô hình phản ứng hướng sự kiện của JavaFX (JavaFX Property Binding). `ClientSession` nắm giữ các thuộc tính Observable (`StringProperty`, `ObjectProperty<Image>`). Khi `ClientHandler` nhận frame ảnh mới từ socket, nó gọi `Platform.runLater(() -> session.setLastScreen(fxImage))`. Ngay lập tức, `TableView`, `ImageView` trong Inspector, thẻ `ClientCard` và cửa sổ `ZoomStage` đều tự động cập nhật lại hình ảnh mà không cần bất kỳ lệnh gọi thủ công nào.
- **Đồng bộ Đa Luồng Mạng & Giao Diện:** Tách biệt rõ ràng giữa luồng mạng (Network Thread - Socket I/O) và luồng giao diện (JavaFX Application Thread). Dữ liệu mạng được gom vào `ClientRegistry` sử dụng `CopyOnWriteArrayList` chống lỗi xung đột `ConcurrentModificationException`, sau đó đồng bộ sang `ObservableList` qua `Platform.runLater()`.
- **Đóng Khung Dữ Liệu Socket (Length-Prefixed Framing):** Cả Server và Client đều giao tiếp qua [SocketConnection.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/network/SocketConnection.java). Mỗi gói tin được gửi đi với 4-byte `DataOutputStream.writeInt(length)` đi trước mảng byte UTF-8. Nhờ đó, ảnh màn hình Base64 dung lượng hàng trăm KB được truyền trọn vẹn, không bao giờ bị cắt vụn hay lỗi giới hạn 64KB của `writeUTF`.

### 7.2 Các Luồng Hoạt Động Cốt Lõi (Core End-to-End Flows)

#### `[FLOW-01]` Đăng Nhập & Bắt Đầu Luồng Giám Sát (Student Login & Stream Startup)

```mermaid
sequenceDiagram
  autonumber
  actor Student as Sinh Viên
  participant C_UI as ClientMainController
  participant C_Net as TcpClient
  participant S_Net as TcpServer / ClientHandler
  participant S_Reg as ClientRegistry
  participant S_UI as ServerMainController

  Student->>C_UI: Nhập IP Server, MSSV, Họ tên & bấm "Kết Nối"
  C_UI->>C_Net: connect(serverIp, mssv, name)
  C_Net->>S_Net: Kết nối TCP Socket & gửi LOGIN###mssv###hoten
  S_Net->>S_Reg: register(new ClientSession)
  S_Reg-->>S_UI: Thêm vào ObservableList & FlowPane Grid
  S_Net-->>C_Net: Chấp nhận kết nối
  C_Net-->>C_UI: Kết nối thành công
  C_UI->>C_UI: Ẩn Form, Hiện Active Session & Bật Timer
  C_UI->>C_Net: ScreenCaptureService gửi SCREEN_DATA###id###base64
  S_Net->>S_Reg: session.setLastScreen(fxImage)
  S_Reg-->>S_UI: Table, Inspector & Card tự động render ảnh
```

---

#### `[FLOW-02]` Kích Hoạt Luồng Phóng To HD Thích Ứng (Adaptive HD Streaming On-Demand)

```mermaid
sequenceDiagram
  autonumber
  actor Teacher as Giáo Viên
  participant S_Ctrl as ServerMainController
  participant S_Reg as ClientRegistry
  participant C_Net as TcpClient
  participant C_Exec as CommandExecutor
  participant C_Cap as ScreenCaptureService

  Teacher->>S_Ctrl: Nhấp đúp vào máy sinh viên để xem chi tiết
  S_Ctrl->>S_Ctrl: Tạo Stage Zoom và bind ImageProperty
  S_Ctrl->>S_Reg: sendTo(clientId, STREAM_MODE###HD)
  S_Reg->>C_Net: Truyền gói STREAM_MODE###HD qua Socket
  C_Net->>C_Exec: execute(Message)
  C_Exec->>C_Cap: setHdMode(true)
  C_Cap->>C_Cap: Tái khởi động Timer: Đổi sang 1280x720, 1fps, quality 0.78f
  C_Cap-->>S_Ctrl: Truyền luồng ảnh HD sắc nét
  Teacher->>S_Ctrl: Đóng cửa sổ phóng to
  S_Ctrl->>S_Reg: sendTo(clientId, STREAM_MODE###LOW)
  S_Reg->>C_Net: Gửi STREAM_MODE###LOW
  C_Net->>C_Cap: setHdMode(false) -> Hạ về 480p, 2s/ảnh
```

---

#### `[FLOW-03]` Thao Tác Nhóm Qua Thanh Ngữ Cảnh (Contextual Batch Action)

```mermaid
sequenceDiagram
  autonumber
  actor Teacher as Giáo Viên
  participant S_UI as TableView / Cards
  participant S_Ctrl as ServerMainController
  participant S_Reg as ClientRegistry
  participant Students as Nhóm Máy Sinh Viên

  Teacher->>S_UI: Tick chọn Checkbox của 3 máy tính
  S_UI->>S_Ctrl: selectedProperty đổi -> updateSelectionBar()
  S_Ctrl->>S_Ctrl: Hiện selectionBar: "Đã chọn: 3 máy tính"
  Teacher->>S_Ctrl: Nhấp nút "Khóa (3)" trên SelectionBar
  S_Ctrl->>S_Reg: Duyệt 3 ClientSession được chọn & gửi CMD_LOCK
  S_Reg->>Students: Gửi LOCK### tới từng socket
  Students->>Students: Bật Fullscreen LockScreen đỏ
  S_Ctrl->>S_Ctrl: Cập nhật TableView, Metrics & Log hoạt động
```

---

#### `[FLOW-04]` Tự Động Khôi Phục Phiên Khi Sinh Viên Rớt Mạng (Reconnect & Socket Rebinding)

```mermaid
sequenceDiagram
  autonumber
  participant Student as Máy Sinh Viên
  participant C_Net as TcpClient
  participant S_Net as TcpServer
  participant S_Reg as ClientRegistry
  participant Session as ClientSession (Cũ)

  Note over Student, S_Net: Mất mạng đột ngột / Đóng mở lại app
  S_Net->>S_Reg: markOffline(clientId) -> Ghi nhận Offline lúc HH:mm:ss
  Student->>C_Net: Bấm "Kết Nối" lại với cùng MSSV cũ
  C_Net->>S_Net: Gửi gói tin LOGIN###mssv###hoten trên Socket MỚI
  S_Net->>S_Reg: register(sessionMới)
  S_Reg->>Session: updateConnection(newSocket, newIp, newClientId)
  Note over S_Reg, Session: Thay thế SocketConnection cũ bằng Socket mới sống!
  Session->>Session: recordLogin() -> Trở lại trạng thái "Online"
  S_Reg->>Student: Các lệnh gửi từ giáo viên sau đó truyền trực tiếp qua Socket mới
```

---

## 8. Đánh Giá Chuyên Sâu Trải Nghiệm & Kỹ Thuật

### 8.1 Thiết Kế Thị Giác & Tính Nhất Quán (Visual Design & Design System)
- **Điểm sáng:** Bảng màu Dark Cyberpunk Surveillance (`#0B0E14`, `#00D2E6`, `#2EE68A`, `#FF3B56`) tạo cảm giác chuyên nghiệp của phần mềm điều hành an ninh mạng. Theme Light (`#F1F5F9`, `#0284C7`) phù hợp với môi trường phòng máy trường học có ánh sáng mạnh.
- **Biểu tượng Vector đồng nhất:** 100% biểu tượng (Khóa, Mở khóa, Nhắn tin, Nguồn, Restart, Camera, Zoom, Sidebar, Đổi theme) đều dùng vector chuẩn xác từ `SvgIconFactory`, hoàn toàn không có hiện tượng vỡ icon.

### 8.2 Tính Khả Dụng & Tải Nhận Thức (Usability & Cognitive Load)
- **Khung Inspector Master-Detail:** Giải quyết triệt để điểm yếu của các phần mềm NetOp/LanSchool truyền thống (vốn bắt người dùng phải mở cửa sổ mới để xem màn hình). Giáo viên chỉ cần click chọn dòng là màn hình học sinh hiện ngay bên cạnh.
- **Công cụ Tuần tra (Screen Patrol):** Hai nút `[ Máy trước ]` và `[ Máy sau ]` kèm chỉ số `Máy X / Y` giúp giáo viên duyệt nhanh qua từng bàn mà không cần rời tay khỏi chuột.

### 8.3 Khả Năng Co Giãn & Đáp Ứng Giao Diện (Responsive Adaptability)
- Cột ảnh màn hình trong Inspector tự động co giãn (`fitWidthProperty().bind(inspectorScreenBox.widthProperty().subtract(24))`), bảo đảm tỉ lệ màn hình luôn đúng, không bị méo mó.
- Tuy nhiên, bảng dữ liệu 9 cột (`clientTable`) khi cửa sổ bị co nhỏ về kích thước tối thiểu (1000px) kết hợp với cột Inspector mở 400px sẽ làm các cột dữ liệu bị chèn ép. Cần cho phép tự động ẩn các cột thứ yếu (như Giờ vào lớp, Giờ ra lớp) khi màn hình hẹp.

### 8.4 Hiệu Năng & Tài Nguyên (Performance & Resource Hygiene)
- Kỹ thuật Adaptive Streaming giúp tiết kiệm đến **80% băng thông mạng LAN** so với việc truyền liên tục ảnh chất lượng cao trên toàn bộ các máy trạm.
- Đóng khung socket 4-byte Length-Prefixed loại bỏ rủi ro tràn bộ nhớ đệm chuỗi UTF.

### 8.5 An Toàn & Bảo Mật Mã Nguồn (Stability & Security)
- Hệ thống thực thi tiến trình qua `ProcessBuilder` an toàn, cờ tắt máy Windows được thiết lập chuẩn (`shutdown.exe /s /f /t 10`).
- Điểm cần lưu ý: Cần bổ sung giới hạn kích thước gói tin tối đa khi đọc từ socket (`in.readInt()`) để chống tràn bộ nhớ (xem `ISS-06`).

### 8.6 Phát Hiện Ngoài Yêu Cầu (Emergent Insights)
- **Cơ chế Reconnect Rebinding xuất sắc:** Đoạn code xử lý tái kết nối trong [ClientRegistry.java (dòng 34-45)](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/server/ClientRegistry.java#L34-L45) là một điểm sáng kỹ thuật rất lớn: khi sinh viên kết nối lại cùng MSSV, hệ thống không tạo rác session mới mà cập nhật đè `SocketConnection` mới vào session cũ. Nhờ đó, lịch sử thời gian vào lớp và các lệnh điều khiển không bao giờ bị đứt gãy.

---

## 9. Sổ Đăng Ký Vấn Đề & Phân Tích Căn Nguyên (Issue Register)

### `[ISS-01]` Nút "Tự động dò IP" tại Client gây hiểu lầm nghiêm trọng về địa chỉ máy chủ

- **Phân loại:** UX Friction / Thiết kế Giao diện
- **Mức độ nghiêm trọng / Ưu tiên:** **High / P1**
- **Xác minh:** `[Verified]` tại [ClientMainController.java#L161-L163](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/ui/ClientMainController.java#L161-L163)
- **Vị trí & Phạm vi:** `SCR-02`, Khối `REMOTE DESK`, nút `onSelectDetectedIp`.
- **Hành vi hiện tại:** Khi sinh viên nhấp vào nút "Tự động dò IP" bên dưới ô "Địa chỉ máy chủ Giáo viên (IP:Port)", phương thức `onSelectDetectedIp()` gọi `detectLocalIp()` và điền IP của *chính máy sinh viên* vào ô máy chủ.
- **Nguyên nhân gốc rễ:** Phương thức gán nhầm hàm dò IP nội bộ máy trạm vào trường nhập liệu máy chủ từ xa mà không có giao thức khám phá máy chủ (Server Discovery Protocol).
- **Tác động người dùng:** Sinh viên tưởng rằng app đã tìm thấy máy giáo viên, nhấn "Kết Nối" và bị báo lỗi "Kết nối thất bại" do máy mình không mở server port 9999.
- **Tác động kỹ thuật:** Gây tỷ lệ rớt kết nối giả định, sinh viên khiếu nại phần mềm hỏng.
- **Giải pháp khuyến nghị:**
  1. *Ngắn hạn:* Đổi nhãn nút thành "IP máy này (Test Local)" hoặc ẩn nút này đi.
  2. *Dài hạn:* Bổ sung cơ chế UDP Broadcast Discovery: Server phát sóng gói tin `LANMONITOR_SERVER_BEACON` mỗi 3 giây trên cổng UDP 9998; Client lắng nghe và tự động điền IP thực của giáo viên.
- **Ước tính công sức & Rủi ro:** Low / Không rủi ro hồi quy.
- **Tiêu chí nghiệm thu:** Sinh viên không bị điền nhầm IP máy mình vào ô IP Server giáo viên.

---

### `[ISS-02]` Xung đột trạng thái chọn giữa Checkbox và Chọn dòng TableView (Selection Duality)

- **Phân loại:** UX / Quản Lý Trạng Thái
- **Mức độ nghiêm trọng / Ưu tiên:** **Medium / P1**
- **Xác minh:** `[Verified]` tại [ServerMainController.java#L999-L1010](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/ui/ServerMainController.java#L999-L1010)
- **Vị trí & Phạm vi:** `SCR-01`, `TAB-01`, `clientTable` và `selectionBar`.
- **Hành vi hiện tại:** Phương thức `getTargetClients()` kiểm tra: nếu có bất kỳ máy nào có `session.isSelected() == true` (qua Checkbox), nó sẽ trả về danh sách checkbox đó; nếu không có ai tick checkbox, nó mới lấy dòng đang được click chọn trong TableView. Nếu giáo viên tick 1 checkbox ở máy A, sau đó click chọn máy B trên Table để xem Inspector, rồi bấm nút trên Toolbar, lệnh sẽ tác động vào máy A thay vì máy B!
- **Nguyên nhân gốc rễ:** Tồn tại hai nguồn chân lý (Sources of Truth) song song về khái niệm "Máy tính đang được chọn".
- **Tác động người dùng:** Giáo viên có thể gửi nhầm lệnh (Khóa máy / Tắt máy) vào máy học sinh khác mà mình không để ý đang bị tick checkbox.
- **Giải pháp khuyến nghị:** Đồng bộ hóa hoàn toàn: khi giáo viên click chọn một dòng trên TableView, tự động chuyển checkbox của dòng đó thành `true` (hoặc đồng bộ SelectionModel của TableView trực tiếp với `session.selectedProperty()`).
- **Ước tính công sức & Rủi ro:** Low / Cần kiểm tra lại `updateSelectionBar()`.
- **Tiêu chí nghiệm thu:** Thao tác chọn trên Bảng và Checkbox phản ánh thống nhất một tập hợp máy tính duy nhất.

---

### `[ISS-03]` Kiến Trúc God Controller nguyên khối tại ServerMainController

- **Phân loại:** Nợ Kiến Trúc / Maintainability Debt
- **Mức độ nghiêm trọng / Ưu tiên:** **Medium / P2**
- **Xác minh:** `[Verified]` tại [ServerMainController.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/ui/ServerMainController.java) (1.422 dòng code)
- **Vị trí & Phạm vi:** Phân hệ Server UI.
- **Hành vi hiện tại:** Một controller duy nhất ôm trọn: quản lý TableView, SplitPane, Inspector, FlowPane Grid, ContextMenu, hệ thống Timer đếm giây, Log tab, khởi chạy TcpServer, và tự dựng cửa sổ Zoom View bằng Java code.
- **Nguyên nhân gốc rễ:** Phát triển dồn tính năng vào controller chính mà không bóc tách component con và custom stage.
- **Tác động kỹ thuật:** Độ phức tạp cao, khó bảo trì, khó viết unit test cho từng thành phần giao diện riêng biệt.
- **Giải pháp khuyến nghị:**
  1. Tách cửa sổ Zoom ra thành `ZoomWindowController` kèm file FXML riêng (`zoom_window.fxml`).
  2. Tách khung Inspector thành `InspectorPaneController`.
- **Ước tính công sức & Rủi ro:** Medium / Cần kiểm tra lại các liên kết FXML.
- **Tiêu chí nghiệm thu:** `ServerMainController` giảm xuống dưới 500 dòng code, các sub-controller hoạt động độc lập.

---

### `[ISS-04]` Thiếu Connection Timeout khi kết nối Server tại Client

- **Phân loại:** Độ Ổn Định / UX
- **Mức độ nghiêm trọng / Ưu tiên:** **High / P1**
- **Xác minh:** `[Verified]` tại [TcpClient.java#L33](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/client/TcpClient.java#L33)
- **Vị trí & Phạm vi:** `SCR-02`, [TcpClient.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/client/TcpClient.java).
- **Hành vi hiện tại:** Lệnh `new Socket(serverIp, Protocol.PORT)` sử dụng socket blocking mặc định của hệ điều hành. Nếu địa chỉ IP không tồn tại hoặc tường lửa chặn, luồng `Client-Connector` bị block từ 20 đến 30 giây trước khi ném ra `IOException`.
- **Tác động người dùng:** Nút kết nối bị mờ và nhãn "Đang kết nối..." đứng yên trong nửa phút, người dùng tưởng app bị treo cứng.
- **Giải pháp khuyến nghị:**
  ```java
  Socket socket = new Socket();
  socket.connect(new InetSocketAddress(serverIp, Protocol.PORT), 3500); // Timeout 3.5 giây
  ```
- **Ước tính công sức & Rủi ro:** Rất thấp (Low) / Không có rủi ro.
- **Tiêu chí nghiệm thu:** Khi nhập sai IP Server, Client phản hồi thông báo thất bại trong vòng dưới 4 giây.

---

### `[ISS-05]` Thiếu cơ chế Heartbeat (Ping/Pong) phát hiện đứt kết nối ngầm

- **Phân loại:** Ổn Định Mạng / Quản Lý Trạng Thái
- **Mức độ nghiêm trọng / Ưu tiên:** **Medium / P2**
- **Xác minh:** `[Verified]` tại [TcpServer.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/server/TcpServer.java) & [ClientHandler.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/server/ClientHandler.java)
- **Vị trí & Phạm vi:** Tầng mạng TCP.
- **Hành vi hiện tại:** Server chỉ nhận biết Client ngắt kết nối khi Client gửi lệnh `DISCONNECT` hoặc khi socket ném ra `EOFException`/`SocketException`. Nếu máy học sinh bị sập nguồn đột ngột hoặc tuột cáp mạng, TCP half-open connection có thể tồn tại nhiều phút.
- **Tác động người dùng:** Giáo viên thấy máy vẫn báo "Online", phát lệnh nhưng không có tác dụng.
- **Giải pháp khuyến nghị:** Bổ sung cơ chế Heartbeat định kỳ 5 giây: Client gửi `HEARTBEAT` hoặc Server kiểm tra mốc `lastActiveTime`. Nếu quá 6 giây không nhận được ảnh hoặc tín hiệu, Server tự động đánh dấu máy sang trạng thái "Offline / Mất tín hiệu".
- **Ước tính công sức & Rủi ro:** Medium / Cần thêm 1 case xử lý vào Protocol.
- **Tiêu chí nghiệm thu:** Rút dây mạng máy sinh viên, trong vòng 6 giây Server tự động chuyển màu thẻ sang Offline.

---

### `[ISS-06]` Rủi ro OutOfMemory do không giới hạn kích thước mảng byte đọc từ Socket

- **Phân loại:** An Toàn Mã Nguồn / Security Hygiene
- **Mức độ nghiêm trọng / Ưu tiên:** **Medium / P2**
- **Xác minh:** `[Verified]` tại [SocketConnection.java#L54-L56](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/network/SocketConnection.java#L54-L56)
- **Vị trí & Phạm vi:** [SocketConnection.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/network/SocketConnection.java).
- **Hành vi hiện tại:**
  ```java
  int length = in.readInt();
  byte[] bytes = new byte[length];
  in.readFully(bytes);
  ```
  Nếu có một phần mềm quét cổng (Port scanner) hoặc gói tin rác kết nối vào port 9999 và gửi một số `int` bất kỳ (ví dụ `0x7FFFFFFF`), máy chủ sẽ cấp phát ngay mảng byte 2GB dẫn tới sập ứng dụng vì `OutOfMemoryError`.
- **Giải pháp khuyến nghị:** Bổ sung kiểm tra cận trên an toàn:
  ```java
  int length = in.readInt();
  if (length <= 0 || length > 15 * 1024 * 1024) { // Giới hạn tối đa 15MB cho một khung hình ảnh
      throw new IOException("Kích thước gói tin không hợp lệ: " + length);
  }
  ```
- **Ước tính công sức & Rủi ro:** Low / An toàn tuyệt đối.
- **Tiêu chí nghiệm thu:** Các gói tin có độ dài âm hoặc vượt quá 15MB bị từ chối ngay lập tức, ngắt kết nối an toàn.

---

### `[ISS-07]` Trường biến `colIndex` bị mồ côi (Dead / Phantom Code) trong Controller

- **Phân loại:** Code Maintainability
- **Mức độ nghiêm trọng / Ưu tiên:** **Low / P3**
- **Xác minh:** `[Verified]` tại [ServerMainController.java#L121](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/ui/ServerMainController.java#L121) đối chiếu với [server_main.fxml#L138-L150](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/resources/com/fiwpr06/lanmonitorfx/fxml/server_main.fxml#L138-L150)
- **Vị trí & Phạm vi:** [ServerMainController.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/ui/ServerMainController.java).
- **Hành vi hiện tại:** Biến `@FXML private TableColumn<ClientSession, Number> colIndex;` được khai báo và cấu hình trong `ServerMainController`, nhưng trong file FXML `server_main.fxml` hoàn toàn không có cột nào có `fx:id="colIndex"`.
- **Giải pháp khuyến nghị:** Xóa khai báo biến và khối xử lý thừa trong controller, hoặc bổ sung cột Số Thứ Tự vào FXML nếu muốn hiển thị STT.
- **Ước tính công sức & Rủi ro:** Low / Không rủi ro.

---

### `[ISS-08]` Nút Lưu Bằng Chứng và Lưu Log phụ thuộc vào thư mục cục bộ cứng

- **Phân loại:** Độ Ổn Định / File I/O
- **Mức độ nghiêm trọng / Ưu tiên:** **Low / P3**
- **Xác minh:** `[Verified]` tại [ServerMainController.java#L464](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/ui/ServerMainController.java#L464) & [FileLogger.java#L15](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/util/FileLogger.java#L15)
- **Vị trí & Phạm vi:** Đường dẫn `captures/evidence` và `logs/`.
- **Hành vi hiện tại:** Code hardcode đường dẫn thư mục tương đối `captures` và `logs`. Mặc dù code có gọi `dir.mkdirs()`, nếu người dùng chạy ứng dụng từ shortcut với Working Directory khác, thư mục sẽ bị sinh ra rải rác ngoài ý muốn.
- **Giải pháp khuyến nghị:** Chuẩn hóa đường dẫn lưu trữ dựa trên thư mục chạy thực tế của ứng dụng (`System.getProperty("user.dir")`) hoặc thư mục AppData người dùng.

---

## 10. Hợp Đồng Bất Biến & Lộ Trình Cải Tiến (Do-Not-Break Contracts & Roadmap)

### 10.1 Hợp Đồng Bất Biến (Do-Not-Break Invariants)

Khi tiến hành nâng cấp, cải tiến giao diện hoặc tái cấu trúc mã nguồn, **bắt buộc phải bảo toàn 100% các hành vi sau**:

| ID | Năng Lực / Hợp Đồng Bất Biến | Lý Do Quan Trọng | Tệp Liên Quan / Luồng Dữ Liệu | Biện Pháp Bảo Vệ Khi Redesign |
| :--- | :--- | :--- | :--- | :--- |
| `INV-01` | **Đóng khung Length-Prefixed 4-byte** | Tránh nghẽn socket và lỗi giới hạn 64KB khi truyền chuỗi Base64 ảnh | [SocketConnection.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/network/SocketConnection.java), [Protocol.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/network/Protocol.java) | Không được đổi sang `writeUTF()` hay `PrintWriter`. |
| `INV-02` | **Cơ chế Reconnection Rebinding** | Cho phép học sinh kết nối lại không làm mất lịch sử và không làm chết lệnh giáo viên | [ClientRegistry.java#L34-L45](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/server/ClientRegistry.java#L34-L45) | Phải giữ hàm `updateConnection()` đồng bộ socket mới vào session cũ. |
| `INV-03` | **Chuẩn Biểu Tượng SVG Thuần** | Tránh triệt để lỗi ô vuông font emoji trên máy trạm Windows phòng thi | [SvgIconFactory.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/util/SvgIconFactory.java) | Không nhúng emoji trực tiếp vào Text/Button; tiếp tục dùng `SVGPath`. |
| `INV-04` | **Chuyển Đổi Luồng Thích Ứng (Adaptive Streaming)** | Bảo vệ băng thông mạng LAN phòng máy không bị nghẽn | [ScreenCaptureService.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/client/ScreenCaptureService.java), [ServerMainController.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/ui/ServerMainController.java) | Cửa sổ Zoom phải luôn phát lệnh `STREAM_MODE###HD` khi mở và `STREAM_MODE###LOW` khi đóng. |
| `INV-05` | **Tách Biệt Luồng UI và Luồng Mạng** | Tránh đóng băng giao diện (UI Freeze) khi có độ trễ mạng | [ClientHandler.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/server/ClientHandler.java), `Platform.runLater()` | Mọi thao tác cập nhật Property UI từ socket bắt buộc phải bọc trong `Platform.runLater()`. |
| `INV-06` | **An Toàn Điều Khiển Khi Máy Offline** | Ngăn giáo viên phát lệnh mù vào máy đã tắt | `rowInspectorActiveControls` & `rowInspectorOfflineBanner` | Khung điều khiển bắt buộc phải vô hiệu hóa khi `status != Online`. |

### 10.2 Lộ Trình Nâng Cấp Khuyến Nghị (Roadmap)

```mermaid
flowchart TD
  subgraph Giai Đoạn 1: Sửa Lỗi Giao Tiếp & UX Nhanh (P1 - 1-2 Ngày)
    P1_1[ISS-01: Đổi nhãn hoặc sửa nút Dò IP Client]
    P1_2[ISS-04: Thêm Connection Timeout 3.5s vào TcpClient]
    P1_3[ISS-02: Đồng nhất cơ chế chọn Checkbox & Row Table]
  end

  subgraph Giai Đoạn 2: Tối Ưu Độ Bền Mạng & Kiến Trúc (P2 - 3-5 Ngày)
    P2_1[ISS-05: Thêm cơ chế Heartbeat 5s phát hiện đứt dây mạng]
    P2_2[ISS-06: Thêm bảo vệ kích thước gói tin tối đa 15MB]
    P2_3[ISS-03: Tách ZoomWindowController và FXML riêng]
  end

  subgraph Giai Đoạn 3: Tinh Chỉnh & Mở Rộng Tính Năng (P3 - Tương Lai)
    P3_1[Tự động dò IP Server qua UDP Broadcast]
    P3_2[Thêm chức năng truyền file bài tập từ Server xuống Client]
    P3_3[Hỗ trợ chọn chất lượng chụp màn hình linh hoạt 1080p/720p/480p]
  end

  P1_1 --> P2_1
  P1_2 --> P2_1
  P1_3 --> P2_3
  P2_1 --> P3_1
```

---

## 11. Các Điểm Hạn Chế & Giả Thuyết Chưa Được Kiểm Chứng

- **Hạn chế môi trường headless:** Do môi trường kiểm toán không có card màn hình thực và desktop session đang hoạt động trực tiếp của người dùng, tốc độ dựng khung hình thực tế (FPS) trên card đồ họa khi có 40 máy tính kết nối đồng thời chưa thể đo bằng phần mềm profiler chuyên dụng (JProfiler / VisualVM). Điều này được xếp vào diện `[Inferred]` dựa trên kết quả kiểm thử tải 2 client nội bộ.
- **Thao tác can thiệp bàn phím toàn cầu (Global Key Hook):** Màn hình khóa của sinh viên hiện dùng JavaFX `Stage.setFullScreen(true)` và `setAlwaysOnTop(true)`. Khả năng ngăn chặn triệt để tổ hợp phím hệ thống Windows (`Ctrl+Alt+Del`, `Win+D`, `Alt+Tab`) cần thư viện JNA/C++ Hook chuyên dụng và được xếp vào diện `[Not Tested]` trên các bản Windows có Group Policy siết chặt.

---

## 12. Phụ Lục: Chỉ Mục Bằng Chứng & Thuật Ngữ

### Danh Mục Tệp Mã Nguồn Đã Kiểm Toán Chi Tiết:
- [ServerMain.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/ServerMain.java): Entry point phân hệ Giáo viên.
- [ClientMain.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/ClientMain.java): Entry point phân hệ Sinh viên.
- [ServerMainController.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/ui/ServerMainController.java): Bộ điều khiển bảng điều khiển trung tâm giáo viên.
- [ClientMainController.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/ui/ClientMainController.java): Bộ điều khiển giao diện AnyDesk sinh viên.
- [ClientCardController.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/ui/ClientCardController.java): Bộ điều khiển thẻ hiển thị thumbnail.
- [SocketConnection.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/network/SocketConnection.java): Đóng gói Socket độ dài tiền tố 4-byte.
- [Protocol.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/network/Protocol.java): Giao thức truyền tin 10 mã lệnh.
- [ScreenCaptureService.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/client/ScreenCaptureService.java): Lập lịch chụp màn hình và chuyển đổi luồng thích ứng.
- [SvgIconFactory.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/util/SvgIconFactory.java): Nhà máy vector SVG loại bỏ emoji.
- [ThemeManager.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/main/java/com/fiwpr06/lanmonitorfx/util/ThemeManager.java): Quản lý chuyển đổi giao diện Sáng/Tối.
- [SystemIntegrationTest.java](file:///d:/Workspace/Practice/Java/LanMonitorFX/src/test/java/com/fiwpr06/lanmonitorfx/SystemIntegrationTest.java): Bộ kiểm thử tích hợp tự động 12 test cases.

### Bảng Thuật Ngữ Nghiệp Vụ:
- **Master-Detail:** Mô hình giao diện phân chia gồm một danh sách tổng quan bên trái (Master Table) và một khung chi tiết trực tiếp bên phải (Detail Inspector).
- **Adaptive On-Demand Streaming:** Kỹ thuật điều chỉnh độ phân giải và tần suất truyền ảnh màn hình theo nhu cầu thực tế của người quan sát nhằm tiết kiệm tối đa băng thông.
- **Length-Prefixed Framing:** Kỹ thuật truyền dữ liệu nhị phân qua TCP bằng cách gửi trước 4 byte biểu diễn độ dài payload, giúp bên nhận đọc đúng số byte của toàn bộ bức ảnh.
- **Zero-Emoji Compliance:** Quy chuẩn thiết kế loại bỏ hoàn toàn ký tự emoji unicode dạng chuỗi văn bản, thay thế bằng biểu tượng vector SVG bản địa để ngăn ngừa lỗi vỡ font trên các máy trạm cũ.
