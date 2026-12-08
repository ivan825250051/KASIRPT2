package main.java.view;

import java.io.InputStream;
import java.util.List;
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
import javafx.util.Duration;
import main.java.util.ResourceHelper;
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

    private CustomerDisplayWindow() {
    }

    public static void open() {
        runOnFxThread(() -> {
            if (stage != null && stage.isShowing()) {
                stage.toFront();
                return;
            }

            stage = new Stage();
            stage.setTitle("Rock Pizza - Layar Pelanggan");

            try (InputStream iconStream = ResourceHelper.openResourceStream("/resources/logo.png")) {
                if (iconStream != null) {
                    stage.getIcons().add(new Image(iconStream));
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
            root.setStyle("-fx-background-color: #f8fafc;");

            Scene scene = new Scene(root, 1080.0, 660.0);
            try {
                String cssUrl = ResourceHelper.resolveUrlString("/resources/css/style.css");
                if (cssUrl != null) {
                    scene.getStylesheets().add(cssUrl);
                }
            } catch (Exception ignored) {
            }

            allowClose = false;
            stage.setScene(scene);
            positionWindowOnTargetScreen(stage);
            stage.setOnCloseRequest(e -> {
                if (!allowClose) {
                    e.consume();
                }
            });
            stage.show();
        });
    }

    public static void close() {
        runOnFxThread(() -> {
            stopSuccessTimer();
            allowClose = true;
            if (stage != null) {
                stage.close();
            }
            cleanupReferences();
        });
    }

    public static void updateCart(List<DisplayCartItem> items, int totalItems, double totalHarga) {
        runOnFxThread(() -> {
            if (stage == null || cartListContainer == null) {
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
            if (stage == null || lblNamaPelanggan == null) {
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

    private static Label createEmptyCartLabel() {
        Label emptyLbl = new Label("Belum ada pesanan\nSilakan sampaikan pesanan Anda kepada kasir");
        emptyLbl.setWrapText(true);
        emptyLbl.setTextAlignment(TextAlignment.CENTER);
        emptyLbl.setAlignment(Pos.CENTER);
        emptyLbl.setMaxWidth(Double.MAX_VALUE);
        emptyLbl.setStyle("-fx-text-fill: #64748b; -fx-font-size: 14px; -fx-padding: 36 16 36 16;");
        return emptyLbl;
    }

    private static VBox buildBrandingPane() {
        VBox box = new VBox(18.0);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(32.0));
        box.setStyle(
                "-fx-background-color: linear-gradient(to bottom right, #DF0001, #990000); "
                        + "-fx-background-radius: 16px;");

        StackPane logoCircle = new StackPane();
        logoCircle.setPrefSize(108.0, 108.0);
        logoCircle.setMaxSize(108.0, 108.0);
        logoCircle.setStyle(
                "-fx-background-color: #fee2e2; -fx-background-radius: 54px; "
                        + "-fx-border-color: rgba(255,255,255,0.55); -fx-border-radius: 54px; -fx-border-width: 2px;");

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
        titleLbl.setStyle("-fx-font-size: 32px; -fx-font-weight: bold; -fx-text-fill: #ffffff;");

        Label subLbl = new Label("Selamat Datang!");
        subLbl.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #fecaca;");

        Separator sep = new Separator();
        sep.setMaxWidth(200.0);
        sep.setStyle("-fx-opacity: 0.35;");

        Label infoLbl = new Label(
                "Silakan periksa rincian pesanan Anda pada daftar di sebelah kanan\n\n"
                        + "Kode QRIS pembayaran akan muncul di layar ini saat transaksi siap dibayar");
        infoLbl.setWrapText(true);
        infoLbl.setTextAlignment(TextAlignment.CENTER);
        infoLbl.setMaxWidth(310.0);
        infoLbl.setStyle("-fx-font-size: 13px; -fx-text-fill: #fee2e2; -fx-line-spacing: 3px;");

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
        box.setStyle(
                "-fx-background-color: #ffffff; -fx-border-color: #DF0001; -fx-border-width: 2px; "
                        + "-fx-background-radius: 16px; -fx-border-radius: 16px;");

        Label badgeLbl = new Label("SCAN QRIS UNTUK MEMBAYAR");
        badgeLbl.setStyle(
                "-fx-background-color: #DF0001; -fx-text-fill: #ffffff; -fx-font-weight: bold; "
                        + "-fx-font-size: 13px; -fx-padding: 7 16 7 16; -fx-background-radius: 20px;");

        Label merchantLbl = new Label("ROCK PIZZA RESTORAN");
        merchantLbl.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #0f172a;");

        qrisImageHolder = new StackPane();
        qrisImageHolder.setPrefSize(250.0, 250.0);
        qrisImageHolder.setMaxSize(260.0, 260.0);
        qrisImageHolder.setStyle(
                "-fx-background-color: #ffffff; -fx-border-color: #cbd5e1; -fx-border-width: 1.5px; "
                        + "-fx-border-radius: 12px; -fx-background-radius: 12px; -fx-padding: 10;");
        refreshQrisGraphic();

        Label totalTitleLbl = new Label("TOTAL PEMBAYARAN");
        totalTitleLbl.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #64748b;");

        lblQrisTotal = new Label("Rp 0");
        lblQrisTotal.setStyle("-fx-font-size: 26px; -fx-font-weight: bold; -fx-text-fill: #16a34a;");

        lblQrisDetail = new Label("");
        lblQrisDetail.setWrapText(true);
        lblQrisDetail.setTextAlignment(TextAlignment.CENTER);
        lblQrisDetail.setStyle("-fx-font-size: 12px; -fx-text-fill: #475569;");

        Label hintLbl = new Label("Mendukung GoPay, OVO, DANA, ShopeePay, dan Mobile Banking");
        hintLbl.setWrapText(true);
        hintLbl.setTextAlignment(TextAlignment.CENTER);
        hintLbl.setStyle(
                "-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #334155; "
                        + "-fx-background-color: #f1f5f9; -fx-padding: 8 12 8 12; -fx-background-radius: 8px;");

        box.getChildren().addAll(badgeLbl, merchantLbl, qrisImageHolder, totalTitleLbl, lblQrisTotal, lblQrisDetail,
                hintLbl);
        return box;
    }

    private static VBox buildSuccessPane() {
        VBox box = new VBox(16.0);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(32.0));
        box.setStyle(
                "-fx-background-color: #f0fdf4; -fx-border-color: #86efac; -fx-border-width: 2px; "
                        + "-fx-background-radius: 16px; -fx-border-radius: 16px;");

        Label checkLbl = new Label("✔");
        checkLbl.setStyle("-fx-font-size: 40px; -fx-font-weight: bold; -fx-text-fill: #ffffff;");

        StackPane checkCircle = new StackPane(checkLbl);
        checkCircle.setPrefSize(84.0, 84.0);
        checkCircle.setMaxSize(84.0, 84.0);
        checkCircle.setStyle("-fx-background-color: #16a34a; -fx-background-radius: 42px;");

        Label titleLbl = new Label("PEMBAYARAN BERHASIL");
        titleLbl.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #15803d;");

        lblSuccessDetail = new Label("");
        lblSuccessDetail.setWrapText(true);
        lblSuccessDetail.setTextAlignment(TextAlignment.CENTER);
        lblSuccessDetail.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #334155;");

        Label thanksLbl = new Label("Terima kasih telah berkunjung ke Rock Pizza!\nPesanan Anda sedang diproses");
        thanksLbl.setWrapText(true);
        thanksLbl.setTextAlignment(TextAlignment.CENTER);
        thanksLbl.setStyle("-fx-font-size: 13px; -fx-text-fill: #475569;");

        box.getChildren().addAll(checkCircle, titleLbl, lblSuccessDetail, thanksLbl);
        return box;
    }

    private static VBox buildCartPanel() {
        VBox panel = new VBox(12.0);
        panel.setPadding(new Insets(18.0));
        panel.setStyle(
                "-fx-background-color: #ffffff; -fx-border-color: #e2e8f0; "
                        + "-fx-border-radius: 14px; -fx-background-radius: 14px;");

        HBox topHeader = new HBox(10.0);
        topHeader.setAlignment(Pos.CENTER_LEFT);

        Label titleLbl = new Label("DAFTAR KERANJANG PESANAN");
        titleLbl.setStyle("-fx-font-weight: bold; -fx-font-size: 16px; -fx-text-fill: #0f172a;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        lblNamaPelanggan = new Label("");
        lblNamaPelanggan.setMinWidth(Region.USE_PREF_SIZE);
        lblNamaPelanggan.setVisible(false);
        lblNamaPelanggan.setManaged(false);
        lblNamaPelanggan.setStyle(
                "-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: #15803d; "
                        + "-fx-background-color: #dcfce7; -fx-border-color: #86efac; -fx-border-width: 1px; "
                        + "-fx-padding: 5 12 5 12; -fx-background-radius: 14px; -fx-border-radius: 14px;");

        lblJumlahItem = new Label("0 Item");
        lblJumlahItem.setStyle(
                "-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: #475569; "
                        + "-fx-background-color: #f1f5f9; -fx-padding: 5 12 5 12; -fx-background-radius: 14px;");

        topHeader.getChildren().addAll(titleLbl, spacer, lblJumlahItem, lblNamaPelanggan);

        GridPane headerGrid = new GridPane();
        headerGrid.setHgap(10.0);
        headerGrid.setAlignment(Pos.CENTER_LEFT);
        headerGrid.setStyle("-fx-background-color: #e2e8f0; -fx-padding: 10 20 10 16; -fx-background-radius: 8px;");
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
        scrollPane.setStyle(
                "-fx-background: #f8fafc; -fx-background-color: #f8fafc; "
                        + "-fx-border-color: #e2e8f0; -fx-border-radius: 10px; -fx-background-radius: 10px;");
        VBox.setVgrow(scrollPane, Priority.ALWAYS);

        HBox totalBox = new HBox(12.0);
        totalBox.setAlignment(Pos.CENTER_LEFT);
        totalBox.setPadding(new Insets(6.0, 6.0, 2.0, 6.0));

        VBox totalLeft = new VBox(2.0);
        Label totalCaption = new Label("TOTAL PEMBAYARAN");
        totalCaption.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #64748b;");

        lblTotalHarga = new Label("Rp 0");
        lblTotalHarga.setStyle("-fx-font-size: 28px; -fx-font-weight: bold; -fx-text-fill: #16a34a;");

        totalLeft.getChildren().addAll(totalCaption, lblTotalHarga);
        totalBox.getChildren().add(totalLeft);

        panel.getChildren().addAll(topHeader, headerGrid, scrollPane, new Separator(), totalBox);
        return panel;
    }

    private static GridPane createReadOnlyCartRow(DisplayCartItem item) {
        GridPane grid = new GridPane();
        grid.setHgap(10.0);
        grid.setAlignment(Pos.CENTER_LEFT);
        grid.setStyle(
                "-fx-background-color: #ffffff; -fx-border-color: #e2e8f0; -fx-border-width: 1px; "
                        + "-fx-border-radius: 10px; -fx-background-radius: 10px; -fx-padding: 10 12 10 12;");
        applyCartColumnConstraints(grid);

        Label namaLbl = createCellLabel(item.namaMenu, false);
        Label hargaLbl = createCellLabel(UiHelper.formatRupiah(item.hargaSatuan), true);
        Label qtyLbl = createCellLabel(String.valueOf(item.qty), true);
        Label subLbl = createCellLabel(
                item.isVoucher ? "GRATIS" : UiHelper.formatRupiah(item.subtotal), true);

        if (item.isVoucher) {
            subLbl.setStyle(
                    "-fx-background-color: #dcfce7; -fx-text-fill: #16a34a; -fx-font-weight: bold; "
                            + "-fx-font-size: 13px; -fx-padding: 6 10 6 10; -fx-background-radius: 6px;");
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
        lbl.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: #334155;");
        return lbl;
    }

    private static Label createCellLabel(String text, boolean center) {
        Label lbl = new Label(text);
        lbl.setWrapText(true);
        lbl.setMaxWidth(Double.MAX_VALUE);
        lbl.setAlignment(center ? Pos.CENTER : Pos.CENTER_LEFT);
        lbl.setStyle(
                "-fx-background-color: #e2e8f0; -fx-text-fill: #1e293b; -fx-font-weight: bold; "
                        + "-fx-font-size: 13px; -fx-padding: 6 10 6 10; -fx-background-radius: 6px;");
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

        gc.setFill(Color.web("#0f172a"));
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
        gc.setStroke(Color.web("#DF0001"));
        gc.setLineWidth(2);
        gc.strokeRect(66, 94, 88, 32);

        gc.setFill(Color.web("#DF0001"));
        gc.setFont(Font.font("Segoe UI", FontWeight.BOLD, 16));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.fillText("QRIS", 110, 116);
        return canvas;
    }

    private static void drawFinderSquare(GraphicsContext gc, double x, double y, double size) {
        gc.setFill(Color.web("#0f172a"));
        gc.fillRect(x, y, size, size);
        gc.setFill(Color.WHITE);
        gc.fillRect(x + 7, y + 7, size - 14, size - 14);
        gc.setFill(Color.web("#0f172a"));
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

    private static void positionWindowOnTargetScreen(Stage targetStage) {
        List<Screen> screens = Screen.getScreens();
        if (screens.size() > 1) {
            Rectangle2D bounds = screens.get(1).getVisualBounds();
            targetStage.setX(bounds.getMinX());
            targetStage.setY(bounds.getMinY());
            targetStage.setWidth(bounds.getWidth());
            targetStage.setHeight(bounds.getHeight());
            targetStage.setMaximized(true);
        } else {
            Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
            double w = Math.min(1040.0, bounds.getWidth() * 0.82);
            double h = Math.min(640.0, bounds.getHeight() * 0.82);
            targetStage.setWidth(w);
            targetStage.setHeight(h);
            targetStage.setX(bounds.getMinX() + (bounds.getWidth() - w) / 2.0 + 30.0);
            targetStage.setY(bounds.getMinY() + (bounds.getHeight() - h) / 2.0 + 30.0);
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