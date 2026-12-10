package main.java.view;

import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;
import main.java.util.ResourceHelper;
import main.java.util.ThemeManager;
import main.java.util.UiHelper;

public class CustomerDisplayWindow {

    public static class DisplayCartItem {
        public final String namaMenu;
        public final double hargaSatuan;
        public final int qty;
        public final double subtotal;
        public final boolean isVoucher;

        public DisplayCartItem(String namaMenu, double hargaSatuan, int qty, double subtotal, boolean isVoucher) {
            this.namaMenu = namaMenu;
            this.hargaSatuan = hargaSatuan;
            this.qty = qty;
            this.subtotal = subtotal;
            this.isVoucher = isVoucher;
        }
    }

    private static Stage stage;
    private static VBox brandingPane;
    private static VBox qrisPane;
    private static VBox successPane;

    private static StackPane qrisImageHolder;
    private static Label lblQrisTotal;
    private static Label lblQrisDetail;
    private static Label lblSuccessDetail;

    private static VBox cartListContainer;
    private static Label lblNamaPelanggan;
    private static Label lblJumlahItem;
    private static Label lblTotalHarga;

    private static PauseTransition successResetTimer;
    private static boolean allowClose = false;
    private static final List<WeakReference<Consumer<Boolean>>> STATE_LISTENERS = new ArrayList<>();

    private CustomerDisplayWindow() {
    }

    public static boolean isOpen() {
        return stage != null && stage.isShowing();
    }

    public static void addStateListener(Consumer<Boolean> listener) {
        if (listener == null) {
            return;
        }
        synchronized (STATE_LISTENERS) {
            Iterator<WeakReference<Consumer<Boolean>>> it = STATE_LISTENERS.iterator();
            boolean exists = false;
            while (it.hasNext()) {
                Consumer<Boolean> existing = it.next().get();
                if (existing == null) {
                    it.remove();
                } else if (existing == listener) {
                    exists = true;
                }
            }
            if (!exists) {
                STATE_LISTENERS.add(new WeakReference<>(listener));
            }
        }
        boolean openNow = isOpen();
        runOnFxThread(() -> listener.accept(openNow));
    }

    public static void setStateListener(Consumer<Boolean> listener) {
        addStateListener(listener);
    }

    private static void notifyStateChanged(boolean open) {
        List<Consumer<Boolean>> snapshot = new ArrayList<>();
        synchronized (STATE_LISTENERS) {
            Iterator<WeakReference<Consumer<Boolean>>> it = STATE_LISTENERS.iterator();
            while (it.hasNext()) {
                Consumer<Boolean> listener = it.next().get();
                if (listener == null) {
                    it.remove();
                } else {
                    snapshot.add(listener);
                }
            }
        }
        if (!snapshot.isEmpty()) {
            runOnFxThread(() -> {
                for (Consumer<Boolean> listener : snapshot) {
                    listener.accept(open);
                }
            });
        }
    }

    public static void open() {
        runOnFxThread(() -> {
            boolean hasSecondScreen = Screen.getScreens().size() > 1;
            Stage cashierStage = findCashierStage(stage);

            if (stage != null && stage.isShowing()) {
                positionWindowOnTargetScreen(stage, cashierStage);
                stage.setFullScreen(true);
                if (hasSecondScreen) {
                    stage.toFront();
                    if (cashierStage != null && cashierStage.isShowing()) {
                        cashierStage.requestFocus();
                    }
                } else {
                    keepBehindCashier(stage, cashierStage);
                }
                notifyStateChanged(true);
                return;
            }

            stage = new Stage();
            Stage currentStage = stage;
            currentStage.setTitle("Rock Pizza - Layar Pelanggan");

            try (InputStream iconStream = ResourceHelper.openResourceStream("/resources/logo.png")) {
                if (iconStream != null) {
                    currentStage.getIcons().add(new Image(iconStream));
                }
            } catch (Exception ignored) {
            }

            brandingPane = buildBrandingPane();
            qrisPane = buildQrisPane();
            successPane = buildSuccessPane();

            setPaneState(qrisPane, false);
            setPaneState(successPane, false);

            StackPane leftPanel = new StackPane(brandingPane, qrisPane, successPane);
            leftPanel.setMinWidth(380.0);
            leftPanel.setPrefWidth(420.0);
            leftPanel.setMaxWidth(450.0);

            VBox rightPanel = buildCartPanel();
            HBox.setHgrow(rightPanel, Priority.ALWAYS);

            HBox root = new HBox(18.0, leftPanel, rightPanel);
            root.setPadding(new Insets(18.0));
            root.getStyleClass().add("app-root");

            Scene scene = new Scene(root, 1080.0, 660.0);
            ThemeManager.registerScene(scene);

            allowClose = false;
            currentStage.setScene(scene);
            positionWindowOnTargetScreen(currentStage, cashierStage);
            currentStage.setFullScreenExitHint("");
            currentStage.setOnCloseRequest(e -> {
                if (!allowClose) {
                    e.consume();
                }
            });
            currentStage.setOnHidden(e -> {
                if (stage == currentStage) {
                    cleanupReferences();
                    notifyStateChanged(false);
                }
            });
            currentStage.setFullScreen(true);
            currentStage.show();

            if (hasSecondScreen) {
                currentStage.toFront();
                if (cashierStage != null && cashierStage.isShowing()) {
                    Platform.runLater(() -> {
                        if (cashierStage.isShowing()) {
                            cashierStage.requestFocus();
                        }
                    });
                }
            } else {
                keepBehindCashier(currentStage, cashierStage);
            }

            notifyStateChanged(true);
        });
    }

    public static void close() {
        runOnFxThread(() -> {
            stopSuccessTimer();
            allowClose = true;
            Stage closingStage = stage;
            cleanupReferences();
            if (closingStage != null) {
                closingStage.setFullScreen(false);
                closingStage.close();
            }
            notifyStateChanged(false);
        });
    }

    public static void updateCart(List<DisplayCartItem> items, int totalItems, double totalHarga) {
        runOnFxThread(() -> {
            if (stage == null || !stage.isShowing() || cartListContainer == null) {
                return;
            }

            if (items != null && !items.isEmpty() && successPane != null && successPane.isVisible()) {
                stopSuccessTimer();
                showLeftMode("BRANDING");
            }

            cartListContainer.getChildren().clear();

            if (items == null || items.isEmpty()) {
                cartListContainer.getChildren().add(createEmptyCartLabel());
            } else {
                for (DisplayCartItem item : items) {
                    cartListContainer.getChildren().add(createReadOnlyCartRow(item));
                }
            }

            if (lblJumlahItem != null) {
                lblJumlahItem.setText(totalItems + " Item");
            }
            if (lblTotalHarga != null) {
                lblTotalHarga.setText(UiHelper.formatRupiah(totalHarga));
            }
        });
    }

    public static void updateCustomerName(String namaPelanggan) {
        runOnFxThread(() -> {
            if (stage == null || !stage.isShowing() || lblNamaPelanggan == null) {
                return;
            }
            String cleanName = namaPelanggan != null ? namaPelanggan.trim() : "";
            boolean hasName = !cleanName.isEmpty();
            lblNamaPelanggan.setText(hasName ? "👤 " + cleanName : "");
            lblNamaPelanggan.setVisible(hasName);
            lblNamaPelanggan.setManaged(hasName);
        });
    }

    public static void showQrisPayment(String idTransaksi, String infoPelanggan, double totalHarga) {
        runOnFxThread(() -> {
            if (stage == null || !stage.isShowing()) {
                return;
            }
            stopSuccessTimer();
            refreshQrisGraphic();

            if (lblQrisTotal != null) {
                lblQrisTotal.setText(UiHelper.formatRupiah(totalHarga));
            }
            if (lblQrisDetail != null) {
                String trx = idTransaksi != null ? idTransaksi : "-";
                String pel = (infoPelanggan != null && !infoPelanggan.trim().isEmpty()) ? infoPelanggan
                        : "Pelanggan Umum";
                lblQrisDetail.setText(pel + "\nNo. Transaksi: " + trx);
            }
            showLeftMode("QRIS");
        });
    }

    public static void cancelQrisPayment() {
        runOnFxThread(() -> {
            if (stage == null || !stage.isShowing()) {
                return;
            }
            stopSuccessTimer();
            showLeftMode("BRANDING");
        });
    }

    public static void showPaymentSuccess(String idTransaksi, double totalHarga) {
        runOnFxThread(() -> {
            if (stage == null || !stage.isShowing()) {
                return;
            }
            stopSuccessTimer();

            if (lblSuccessDetail != null) {
                String trx = idTransaksi != null ? idTransaksi : "-";
                lblSuccessDetail.setText("Total Dibayar: " + UiHelper.formatRupiah(totalHarga)
                        + "\nNo. Transaksi: " + trx);
            }

            showLeftMode("SUCCESS");
            successResetTimer = new PauseTransition(Duration.seconds(4.5));
            successResetTimer.setOnFinished(e -> {
                if (stage != null && stage.isShowing()) {
                    showLeftMode("BRANDING");
                }
            });
            successResetTimer.playFromStart();
        });
    }

    private static Stage findCashierStage(Stage exclude) {
        Stage fallback = null;
        for (Window w : Window.getWindows()) {
            if (w instanceof Stage && w != exclude && w.isShowing()) {
                Stage s = (Stage) w;
                String title = s.getTitle();
                if (title != null && title.startsWith("Aplikasi Rock Pizza")) {
                    return s;
                }
                if (fallback == null) {
                    fallback = s;
                }
            }
        }
        return fallback;
    }

    private static void keepBehindCashier(Stage customerStage, Stage cashierStage) {
        sendBehindNow(customerStage, cashierStage);
        Platform.runLater(() -> sendBehindNow(customerStage, cashierStage));

        PauseTransition settleDelay = new PauseTransition(Duration.millis(120));
        settleDelay.setOnFinished(e -> sendBehindNow(customerStage, cashierStage));
        settleDelay.play();
    }

    private static void sendBehindNow(Stage customerStage, Stage cashierStage) {
        if (customerStage == null || !customerStage.isShowing()) {
            return;
        }
        Stage targetCashier = (cashierStage != null && cashierStage.isShowing())
                ? cashierStage
                : findCashierStage(customerStage);
        customerStage.toBack();
        if (targetCashier != null && targetCashier.isShowing()) {
            targetCashier.toFront();
            targetCashier.requestFocus();
        }
    }

    private static Screen resolveTargetScreen(Stage cashierStage) {
        List<Screen> screens = Screen.getScreens();
        if (screens.size() <= 1) {
            return Screen.getPrimary();
        }

        Screen cashierScreen = Screen.getPrimary();
        if (cashierStage != null && cashierStage.isShowing()) {
            double cx = cashierStage.getX() + Math.max(1.0, cashierStage.getWidth()) / 2.0;
            double cy = cashierStage.getY() + Math.max(1.0, cashierStage.getHeight()) / 2.0;
            List<Screen> matched = Screen.getScreensForRectangle(cx, cy, 1.0, 1.0);
            if (!matched.isEmpty()) {
                cashierScreen = matched.get(0);
            }
        }

        for (Screen s : screens) {
            if (!s.equals(cashierScreen)) {
                return s;
            }
        }
        return screens.get(1);
    }

    private static void positionWindowOnTargetScreen(Stage targetStage, Stage cashierStage) {
        Screen targetScreen = resolveTargetScreen(cashierStage);
        Rectangle2D bounds = targetScreen.getBounds();
        targetStage.setX(bounds.getMinX());
        targetStage.setY(bounds.getMinY());
        targetStage.setWidth(bounds.getWidth());
        targetStage.setHeight(bounds.getHeight());
    }

    private static Label createEmptyCartLabel() {
        Label emptyLbl = new Label("Belum ada pesanan\nSilakan sampaikan pesanan Anda kepada kasir");
        emptyLbl.setWrapText(true);
        emptyLbl.setTextAlignment(TextAlignment.CENTER);
        emptyLbl.setAlignment(Pos.CENTER);
        emptyLbl.setMaxWidth(Double.MAX_VALUE);
        emptyLbl.getStyleClass().add("empty-state-label");
        emptyLbl.setStyle("-fx-font-size: 14px; -fx-padding: 36 16 36 16;");
        return emptyLbl;
    }

    private static VBox buildBrandingPane() {
        VBox box = new VBox(18.0);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(32.0));
        box.getStyleClass().add("customer-brand-panel");

        StackPane logoCircle = new StackPane();
        logoCircle.setPrefSize(108.0, 108.0);
        logoCircle.setMaxSize(108.0, 108.0);
        logoCircle.getStyleClass().add("logo-circle");

        try (InputStream logoStream = ResourceHelper.openResourceStream("/resources/logo.png")) {
            if (logoStream != null) {
                ImageView logoView = new ImageView(new Image(logoStream));
                logoView.setFitWidth(76.0);
                logoView.setFitHeight(76.0);
                logoView.setPreserveRatio(true);
                logoView.setSmooth(true);
                logoCircle.getChildren().add(logoView);
            } else {
                addFallbackLogo(logoCircle);
            }
        } catch (Exception e) {
            addFallbackLogo(logoCircle);
        }

        Label titleLbl = new Label("ROCK PIZZA");
        titleLbl.getStyleClass().add("brand-title");

        Label subLbl = new Label("Selamat Datang!");
        subLbl.getStyleClass().add("brand-welcome");

        Separator sep = new Separator();
        sep.setMaxWidth(200.0);
        sep.getStyleClass().add("brand-separator");

        Label infoLbl = new Label(
                "Silakan periksa rincian pesanan Anda pada daftar di sebelah kanan\n\n"
                        + "Kode QRIS pembayaran akan muncul di layar ini saat transaksi siap dibayar");
        infoLbl.setWrapText(true);
        infoLbl.setTextAlignment(TextAlignment.CENTER);
        infoLbl.setMaxWidth(310.0);
        infoLbl.getStyleClass().add("brand-desc");

        box.getChildren().addAll(logoCircle, titleLbl, subLbl, sep, infoLbl);
        return box;
    }

    private static void addFallbackLogo(StackPane holder) {
        Label fallbackIcon = new Label("🍕");
        fallbackIcon.setStyle("-fx-font-size: 42px;");
        holder.getChildren().add(fallbackIcon);
    }

    private static VBox buildQrisPane() {
        VBox box = new VBox(14.0);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(24.0));
        box.getStyleClass().add("customer-qris-pane");

        Label badgeLbl = new Label("SCAN QRIS UNTUK MEMBAYAR");
        badgeLbl.getStyleClass().add("customer-qris-badge");

        Label merchantLbl = new Label("ROCK PIZZA RESTORAN");
        merchantLbl.getStyleClass().add("section-title");
        merchantLbl.setStyle("-fx-font-size: 16px;");

        qrisImageHolder = new StackPane();
        qrisImageHolder.setPrefSize(250.0, 250.0);
        qrisImageHolder.setMaxSize(260.0, 260.0);
        qrisImageHolder.getStyleClass().add("customer-qris-holder");
        refreshQrisGraphic();

        Label totalTitleLbl = new Label("TOTAL PEMBAYARAN");
        totalTitleLbl.getStyleClass().add("caption-label");

        lblQrisTotal = new Label("Rp 0");
        lblQrisTotal.getStyleClass().add("total-price-label");
        lblQrisTotal.setStyle("-fx-font-size: 26px;");

        lblQrisDetail = new Label("");
        lblQrisDetail.setWrapText(true);
        lblQrisDetail.setTextAlignment(TextAlignment.CENTER);
        lblQrisDetail.getStyleClass().add("page-subtitle");

        Label hintLbl = new Label("Mendukung GoPay, OVO, DANA, ShopeePay, dan Mobile Banking");
        hintLbl.setWrapText(true);
        hintLbl.setTextAlignment(TextAlignment.CENTER);
        hintLbl.getStyleClass().add("customer-qris-hint");

        box.getChildren().addAll(badgeLbl, merchantLbl, qrisImageHolder, totalTitleLbl, lblQrisTotal, lblQrisDetail,
                hintLbl);
        return box;
    }

    private static VBox buildSuccessPane() {
        VBox box = new VBox(16.0);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(32.0));
        box.getStyleClass().add("customer-success-pane");

        Label checkLbl = new Label("✔");
        checkLbl.setStyle("-fx-font-size: 40px; -fx-font-weight: bold; -fx-text-fill: #ffffff;");

        StackPane checkCircle = new StackPane(checkLbl);
        checkCircle.setPrefSize(84.0, 84.0);
        checkCircle.setMaxSize(84.0, 84.0);
        checkCircle.getStyleClass().add("customer-success-circle");

        Label titleLbl = new Label("PEMBAYARAN BERHASIL");
        titleLbl.getStyleClass().add("customer-success-title");

        lblSuccessDetail = new Label("");
        lblSuccessDetail.setWrapText(true);
        lblSuccessDetail.setTextAlignment(TextAlignment.CENTER);
        lblSuccessDetail.getStyleClass().add("field-label");
        lblSuccessDetail.setStyle("-fx-font-size: 13px;");

        Label thanksLbl = new Label("Terima kasih telah berkunjung ke Rock Pizza!\nPesanan Anda sedang diproses");
        thanksLbl.setWrapText(true);
        thanksLbl.setTextAlignment(TextAlignment.CENTER);
        thanksLbl.getStyleClass().add("page-subtitle");
        thanksLbl.setStyle("-fx-font-size: 13px;");

        box.getChildren().addAll(checkCircle, titleLbl, lblSuccessDetail, thanksLbl);
        return box;
    }

    private static VBox buildCartPanel() {
        VBox panel = new VBox(12.0);
        panel.setPadding(new Insets(18.0));
        panel.getStyleClass().add("card-surface");

        HBox topHeader = new HBox(10.0);
        topHeader.setAlignment(Pos.CENTER_LEFT);

        Label titleLbl = new Label("DAFTAR KERANJANG PESANAN");
        titleLbl.getStyleClass().add("section-title");
        titleLbl.setStyle("-fx-font-size: 16px;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        lblNamaPelanggan = new Label("");
        lblNamaPelanggan.setMinWidth(Region.USE_PREF_SIZE);
        lblNamaPelanggan.setVisible(false);
        lblNamaPelanggan.setManaged(false);
        lblNamaPelanggan.getStyleClass().add("pill-customer");

        lblJumlahItem = new Label("0 Item");
        lblJumlahItem.getStyleClass().add("pill-count");

        topHeader.getChildren().addAll(titleLbl, spacer, lblJumlahItem, lblNamaPelanggan);

        GridPane headerGrid = new GridPane();
        headerGrid.setHgap(10.0);
        headerGrid.setAlignment(Pos.CENTER_LEFT);
        headerGrid.getStyleClass().add("table-header-compact");
        applyCartColumnConstraints(headerGrid);

        headerGrid.add(createHeaderLabel("Nama Menu"), 0, 0);
        headerGrid.add(createHeaderLabel("Harga"), 1, 0);
        headerGrid.add(createHeaderLabel("Qty"), 2, 0);
        headerGrid.add(createHeaderLabel("Subtotal"), 3, 0);

        cartListContainer = new VBox(8.0);
        cartListContainer.setPadding(new Insets(10.0));
        cartListContainer.getChildren().add(createEmptyCartLabel());

        ScrollPane scrollPane = new ScrollPane(cartListContainer);
        scrollPane.setFitToWidth(true);
        scrollPane.getStyleClass().add("menu-list-scroll");
        VBox.setVgrow(scrollPane, Priority.ALWAYS);

        HBox totalBox = new HBox(12.0);
        totalBox.setAlignment(Pos.CENTER_LEFT);
        totalBox.setPadding(new Insets(6.0, 6.0, 2.0, 6.0));

        VBox totalLeft = new VBox(2.0);
        Label totalCaption = new Label("TOTAL PEMBAYARAN");
        totalCaption.getStyleClass().add("caption-label");
        totalCaption.setStyle("-fx-font-size: 12px;");

        lblTotalHarga = new Label("Rp 0");
        lblTotalHarga.getStyleClass().add("total-price-xl");

        totalLeft.getChildren().addAll(totalCaption, lblTotalHarga);
        totalBox.getChildren().add(totalLeft);

        panel.getChildren().addAll(topHeader, headerGrid, scrollPane, new Separator(), totalBox);
        return panel;
    }

    private static GridPane createReadOnlyCartRow(DisplayCartItem item) {
        GridPane grid = new GridPane();
        grid.setHgap(10.0);
        grid.setAlignment(Pos.CENTER_LEFT);
        grid.getStyleClass().add("menu-row-card");
        applyCartColumnConstraints(grid);

        Label namaLbl = createCellLabel(item.namaMenu, false);
        Label hargaLbl = createCellLabel(UiHelper.formatRupiah(item.hargaSatuan), true);
        Label qtyLbl = createCellLabel(String.valueOf(item.qty), true);
        Label subLbl = createCellLabel(
                item.isVoucher ? "GRATIS" : UiHelper.formatRupiah(item.subtotal), true);

        if (item.isVoucher) {
            subLbl.getStyleClass().remove("menu-id-readonly");
            subLbl.getStyleClass().add("badge-success");
        }

        grid.add(namaLbl, 0, 0);
        grid.add(hargaLbl, 1, 0);
        grid.add(qtyLbl, 2, 0);
        grid.add(subLbl, 3, 0);
        return grid;
    }

    private static void applyCartColumnConstraints(GridPane grid) {
        ColumnConstraints col0 = new ColumnConstraints(180.0, 260.0, Double.MAX_VALUE);
        col0.setHgrow(Priority.ALWAYS);
        ColumnConstraints col1 = new ColumnConstraints(110.0, 125.0, 140.0);
        col1.setHalignment(HPos.CENTER);
        ColumnConstraints col2 = new ColumnConstraints(65.0, 75.0, 85.0);
        col2.setHalignment(HPos.CENTER);
        ColumnConstraints col3 = new ColumnConstraints(120.0, 135.0, 150.0);
        col3.setHalignment(HPos.CENTER);
        grid.getColumnConstraints().setAll(col0, col1, col2, col3);
    }

    private static Label createHeaderLabel(String text) {
        Label lbl = new Label(text);
        lbl.getStyleClass().add("col-header-label");
        return lbl;
    }

    private static Label createCellLabel(String text, boolean center) {
        Label lbl = UiHelper.createReadOnlyLabel(text, center);
        lbl.setStyle("-fx-font-size: 13px;");
        return lbl;
    }

    private static void refreshQrisGraphic() {
        if (qrisImageHolder == null) {
            return;
        }
        qrisImageHolder.getChildren().clear();

        try (InputStream qrisStream = ResourceHelper.openResourceStream("/resources/qris.png")) {
            if (qrisStream != null) {
                ImageView iv = new ImageView(new Image(qrisStream));
                iv.setFitWidth(230.0);
                iv.setFitHeight(230.0);
                iv.setPreserveRatio(true);
                iv.setSmooth(true);
                qrisImageHolder.getChildren().add(iv);
                return;
            }
        } catch (Exception ignored) {
        }

        qrisImageHolder.getChildren().add(createFallbackQrisCanvas());
    }

    private static Canvas createFallbackQrisCanvas() {
        Canvas canvas = new Canvas(220.0, 220.0);
        GraphicsContext gc = canvas.getGraphicsContext2D();

        gc.setFill(Color.WHITE);
        gc.fillRect(0, 0, 220, 220);

        gc.setFill(Color.web("#2C1810"));
        drawFinderSquare(gc, 14, 14, 48);
        drawFinderSquare(gc, 158, 14, 48);
        drawFinderSquare(gc, 14, 158, 48);

        int cell = 8;
        for (int r = 0; r < 18; r++) {
            for (int c = 0; c < 18; c++) {
                double x = 38 + c * cell;
                double y = 38 + r * cell;
                if ((x < 68 && y < 68) || (x > 150 && y < 68) || (x < 68 && y > 150)) {
                    continue;
                }
                if ((r * 7 + c * 13 + (r ^ c)) % 3 == 0) {
                    gc.fillRect(x, y, cell - 1, cell - 1);
                }
            }
        }

        gc.setFill(Color.WHITE);
        gc.fillRect(66, 94, 88, 32);
        gc.setStroke(Color.web("#D9321F"));
        gc.setLineWidth(2);
        gc.strokeRect(66, 94, 88, 32);

        gc.setFill(Color.web("#D9321F"));
        gc.setFont(Font.font("Segoe UI", FontWeight.BOLD, 16));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.fillText("QRIS", 110, 116);
        return canvas;
    }

    private static void drawFinderSquare(GraphicsContext gc, double x, double y, double size) {
        gc.setFill(Color.web("#2C1810"));
        gc.fillRect(x, y, size, size);
        gc.setFill(Color.WHITE);
        gc.fillRect(x + 7, y + 7, size - 14, size - 14);
        gc.setFill(Color.web("#2C1810"));
        gc.fillRect(x + 14, y + 14, size - 28, size - 28);
    }

    private static void showLeftMode(String mode) {
        setPaneState(brandingPane, "BRANDING".equals(mode));
        setPaneState(qrisPane, "QRIS".equals(mode));
        setPaneState(successPane, "SUCCESS".equals(mode));
    }

    private static void setPaneState(VBox pane, boolean visible) {
        if (pane != null) {
            pane.setVisible(visible);
            pane.setManaged(visible);
        }
    }

    private static void stopSuccessTimer() {
        if (successResetTimer != null) {
            successResetTimer.stop();
            successResetTimer = null;
        }
    }

    private static void cleanupReferences() {
        stopSuccessTimer();
        allowClose = false;
        stage = null;
        brandingPane = null;
        qrisPane = null;
        successPane = null;
        qrisImageHolder = null;
        lblQrisTotal = null;
        lblQrisDetail = null;
        lblSuccessDetail = null;
        cartListContainer = null;
        lblNamaPelanggan = null;
        lblJumlahItem = null;
        lblTotalHarga = null;
    }

    private static void runOnFxThread(Runnable task) {
        if (Platform.isFxApplicationThread()) {
            task.run();
        } else {
            Platform.runLater(task);
        }
    }
}