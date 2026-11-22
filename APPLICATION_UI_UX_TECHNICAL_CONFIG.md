Dựa trên các thông số kỹ thuật và wireframe trong báo cáo kiểm toán `APPLICATION_UI_UX_TECHNICAL_AUDIT.md`, LanMonitorFX có nền tảng kỹ thuật rất vững (JavaFX 21, `SvgIconFactory` không lỗi font, Adaptive Streaming 480p/720p, Reconnect Rebinding). Tuy nhiên, đứng dưới góc độ **Product Design & Desktop UI/UX thực chiến**, giao diện hiện tại đang mắc nhiều lỗi kinh điển của thiết kế "AI-generated / developer-first" khiến màn hình dễ bị rối, chữ cắt thành `...` và lệch tông với môi trường học đường.

---

## 1. "Bắt bệnh" trực diện: Chỗ nào đang rối, thừa chữ, cắt `...` và mang hơi hướng AI Slop?

### 1.1 Toán học chứng minh lỗi cắt chữ `...` xảy ra ngay từ mặc định

* **Bảng 9 cột bị ép chặt trong không gian hẹp:** Cửa sổ Giáo viên `SCR-01` có kích thước mặc định `1320 x 840 px` (tối thiểu `1000 x 650 px`), chia `SplitPane` tỷ lệ 60/40 với cột Inspector bên phải giữ `minWidth: 400px`. Như vậy, bảng danh sách bên trái chỉ còn khoảng `770px` (và tụt xuống còn `~580px` ở màn hình tối thiểu). Trong khi đó, tổng chiều rộng mặc định của 9 cột trong `clientTable` là **820px** (`45 + 85 + 160 + 105 + 100 + 85 + 85 + 80 + 75`) và chiều rộng tối thiểu đã là **745px**. Hệ quả là ngay khi mở app, tên tiếng Việt dài (ví dụ *"Nguyễn Thị Minh Phương"*), nhãn *"Đang hoạt động"*, hoặc tiêu đề *"Giờ rời mạng"* chắc chắn bị bóp thành `...` hoặc sinh thanh cuộn ngang khó chịu.


* **Thẻ `ClientCard` (250px) nhồi quá nhiều thông tin trên cùng 1 hàng:** Ở `TAB-02`, dòng chân thẻ đặt `Nguyễn Văn A [23DA001]` căn giữa trên chiều rộng `250px`, còn dòng đầu đặt cùng lúc Checkbox + Badge trạng thái + địa chỉ IP. Với tên sinh viên 4–5 chữ, chuỗi tên + MSSV sẽ lập tức bị cắt `...`.


* **Thanh công cụ trên cùng (`CMP-01`) quá dài:** Hàng `HBox.tool-bar` chứa tới 5 nút chữ tiếng Việt dài (*Khóa cả lớp, Mở khóa cả lớp, Tác vụ hệ thống, Gửi thông báo cả lớp, Xem nhật ký*) cộng thêm cụm *IP Máy chủ + Sao chép IP + Giao diện sáng* trên cùng một dòng. Ở độ rộng `1000px`–`1280px` (rất phổ biến trên máy chiếu/màn hình phòng lab), thanh này chắc chắn bị tràn hoặc cắt chữ nút bấm.



### 1.2 Giao diện bị "chồng tầng" và trùng lặp thông tin thiếu logic

* **Hội chứng 5 thanh ngang chồng lên nhau (Toolbar Bloat):** Trên `SCR-01`, trước khi nhìn thấy dòng sinh viên đầu tiên, mắt giáo viên phải vượt qua 5 dải ngang liên tiếp: (1) Main Toolbar -> (2) Contextual Action Bar -> (3) Telemetry Metric Bar -> (4) Thanh TabPane -> (5) Filter Bar trong `TAB-01`. Chúng chiếm mất 200–240px chiều cao quý giá.


* **Lặp dữ liệu thừa giữa Bảng và Inspector:** 3 cột `Giờ vào lớp`, `Giờ rời mạng`, `Thời lượng` chiếm mất `250px` trên bảng chính, nhưng lại được lặp lại y hệt ở `CARD 3` của khung Inspector ngay bên cạnh.


* **Lặp nút chức năng ở 4 nơi khác nhau:** Các nút *Khóa / Mở khóa / Nhắn tin / Tắt máy* xuất hiện đồng thời ở Top Toolbar, Selection Bar, cột `Thao tác` trong bảng và Card 2 của Inspector. Ngoài ra, nút `Xem nhật ký` trên Top Bar hoàn toàn thừa vì `TAB 3: Nhật Ký Hoạt Động` nằm ngay bên dưới.


* **Lệch logic nghiệp vụ ở màn hình Sinh viên (`SCR-02`):** Ứng dụng đang sao chép bố cục 2 cột `THIS DESK` / `REMOTE DESK` của AnyDesk. AnyDesk cần làm vậy vì 2 máy có thể điều khiển qua lại. Nhưng trong phòng học LAN, sinh viên chỉ cần **nhập IP thầy/cô + MSSV + Họ tên để vào lớp**, hầu như không bao giờ phải sao chép IP máy mình để đọc cho ai cả. Việc dành hẳn thẻ `THIS DESK` rộng `340px` viền đỏ chiếm gần nửa màn hình, đồng thời lại lặp lại `IP: 192.168.1.15 [Chép]` trên thanh Header, là ví dụ điển hình của việc bê nguyên mẫu có sẵn mà không xét ngữ cảnh sử dụng. Tương tự, nút gợi ý `127.0.0.1 (Local)` và `Tự động dò IP` (gây ra `ISS-01`) chỉ là công cụ debug cho lập trình viên, không nên xuất hiện trước mặt sinh viên.



### 1.3 Dấu hiệu "AI Slop" cần loại bỏ ngay

* **Thẩm mỹ "Dark Cyberpunk Surveillance" & "DropShadow Neon":** Nền đen tuyền `#0B0E14`, viền phát sáng Neon Cyan `#00D2E6`, hộp thoại có `DropShadow Neon` là phong cách rất hay bị AI lạm dụng cho mọi app kỹ thuật. Trong phòng máy trường học đầy ánh đèn tuýp và ánh sáng cửa sổ, nền đen chói neon gây lóa, tạo cảm giác lạnh lẽo kiểu "camera giám sát nhà tù" thay vì môi trường sư phạm.


* **Màn hình khóa mang cảm giác phần mềm tống tiền (Ransomware vibe):** Màn hình khóa `SCR-04` hiện chỉ là nền đen `#0B0E14` với dòng chữ đỏ `#FF3B56` cỡ `38px`: *"MÁY TÍNH ĐANG BỊ KHÓA BỞI GIÁO VIÊN"*. Nó tạo tâm lý căng thẳng cho sinh viên thay vì nhắc nhở nhẹ nhàng mà nghiêm túc (*"Tạm khóa màn hình — Mời cả lớp nhìn lên bảng"*).



---

## 2. Design System chủ đề "Modern Classroom" (Sư phạm, tinh gọn, chống AI Slop)

Thay vì Cyberpunk, hãy định vị LanMonitorFX theo phong cách **Modern Classroom / Nordic Desk** (lấy cảm hứng từ tinh thần tinh gọn của **Apple Classroom**, **Linear** và **Notion**): sạch sẽ, có độ thở (whitespace), sắc thái thân thiện của trường học nhưng vẫn sắc bén cho công việc quản trị.

### 2.1 Nguyên tắc chống AI Slop (Design Guardrails)

1. **Light Mode là mặc định ban ngày, Soft Dark Mode là tùy chọn dịu mắt:** Không dùng đen tuyền `#000`/`#0B0E14` và không dùng màu Neon chói (`#00D2E6`).
2. **Bỏ toàn bộ viền phát sáng (Neon Glow) và `DropShadow` đậm:** Phân cấp độ sâu bằng **chênh lệch độ sáng bề mặt (Surface Layering)** và đường viền mảnh `1px` độ trong suốt thấp.
3. **1 màn hình chỉ có tối đa 1 nút Primary đặc màu (Solid Accent):** Các nút còn lại dùng kiểu Secondary (nền xám nhạt) hoặc Ghost (trong suốt, hiện nền khi hover). Các nút nguy hiểm (*Tắt máy, Khởi động lại, Khóa cả lớp*) **tuyệt đối không để thành nút đỏ rực tràn lan** — gom vào menu dropdown hoặc chỉ hiện màu đỏ khi hover/vào hộp thoại xác nhận.
4. **Ngắn gọn nhãn nút (Microcopy):** Ưu tiên 1–2 từ thay vì cả câu. Ví dụ: *"Gửi thông báo cả lớp"* -> **"Thông báo lớp"**; *"Đang hoạt động"* -> **"Online"** (hoặc chấm xanh + **"Trực tuyến"**); *"Thời lượng online"* -> **"Thời lượng"**.

### 2.2 Bảng màu chuẩn (Design Tokens cho JavaFX CSS)

| Vai trò Token | Light Mode (Mặc định học đường) | Soft Dark Mode (Dịu mắt, không Cyberpunk) | Mục đích sử dụng |
| --- | --- | --- | --- |
| `--bg-canvas` | `#F6F7FB` (Xám trắng ấm nhẹ) | `#12151C` (Slate sâu) | Nền chính toàn app |
| `--bg-surface` | `#FFFFFF` | `#1A1F2B` | Card, Bảng, Inspector, Sidebar |
| `--bg-subtle` | `#EEF1F7` | `#232A38` | Header bảng, Input nền, Hover nhẹ |
| `--border-hairline` | `#E2E6F0` | `#2C3547` | Viền mảnh `1px` phân tách vùng |
| `--text-primary` | `#182032` | `#EEF2F8` | Tiêu đề, Tên sinh viên |
| `--text-secondary` | `#5B667D` | `#96A2B8` | MSSV, IP, Nhãn phụ |
| `--accent-primary` | `#3B6EF5` (Chàm học đường / Classroom Indigo) | `#5B87FF` | Nút chính, Tab active, Viền chọn |
| `--accent-soft` | `#EBF1FF` | `#223052` | Nền badge chọn, Hàng đang highlight |
| `--status-online` | `#16A34A` (Nền pill `#DCFCE7`) | `#34D399` (Nền pill `#132F26`) | Trạng thái trực tuyến |
| `--status-locked` | `#D97706` (Hổ phách `#FEF3C7`) | `#FBBF24` (Nền `#332613`) | Máy đang khóa (nhắc nhở tập trung) |
| `--status-danger` | `#DC2626` (Nền `#FEE2E2`) | `#F87171` (Nền `#36191D`) | Tắt máy, Lỗi kết nối, Mất tín hiệu |
| `--status-offline` | `#64748B` (Nền `#F1F5F9`) | `#64748B` (Nền `#1E2430`) | Đã rời mạng |

*(Mẹo UX quan trọng: Tách màu **Khóa máy** sang **Hổ phách/Cam ấm** thay vì dùng chung màu Đỏ với lỗi/tắt máy giúp giáo viên phân biệt ngay lập tức đâu là máy mình chủ động khóa giảng bài, đâu là máy gặp sự cố).*

### 2.3 Quy chuẩn Typography, Spacing & Chống cắt chữ `...`

* **Font chữ:** `Segoe UI Variable` / `Inter` / `Segoe UI` cho chữ Việt; `JetBrains Mono` / `Cascadia Mono` / `Consolas` (có `tabular-nums` để số giây/IP không bị nhảy rung ngang mỗi giây) cho MSSV, IP và đồng hồ thời lượng.
* **Thang khoảng cách (4pt/8pt grid):**
* Khoảng cách giữa icon và text trong nút: `6px`
* Padding nút tiêu chuẩn: `6px 12px` (chiều cao cố định `32px` hoặc `36px`)
* Padding trong Card: `14px`–`16px`
* Gap giữa các khu vực lớn: `12px`–`16px`
* Bo góc nhất quán: Nút/Input `8px`, Card/Panel `12px`, Badge/Pill `999px`.


* **Quy tắc chống `...` (Truncation Policy):**
* **Không bao giờ** đặt tiêu đề cột dài hơn dữ liệu bên trong (ví dụ cột `80px` chỉ ghi `"Vào lúc"` thay vì `"Giờ vào lớp"`).
* Bắt buộc gắn **`Tooltip`** hiển thị chuỗi đầy đủ cho mọi `TableCell` và `Label` có khả năng vượt chiều rộng (nhất là cột Họ tên và tiêu đề Card).
* Nút trên Toolbar chỉ giữ **1–2 từ ngắn**; các thao tác phụ gom vào `MenuButton` (ví dụ nút `Lớp học v` chứa *Khóa cả lớp, Mở khóa cả lớp, Tắt cả lớp, Khởi động lại cả lớp*).



---

## 3. Thiết kế lại Bố cục (Layout Architecture & Wireframes)

### 3.1 `[SCR-01]` Dashboard Giáo Viên: Gom từ 5 tầng ngang xuống 2 tầng cực gọn

Thay vì nhồi mọi thứ lên 3 thanh ngang phía trên rồi lại để Tab ở giữa, hãy chuyển sang mô hình **Top Header gọn (52px) + Navigation Rail / Segmented Tabs + Workspace sạch**:

```text
+----------------------------------------------------------------------------------------------------------+
| [TOP HEADER - 52px duy nhất]                                                                             |
| (Logo) LanMonitor   |  [ Danh sách (22) | Lưới màn hình | Nhật ký ]   |  IP: 192.168.1.10 [Copy]         |
|                                               [+ Thông báo lớp]  [Điều khiển lớp v]  [Sáng/Tối]          |
+----------------------------------------------------------------------------------------------------------+
| [SUB-BAR - 44px] (Hoán đổi thông minh 2 chế độ — KHÔNG xếp chồng lên nhau!)                              |
|  * Khi CHƯA chọn máy nào (Chế độ Lọc & Sĩ số):                                                           |
|    [ 🔍 Tìm tên, MSSV, IP... ]  [Tất cả 24] [Online 22] [Đang khóa 1] [Offline 1]    [Hiện/Ẩn Inspector] |
|  * Khi ĐÃ chọn >= 1 máy (Biến thành Thanh tác vụ nhóm màu Indigo nhẹ — thay thế vị trí thanh lọc):       |
|    [x] Đã chọn 3 máy   |   [Gửi tin (3)]  [Khóa (3)]  [Mở khóa (3)]  [Nguồn v]      [Bỏ chọn (Esc)]      |
+----------------------------------------------------------------------------------------------------------+
| [WORKSPACE — Chiếm trọn 85%+ diện tích màn hình]                                                         |
|  +------------------------------------------------------------+----------------------------------------+ |
|  | BẢNG DANH SÁCH (Gọn còn 5 cột - KHÔNG BAO GIỜ CẮT CHỮ)     | LIVE INSPECTOR (380px - 420px)         | |
|  | +---+--------------------+---------+------------+--------+ | +------------------------------------+ | |
|  | |[#]| Sinh viên          | IP      | Trạng thái | Nhanh  | | | Nguyễn Văn A             [Online]  | | |
|  | +---+--------------------+---------+------------+--------+ | | 23DA001 • 192.168.1.15   [Zoom][Ảnh] | | |
|  | |[x]| Nguyễn Văn A       | .1.15   | ● Online   | [✉][🔒]| | | +--------------------------------+ | | |
|  | |   | 23DA001 • 45p      |         |            |        | | | |                                | | | |
|  | +---+--------------------+---------+------------+--------+ | | |      MÀN HÌNH TRỰC TIẾP        | | | |
|  | |[ ]| Trần Thị Minh Anh  | .1.16   | ● Online   | [✉][🔒]| | | |        (Tỷ lệ 16:9 sắc)        | | | |
|  | |   | 23DA002 • 44p      |         |            |        | | | +--------------------------------+ | | |
|  | +---+--------------------+---------+------------+--------+ | | [< Trước]   Máy 1 / 22   [Sau >]   | | |
|  | |[ ]| Lê Hoàng C         | .1.17   | ● Bị khóa  | [✉][🔓]| | +------------------------------------+ | |
|  | |   | 23DA003 • 43p      |         |            |        | | [Khóa máy] [Nhắn tin]   [Nguồn v]    | | |
|  | +---+--------------------+---------+------------+--------+ | -------------------------------------- | |
|  |                                                            | Vào lớp: 14:05   |  Online: 45m 12s    | |
|  |                                                            | Rời mạng: --     |  Khung hình: 1,340  | |
|  +------------------------------------------------------------+----------------------------------------+ |
| [BOTTOM STATUS BAR - 26px mảnh]  ● Cổng 9999 hoạt động  •  22/24 máy trực tuyến  •  Chu kỳ ảnh: 2s/480p  |
+----------------------------------------------------------------------------------------------------------+

```

**Vì sao bố cục này "ăn đứt" bản cũ?**

1. **Tiết kiệm ~120px chiều cao:** Gom Telemetry Metric Bar thành **Filter Pills có đếm số** (`[Tất cả 24] [Online 22] [Đang khóa 1] [Offline 1]`). Giáo viên vừa xem sĩ số vừa click lọc ngay một chạm! Và khi tick chọn máy, thanh Sub-bar chuyển mượt thành Contextual Action Bar thay vì đẻ thêm tầng thứ 5 làm nhảy giật bảng bên dưới (Zero Layout Shift!).
2. **Bảng 9 cột tinh gọn còn 5 cột (tổng min-width chỉ ~510px — dư sức hiển thị đẹp ngay cả ở cửa sổ 1000px):**
* Cột 1 (`40px`): Checkbox (đồng nhất 100% với chọn dòng, xử lý dứt điểm `ISS-02` — click vào dòng = xem Inspector; tick checkbox hoặc `Ctrl/Shift+Click` = chọn nhóm; bỏ hoàn toàn sự mập mờ của `getTargetClients()`).


* Cột 2 (`Flex / min 190px`): **Sinh viên (2 dòng gọn)** — Dòng trên **Họ và tên** đậm, dòng dưới phụ nhỏ `23DA001 • 45p` (hoặc `Đã rời 14:20`). Cách xếp 2 dòng này cực thoáng, tên dài 30 ký tự vẫn không bị `...`!
* Cột 3 (`115px`): **Địa chỉ IP** (font monospace).
* Cột 4 (`105px`): **Trạng thái** (dạng Pill nhỏ gọn với chấm màu: `Online`, `Bị khóa`, `Offline`).
* Cột 5 (`76px`): **Thao tác nhanh** (2 icon SVG Ghost: Nhắn tin + Khóa/Mở khóa).
* Các thông số chi tiết (*Giờ vào lớp, Giờ rời mạng, Thời lượng, Số khung hình*) chỉ hiển thị duy nhất ở cụm **2x2 Compact Metadata** cuối khung Inspector (không trùng lặp trên bảng).


3. **Chống bấm nhầm nút nguy hiểm trên Inspector:** Thay vì lưới 2x2 đặt nút `Tắt máy` và `Khởi động lại` to ngang ngửa nút `Nhắn tin riêng`, hãy tách thành 1 hàng ngang rõ cấp bậc: `[Khóa máy]` (Primary/Amber) + `[Nhắn tin]` (Secondary) + `[Nguồn ▾]` (Menu phụ chứa *Khởi động lại* và *Tắt máy*, yêu cầu xác nhận).



---

### 3.2 `[TAB-02]` Lưới Giám Sát Màn Hình (`ClientCard`)

Thiết kế lại thẻ máy trạm theo tỷ lệ chuẩn **16:9**, thoáng chữ và dễ quét nhanh cả phòng 40 máy:

```text
+-- [ClientCard: 264 x 204 px, bo góc 12px] ---+
| +------------------------------------------+ |
| | [x]                          [● Online]  | | <-- Overlay góc trên có nền bán trong suốt
| |                                          | |
| |          THUMBNAIL 16:9 (248x140)        | | <-- Click ảnh = Mở Zoom HD; Hover hiện icon 🔍
| |                                          | |
| +------------------------------------------+ |
|  Nguyễn Thị Minh Phương               [⋮]   | <-- Tên căn trái, font Medium, có Tooltip nếu quá dài
|  23DA001 • 192.168.1.15         14:05:12    | <-- Dòng phụ màu xám nhạt, căn 2 đầu rõ ràng
+----------------------------------------------+

```

* **Bổ sung thanh trượt kích thước thẻ (Card Zoom Slider: Nhỏ / Vừa / Lớn)** ở góc phải Sub-bar khi sang `TAB-02`: Phòng 15 máy giáo viên kéo thẻ lớn xem rõ, phòng 45 máy thu thẻ nhỏ xem hết cả lớp không cần cuộn nhiều.
* **Trạng thái Offline trực quan hơn:** Thay vì chỉ giảm opacity 45%, đặt thêm một dải mờ gọn ở giữa ảnh với icon dây mạng đứt + dòng nhỏ *"Đã rời mạng lúc 14:20"*.



---

### 3.3 `[TAB-03]` Nhật Ký Hoạt Động (Activity Log)

Thay vì một `TextArea` văn bản thô đơn điệu, giữ `TextArea` hoặc nâng cấp nhẹ thành `ListView` lọc được theo loại sự kiện (`Tất cả`, `Kết nối`, `Điều khiển`, `Thông báo`, `Cảnh báo`) + ô tìm kiếm nhanh theo tên/MSSV. Tô màu nhẹ theo loại thẻ log (`[KẾT NỐI]` xanh lá, `[KHÓA MÁY]` cam, `[NGẮT KẾT NỐI]` xám/đỏ) để giáo viên tra cứu sự cố trong 2 giây.

---

### 3.4 `[SCR-02]` Màn Hình Sinh Viên: Bỏ vỏ AnyDesk thừa, làm "Thẻ Điểm Danh Lớp Học" siêu sạch

Cửa sổ Sinh viên (`860 x 620 px`, hoặc gọn hơn nữa là `780 x 560 px`) không cần 2 cột `THIS DESK` / `REMOTE DESK` gây rối. Hãy chia theo đúng dòng thời gian tự nhiên của sinh viên:

#### Trạng thái A: Chưa kết nối (Màn hình vào lớp gọn gàng, 1 cột trung tâm hoặc 40/60 có hình minh họa học đường)

```text
+---------------------------------------------------------------------------------+
| (Logo) LanMonitor Sinh Viên                          IP máy: 192.168.1.15  [☀]  |
+---------------------------------------------------------------------------------+
|                                                                                 |
|   +-----------------------------+   +---------------------------------------+   |
|   |                             |   |  Tham gia phòng thực hành             |   |
|   |   [ MINH HỌA VECTOR SVG     |   |  Nhập địa chỉ máy giáo viên để bắt đầu|   |
|   |     Góc bàn học & Laptop    |   |                                       |   |
|   |     phong cách học đường ]  |   |  IP Máy chủ Giáo viên                 |   |
|   |                             |   |  [ 192.168.1.10                  ]    |   |
|   |   Máy trạm: LAB01-PC15      |   |  (Gần đây: 192.168.1.10)              |   |
|   |   ● Sẵn sàng kết nối LAN    |   |                                       |   |
|   |                             |   |  Mã số sinh viên (MSSV)               |   |
|   |                             |   |  [ 23DA001                       ]    |   |
|   |                             |   |                                       |   |
|   |                             |   |  Họ và tên                            |   |
|   |                             |   |  [ Nguyễn Văn A                  ]    |   |
|   |                             |   |                                       |   |
|   |                             |   |  [        Vào lớp học  →         ]    |   |
|   +-----------------------------+   +---------------------------------------+   |
|                                                                                 |
+---------------------------------------------------------------------------------+

```

* **Ghi nhớ tự động (Smart Defaults):** Lưu lại `serverIp`, `mssv`, `hoTen` lần cuối vào `Preferences` (như cách `ThemeManager` đang làm) để buổi học sau sinh viên mở lên chỉ cần bấm **Vào lớp học** 1 chạm.


* Xóa bỏ hoàn toàn nút `127.0.0.1 (Local)` và `Tự động dò IP` bị lỗi (`ISS-01`). Nếu sau này làm UDP Discovery, hiển thị 1 chip nhỏ tự động xuất hiện khi phát hiện thấy phòng: `Tìm thấy lớp: 192.168.1.10 (Click để điền)`.



#### Trạng thái B: Đã kết nối (Phiên làm việc gọn gàng + Hộp thư thông báo sạch)

```text
+---------------------------------------------------------------------------------+
| (Logo) LanMonitor Sinh Viên               ● Đang trong lớp (00:45:12)      [☀]  |
+---------------------------------------------------------------------------------+
| +-- [THANH PHIÊN HỌC GỌN - 1 KHỐI DUY NHẤT] ----------------------------------+ |
| | (Avatar chữ "NA") Nguyễn Văn A • 23DA001                                    | |
| | Máy chủ: 192.168.1.10   •   Màn hình: Tiết kiệm (480p)    [ Rời lớp học ]   | |
| +-----------------------------------------------------------------------------+ |
|                                                                                 |
|  Thông báo từ giáo viên (2)                                     [Xóa lịch sử]   |
|  +---------------------------------------------------------------------------+  |
|  | | [Tin riêng] • 14:22                                                     |  |
|  | | Em Nguyễn Văn A kiểm tra lại câu số 4 phần thực hành mạng nhé.          |  |
|  +---------------------------------------------------------------------------+  |
|  | | [Cả lớp] • 14:10                                                        |  |
|  | | Cả lớp chú ý: Còn 30 phút nữa kết thúc buổi thực hành.                  |  |
|  +---------------------------------------------------------------------------+  |
+---------------------------------------------------------------------------------+

```

(Bỏ nhãn dư thừa `"Từ: Giáo viên"` lặp lại ở mọi thẻ tin nhắn — vì tiêu đề mục đã ghi rõ "Thông báo từ giáo viên"! Thay khung viền dày thành vạch nhấn dọc `3px` bên trái: màu Hổ phách cho Tin riêng, màu Chàm Indigo cho Cả lớp).

---

### 3.5 `[SCR-04]` Màn Hình Khóa & `[CMP-06]` Thông Báo Nổi

* **Màn hình khóa `SCR-04` thân thiện sư phạm:** Thay nền đen tuyền + chữ đỏ `38px` bằng nền **Slate Xanh Than dịu (`#162033`)** (hoặc gradient cực nhẹ xanh chàm -> xanh đen), ở giữa là **minh họa vector học đường** (ví dụ: hình chiếc bảng xanh + mắt kính thầy giáo / đồng hồ cát dễ thương), tiêu đề trắng rõ ràng: **"Mời cả lớp tập trung lên bảng"**, dòng phụ dịu nhẹ bên dưới: *"Màn hình máy tính đang được giáo viên tạm khóa để hướng dẫn bài học"*, kèm một pill đồng hồ nhỏ ở góc dưới hiển thị giờ hiện tại. Vẫn tuyệt đối nghiêm túc, không thể tắt, nhưng văn minh và dễ chịu hơn rất nhiều.


* **Popup thông báo nổi `CMP-06`:** Thay `TextArea` thô và `DropShadow Neon` bằng `Label` (`wrapText=true`) đặt trong `ScrollPane` không viền khi tin ngắn, chỉ cuộn khi tin quá dài; dùng bóng đổ mềm chuẩn (`rgba(15, 23, 42, 0.18)`, radius `18`), đồng thời nếu có tin mới gửi đến khi popup cũ chưa đóng thì **cập nhật/gom danh sách trong cùng 1 cửa sổ nổi** (kèm badge *"2 tin chưa đọc"*) thay vì mở 5 cửa sổ đè chồng lên nhau.



---

## 4. Ý tưởng Minh Họa Học Đường Vui Nhộn (Tuân thủ `INV-03` Zero-Emoji)

Để ứng dụng có "hồn" học đường mà vẫn nhẹ, sắc nét trên mọi độ phân giải và tuân thủ tuyệt đối hợp đồng bất biến `INV-03` (dùng `SVGPath` / đồ họa vector bản địa, không dùng ký tự Emoji), bạn có thể vẽ 4 bộ minh họa phẳng (Flat / Duotone Vector Style, chỉ dùng 2–3 màu từ bộ token) đặt đúng vào các **Empty States** và màn hình chờ:

1. **Empty State — Lớp học chưa có ai kết nối (`TAB-01` & `TAB-02`):**
* *Hình ảnh:* 1 chiếc bàn máy tính gọn gàng với chậu cây sen đá nhỏ và 3 vòng sóng Wi-Fi/LAN tỏa ra nhẹ nhàng.
* *Chữ ngắn:* **"Phòng máy đang chờ sinh viên kết nối"** + dòng phụ hiển thị luôn thẻ `IP: 192.168.1.10` kèm nút `[Sao chép IP gửi lớp]` ngay tại chỗ! (Biến trạng thái trống thành hành động hữu ích).


2. **Inspector Placeholder — Chưa chọn máy tính (`TAB-01`):**
* *Hình ảnh:* Minh họa chiếc màn hình máy tính có kính lúp đặt nghiêng nhẹ.
* *Chữ ngắn:* **"Chọn một sinh viên bên trái để xem màn hình"** (rút gọn 1/2 số chữ so với bản cũ).




3. **Empty State — Hộp thư Sinh viên trống (`SCR-02`):**
* *Hình ảnh:* Một chiếc máy bay giấy nhỏ đang nghỉ trên quyển vở mở.
* *Chữ ngắn:* **"Chưa có thông báo mới — Chúc bạn làm bài tốt!"**


4. **Màn hình khóa (`SCR-04`):**
* *Hình ảnh:* Hình chiếc bảng đen + viên phấn hoặc nhân vật linh vật (ví dụ: chú cú học bài đeo kính / chiếc laptop đang "ngủ gật" với dấu `Zzz` vector đơn giản).
* *Chữ ngắn:* **"Tạm nghỉ màn hình — Cùng nhìn lên bảng nhé!"**



*Kỹ thuật triển khai trong JavaFX:* Vẽ các hình này bằng Figma/Inkscape (tối đa 5–12 path đơn giản), export SVG rồi nạp qua lớp `SvgIllustrationFactory` (tương tự `SvgIconFactory`) dùng `Group` chứa các `SVGPath` gán màu theo CSS class (`.illus-stroke`, `.illus-accent`, `.illus-muted`) để tự động đổi màu khi chuyển Sáng/Tối!

---

## 5. Hệ Thống Motion & Hiệu Ứng Mượt 60 FPS Trên JavaFX 21 (Đẹp nhưng KHÔNG giật lag)

JavaFX sử dụng pipeline đồ họa Prism (GPU Hardware Acceleration), nhưng rất dễ bị rớt FPS (tụt xuống 15–20fps) nếu lạm dụng hiệu ứng CSS sai cách. Dưới đây là quy tắc thiết kế chuyển động (Motion System) chuẩn cho LanMonitorFX:

### 5.1 Các hiệu ứng NÊN dùng (nhẹ, sang, mang lại cảm giác "xịn")

| Vị trí | Hiệu ứng Motion | Thông số kỹ thuật JavaFX | Giá trị UX mang lại |
| --- | --- | --- | --- |
| **Chuyển đổi Sub-bar (Lọc <-> Chọn nhóm)** | Cross-fade + trượt nhẹ | `FadeTransition` (0->1) + `TranslateTransition` (`Y: -6 -> 0`), `160ms`, `Interpolator.EASE_OUT` | Thay thế mượt mà, không gây giật layout bảng bên dưới |
| **Chuyển trạng thái Online / Live Indicator** | Chấm xanh "nhịp thở" nhẹ | `ScaleTransition` (`1.0 -> 1.35`) + `FadeTransition` trên 1 vòng tròn `Circle` riêng, chu kỳ `1.8s` | Tạo cảm giác hệ thống đang sống thực sự (chỉ gắn trên 1 chấm của Inspector/Header, **không** gắn lên 40 card cùng lúc!) |
| **Đóng/mở khung Inspector** | Fade nội dung + mượt thanh chia | `Timeline` nội suy `SplitPane` dividerPosition (`200ms`, `EASE_BOTH`) | Tự nhiên hơn hẳn việc ẩn/hiện đột ngột |
| **Thẻ Tin nhắn mới (`SCR-02`)** | Trượt nhẹ từ trên xuống | `FadeTransition` + `TranslateTransition` (`Y: -10 -> 0`, `200ms`, `EASE_OUT`) | Thu hút sự chú ý vào tin nhắn mới vừa đến |
| **Nút `Sao chép IP` thành công** | Micro-feedback đổi icon | Đổi icon `Copy` -> `Check` màu xanh + chữ `"Đã chép"` trong `1.5s` (`PauseTransition`) rồi tự trả lại | Không cần bật `Alert` popup phiền phức chỉ vì bấm Copy |
| **Popup thông báo nổi (`CMP-06`)** | Pop-in tinh tế | `Scale` `0.95 -> 1.0` + `Opacity` `0 -> 1` trong `180ms` (`EASE_OUT`) | Nổi bật, chuyên nghiệp, không bị giật cục |
| **Hover trên `ClientCard**` | Đổi màu viền + nâng nhẹ | CSS `-fx-border-color` + `TranslateY` (`0 -> -2px`, `120ms`) | Phản hồi trực quan khi rê chuột qua phòng máy |

### 5.2 "Vùng cấm" hiệu năng trên JavaFX (Tránh tuyệt đối để không giật lag!)

1. **KHÔNG gắn `DropShadow` hoặc `GaussianBlur` lên 40 `ClientCard` bên trong `ScrollPane`/`FlowPane`:** Hiệu ứng đổ bóng mềm trên nhiều node có ảnh `ImageView` thay đổi mỗi 2 giây buộc JavaFX phải tính lại bộ đệm bóng liên tục khi cuộn và khi nhận frame mới -> lag rất nặng. Hãy dùng **viền 1px sắc nét** cho Card; chỉ dùng 1 `DropShadow` rất nhẹ cho Popup/Modal tĩnh.
2. **KHÔNG animate thuộc tính Layout (`prefWidth`, `prefHeight`, `padding`) liên tục:** Thay đổi kích thước layout ép JavaFX chạy lại vòng `layoutChildren()` toàn bộ cây Scene Graph ở mỗi khung hình. Luôn ưu tiên animate **`opacity`**, **`translateX/Y`**, **`scaleX/Y`** (chạy trực tiếp trên GPU texture).
3. **Bật `setCache(true)` + `CacheHint.SPEED` trong lúc animate Panel phức tạp**, sau đó tắt về `CacheHint.DEFAULT` khi hiệu ứng kết thúc (đặc biệt với màn hình khóa hoặc chuyển tab) để chữ không bị mờ mà chuyển động vẫn 60fps.
4. **Không chạy animation vô hạn trên từng dòng TableView hoặc 40 thẻ Grid:** Nếu muốn thể hiện máy đang ở chế độ HD hay Online trên 40 thẻ, dùng chấm tĩnh có viền nhẹ; chỉ chạy hiệu ứng nhịp thở (`Pulse`) ở đúng 1 vị trí trung tâm (Inspector hoặc thanh trạng thái Client).
5. **Giữ vững `INV-04` và `INV-05`:** Mọi trigger hiệu ứng nhận từ socket (`Platform.runLater()`) nên được chống dội (debounce/coalesce) để nếu có 20 máy kết nối cùng 1 giây thì UI không chạy 20 animation chồng chéo nhau.



---

## 6. Lộ trình thực hiện theo thứ tự ưu tiên (giữ nguyên 100% `INV-01`–`INV-06`)

Để tránh việc đập đi xây lại gây hỏng các tính năng mạng đang chạy tốt (`INV-01` đến `INV-06`), bạn nên làm theo 4 bước cuốn chiếu:

1. **Bước 1 — Dựng bộ Design Tokens & CSS mới (`theme-light.css` làm mặc định, `theme.css` làm Soft Dark):**
* Thay bảng màu Cyberpunk bằng bảng màu **Modern Classroom**, xóa toàn bộ `DropShadow Neon`, chuẩn hóa bo góc (`8px`/`12px`) và font monospace cho số liệu.


2. **Bước 2 — Tinh gọn Layout FXML & Xóa lỗi cắt chữ `...`:**
* Rút gọn `server_main.fxml` từ 5 tầng ngang xuống 2 tầng; rút gọn `clientTable` từ 9 cột xuống 5 cột (gộp `Tên + MSSV + Thời lượng` vào 1 cell 2 dòng có Tooltip); gom nút nguy hiểm vào `MenuButton`; sửa lỗi Selection Duality (`ISS-02`).


* Làm lại `client_main.fxml` theo layout 1 cột điểm danh + minh họa học đường, loại bỏ thẻ `THIS DESK` thừa và lỗi `ISS-01`.




3. **Bước 3 — Nâng cấp thẩm mỹ học đường (`SvgIllustrationFactory`) & `SCR-04`:**
* Thêm 4 minh họa vector phẳng cho Empty State & Màn hình khóa thân thiện; gom Popup `CMP-06` chống mở chồng nhiều cửa sổ.


4. **Bước 4 — Gắn lớp Motion Utility (`MotionHelper.java`):**
* Viết 1 class nhỏ cung cấp các hàm tĩnh tái sử dụng (`fadeSlideIn`, `swapBars`, `pulseNode`, `copyFeedback`) với thông số `150–200ms` chuẩn xác.



Bạn có muốn mình tạo luôn một **bản Interactive Prototype HTML/CSS/JS trực quan** (xem thử trực tiếp cả màn hình Giáo viên, màn hình Sinh viên, Màn hình khóa, chuyển Sáng/Tối và test animation ngay tại đây) hoặc viết sẵn **file `theme-light.css` + `theme-dark.css` + `MotionHelper.java` chuẩn JavaFX 21** để bạn ghép thẳng vào dự án LanMonitorFX không?