package com.fiwpr06.lanmonitorfx.ui;

import com.fiwpr06.lanmonitorfx.ai.AiConfig;
import com.fiwpr06.lanmonitorfx.ai.AiEvidence;
import com.fiwpr06.lanmonitorfx.ai.AiProctoringService;
import com.fiwpr06.lanmonitorfx.event.AiAlertEvent;
import com.fiwpr06.lanmonitorfx.event.EventBus;
import com.fiwpr06.lanmonitorfx.model.ClientSession;
import com.fiwpr06.lanmonitorfx.network.Protocol;
import com.fiwpr06.lanmonitorfx.server.ClientRegistry;
import com.fiwpr06.lanmonitorfx.server.TcpServer;
import com.fiwpr06.lanmonitorfx.util.AlertHelper;
import com.fiwpr06.lanmonitorfx.util.FileLogger;
import com.fiwpr06.lanmonitorfx.util.ImageUtil;
import com.fiwpr06.lanmonitorfx.util.SvgIconFactory;
import com.fiwpr06.lanmonitorfx.util.ThemeManager;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.value.ChangeListener;
import javafx.css.PseudoClass;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.PasswordField;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.control.cell.CheckBoxTableCell;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import com.fiwpr06.lanmonitorfx.util.MotionHelper;
import com.fiwpr06.lanmonitorfx.util.SvgIllustrationFactory;
import javafx.beans.binding.Bindings;
import javafx.beans.property.SimpleObjectProperty;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Controller chính quản lý bảng điều khiển phía Giáo viên (Surveillance Dashboard).
 * Hỗ trợ các tính năng giám sát chuyên sâu:
 * - Bảng Master-Detail: Nhấp chọn một máy tính bất kỳ để hiển thị màn hình trực tiếp và telemetry chi tiết.
 * - Cột thao tác nhanh trực tiếp trên từng dòng bảng (Nhắn tin, Khóa / Mở khóa động).
 * - Cơ chế kiểm soát trạng thái thông minh (State-Driven Controls): tự động vô hiệu hóa lệnh khi máy Offline.
 * - Tự động co giãn màn hình trực tiếp kích thước lớn, sắc nét.
 * - Lưu ảnh bằng chứng giám sát (Snapshot Evidence Capture) vào thư mục captures/evidence/.
 * - Tuần tra màn hình (Screen Patrol): duyệt nhanh qua màn hình các máy tính.
 * - Bộ lọc & tìm kiếm tức thì theo Tên, MSSV, IP và trạng thái.
 * - Thanh thống kê tổng quan phòng máy LAN theo thời gian thực.
 * - Tuân thủ nghiêm ngặt chuẩn Zero-Emoji để loại bỏ hoàn toàn lỗi hiển thị font.
 */
public class ServerMainController {

    @FXML private TabPane tabPane;
    @FXML private Tab tabLog;
    @FXML private SplitPane splitPane;

    // --- ĐIỀU HƯỚNG TAB HEADER & SUB-BAR ---
    @FXML private ToggleGroup tabToggleGroup;
    @FXML private ToggleButton btnTabList;
    @FXML private ToggleButton btnTabGrid;
    @FXML private ToggleButton btnTabLogs;
    @FXML private ToggleButton btnTabAi;
    @FXML private StackPane subBarStack;
    @FXML private HBox barFilter;
    @FXML private Label lblOnlineCountBadge;
    @FXML private MenuButton menuGlobalActions;
    @FXML private MenuItem menuItemLockAll;
    @FXML private MenuItem menuItemUnlockAll;

    // --- CÁC NÚT ĐIỀU KHIỂN CŨ (BACKWARD-COMPATIBLE) ---
    @FXML private Button btnLockAll;
    @FXML private Button btnUnlockAll;

    // --- THANH THAO TÁC THEO MÁY ĐƯỢC CHỌN (CONTEXTUAL ACTION BAR) ---
    @FXML private HBox selectionBar;
    @FXML private Label lblSelectedCount;
    @FXML private Button btnActionNotify;
    @FXML private Button btnActionLock;
    @FXML private Button btnActionUnlock;
    @FXML private Button btnActionShutdown;
    @FXML private Button btnActionRestart;

    // --- THANH THỐNG KÊ GIÁM SÁT (CLASSROOM TELEMETRY METRIC BAR) ---
    @FXML private Label lblMetricTotal;
    @FXML private Label lblMetricOnline;
    @FXML private Label lblMetricOffline;
    @FXML private Label lblMetricWarning;

    // --- BỘ LỌC & TÌM KIẾM ---
    @FXML private TextField txtSearch;
    @FXML private ComboBox<String> cboStatusFilter;

    // --- BẢNG DANH SÁCH MÁY TÍNH (MASTER TABLE - 5 CỘT TINH GỌN) ---
    @FXML private TableView<ClientSession> clientTable;
    @FXML private TableColumn<ClientSession, Boolean> colSelect;
    @FXML private TableColumn<ClientSession, ClientSession> colStudent;
    @FXML private TableColumn<ClientSession, String> colIp;
    @FXML private TableColumn<ClientSession, String> colStatus;
    @FXML private TableColumn<ClientSession, Void> colActions;

    // --- KHUNG GIÁM SÁT CHI TIẾT TRỰC TIẾP (LIVE SURVEILLANCE INSPECTOR) ---
    @FXML private VBox inspectorContainer;
    @FXML private VBox inspectorPlaceholder;
    @FXML private VBox inspectorContent;
    @FXML private VBox inspectorScreenBox;
    @FXML private Label lblInspectorName;
    @FXML private Label lblInspectorSub;
    @FXML private Label lblInspectorBadge;
    @FXML private ImageView imgInspectorScreen;
    @FXML private Label lblInspectorSignal;
    @FXML private Label lblPatrolIndex;
    @FXML private Label lblInspectorConnect;
    @FXML private Label lblInspectorDisconnect;
    @FXML private Label lblInspectorDuration;
    @FXML private Label lblInspectorFrames;

    // --- HỘP ĐIỀU KHIỂN INSPECTOR THÔNG MINH ---
    @FXML private VBox boxInspectorControls;
    @FXML private Pane rowInspectorActiveControls;
    @FXML private HBox rowInspectorOfflineBanner;
    @FXML private Label lblInspectorOfflineNotice;
    @FXML private Button btnInspectorToggleLock;
    @FXML private Button btnInspectorNotify;
    @FXML private Button btnInspectorRestart;
    @FXML private Button btnInspectorShutdown;

    // --- NÚT TIỆN ÍCH INSPECTOR & SIDEBAR ---
    @FXML private Button btnZoomInspector;
    @FXML private Button btnSaveEvidence;
    @FXML private Button btnToggleInspector;
    @FXML private Button btnPrevPatrol;
    @FXML private Button btnNextPatrol;

    // --- LƯỚI GIÁM SÁT MÀN HÌNH & NHẬT KÝ ---
    @FXML private FlowPane monitorGrid;
    @FXML private Label statusBar;

    @FXML private Label lblServerIp;
    @FXML private Button btnCopyIp;
    @FXML private Button btnThemeToggle;

    @FXML private TextArea txtLiveLog;
    @FXML private Label lblLogStatus;

    // --- TAB CẢNH BÁO AI & XEM BẰNG CHỨNG ---
    @FXML private Tab tabAi;
    @FXML private ToggleButton btnToggleAiMonitor;
    @FXML private Button btnAiSettings;
    @FXML private Label lblAiModeStatus;
    @FXML private Button btnClearGoldenRef;
    @FXML private Button btnOpenAiEvidenceFolder;
    @FXML private TableView<AiEvidence> aiEvidenceTable;
    @FXML private TableColumn<AiEvidence, String> colAiTime;
    @FXML private TableColumn<AiEvidence, String> colAiStudent;
    @FXML private TableColumn<AiEvidence, String> colAiDeviation;
    @FXML private TableColumn<AiEvidence, String> colAiCategory;
    @FXML private TableColumn<AiEvidence, String> colAiConfidence;
    @FXML private Label lblAiDetailTitle;
    @FXML private Label lblAiDetailApp;
    @FXML private Label lblAiDetailReason;
    @FXML private StackPane aiPreviewBox;
    @FXML private ImageView imgAiEvidencePreview;
    @FXML private Button btnAiZoomClient;
    @FXML private Button btnAiNotifyClient;
    @FXML private Button btnAiLockClient;
    @FXML private Button btnAiMarkReviewed;

    private ClientRegistry registry;
    private TcpServer tcpServer;
    private final Map<String, Node> cardNodes = new HashMap<>();

    private FilteredList<ClientSession> filteredClients;
    private SortedList<ClientSession> sortedClients;
    private ClientSession currentInspectedSession;
    private Timeline liveTelemetryTimer;

    private AiConfig aiConfig;
    private AiProctoringService aiProctoringService;
    private final ObservableList<AiEvidence> aiEvidenceList = FXCollections.observableArrayList();
    private java.util.function.Consumer<AiAlertEvent> aiAlertListener;

    @FXML
    public void initialize() {
        setupTabNavigation();
        setupFilterControls();
        setupTableColumns();
        setupTableRowContextMenu();
        setupTableSelectionListener();
        setupResponsiveScreenScaling();
        setupButtonIcons();
        initServerIpDisplay();
        initLiveLogTab();
        initAiProctoringTab();
        initTelemetryTimer();
        initThemeToggle();
        showInspectorFor(null);
    }

    private void setupTabNavigation() {
        if (tabToggleGroup != null) {
            tabToggleGroup.selectedToggleProperty().addListener((obs, oldVal, newVal) -> {
                if (newVal == null && oldVal != null) {
                    oldVal.setSelected(true); // Ngăn bỏ chọn rỗng
                    return;
                }
                if (tabPane != null) {
                    if (newVal == btnTabList) {
                        tabPane.getSelectionModel().select(0);
                        if (subBarStack != null) {
                            subBarStack.setVisible(true);
                            subBarStack.setManaged(true);
                        }
                    } else if (newVal == btnTabGrid) {
                        tabPane.getSelectionModel().select(1);
                        if (subBarStack != null) {
                            subBarStack.setVisible(true);
                            subBarStack.setManaged(true);
                        }
                    } else if (newVal == btnTabLogs) {
                        tabPane.getSelectionModel().select(2);
                        if (subBarStack != null) {
                            subBarStack.setVisible(false);
                            subBarStack.setManaged(false);
                        }
                    } else if (newVal == btnTabAi) {
                        tabPane.getSelectionModel().select(3);
                        if (subBarStack != null) {
                            subBarStack.setVisible(false);
                            subBarStack.setManaged(false);
                        }
                    }
                }
            });

            if (tabPane != null) {
                tabPane.getSelectionModel().selectedIndexProperty().addListener((obs, oldIdx, newIdx) -> {
                    if (newIdx != null) {
                        int idx = newIdx.intValue();
                        if (idx == 0 && btnTabList != null) btnTabList.setSelected(true);
                        else if (idx == 1 && btnTabGrid != null) btnTabGrid.setSelected(true);
                        else if (idx == 2 && btnTabLogs != null) btnTabLogs.setSelected(true);
                        else if (idx == 3 && btnTabAi != null) btnTabAi.setSelected(true);
                    }
                });
            }
        }
    }

    private void setupButtonIcons() {
        if (btnInspectorNotify != null) {
            btnInspectorNotify.setGraphic(SvgIconFactory.createChatIcon("#00D2E6", 0.7));
        }
        if (btnInspectorRestart != null) {
            btnInspectorRestart.setGraphic(SvgIconFactory.createRestartIcon("#94A3B8", 0.7));
        }
        if (btnInspectorShutdown != null) {
            btnInspectorShutdown.setGraphic(SvgIconFactory.createPowerIcon("#EF4444", 0.7));
        }
        if (btnZoomInspector != null) {
            btnZoomInspector.setGraphic(SvgIconFactory.createZoomIcon("#00D2E6", 0.7));
        }
        if (btnSaveEvidence != null) {
            btnSaveEvidence.setGraphic(SvgIconFactory.createCameraIcon("#2EE68A", 0.7));
        }
        if (btnToggleInspector != null) {
            btnToggleInspector.setGraphic(SvgIconFactory.createSidebarHideIcon("#94A3B8", 0.65));
        }
        if (btnPrevPatrol != null) {
            btnPrevPatrol.setTooltip(new Tooltip("Tuần tra máy tính phía trước trong danh sách"));
        }
        if (btnNextPatrol != null) {
            btnNextPatrol.setTooltip(new Tooltip("Tuần tra máy tính tiếp theo trong danh sách"));
        }
    }

    @FXML
    private void onToggleInspector() {
        if (splitPane != null && inspectorContainer != null) {
            if (splitPane.getItems().contains(inspectorContainer)) {
                // Đang hiện -> Ẩn hoàn toàn 100% để mở rộng danh sách bảng
                splitPane.getItems().remove(inspectorContainer);
                inspectorContainer.setVisible(false);
                inspectorContainer.setManaged(false);
                if (btnToggleInspector != null) {
                    btnToggleInspector.setText("Hiện màn hình");
                    btnToggleInspector.setGraphic(SvgIconFactory.createSidebarShowIcon("#00D2E6", 0.65));
                }
                setStatus("Đã ẩn khung màn hình giám sát để mở rộng bảng danh sách máy tính 100%");
            } else {
                // Đang ẩn -> Hiện lại với tỷ lệ chuẩn 60/40
                inspectorContainer.setVisible(true);
                inspectorContainer.setManaged(true);
                splitPane.getItems().add(inspectorContainer);
                Platform.runLater(() -> splitPane.setDividerPosition(0, 0.60));
                if (btnToggleInspector != null) {
                    btnToggleInspector.setText("Ẩn màn hình");
                    btnToggleInspector.setGraphic(SvgIconFactory.createSidebarHideIcon("#94A3B8", 0.65));
                }
                setStatus("Đã hiển thị lại khung màn hình giám sát chi tiết");
            }
        }
    }

    private void setupResponsiveScreenScaling() {
        // Tự động co giãn kích thước ảnh chụp màn hình theo chiều rộng thực tế của khung
        if (inspectorScreenBox != null && imgInspectorScreen != null) {
            imgInspectorScreen.fitWidthProperty().bind(inspectorScreenBox.widthProperty().subtract(24));
        }
    }

    private void setupFilterControls() {
        if (cboStatusFilter != null) {
            cboStatusFilter.getItems().addAll("Tất cả trạng thái", "Trực tuyến (Online)", "Rời mạng (Offline)", "Đang khóa");
            cboStatusFilter.setValue("Tất cả trạng thái");
            cboStatusFilter.setOnAction(e -> applyFilter());
        }
        if (txtSearch != null) {
            txtSearch.textProperty().addListener((obs, oldVal, newVal) -> applyFilter());
        }
    }

    private void applyFilter() {
        if (filteredClients == null) return;

        String search = txtSearch != null ? txtSearch.getText().trim().toLowerCase() : "";
        String statusFilter = cboStatusFilter != null ? cboStatusFilter.getValue() : "Tất cả trạng thái";

        filteredClients.setPredicate(session -> {
            boolean matchesSearch = search.isEmpty()
                    || session.getHoTen().toLowerCase().contains(search)
                    || session.getMssv().toLowerCase().contains(search)
                    || session.getIpAddress().toLowerCase().contains(search);

            if (!matchesSearch) return false;

            if ("Trực tuyến (Online)".equals(statusFilter)) {
                return "Online".equalsIgnoreCase(session.getStatus());
            } else if ("Rời mạng (Offline)".equals(statusFilter)) {
                return "Offline".equalsIgnoreCase(session.getStatus());
            } else if ("Đang khóa".equals(statusFilter)) {
                return session.isWarning();
            }
            return true;
        });

        updatePatrolIndex();
    }

    @FXML
    private void onRefreshTable() {
        if (txtSearch != null) txtSearch.clear();
        if (cboStatusFilter != null) cboStatusFilter.setValue("Tất cả trạng thái");
        applyFilter();
        updateStatusAndMetrics();
    }

    private void setupTableSelectionListener() {
        clientTable.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            showInspectorFor(newVal);
            updatePatrolIndex();
        });
    }

    // --- HIỂN THỊ KHUNG GIÁM SÁT CHI TIẾT (LIVE INSPECTOR) ---

    private void showInspectorFor(ClientSession session) {
        if (session == null) {
            currentInspectedSession = null;
            if (inspectorPlaceholder != null) {
                inspectorPlaceholder.getChildren().clear();
                Node emptyIllus = SvgIllustrationFactory.createNoSelection(140, 100);
                Label title = new Label("CHƯA CHỌN HỌC SINH");
                title.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: -text-secondary;");
                Label desc = new Label("Nhấp chọn một học sinh trong bảng bên trái để theo dõi màn hình trực tiếp và điều khiển.");
                desc.setWrapText(true);
                desc.setMaxWidth(340);
                desc.setStyle("-fx-font-size: 12px; -fx-text-fill: -text-muted; -fx-text-alignment: center;");
                inspectorPlaceholder.getChildren().addAll(emptyIllus, title, desc);
                inspectorPlaceholder.setVisible(true);
                inspectorPlaceholder.setManaged(true);
            }
            if (inspectorContent != null) {
                inspectorContent.setVisible(false);
                inspectorContent.setManaged(false);
            }
            if (imgInspectorScreen != null) {
                imgInspectorScreen.imageProperty().unbind();
                imgInspectorScreen.setImage(null);
            }
            return;
        }

        currentInspectedSession = session;
        if (inspectorPlaceholder != null) {
            inspectorPlaceholder.setVisible(false);
            inspectorPlaceholder.setManaged(false);
        }
        if (inspectorContent != null) {
            inspectorContent.setVisible(true);
            inspectorContent.setManaged(true);
        }

        lblInspectorName.setText(session.getHoTen());
        lblInspectorSub.setText("MSSV: " + session.getMssv() + " | IP: " + session.getIpAddress());

        // Gắn liên kết màn hình trực tiếp
        imgInspectorScreen.imageProperty().unbind();
        imgInspectorScreen.imageProperty().bind(session.lastScreenProperty());

        updateInspectorDetails();
    }

    private void updateInspectorDetails() {
        if (currentInspectedSession == null) return;

        boolean isOnline = "Online".equalsIgnoreCase(currentInspectedSession.getStatus());
        boolean isWarning = currentInspectedSession.isWarning();

        lblInspectorBadge.getStyleClass().removeAll("badge-online", "badge-offline", "badge-warning");
        if (isWarning) {
            lblInspectorBadge.setText("Đang bị khóa");
            lblInspectorBadge.getStyleClass().add("badge-warning");
        } else if (isOnline) {
            lblInspectorBadge.setText("Đang hoạt động");
            lblInspectorBadge.getStyleClass().add("badge-online");
        } else {
            lblInspectorBadge.setText("Đã rời mạng");
            lblInspectorBadge.getStyleClass().add("badge-offline");
        }

        if (lblInspectorSignal != null) {
            if (isOnline) {
                lblInspectorSignal.setText("Trực tiếp (" + currentInspectedSession.getLastActiveTime() + ")");
                lblInspectorSignal.getStyleClass().setAll("inspector-signal-live");
            } else {
                lblInspectorSignal.setText("Mất kết nối lúc " + currentInspectedSession.getDisconnectTime());
                lblInspectorSignal.getStyleClass().setAll("inspector-signal-offline");
            }
        }

        // Cập nhật các nút thao tác thông minh theo trạng thái
        if (rowInspectorActiveControls != null && rowInspectorOfflineBanner != null) {
            if (isOnline) {
                rowInspectorActiveControls.setVisible(true);
                rowInspectorActiveControls.setManaged(true);
                rowInspectorOfflineBanner.setVisible(false);
                rowInspectorOfflineBanner.setManaged(false);

                if (btnInspectorToggleLock != null) {
                    btnInspectorToggleLock.setAlignment(Pos.CENTER);
                    if (isWarning) {
                        btnInspectorToggleLock.setText("Mở khóa");
                        btnInspectorToggleLock.setGraphic(SvgIconFactory.createUnlockIcon("#0B0E14", 0.7));
                        btnInspectorToggleLock.getStyleClass().setAll("button", "btn-action-primary-highlight");
                    } else {
                        btnInspectorToggleLock.setText("Khóa máy");
                        btnInspectorToggleLock.setGraphic(SvgIconFactory.createLockIcon("#0B0E14", 0.7));
                        btnInspectorToggleLock.getStyleClass().setAll("button", "btn-action-primary");
                    }
                }
            } else {
                rowInspectorActiveControls.setVisible(false);
                rowInspectorActiveControls.setManaged(false);
                rowInspectorOfflineBanner.setVisible(true);
                rowInspectorOfflineBanner.setManaged(true);
                if (lblInspectorOfflineNotice != null) {
                    lblInspectorOfflineNotice.setText("Máy tính đã rời mạng lúc " + currentInspectedSession.getDisconnectTime() + " (Không thể gửi lệnh khi máy tắt)");
                }
            }
        }

        lblInspectorConnect.setText(currentInspectedSession.getConnectTime());
        lblInspectorDisconnect.setText(currentInspectedSession.getDisconnectTime());
        lblInspectorDuration.setText(currentInspectedSession.getDuration());
        lblInspectorFrames.setText(currentInspectedSession.getFrameCount() + " frames");
    }

    private void updatePatrolIndex() {
        if (lblPatrolIndex == null) return;
        int total = clientTable.getItems().size();
        int current = clientTable.getSelectionModel().getSelectedIndex() + 1;
        if (total == 0 || current <= 0) {
            lblPatrolIndex.setText("Máy 0 / 0");
        } else {
            lblPatrolIndex.setText("Máy " + current + " / " + total);
        }
    }

    // --- CÁC HÀNH ĐỘNG TUẦN TRA & LƯU BẰNG CHỨNG GIÁM SÁT ---

    @FXML
    private void onPrevClient() {
        int index = clientTable.getSelectionModel().getSelectedIndex();
        if (index > 0) {
            clientTable.getSelectionModel().select(index - 1);
            clientTable.scrollTo(index - 1);
        }
    }

    @FXML
    private void onNextClient() {
        int index = clientTable.getSelectionModel().getSelectedIndex();
        if (index < clientTable.getItems().size() - 1) {
            clientTable.getSelectionModel().select(index + 1);
            clientTable.scrollTo(index + 1);
        }
    }

    @FXML
    private void onInspectorScreenClick(MouseEvent event) {
        if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2) {
            onZoomInspector();
        }
    }

    @FXML
    private void onZoomInspector() {
        if (currentInspectedSession != null) {
            openZoomWindow(currentInspectedSession);
        }
    }

    @FXML
    private void onSaveEvidence() {
        if (currentInspectedSession == null) {
            AlertHelper.warn("Chưa chọn máy tính", "Vui lòng chọn một máy tính để lưu ảnh bằng chứng.");
            return;
        }

        if (currentInspectedSession.getLastScreen() == null) {
            AlertHelper.warn("Chưa có hình ảnh", "Máy tính này hiện chưa truyền ảnh chụp màn hình.");
            return;
        }

        try {
            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            String fileName = "Evidence_" + currentInspectedSession.getMssv() + "_" + timestamp + ".png";
            File dir = new File("captures" + File.separator + "evidence");
            if (!dir.exists()) {
                dir.mkdirs();
            }

            File targetFile = new File(dir, fileName);
            boolean success = ImageUtil.saveImageToFile(currentInspectedSession.getLastScreen(), targetFile);

            if (success) {
                FileLogger.log("[GIÁM SÁT] [BẰNG CHỨNG] Đã lưu ảnh bằng chứng máy sinh viên "
                        + currentInspectedSession.getHoTen() + " (MSSV: " + currentInspectedSession.getMssv()
                        + ", IP: " + currentInspectedSession.getIpAddress() + ") vào: " + targetFile.getAbsolutePath());
                setStatus("Đã lưu ảnh bằng chứng vào " + targetFile.getName());
                AlertHelper.info("Lưu bằng chứng thành công",
                        "Đã lưu ảnh chụp màn hình làm bằng chứng vào:\n" + targetFile.getAbsolutePath());
            } else {
                AlertHelper.warn("Lỗi lưu ảnh", "Không thể ghi file ảnh bằng chứng xuống đĩa.");
            }
        } catch (Exception e) {
            AlertHelper.warn("Lỗi lưu ảnh", "Đã xảy ra lỗi: " + e.getMessage());
        }
    }

    @FXML
    private void onInspectorToggleLock() {
        if (currentInspectedSession == null || registry == null) return;
        if (!"Online".equalsIgnoreCase(currentInspectedSession.getStatus())) {
            AlertHelper.warn("Không thể thực thi", "Máy tính đã rời mạng. Không thể gửi lệnh tới máy tính đã tắt.");
            return;
        }

        if (currentInspectedSession.isWarning()) {
            registry.sendTo(currentInspectedSession.getClientId(), Protocol.CMD_UNLOCK);
            currentInspectedSession.setWarning(false);
            FileLogger.log("[GIÁM SÁT] [MỞ KHÓA] Giáo viên đã phát lệnh MỞ KHÓA máy sinh viên: " + currentInspectedSession.getHoTen());
            setStatus("Đã mở khóa máy: " + currentInspectedSession.getHoTen());
        } else {
            registry.sendTo(currentInspectedSession.getClientId(), Protocol.CMD_LOCK);
            currentInspectedSession.setWarning(true);
            FileLogger.log("[GIÁM SÁT] [KHÓA MÁY] Giáo viên đã phát lệnh KHÓA máy sinh viên: " + currentInspectedSession.getHoTen());
            setStatus("Đã khóa máy: " + currentInspectedSession.getHoTen());
        }

        updateInspectorDetails();
        if (clientTable != null) clientTable.refresh();
        updateStatusAndMetrics();
    }

    @FXML private void onInspectorNotify() {
        if (currentInspectedSession != null) {
            sendNotifyToClient(currentInspectedSession);
        }
    }

    @FXML private void onInspectorShutdown() {
        if (currentInspectedSession != null) {
            shutdownSingleClient(currentInspectedSession);
        }
    }

    @FXML private void onInspectorRestart() {
        if (currentInspectedSession != null) {
            restartSingleClient(currentInspectedSession);
        }
    }

    private void initTelemetryTimer() {
        liveTelemetryTimer = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            if (registry != null) {
                for (ClientSession c : registry.getClients()) {
                    c.updateLiveDuration();
                }
            }
            updateStatusAndMetrics();
            if (currentInspectedSession != null) {
                updateInspectorDetails();
            }
        }));
        liveTelemetryTimer.setCycleCount(Timeline.INDEFINITE);
        liveTelemetryTimer.play();
    }

    private void initServerIpDisplay() {
        String ip = detectLocalLanIp();
        if (lblServerIp != null) {
            lblServerIp.setText(ip);
        }
    }

    public static String detectLocalLanIp() {
        try {
            try (DatagramSocket socket = new DatagramSocket()) {
                socket.connect(InetAddress.getByName("8.8.8.8"), 10002);
                String ip = socket.getLocalAddress().getHostAddress();
                if (ip != null && !ip.isBlank() && !ip.startsWith("127.") && !ip.equals("0.0.0.0")) {
                    return ip;
                }
            } catch (Exception ignored) {}

            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface iface = interfaces.nextElement();
                if (iface.isLoopback() || !iface.isUp()) continue;

                Enumeration<InetAddress> addresses = iface.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress addr = addresses.nextElement();
                    if (addr instanceof Inet4Address && addr.isSiteLocalAddress()) {
                        return addr.getHostAddress();
                    }
                }
            }
            return InetAddress.getLocalHost().getHostAddress();
        } catch (Exception e) {
            return "127.0.0.1";
        }
    }

    
    private void initThemeToggle() {
        updateThemeButton(ThemeManager.getCurrentTheme());
        ThemeManager.addListener(this::updateThemeButton);
    }

    @FXML
    private void onToggleTheme() {
        if (btnThemeToggle != null && btnThemeToggle.getScene() != null) {
            ThemeManager.toggleTheme(btnThemeToggle.getScene());
        }
    }

    private void updateThemeButton(ThemeManager.Theme theme) {
        if (btnThemeToggle == null) return;
        if (theme == ThemeManager.Theme.DARK) {
            btnThemeToggle.setText("Giao diện sáng");
            btnThemeToggle.setGraphic(SvgIconFactory.createSunIcon("#F59E0B", 0.65));
            btnThemeToggle.setTooltip(new Tooltip("Chuyển sang giao diện sáng dịu mắt"));
        } else {
            btnThemeToggle.setText("Giao diện tối");
            btnThemeToggle.setGraphic(SvgIconFactory.createMoonIcon("#0284C7", 0.65));
            btnThemeToggle.setTooltip(new Tooltip("Chuyển sang giao diện tối bảo vệ mắt"));
        }
    }

    @FXML
    private void onCopyServerIp() {
        String ip = lblServerIp != null ? lblServerIp.getText().trim() : detectLocalLanIp();
        copyToClipboard(ip);

        if (btnCopyIp != null) {
            MotionHelper.copyFeedback(btnCopyIp);
            btnCopyIp.setText("Đã sao chép!");
            PauseTransition pause = new PauseTransition(Duration.seconds(2));
            pause.setOnFinished(e -> btnCopyIp.setText("Sao chép"));
            pause.play();
        }

        setStatus("Đã sao chép IP máy chủ (" + ip + ") vào bộ nhớ tạm.");
    }

    public static void copyToClipboard(String text) {
        Clipboard clipboard = Clipboard.getSystemClipboard();
        ClipboardContent content = new ClipboardContent();
        content.putString(text);
        clipboard.setContent(content);
    }

    private void initLiveLogTab() {
        if (txtLiveLog != null) {
            txtLiveLog.setText(FileLogger.readTodayLog());
            txtLiveLog.positionCaret(txtLiveLog.getLength());

            FileLogger.addListener(logLine -> Platform.runLater(() -> {
                txtLiveLog.appendText(logLine);
                txtLiveLog.positionCaret(txtLiveLog.getLength());
            }));
        }
    }

    public void initServer() {
        if (tcpServer != null) {
            tcpServer.stop();
        }
        initWithoutNetwork(new ClientRegistry());

        tcpServer = new TcpServer(Protocol.PORT, registry, session -> {
            Platform.runLater(this::updateStatusAndMetrics);
        });
        tcpServer.start();

        updateStatusAndMetrics();
        updateSelectionBar();
        initAiServiceForRegistry();
    }

    /**
     * Khởi tạo giao diện Server với ClientRegistry tùy biến mà không cần mở TCP Socket (Hữu ích cho UI Harness & Mock).
     */
    public void initWithoutNetwork(ClientRegistry customRegistry) {
        this.registry = customRegistry != null ? customRegistry : new ClientRegistry();

        filteredClients = new FilteredList<>(registry.getClients(), p -> true);
        sortedClients = new SortedList<>(filteredClients);
        sortedClients.comparatorProperty().bind(clientTable.comparatorProperty());

        clientTable.setItems(sortedClients);

        registry.getClients().addListener((ListChangeListener<ClientSession>) change -> {
            while (change.next()) {
                if (change.wasAdded()) {
                    for (ClientSession addedSession : change.getAddedSubList()) {
                        addClientCard(addedSession);
                        addedSession.selectedProperty().addListener((obs, oldVal, newVal) -> updateSelectionBar());
                    }
                }
                if (change.wasRemoved()) {
                    for (ClientSession removedSession : change.getRemoved()) {
                        removeClientCard(removedSession);
                    }
                }
            }
            updateStatusAndMetrics();
            updateSelectionBar();
            updatePatrolIndex();
        });

        updateStatusAndMetrics();
        updateSelectionBar();
        initAiServiceForRegistry();
    }

    private void setupTableColumns() {
        clientTable.setEditable(true);
        clientTable.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);

        if (colSelect != null) {
            CheckBox selectAll = new CheckBox();
            selectAll.setOnAction(e -> {
                boolean val = selectAll.isSelected();
                if (registry != null) {
                    for (ClientSession c : registry.getClients()) {
                        c.setSelected(val);
                    }
                }
            });
            colSelect.setGraphic(selectAll);
            colSelect.setCellValueFactory(cellData -> cellData.getValue().selectedProperty());
            colSelect.setCellFactory(CheckBoxTableCell.forTableColumn(colSelect));
            colSelect.setEditable(true);
        }

        // CỘT HỌC SINH (2 DÒNG: Họ tên trên + MSSV • Thời lượng dưới)
        if (colStudent != null) {
            colStudent.setCellValueFactory(cellData -> new SimpleObjectProperty<>(cellData.getValue()));
            colStudent.setCellFactory(col -> new TableCell<ClientSession, ClientSession>() {
                private final VBox box = new VBox(2);
                private final Label lblName = new Label();
                private final Label lblSub = new Label();

                {
                    box.setAlignment(Pos.CENTER_LEFT);
                    lblName.getStyleClass().add("table-row-student-name");
                    lblSub.getStyleClass().add("table-row-student-sub");
                    box.getChildren().addAll(lblName, lblSub);
                }

                @Override
                protected void updateItem(ClientSession session, boolean empty) {
                    super.updateItem(session, empty);
                    lblSub.textProperty().unbind(); // Bắt buộc unbind tránh rò rỉ bộ nhớ và nhảy sai khi VirtualFlow tái sử dụng cell

                    if (empty || session == null) {
                        setGraphic(null);
                        setText(null);
                    } else {
                        lblName.setText(session.getHoTen());
                        lblSub.textProperty().bind(Bindings.createStringBinding(
                                () -> session.getMssv() + " • " + session.getDuration(),
                                session.durationProperty(), session.mssvProperty()
                        ));
                        setGraphic(box);
                        setText(null);
                    }
                }
            });
        }

        // CỘT ĐỊA CHỈ IP
        if (colIp != null) {
            colIp.setCellValueFactory(data -> data.getValue().ipAddressProperty());
            colIp.setCellFactory(col -> new TableCell<ClientSession, String>() {
                @Override
                protected void updateItem(String ip, boolean empty) {
                    super.updateItem(ip, empty);
                    if (empty || ip == null) {
                        setText(null);
                        setGraphic(null);
                    } else {
                        setText(ip);
                        setStyle("-fx-font-family: 'Consolas', monospace; -fx-alignment: CENTER; -fx-font-size: 12px;");
                    }
                }
            });
        }

        // CỘT TRẠNG THÁI: Hiển thị 3 trạng thái dạng Pill Badge tinh tế
        if (colStatus != null) {
            colStatus.setCellValueFactory(data -> data.getValue().statusProperty());
            colStatus.setCellFactory(col -> new TableCell<ClientSession, String>() {
                private final Label pill = new Label();
                {
                    pill.setAlignment(Pos.CENTER);
                    setAlignment(Pos.CENTER);
                }
                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                        setText(null);
                        setGraphic(null);
                    } else {
                        ClientSession s = getTableRow().getItem();
                        String detail = s.getDetailedStatus();
                        pill.setText(detail);
                        if ("Đang hoạt động".equals(detail)) {
                            pill.setStyle("-fx-background-color: -color-success-subtle; -fx-text-fill: -color-success; -fx-font-weight: bold; -fx-padding: 3px 8px; -fx-background-radius: 12px; -fx-font-size: 11px;");
                        } else if ("Đang bị khóa".equals(detail)) {
                            pill.setStyle("-fx-background-color: -color-danger-subtle; -fx-text-fill: -color-danger; -fx-font-weight: bold; -fx-padding: 3px 8px; -fx-background-radius: 12px; -fx-font-size: 11px;");
                        } else {
                            pill.setStyle("-fx-background-color: -bg-subtle; -fx-text-fill: -text-muted; -fx-font-weight: bold; -fx-padding: 3px 8px; -fx-background-radius: 12px; -fx-font-size: 11px;");
                        }
                        setGraphic(pill);
                        setText(null);
                    }
                }
            });
        }

        // CỘT THAO TÁC NHANH: Nút Nhắn tin và Nút Khóa / Mở khóa động dạng Icon Vector SVG + Tooltip
        if (colActions != null) {
            colActions.setCellFactory(col -> new TableCell<>() {
                private final Button btnMsg = new Button();
                private final Button btnLock = new Button();
                private final HBox pane = new HBox(5, btnMsg, btnLock);

                {
                    pane.setAlignment(Pos.CENTER);
                    btnMsg.getStyleClass().addAll("btn-icon-cell", "btn-table-action-msg");
                    btnLock.getStyleClass().addAll("btn-icon-cell", "btn-table-action-lock");

                    btnMsg.setGraphic(SvgIconFactory.createChatIcon("#00D2E6", 0.65));

                    btnMsg.setOnAction(e -> {
                        ClientSession s = getTableRow() != null ? getTableRow().getItem() : null;
                        if (s != null) sendNotifyToClient(s);
                    });

                    btnLock.setOnAction(e -> {
                        ClientSession s = getTableRow() != null ? getTableRow().getItem() : null;
                        if (s != null && registry != null) {
                            if (!"Online".equalsIgnoreCase(s.getStatus())) {
                                AlertHelper.warn("Không thể thực thi", "Máy tính đã ngắt kết nối. Không thể gửi lệnh tới máy đã tắt.");
                                return;
                            }
                            if (s.isWarning()) {
                                registry.sendTo(s.getClientId(), Protocol.CMD_UNLOCK);
                                s.setWarning(false);
                                FileLogger.log("[GIÁM SÁT] [MỞ KHÓA] Giáo viên đã phát lệnh MỞ KHÓA máy sinh viên: " + s.getHoTen());
                                setStatus("Đã mở khóa máy: " + s.getHoTen());
                            } else {
                                registry.sendTo(s.getClientId(), Protocol.CMD_LOCK);
                                s.setWarning(true);
                                FileLogger.log("[GIÁM SÁT] [KHÓA MÁY] Giáo viên đã phát lệnh KHÓA máy sinh viên: " + s.getHoTen());
                                setStatus("Đã khóa máy: " + s.getHoTen());
                            }
                            clientTable.refresh();
                            updateStatusAndMetrics();
                            if (currentInspectedSession == s) updateInspectorDetails();
                        }
                    });
                }

                @Override
                protected void updateItem(Void item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                        setGraphic(null);
                    } else {
                        ClientSession s = getTableRow().getItem();
                        boolean isOnline = "Online".equalsIgnoreCase(s.getStatus());
                        btnMsg.setDisable(!isOnline);
                        btnLock.setDisable(!isOnline);

                        if (isOnline) {
                            Tooltip.install(btnMsg, new Tooltip("Nhắn tin riêng cho " + s.getHoTen()));
                            if (s.isWarning()) {
                                btnLock.setGraphic(SvgIconFactory.createUnlockIcon("#2EE68A", 0.65));
                                btnLock.getStyleClass().setAll("btn-icon-cell", "btn-table-action-unlock");
                                Tooltip.install(btnLock, new Tooltip("Mở khóa màn hình máy " + s.getHoTen()));
                            } else {
                                btnLock.setGraphic(SvgIconFactory.createLockIcon("#F59E0B", 0.65));
                                btnLock.getStyleClass().setAll("btn-icon-cell", "btn-table-action-lock");
                                Tooltip.install(btnLock, new Tooltip("Khóa màn hình máy " + s.getHoTen()));
                            }
                        } else {
                            btnLock.setGraphic(SvgIconFactory.createLockIcon("#64748B", 0.65));
                            btnLock.getStyleClass().setAll("btn-icon-cell", "btn-table-action-lock");
                            Tooltip.install(btnMsg, new Tooltip("Máy tính đã ngắt kết nối"));
                            Tooltip.install(btnLock, new Tooltip("Máy tính đã ngắt kết nối"));
                        }
                        setGraphic(pane);
                    }
                }
            });
        }
    }

    private void setupTableRowContextMenu() {
        clientTable.setRowFactory(tv -> {
            TableRow<ClientSession> row = new TableRow<>() {
                private final Tooltip rowTooltip = new Tooltip();
                private ChangeListener<String> statusListener;
                private ClientSession boundSession;

                @Override
                protected void updateItem(ClientSession session, boolean empty) {
                    super.updateItem(session, empty);
                    if (boundSession != null && statusListener != null) {
                        boundSession.statusProperty().removeListener(statusListener);
                        boundSession = null;
                        statusListener = null;
                    }
                    if (empty || session == null) {
                        setTooltip(null);
                        pseudoClassStateChanged(PseudoClass.getPseudoClass("offline-row"), false);
                    } else {
                        boundSession = session;
                        updateRowAppearance(session);
                        statusListener = (obs, oldVal, newVal) -> updateRowAppearance(session);
                        session.statusProperty().addListener(statusListener);
                    }
                }

                private void updateRowAppearance(ClientSession session) {
                    boolean isOffline = "Offline".equalsIgnoreCase(session.getStatus());
                    pseudoClassStateChanged(PseudoClass.getPseudoClass("offline-row"), isOffline);
                    String enterTime = session.getConnectTime();
                    String leaveTime = isOffline ? session.getDisconnectTime() : "-- (Đang hoạt động)";
                    rowTooltip.setText("Học sinh: " + session.getHoTen() + " (" + session.getMssv() + ")\n"
                            + "Địa chỉ IP: " + session.getIpAddress() + "\n"
                            + "Giờ vào lớp: " + enterTime + "\n"
                            + "Giờ rời mạng: " + leaveTime + "\n"
                            + "Thời lượng: " + session.getDuration());
                    setTooltip(rowTooltip);
                }
            };
            ContextMenu contextMenu = new ContextMenu();

            MenuItem copyIpItem = new MenuItem("Sao chép IP");
            copyIpItem.setOnAction(e -> {
                ClientSession item = row.getItem();
                if (item != null) {
                    copyToClipboard(item.getIpAddress());
                    setStatus("Đã sao chép IP (" + item.getIpAddress() + ") của sinh viên " + item.getHoTen());
                }
            });

            MenuItem sendNotifyItem = new MenuItem("Gửi thông báo riêng");
            sendNotifyItem.setOnAction(e -> {
                ClientSession item = row.getItem();
                if (item != null) sendNotifyToClient(item);
            });

            MenuItem lockItem = new MenuItem("Khóa máy này");
            lockItem.setOnAction(e -> {
                ClientSession item = row.getItem();
                if (item != null) {
                    if (!"Online".equalsIgnoreCase(item.getStatus())) {
                        AlertHelper.warn("Không thể thực thi", "Máy tính này đã tắt hoặc ngắt kết nối.");
                        return;
                    }
                    registry.sendTo(item.getClientId(), Protocol.CMD_LOCK);
                    item.setWarning(true);
                    FileLogger.log("[GIÁM SÁT] [KHÓA MÁY] Giáo viên đã phát lệnh KHÓA máy sinh viên: " + item.getHoTen());
                    clientTable.refresh();
                    updateStatusAndMetrics();
                    if (currentInspectedSession == item) updateInspectorDetails();
                }
            });

            MenuItem unlockItem = new MenuItem("Mở khóa máy này");
            unlockItem.setOnAction(e -> {
                ClientSession item = row.getItem();
                if (item != null) {
                    if (!"Online".equalsIgnoreCase(item.getStatus())) {
                        AlertHelper.warn("Không thể thực thi", "Máy tính này đã tắt hoặc ngắt kết nối.");
                        return;
                    }
                    registry.sendTo(item.getClientId(), Protocol.CMD_UNLOCK);
                    item.setWarning(false);
                    FileLogger.log("[GIÁM SÁT] [MỞ KHÓA] Giáo viên đã phát lệnh MỞ KHÓA máy sinh viên: " + item.getHoTen());
                    clientTable.refresh();
                    updateStatusAndMetrics();
                    if (currentInspectedSession == item) updateInspectorDetails();
                }
            });

            MenuItem shutdownItem = new MenuItem("Tắt máy này");
            shutdownItem.setOnAction(e -> {
                ClientSession item = row.getItem();
                if (item != null) shutdownSingleClient(item);
            });

            MenuItem restartItem = new MenuItem("Khởi động lại máy này");
            restartItem.setOnAction(e -> {
                ClientSession item = row.getItem();
                if (item != null) restartSingleClient(item);
            });

            MenuItem zoomItem = new MenuItem("Phóng to màn hình");
            zoomItem.setOnAction(e -> {
                ClientSession item = row.getItem();
                if (item != null) openZoomWindow(item);
            });

            contextMenu.getItems().addAll(
                    zoomItem,
                    copyIpItem,
                    new SeparatorMenuItem(),
                    sendNotifyItem,
                    lockItem,
                    unlockItem,
                    new SeparatorMenuItem(),
                    shutdownItem,
                    restartItem
            );

            row.contextMenuProperty().bind(
                    javafx.beans.binding.Bindings.when(row.emptyProperty())
                            .then((ContextMenu) null)
                            .otherwise(contextMenu)
            );

            // Nhấp đúp vào dòng để mở cửa sổ phóng to toàn màn hình
            row.setOnMouseClicked(event -> {
                if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2 && (!row.isEmpty())) {
                    openZoomWindow(row.getItem());
                }
            });

            return row;
        });
    }

    private void addClientCard(ClientSession session) {
        if (cardNodes.containsKey(session.getClientId())) {
            return;
        }

        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/fiwpr06/lanmonitorfx/fxml/client_card.fxml"));
            Node cardNode = loader.load();
            ClientCardController controller = loader.getController();
            controller.init(session, this);

            cardNodes.put(session.getClientId(), cardNode);
            monitorGrid.getChildren().add(cardNode);
        } catch (IOException e) {
            System.err.println("Lỗi tạo thẻ giám sát: " + e.getMessage());
        }
    }

    private void removeClientCard(ClientSession session) {
        Node node = cardNodes.remove(session.getClientId());
        if (node != null) {
            monitorGrid.getChildren().remove(node);
        }
    }

    private void updateStatusAndMetrics() {
        long online = registry != null ? registry.getOnlineCount() : 0;
        long offline = registry != null ? registry.getOfflineCount() : 0;
        long warning = registry != null ? registry.getWarningCount() : 0;
        int total = registry != null ? registry.getTotalCount() : 0;

        if (lblMetricTotal != null) lblMetricTotal.setText(String.valueOf(total));
        if (lblMetricOnline != null) lblMetricOnline.setText(String.valueOf(online));
        if (lblMetricOffline != null) lblMetricOffline.setText(String.valueOf(offline));
        if (lblMetricWarning != null) lblMetricWarning.setText(String.valueOf(warning));
        if (lblOnlineCountBadge != null) lblOnlineCountBadge.setText(online + " máy trực tuyến");

        // Kiểm soát tính logic của các nút trên Menu tác vụ toàn phòng:
        if (menuItemLockAll != null) {
            menuItemLockAll.setDisable(online == 0 || (online > 0 && warning == online));
        }
        if (menuItemUnlockAll != null) {
            menuItemUnlockAll.setDisable(online == 0 || warning == 0);
        }
        if (btnLockAll != null) {
            btnLockAll.setDisable(online == 0 || (online > 0 && warning == online));
        }
        if (btnUnlockAll != null) {
            btnUnlockAll.setDisable(online == 0 || warning == 0);
        }

        String ip = lblServerIp != null ? lblServerIp.getText() : detectLocalLanIp();
        if (statusBar != null) {
            statusBar.setText("Đang lắng nghe cổng " + Protocol.PORT + "   |   IP Máy chủ: " + ip + "   |   Sĩ số: " + online + " máy đang kết nối");
        }
    }

    public void setStatus(String text) {
        if (statusBar != null) {
            statusBar.setText(text);
        }
    }

    // --- CONTEXTUAL SELECTION MANAGEMENT ---

    public void updateSelectionBar() {
        Platform.runLater(() -> {
            if (selectionBar == null || registry == null) return;
            List<ClientSession> selected = registry.getClients().stream()
                    .filter(ClientSession::isSelected)
                    .toList();
            int count = selected.size();
            if (count > 0) {
                if (!selectionBar.isVisible() && barFilter != null) {
                    MotionHelper.swapViews(barFilter, selectionBar, Duration.millis(160));
                } else {
                    selectionBar.setVisible(true);
                    selectionBar.setMouseTransparent(false);
                    if (barFilter != null) {
                        barFilter.setVisible(false);
                        barFilter.setMouseTransparent(true);
                    }
                }
                if (lblSelectedCount != null) {
                    lblSelectedCount.setText("Đã chọn: " + count + " máy");
                }
                if (btnActionNotify != null) btnActionNotify.setText("Gửi thông báo (" + count + ")");
                if (btnActionLock != null) btnActionLock.setText("Khóa (" + count + ")");
                if (btnActionUnlock != null) btnActionUnlock.setText("Mở khóa (" + count + ")");
                if (btnActionShutdown != null) btnActionShutdown.setText("Tắt máy (" + count + ")");
                if (btnActionRestart != null) btnActionRestart.setText("Khởi động lại (" + count + ")");
            } else {
                if (selectionBar.isVisible() && barFilter != null) {
                    MotionHelper.swapViews(selectionBar, barFilter, Duration.millis(160));
                } else {
                    selectionBar.setVisible(false);
                    selectionBar.setMouseTransparent(true);
                    if (barFilter != null) {
                        barFilter.setVisible(true);
                        barFilter.setMouseTransparent(false);
                    }
                }
            }
        });
    }

    public List<ClientSession> getCheckedClients() {
        if (registry == null) return List.of();
        return registry.getClients().stream().filter(ClientSession::isSelected).toList();
    }

    public List<ClientSession> getTargetClients() {
        List<ClientSession> checked = getCheckedClients();
        if (!checked.isEmpty()) {
            return checked;
        }
        ClientSession tableSelected = clientTable.getSelectionModel().getSelectedItem();
        if (tableSelected != null) {
            return List.of(tableSelected);
        }
        return List.of();
    }

    @FXML
    private void onClearSelection() {
        if (registry != null) {
            for (ClientSession c : registry.getClients()) {
                c.setSelected(false);
            }
        }
        clientTable.getSelectionModel().clearSelection();
    }

    @FXML
    private void onNotifySelected() {
        List<ClientSession> targets = getCheckedClients();
        if (targets.isEmpty()) {
            AlertHelper.warn("Chưa chọn máy tính", "Vui lòng tick chọn ít nhất một máy tính cần gửi thông báo.");
            return;
        }

        Optional<String> msgOpt = AlertHelper.textInput(
                "Gửi thông báo (" + targets.size() + " máy tính)",
                "Nhập nội dung gửi tới " + targets.size() + " máy tính đã chọn:"
        );
        msgOpt.ifPresent(msg -> {
            if (!msg.isBlank()) {
                String payload = targets.size() == 1
                        ? Protocol.buildPrivateNotify(msg.trim())
                        : Protocol.buildGroupNotify(targets.size(), msg.trim());
                for (ClientSession c : targets) {
                    if ("Online".equalsIgnoreCase(c.getStatus())) {
                        registry.sendTo(c.getClientId(), payload);
                    }
                }
                FileLogger.log("[GIÁM SÁT] [THÔNG BÁO NHÓM] Giáo viên gửi thông báo tới " + targets.size() + " máy tính đã chọn: " + msg.trim());
                setStatus("Đã gửi thông báo tới " + targets.size() + " máy tính đã chọn.");
            }
        });
    }

    @FXML
    private void onLockSelected() {
        List<ClientSession> targets = getCheckedClients();
        if (targets.isEmpty()) {
            AlertHelper.warn("Chưa chọn máy tính", "Vui lòng tick chọn ít nhất một máy tính cần khóa.");
            return;
        }
        for (ClientSession c : targets) {
            if ("Online".equalsIgnoreCase(c.getStatus())) {
                registry.sendTo(c.getClientId(), Protocol.CMD_LOCK);
                c.setWarning(true);
            }
        }
        FileLogger.log("[GIÁM SÁT] [KHÓA MÁY NHÓM] Giáo viên đã phát lệnh KHÓA " + targets.size() + " máy tính đã chọn.");
        setStatus("Đã gửi lệnh KHÓA tới " + targets.size() + " máy tính đã chọn.");
        clientTable.refresh();
        updateStatusAndMetrics();
    }

    @FXML
    private void onUnlockSelected() {
        List<ClientSession> targets = getCheckedClients();
        if (targets.isEmpty()) {
            AlertHelper.warn("Chưa chọn máy tính", "Vui lòng tick chọn ít nhất một máy tính cần mở khóa.");
            return;
        }
        for (ClientSession c : targets) {
            if ("Online".equalsIgnoreCase(c.getStatus())) {
                registry.sendTo(c.getClientId(), Protocol.CMD_UNLOCK);
                c.setWarning(false);
            }
        }
        FileLogger.log("[GIÁM SÁT] [MỞ KHÓA NHÓM] Giáo viên đã phát lệnh MỞ KHÓA " + targets.size() + " máy tính đã chọn.");
        setStatus("Đã gửi lệnh MỞ KHÓA tới " + targets.size() + " máy tính đã chọn.");
        clientTable.refresh();
        updateStatusAndMetrics();
    }

    @FXML
    private void onShutdownSelected() {
        List<ClientSession> targets = getCheckedClients();
        if (targets.isEmpty()) {
            AlertHelper.warn("Chưa chọn máy tính", "Vui lòng chọn ít nhất một máy tính cần tắt nguồn.");
            return;
        }
        boolean confirmed = AlertHelper.confirm(
                "CẢNH BÁO TẮT NGUỒN",
                "CẢNH BÁO: Lệnh này sẽ tắt nguồn hoàn toàn " + targets.size() + " máy tính đã chọn.\n\n"
                + "Sau khi tắt, các máy tính này sẽ ngắt kết nối và bạn sẽ KHÔNG THỂ bật lại từ xa qua phần mềm.\n\n"
                + "Bạn có chắc chắn muốn TẮT NGUỒN không?"
        );
        if (confirmed) {
            for (ClientSession c : targets) {
                if ("Online".equalsIgnoreCase(c.getStatus())) {
                    registry.sendTo(c.getClientId(), Protocol.CMD_SHUTDOWN);
                }
            }
            FileLogger.log("[GIÁM SÁT] [TẮT MÁY NHÓM] Giáo viên đã phát lệnh TẮT NGUỒN " + targets.size() + " máy tính đã chọn.");
            setStatus("Đã gửi lệnh tắt nguồn tới " + targets.size() + " máy tính đã chọn.");
        }
    }

    @FXML
    private void onRestartSelected() {
        List<ClientSession> targets = getCheckedClients();
        if (targets.isEmpty()) {
            AlertHelper.warn("Chưa chọn máy tính", "Vui lòng chọn ít nhất một máy tính cần khởi động lại.");
            return;
        }
        boolean confirmed = AlertHelper.confirm(
                "Xác nhận khởi động lại",
                "Bạn có chắc chắn muốn KHỞI ĐỘNG LẠI " + targets.size() + " máy tính đã chọn?"
        );
        if (confirmed) {
            for (ClientSession c : targets) {
                if ("Online".equalsIgnoreCase(c.getStatus())) {
                    registry.sendTo(c.getClientId(), Protocol.CMD_RESTART);
                }
            }
            FileLogger.log("[GIÁM SÁT] [KHỞI ĐỘNG LẠI NHÓM] Giáo viên đã phát lệnh KHỞI ĐỘNG LẠI " + targets.size() + " máy tính đã chọn.");
            setStatus("Đã gửi lệnh khởi động lại tới " + targets.size() + " máy tính đã chọn.");
        }
    }

    // --- CÁC HÀNH ĐỘNG TOÀN CỤC CẢ LỚP ---

    @FXML
    private void onLock() {
        if (ensureClientsConnected()) {
            registry.sendToAll(Protocol.CMD_LOCK);
            registry.setAllWarning(true);
            FileLogger.log("[GIÁM SÁT] [KHÓA CẢ LỚP] Giáo viên đã phát lệnh KHÓA TOÀN BỘ máy tính trong lớp.");
            AlertHelper.info("Thành công", "Đã gửi lệnh KHÓA màn hình tới tất cả máy tính.");
            clientTable.refresh();
            updateStatusAndMetrics();
            if (currentInspectedSession != null) updateInspectorDetails();
        }
    }

    @FXML
    private void onUnlock() {
        if (ensureClientsConnected()) {
            registry.sendToAll(Protocol.CMD_UNLOCK);
            registry.setAllWarning(false);
            FileLogger.log("[GIÁM SÁT] [MỞ KHÓA CẢ LỚP] Giáo viên đã phát lệnh MỞ KHÓA TOÀN BỘ máy tính trong lớp.");
            AlertHelper.info("Thành công", "Đã gửi lệnh MỞ KHÓA màn hình tới tất cả máy tính.");
            clientTable.refresh();
            updateStatusAndMetrics();
            if (currentInspectedSession != null) updateInspectorDetails();
        }
    }

    @FXML
    private void onShutdownAll() {
        if (!ensureClientsConnected()) return;
        boolean confirmed = AlertHelper.confirm(
                "Cảnh báo tắt máy",
                "CẢNH BÁO: Lệnh này sẽ tắt máy tính đang kết nối trong lớp.\n\n"
                + "Sau khi tắt máy, máy tính sẽ ngắt kết nối mạng và bạn sẽ KHÔNG THỂ bật lại máy từ xa qua phần mềm.\n\n"
                + "Bạn có chắc chắn muốn TẮT TOÀN BỘ máy tính không?"
        );
        if (confirmed) {
            registry.sendToAll(Protocol.CMD_SHUTDOWN);
            FileLogger.log("[GIÁM SÁT] [TẮT CẢ LỚP] Giáo viên đã phát lệnh TẮT NGUỒN TOÀN BỘ máy tính trong lớp.");
            AlertHelper.info("Thành công", "Đã gửi lệnh tắt nguồn tới toàn bộ máy tính.");
        }
    }

    @FXML
    private void onRestartAll() {
        if (ensureClientsConnected() && AlertHelper.confirm("Xác nhận khởi động lại toàn bộ", "Bạn có chắc chắn muốn KHỞI ĐỘNG LẠI TOÀN BỘ máy tính trong lớp?")) {
            registry.sendToAll(Protocol.CMD_RESTART);
            FileLogger.log("[GIÁM SÁT] [KHỞI ĐỘNG LẠI CẢ LỚP] Giáo viên đã phát lệnh KHỞI ĐỘNG LẠI TOÀN BỘ máy tính trong lớp.");
            AlertHelper.info("Thành công", "Đã gửi lệnh khởi động lại tới toàn bộ máy tính.");
        }
    }

    @FXML
    private void onLogoutAll() {
        if (ensureClientsConnected() && AlertHelper.confirm("Xác nhận đăng xuất toàn bộ", "Bạn có chắc chắn muốn ĐĂNG XUẤT TOÀN BỘ máy tính trong lớp?")) {
            registry.sendToAll(Protocol.CMD_LOGOUT);
            FileLogger.log("[GIÁM SÁT] [ĐĂNG XUẤT CẢ LỚP] Giáo viên đã phát lệnh ĐĂNG XUẤT TOÀN BỘ máy tính trong lớp.");
            AlertHelper.info("Thành công", "Đã gửi lệnh đăng xuất tới toàn bộ máy tính.");
        }
    }

    @FXML
    private void onNotify() {
        if (!ensureClientsConnected()) return;

        Optional<String> msgOpt = AlertHelper.textInput("Gửi thông báo cả lớp", "Nhập nội dung thông báo gửi tới toàn bộ lớp học:");
        msgOpt.ifPresent(msg -> {
            if (!msg.isBlank()) {
                registry.sendToAll(Protocol.buildBroadcastNotify(msg.trim()));
                FileLogger.log("[GIÁM SÁT] [THÔNG BÁO CẢ LỚP] Giáo viên gửi thông báo: " + msg.trim());
                AlertHelper.info("Thành công", "Đã gửi thông báo thành công tới cả lớp.");
            }
        });
    }

    // --- CÁC HÀNH ĐỘNG RIÊNG LẺ ---

    public void shutdownSingleClient(ClientSession session) {
        if (!"Online".equalsIgnoreCase(session.getStatus())) {
            AlertHelper.warn("Không thể thực thi", "Máy tính này đã tắt hoặc ngắt kết nối.");
            return;
        }
        boolean confirmed = AlertHelper.confirm(
                "CẢNH BÁO TẮT NGUỒN",
                "CẢNH BÁO: Bạn có chắc chắn muốn TẮT NGUỒN máy tính của sinh viên:\n"
                        + session.getHoTen() + " (MSSV: " + session.getMssv() + " | IP: " + session.getIpAddress() + ")?\n\n"
                        + "Sau khi tắt, máy tính sẽ ngắt kết nối hoàn toàn và không thể bật lại từ xa qua phần mềm."
        );
        if (confirmed) {
            registry.sendTo(session.getClientId(), Protocol.CMD_SHUTDOWN);
            FileLogger.log("[GIÁM SÁT] [TẮT MÁY ĐƠN] Giáo viên đã phát lệnh TẮT NGUỒN máy tính: " + session.getHoTen() + " (" + session.getIpAddress() + ")");
            AlertHelper.info("Thành công", "Đã gửi lệnh tắt nguồn tới máy tính của " + session.getHoTen() + ".");
        }
    }

    public void restartSingleClient(ClientSession session) {
        if (!"Online".equalsIgnoreCase(session.getStatus())) {
            AlertHelper.warn("Không thể thực thi", "Máy tính này đã tắt hoặc ngắt kết nối.");
            return;
        }
        boolean confirmed = AlertHelper.confirm(
                "Xác nhận khởi động lại",
                "Bạn có chắc chắn muốn KHỞI ĐỘNG LẠI máy tính của sinh viên:\n"
                        + session.getHoTen() + " (MSSV: " + session.getMssv() + " | IP: " + session.getIpAddress() + ")?"
        );
        if (confirmed) {
            registry.sendTo(session.getClientId(), Protocol.CMD_RESTART);
            FileLogger.log("[GIÁM SÁT] [KHỞI ĐỘNG LẠI ĐƠN] Giáo viên đã phát lệnh KHỞI ĐỘNG LẠI máy tính: " + session.getHoTen() + " (" + session.getIpAddress() + ")");
            AlertHelper.info("Thành công", "Đã gửi lệnh khởi động lại tới máy tính của " + session.getHoTen() + ".");
        }
    }

    public void sendNotifyToClient(ClientSession session) {
        if (!"Online".equalsIgnoreCase(session.getStatus())) {
            AlertHelper.warn("Không thể gửi tin", "Máy tính này đã rời mạng. Không thể gửi tin nhắn tới máy tính đã tắt.");
            return;
        }
        Optional<String> msgOpt = AlertHelper.textInput(
                "Gửi thông báo riêng",
                "Nhập nội dung gửi riêng tới " + session.getHoTen() + " (" + session.getIpAddress() + "):"
        );
        msgOpt.ifPresent(msg -> {
            if (!msg.isBlank()) {
                registry.sendTo(session.getClientId(), Protocol.buildPrivateNotify(msg.trim()));
                FileLogger.log("[GIÁM SÁT] [TIN NHẮN RIÊNG] Giáo viên gửi thông báo RIÊNG tới " + session.getHoTen() + " [" + session.getMssv() + "]: " + msg.trim());
                AlertHelper.info("Thành công", "Đã gửi thông báo riêng thành công tới " + session.getHoTen() + ".");
            }
        });
    }

    public void openZoomWindow(ClientSession session) {
        if (session == null) return;
        Stage zoomStage = new Stage();
        zoomStage.setTitle("Giám sát HD 720p: " + session.getHoTen() + " [" + session.getMssv() + "] - " + session.getIpAddress());

        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: #080B10;");

        // Thanh công cụ trên cùng của cửa sổ phóng to
        HBox topBar = new HBox(12);
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setPadding(new Insets(10, 16, 10, 16));
        topBar.setStyle("-fx-background-color: #0E131F; -fx-border-color: #1E293B; -fx-border-width: 0 0 1 0;");

        Label lblInfo = new Label(session.getHoTen() + " (MSSV: " + session.getMssv() + " | IP: " + session.getIpAddress() + ")");
        lblInfo.setStyle("-fx-text-fill: #F1F5F9; -fx-font-weight: bold; -fx-font-size: 13px;");

        Label lblBadge = new Label("HD 720p - Trực tiếp");
        lblBadge.getStyleClass().add("badge-online");
        lblBadge.setStyle("-fx-padding: 3 8; -fx-background-radius: 4px; -fx-font-size: 11px; -fx-font-weight: bold;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button btnCapture = new Button("Lưu ảnh bằng chứng");
        btnCapture.getStyleClass().addAll("button", "btn-action-evidence");
        btnCapture.setGraphic(SvgIconFactory.createCameraIcon("#00D2E6", 0.7));
        btnCapture.setOnAction(e -> {
            if (session.getLastScreen() != null) {
                try {
                    String timestamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
                    String fileName = "Evidence_" + session.getMssv() + "_" + timestamp + ".png";
                    File dir = new File("captures" + File.separator + "evidence");
                    if (!dir.exists()) dir.mkdirs();
                    File targetFile = new File(dir, fileName);
                    boolean ok = ImageUtil.saveImageToFile(session.getLastScreen(), targetFile);
                    if (ok) {
                        AlertHelper.info("Đã lưu ảnh bằng chứng", "Ảnh chụp màn hình HD đã được lưu tại:\n" + targetFile.getAbsolutePath());
                    } else {
                        AlertHelper.error("Lỗi lưu ảnh", "Không thể lưu tệp ảnh chụp.");
                    }
                } catch (Exception ex) {
                    AlertHelper.error("Lỗi lưu ảnh", ex.getMessage());
                }
            } else {
                AlertHelper.warn("Chưa có hình ảnh", "Máy tính hiện chưa truyền ảnh chụp màn hình.");
            }
        });

        topBar.getChildren().addAll(lblInfo, lblBadge, spacer, btnCapture);
        root.setTop(topBar);

        ImageView zoomedView = new ImageView();
        zoomedView.setPreserveRatio(true);
        zoomedView.setSmooth(true);
        zoomedView.imageProperty().bind(session.lastScreenProperty());

        StackPane centerPane = new StackPane(zoomedView);
        centerPane.setPadding(new Insets(10));
        zoomedView.fitWidthProperty().bind(centerPane.widthProperty().subtract(20));
        zoomedView.fitHeightProperty().bind(centerPane.heightProperty().subtract(20));
        root.setCenter(centerPane);

        Scene scene = new Scene(root, 1280, 750);
        ThemeManager.applyTheme(scene);
        java.util.function.Consumer<ThemeManager.Theme> zoomThemeListener = t -> ThemeManager.applyTheme(scene);
        ThemeManager.addListener(zoomThemeListener);

        zoomStage.setScene(scene);
        zoomStage.setMinWidth(960);
        zoomStage.setMinHeight(560);

        // Kích hoạt luồng truyền HD On-Demand tới duy nhất máy sinh viên này
        if (session != null && "Online".equalsIgnoreCase(session.getStatus())) {
            registry.sendTo(session.getClientId(), Protocol.buildStreamMode(true));
        }

        // Khi đóng cửa sổ phóng to, tự động gỡ listener và yêu cầu Client hạ luồng về lại chế độ Tiết kiệm
        zoomStage.setOnHidden(e -> {
            ThemeManager.removeListener(zoomThemeListener);
            if (session != null && "Online".equalsIgnoreCase(session.getStatus())) {
                registry.sendTo(session.getClientId(), Protocol.buildStreamMode(false));
            }
        });

        zoomStage.show();
    }

    // --- NHẬT KÝ HOẠT ĐỘNG ---

    @FXML
    private void onViewLog() {
        if (tabPane != null && tabLog != null) {
            tabPane.getSelectionModel().select(tabLog);
        }
        onRefreshLog();
    }

    @FXML
    private void onRefreshLog() {
        if (txtLiveLog != null) {
            txtLiveLog.setText(FileLogger.readTodayLog());
            txtLiveLog.positionCaret(txtLiveLog.getLength());
        }
        if (lblLogStatus != null) {
            lblLogStatus.setText("Đã làm mới lúc " + java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")));
        }
    }

    @FXML
    private void onOpenLogFolder() {
        try {
            File logDir = new File("logs");
            if (!logDir.exists()) {
                logDir.mkdirs();
            }
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(logDir);
            } else {
                AlertHelper.info("Thư mục Log", "Đường dẫn thư mục log: " + logDir.getAbsolutePath());
            }
        } catch (Exception e) {
            AlertHelper.warn("Lỗi mở thư mục", "Không thể mở thư mục logs: " + e.getMessage());
        }
    }

    @FXML
    private void onClearLog() {
        boolean confirmed = AlertHelper.confirm("Xóa nhật ký", "Bạn có chắc chắn muốn XÓA TOÀN BỘ nhật ký hoạt động ngày hôm nay?");
        if (confirmed) {
            boolean success = FileLogger.clearTodayLog();
            if (success) {
                if (txtLiveLog != null) {
                    txtLiveLog.setText(FileLogger.readTodayLog());
                }
                AlertHelper.info("Thành công", "Đã xóa sạch nội dung nhật ký ngày hôm nay.");
            }
        }
    }

    private boolean ensureClientsConnected() {
        if (registry == null || registry.getOnlineCount() == 0) {
            AlertHelper.warn("Chưa có kết nối", "Hiện chưa có máy tính nào kết nối tới Server.");
            return false;
        }
        return true;
    }

    public ClientRegistry getRegistry() {
        return registry;
    }

    public void shutdown() {
        if (aiProctoringService != null) {
            aiProctoringService.stop();
        }
        if (aiAlertListener != null) {
            EventBus.getInstance().unsubscribe(AiAlertEvent.class, aiAlertListener);
            aiAlertListener = null;
        }
        if (liveTelemetryTimer != null) {
            liveTelemetryTimer.stop();
        }
        if (tcpServer != null) {
            tcpServer.stop();
        }
    }

    // =========================================================================
    // GIÁM SÁT AI 2 TẦNG (RAM FRAME DEVIATION + CLOUD VISION API)
    // =========================================================================

    private void initAiProctoringTab() {
        aiConfig = AiConfig.load();

        if (aiPreviewBox != null && imgAiEvidencePreview != null) {
            imgAiEvidencePreview.fitWidthProperty().bind(aiPreviewBox.widthProperty().subtract(20));
            imgAiEvidencePreview.fitHeightProperty().bind(aiPreviewBox.heightProperty().subtract(20));
        }

        if (aiEvidenceTable != null) {
            colAiTime.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getTimestamp()));
            colAiStudent.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStudentDisplay()));
            colAiDeviation.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getDeviationDisplay()));
            colAiCategory.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getCategory()));
            colAiConfidence.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getConfidencePercent()));

            aiEvidenceTable.setItems(aiEvidenceList);
            aiEvidenceTable.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> showAiEvidenceDetail(newVal));
        }

        aiEvidenceList.setAll(AiEvidence.loadRecent(AiEvidence.defaultBaseDir(), 100));
        refreshAiUnreadTabTitle();

        aiAlertListener = event -> Platform.runLater(() -> {
            if (event != null && event.getEvidence() != null) {
                aiEvidenceList.add(0, event.getEvidence());
                if (aiEvidenceTable != null) {
                    aiEvidenceTable.getSelectionModel().select(0);
                }
                refreshAiUnreadTabTitle();
                setStatus("[AI-CẢNH BÁO] Phát hiện bất thường: " + event.getEvidence().getStudentDisplay()
                        + " (" + event.getEvidence().getCategory() + ")");
            }
        });
        EventBus.getInstance().subscribe(AiAlertEvent.class, aiAlertListener);
    }

    private void initAiServiceForRegistry() {
        if (aiProctoringService != null) {
            aiProctoringService.stop();
        }
        if (aiConfig == null) {
            aiConfig = AiConfig.load();
        }
        aiProctoringService = new AiProctoringService(registry, aiConfig);
        aiProctoringService.setStatusListener(text -> Platform.runLater(() -> {
            if (lblAiModeStatus != null && aiProctoringService != null && aiProctoringService.isRunning()) {
                lblAiModeStatus.setText(text);
            }
        }));
        if (btnToggleAiMonitor != null) {
            btnToggleAiMonitor.setSelected(false);
            btnToggleAiMonitor.setText("Giám sát AI: TẮT");
        }
        if (lblAiModeStatus != null) {
            lblAiModeStatus.setText("Chế độ: Chưa bật (" + aiConfig.getProvider().getDisplayName() + ")");
        }
    }

    @FXML
    private void onToggleAiMonitor() {
        if (aiProctoringService == null) {
            initAiServiceForRegistry();
        }
        if (btnToggleAiMonitor != null && btnToggleAiMonitor.isSelected()) {
            if (aiConfig.resolveApiKey().isBlank()) {
                btnToggleAiMonitor.setSelected(false);
                boolean configured = showAiSettingsDialog();
                if (!configured || aiConfig.resolveApiKey().isBlank()) {
                    AlertHelper.warn("Thiếu API Key", "Vui lòng nhập API Key cho " + aiConfig.getProvider().getDisplayName() + " để bật giám sát AI.");
                    return;
                }
                btnToggleAiMonitor.setSelected(true);
            }
            aiProctoringService.start();
            btnToggleAiMonitor.setText("Giám sát AI: ĐANG CHẠY");
            if (lblAiModeStatus != null) {
                lblAiModeStatus.setText(aiProctoringService.hasGoldenReference()
                        ? "Mẫu chuẩn: " + aiProctoringService.getGoldenReferenceLabel()
                        : "Đang quét (" + aiConfig.getProvider().getDisplayName() + ")");
            }
            setStatus("Đã bật giám sát AI 2 tầng (" + aiConfig.getActiveModel() + ")");
        } else {
            aiProctoringService.stop();
            if (btnToggleAiMonitor != null) {
                btnToggleAiMonitor.setText("Giám sát AI: TẮT");
            }
            if (lblAiModeStatus != null) {
                lblAiModeStatus.setText("Chế độ: Đã tạm dừng");
            }
            setStatus("Đã tắt giám sát AI");
        }
    }

    @FXML
    private void onOpenAiSettings() {
        showAiSettingsDialog();
    }

    private boolean showAiSettingsDialog() {
        if (aiConfig == null) {
            aiConfig = AiConfig.load();
        }
        Dialog<Boolean> dialog = new Dialog<>();
        dialog.setTitle("Cài đặt Giám sát AI (Cloud Vision API)");
        dialog.setHeaderText("Cấu hình nhà cung cấp AI và ngưỡng phát hiện sai lệch");

        ButtonType saveBtnType = new ButtonType("Lưu cấu hình", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtnType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        ComboBox<AiConfig.Provider> cboProvider = new ComboBox<>();
        cboProvider.getItems().addAll(AiConfig.Provider.GEMINI, AiConfig.Provider.DEEPSEEK);
        cboProvider.setValue(aiConfig.getProvider());

        TextField txtModel = new TextField(aiConfig.getActiveModel());
        PasswordField txtApiKey = new PasswordField();
        txtApiKey.setPromptText("Để trống nếu đã đặt biến môi trường");
        txtApiKey.setText(aiConfig.getApiKey());

        cboProvider.setOnAction(e -> {
            AiConfig.Provider selected = cboProvider.getValue();
            if (selected != null) {
                txtModel.setText(selected == AiConfig.Provider.GEMINI ? aiConfig.getGeminiModel() : aiConfig.getDeepseekModel());
            }
        });

        TextField txtInterval = new TextField(String.valueOf(aiConfig.getScanIntervalSec()));
        TextField txtThreshold = new TextField(String.valueOf(aiConfig.getDeviationThreshold()));
        TextField txtDebounce = new TextField(String.valueOf(aiConfig.getDebounceTicks()));
        TextField txtCooldown = new TextField(String.valueOf(aiConfig.getCooldownSec()));

        grid.add(new Label("Nhà cung cấp Cloud:"), 0, 0);
        grid.add(cboProvider, 1, 0);
        grid.add(new Label("Model Vision:"), 0, 1);
        grid.add(txtModel, 1, 1);
        grid.add(new Label("API Key:"), 0, 2);
        grid.add(txtApiKey, 1, 2);
        grid.add(new Label("Chu kỳ quét RAM (giây):"), 0, 3);
        grid.add(txtInterval, 1, 3);
        grid.add(new Label("Ngưỡng sai lệch (0.10 - 0.90):"), 0, 4);
        grid.add(txtThreshold, 1, 4);
        grid.add(new Label("Số lần lệch liên tiếp (Debounce):"), 0, 5);
        grid.add(txtDebounce, 1, 5);
        grid.add(new Label("Thời gian nghỉ (Cooldown giây):"), 0, 6);
        grid.add(txtCooldown, 1, 6);

        dialog.getDialogPane().setContent(grid);
        if (btnAiSettings != null && btnAiSettings.getScene() != null) {
            ThemeManager.applyTheme(dialog.getDialogPane().getScene());
        }

        dialog.setResultConverter(btn -> btn == saveBtnType);
        Optional<Boolean> result = dialog.showAndWait();
        if (result.orElse(false)) {
            aiConfig.setProvider(cboProvider.getValue());
            aiConfig.setActiveModel(txtModel.getText());
            aiConfig.setApiKey(txtApiKey.getText());
            try { aiConfig.setScanIntervalSec(Integer.parseInt(txtInterval.getText().trim())); } catch (NumberFormatException ignored) {}
            try { aiConfig.setDeviationThreshold(Double.parseDouble(txtThreshold.getText().trim())); } catch (NumberFormatException ignored) {}
            try { aiConfig.setDebounceTicks(Integer.parseInt(txtDebounce.getText().trim())); } catch (NumberFormatException ignored) {}
            try { aiConfig.setCooldownSec(Integer.parseInt(txtCooldown.getText().trim())); } catch (NumberFormatException ignored) {}
            aiConfig.save();
            if (lblAiModeStatus != null && (aiProctoringService == null || !aiProctoringService.isRunning())) {
                lblAiModeStatus.setText("Chế độ: Chưa bật (" + aiConfig.getProvider().getDisplayName() + ")");
            }
            return true;
        }
        return false;
    }

    public void pinGoldenReference(ClientSession session) {
        if (aiProctoringService == null) {
            initAiServiceForRegistry();
        }
        if (session == null || session.getLatestFingerprint() == null) {
            AlertHelper.warn("Chưa có khung hình", "Máy tính này chưa gửi khung hình về Server để làm mẫu chuẩn.");
            return;
        }
        if (aiProctoringService.pinGoldenReference(session)) {
            if (lblAiModeStatus != null) {
                lblAiModeStatus.setText("Mẫu chuẩn: " + aiProctoringService.getGoldenReferenceLabel());
            }
            if (btnClearGoldenRef != null) {
                btnClearGoldenRef.setVisible(true);
                btnClearGoldenRef.setManaged(true);
            }
            setStatus("Đã ghim màn hình chuẩn AI: " + session.getHoTen() + " [" + session.getMssv() + "]");
        }
    }

    @FXML
    private void onClearGoldenRef() {
        if (aiProctoringService != null) {
            aiProctoringService.clearGoldenReference();
        }
        if (btnClearGoldenRef != null) {
            btnClearGoldenRef.setVisible(false);
            btnClearGoldenRef.setManaged(false);
        }
        if (lblAiModeStatus != null) {
            lblAiModeStatus.setText("Chế độ: So khớp nhóm đồng đẳng (>= 4 máy)");
        }
        setStatus("Đã bỏ ghim màn hình chuẩn AI");
    }

    @FXML
    private void onOpenAiEvidenceFolder() {
        try {
            File dir = AiEvidence.defaultBaseDir();
            if (!dir.exists()) {
                dir.mkdirs();
            }
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(dir);
            } else {
                AlertHelper.info("Thư mục bằng chứng AI", "Đường dẫn: " + dir.getAbsolutePath());
            }
        } catch (Exception e) {
            AlertHelper.warn("Lỗi mở thư mục", "Không thể mở thư mục bằng chứng AI: " + e.getMessage());
        }
    }

    private void showAiEvidenceDetail(AiEvidence ev) {
        boolean hasSelection = ev != null;
        if (btnAiZoomClient != null) btnAiZoomClient.setDisable(!hasSelection);
        if (btnAiNotifyClient != null) btnAiNotifyClient.setDisable(!hasSelection);
        if (btnAiLockClient != null) btnAiLockClient.setDisable(!hasSelection);
        if (btnAiMarkReviewed != null) btnAiMarkReviewed.setDisable(!hasSelection);

        if (!hasSelection) {
            if (lblAiDetailTitle != null) lblAiDetailTitle.setText("Chưa chọn bằng chứng AI");
            if (lblAiDetailApp != null) lblAiDetailApp.setText("Chọn một dòng cảnh báo bên trái để xem ảnh HD và kết luận từ Cloud Vision AI.");
            if (lblAiDetailReason != null) lblAiDetailReason.setText("");
            if (imgAiEvidencePreview != null) imgAiEvidencePreview.setImage(null);
            return;
        }

        if (lblAiDetailTitle != null) {
            lblAiDetailTitle.setText(ev.getStudentDisplay() + " | " + ev.getVerdict() + " (" + ev.getConfidencePercent() + ")");
        }
        if (lblAiDetailApp != null) {
            lblAiDetailApp.setText("Ứng dụng: " + ev.getDetectedApp() + " | Thời gian: " + ev.getTimestamp() + (ev.isReviewed() ? " [Đã xem]" : ""));
        }
        if (lblAiDetailReason != null) {
            lblAiDetailReason.setText(ev.getReasonVi());
        }
        if (imgAiEvidencePreview != null) {
            File imgFile = ev.getImagePath() != null ? new File(ev.getImagePath()) : null;
            if (imgFile != null && imgFile.exists()) {
                imgAiEvidencePreview.setImage(new Image(imgFile.toURI().toString()));
            } else {
                imgAiEvidencePreview.setImage(null);
            }
        }
    }

    private Optional<ClientSession> resolveSessionForEvidence(AiEvidence ev) {
        if (ev == null || registry == null) {
            return Optional.empty();
        }
        Optional<ClientSession> byId = registry.findById(ev.getClientId());
        if (byId.isPresent()) {
            return byId;
        }
        return registry.findById(ev.getMssv());
    }

    @FXML
    private void onAiZoomClient() {
        AiEvidence selected = aiEvidenceTable != null ? aiEvidenceTable.getSelectionModel().getSelectedItem() : null;
        resolveSessionForEvidence(selected).ifPresentOrElse(
                this::openZoomWindow,
                () -> AlertHelper.warn("Không tìm thấy máy", "Máy sinh viên hiện không có trong danh sách kết nối.")
        );
    }

    @FXML
    private void onAiNotifyClient() {
        AiEvidence selected = aiEvidenceTable != null ? aiEvidenceTable.getSelectionModel().getSelectedItem() : null;
        resolveSessionForEvidence(selected).ifPresentOrElse(
                this::sendNotifyToClient,
                () -> AlertHelper.warn("Không tìm thấy máy", "Máy sinh viên hiện không có trong danh sách kết nối.")
        );
    }

    @FXML
    private void onAiLockClient() {
        AiEvidence selected = aiEvidenceTable != null ? aiEvidenceTable.getSelectionModel().getSelectedItem() : null;
        if (selected == null) return;
        resolveSessionForEvidence(selected).ifPresentOrElse(session -> {
            if (!"Online".equalsIgnoreCase(session.getStatus())) {
                AlertHelper.warn("Không thể khóa", "Máy sinh viên hiện đang Offline.");
                return;
            }
            if (AlertHelper.confirm("Xác nhận khóa máy", "Khóa màn hình máy " + session.getHoTen() + " [" + session.getMssv() + "]?")) {
                registry.sendTo(session.getClientId(), Protocol.CMD_LOCK);
                session.setWarning(true);
                FileLogger.log("[GIÁM SÁT] [KHÓA MÁY] Giáo viên đã khóa máy từ bằng chứng AI: " + session.getHoTen());
            }
        }, () -> AlertHelper.warn("Không tìm thấy máy", "Máy sinh viên hiện không có trong danh sách kết nối."));
    }

    @FXML
    private void onAiMarkReviewed() {
        AiEvidence selected = aiEvidenceTable != null ? aiEvidenceTable.getSelectionModel().getSelectedItem() : null;
        if (selected == null) return;
        AiEvidence.markReviewed(selected);
        resolveSessionForEvidence(selected).ifPresent(ClientSession::clearAiAlert);
        if (aiEvidenceTable != null) {
            aiEvidenceTable.refresh();
        }
        showAiEvidenceDetail(selected);
        refreshAiUnreadTabTitle();
    }

    private void refreshAiUnreadTabTitle() {
        if (btnTabAi == null) return;
        long unread = aiEvidenceList.stream().filter(ev -> !ev.isReviewed()).count();
        btnTabAi.setText(unread > 0 ? "Cảnh Báo AI (" + unread + ")" : "Cảnh Báo AI");
    }
}
