package main.java.util;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.Window;

public final class WebcamScannerService {
    private static final double CAMERA_PREVIEW_WIDTH = 460.0;
    private static final double CAMERA_PREVIEW_HEIGHT = 260.0;
    private static final String CAM_WORKER_SCRIPT_RESOURCE = "/resources/scripts/cam_worker.ps1";

    private static final String[] STATUS_CLASSES = {
            "status-info-label", "status-success-label", "status-error-label"
    };

    private WebcamScannerService() {
    }

    public static void openScannerDialog(Window owner, List<String> stylesheets, Consumer<String> onVoucherDetected) {
        boolean izinkanKamera = requestCameraPermission(owner);

        Stage scanStage = ModalDialogHelper.createTransparentModalStage(owner, "Scan Barcode Voucher");
        AtomicBoolean running = new AtomicBoolean(true);
        Process[] cameraProcessHolder = new Process[1];

        Label titleLbl = new Label("SCAN BARCODE VOUCHER");
        titleLbl.getStyleClass().add("dialog-title");

        Label statusScanLbl = new Label(izinkanKamera
                ? "Menghubungkan ke kamera laptop..."
                : "Akses kamera ditolak. Klik 'Aktifkan Kamera' atau pilih gambar barcode (.PNG)");
        statusScanLbl.setWrapText(true);
        statusScanLbl.setAlignment(Pos.CENTER);
        UiComponentFactory.setSingleStyleClass(statusScanLbl, "status-info-label", STATUS_CLASSES);

        ImageView cameraView = new ImageView();
        cameraView.setSmooth(true);
        cameraView.setFitWidth(CAMERA_PREVIEW_WIDTH);
        cameraView.setFitHeight(CAMERA_PREVIEW_HEIGHT);
        cameraView.setPreserveRatio(true);

        StackPane previewViewport = new StackPane(cameraView);
        previewViewport.setAlignment(Pos.CENTER);
        previewViewport.setMinSize(CAMERA_PREVIEW_WIDTH, CAMERA_PREVIEW_HEIGHT);
        previewViewport.setPrefSize(CAMERA_PREVIEW_WIDTH, CAMERA_PREVIEW_HEIGHT);
        previewViewport.setMaxSize(CAMERA_PREVIEW_WIDTH, CAMERA_PREVIEW_HEIGHT);

        Rectangle clipRect = new Rectangle(CAMERA_PREVIEW_WIDTH, CAMERA_PREVIEW_HEIGHT);
        clipRect.setArcWidth(18.0);
        clipRect.setArcHeight(18.0);
        previewViewport.setClip(clipRect);

        StackPane cameraBox = new StackPane(previewViewport);
        cameraBox.setAlignment(Pos.CENTER);
        cameraBox.setPadding(Insets.EMPTY);
        cameraBox.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        cameraBox.getStyleClass().add("camera-preview-box");

        Button btnPilihFile = new Button("Pilih Gambar Barcode (.PNG)");
        btnPilihFile.setGraphic(UiComponentFactory.createSvgIcon(IconPaths.FOLDER_ICON_PATH, 0.65, "btn-icon-light"));
        btnPilihFile.setGraphicTextGap(6.0);
        btnPilihFile.getStyleClass().add("btn-success");
        btnPilihFile.setPrefHeight(36.0);
        btnPilihFile.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle("Pilih Gambar Barcode Voucher");
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Gambar PNG (*.png)", "*.png"));

            File selected = fc.showOpenDialog(scanStage);
            if (selected != null) {
                try {
                    BufferedImage img = ImageIO.read(selected);
                    cameraView.setViewport(null);
                    cameraView.setPreserveRatio(true);
                    cameraView.setFitWidth(CAMERA_PREVIEW_WIDTH - 16.0);
                    cameraView.setFitHeight(CAMERA_PREVIEW_HEIGHT - 16.0);
                    cameraView.setImage(new Image(selected.toURI().toString()));

                    String decoded = Code39BarcodeUtil.decodeVoucherCodeFromImage(img);
                    if (decoded == null || decoded.isEmpty()) {
                        decoded = Code39BarcodeUtil.extractVoucherCodeFromFileName(selected.getName());
                    }

                    if (decoded != null && !decoded.isEmpty()) {
                        running.set(false);
                        cleanupCameraResources(cameraProcessHolder[0]);
                        scanStage.close();
                        onVoucherDetected.accept(decoded);
                    } else {
                        UiComponentFactory.setSingleStyleClass(statusScanLbl, "status-error-label", STATUS_CLASSES);
                        statusScanLbl.setText("✖ Barcode tidak terbaca dari gambar tersebut. Pastikan gambar jelas");
                    }
                } catch (Exception ex) {
                    ModalDialogHelper.showWarningAlert(scanStage, "Gagal Membaca Gambar", ex.getMessage());
                }
            }
        });

        Button btnAktifkanCam = new Button("Aktifkan Kamera");
        btnAktifkanCam.setGraphic(UiComponentFactory.createSvgIcon(IconPaths.CAMERA_ICON_PATH, 0.65, "btn-icon-accent"));
        btnAktifkanCam.setGraphicTextGap(6.0);
        btnAktifkanCam.getStyleClass().add("add-paket-item-btn");
        btnAktifkanCam.setPrefHeight(36.0);
        btnAktifkanCam.setStyle("-fx-font-size: 12px; -fx-padding: 6 12 6 12;");
        btnAktifkanCam.setOnAction(e -> {
            if (!requestCameraPermission(scanStage)) {
                return;
            }
            cleanupCameraResources(cameraProcessHolder[0]);
            running.set(true);
            UiComponentFactory.setSingleStyleClass(statusScanLbl, "status-info-label", STATUS_CLASSES);
            statusScanLbl.setText("Menghubungkan ke kamera laptop...");

            Thread restartCamThread = new Thread(
                    () -> startLiveWebcamStream(running, cameraProcessHolder, cameraView, statusScanLbl, scanStage,
                            onVoucherDetected),
                    "RockPizza-WebcamStream");
            restartCamThread.setDaemon(true);
            restartCamThread.start();
        });

        Runnable closeScanner = () -> {
            running.set(false);
            cleanupCameraResources(cameraProcessHolder[0]);
            scanStage.close();
        };

        Button btnTutup = new Button("Tutup");
        btnTutup.getStyleClass().add("back-btn");
        btnTutup.setPrefHeight(36.0);
        btnTutup.setOnAction(e -> closeScanner.run());

        HBox actionBox = new HBox(8.0, btnPilihFile, btnAktifkanCam, btnTutup);
        actionBox.setAlignment(Pos.CENTER);

        VBox root = new VBox(12.0, titleLbl, statusScanLbl, cameraBox, actionBox);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(22.0, 24.0, 22.0, 24.0));
        root.getStyleClass().add("dialog-card");

        scanStage.setOnCloseRequest(e -> {
            running.set(false);
            cleanupCameraResources(cameraProcessHolder[0]);
        });

        if (izinkanKamera) {
            Thread camThread = new Thread(
                    () -> startLiveWebcamStream(running, cameraProcessHolder, cameraView, statusScanLbl, scanStage,
                            onVoucherDetected),
                    "RockPizza-WebcamStream");
            camThread.setDaemon(true);
            camThread.start();
        }

        scanStage.setScene(
                ModalDialogHelper.createTransparentDialogScene(root, scanStage, stylesheets, closeScanner, null));
        scanStage.setResizable(false);
        scanStage.showAndWait();
    }

    private static void applyCoverCameraFrame(ImageView view, Image img) {
        double imgW = img.getWidth();
        double imgH = img.getHeight();
        if (imgW <= 0 || imgH <= 0) {
            return;
        }
        double boxRatio = CAMERA_PREVIEW_WIDTH / CAMERA_PREVIEW_HEIGHT;
        double imgRatio = imgW / imgH;

        double cropW;
        double cropH;
        double cropX;
        double cropY;

        if (imgRatio > boxRatio) {
            cropH = imgH;
            cropW = imgH * boxRatio;
            cropX = (imgW - cropW) / 2.0;
            cropY = 0.0;
        } else {
            cropW = imgW;
            cropH = imgW / boxRatio;
            cropX = 0.0;
            cropY = (imgH - cropH) / 2.0;
        }

        view.setPreserveRatio(false);
        view.setViewport(new Rectangle2D(cropX, cropY, cropW, cropH));
        view.setFitWidth(CAMERA_PREVIEW_WIDTH);
        view.setFitHeight(CAMERA_PREVIEW_HEIGHT);
        view.setImage(img);
    }

    private static boolean requestCameraPermission(Window owner) {
        AtomicBoolean diizinkan = new AtomicBoolean(false);
        Stage dialog = ModalDialogHelper.createTransparentModalStage(owner, "Izin Akses Kamera");

        SVGPath camSvg = new SVGPath();
        camSvg.setContent(IconPaths.CAMERA_ICON_PATH);
        camSvg.setFill(Color.web("#D97724"));
        camSvg.setScaleX(1.25);
        camSvg.setScaleY(1.25);

        StackPane iconCircle = new StackPane(camSvg);
        iconCircle.setPrefSize(56.0, 56.0);
        iconCircle.setMaxSize(56.0, 56.0);
        iconCircle.getStyleClass().add("dialog-icon-info");

        Label titleLbl = new Label("Izinkan Rock Pizza mengakses kamera perangkat?");
        titleLbl.setWrapText(true);
        titleLbl.setAlignment(Pos.CENTER);
        titleLbl.getStyleClass().add("dialog-title");

        Label badgeLbl = new Label(
                "Aplikasi memerlukan izin kamera untuk memindai barcode voucher secara langsung di dalam aplikasi\n\n"
                        + "Jika ditolak, Anda tetap dapat memindai barcode melalui file gambar (.PNG)");
        badgeLbl.setWrapText(true);
        badgeLbl.setAlignment(Pos.CENTER);
        badgeLbl.setMaxWidth(Double.MAX_VALUE);
        badgeLbl.getStyleClass().add("dialog-badge-info");

        Button btnTolak = new Button("Tolak");
        btnTolak.setPrefHeight(38.0);
        btnTolak.setMaxWidth(Double.MAX_VALUE);
        btnTolak.getStyleClass().add("back-btn");
        HBox.setHgrow(btnTolak, Priority.ALWAYS);
        btnTolak.setOnAction(e -> {
            diizinkan.set(false);
            dialog.close();
        });

        Button btnIzinkan = new Button("Izinkan Kamera");
        btnIzinkan.setGraphic(UiComponentFactory.createSvgIcon(IconPaths.CAMERA_ICON_PATH, 0.68, "btn-icon-light"));
        btnIzinkan.setGraphicTextGap(6.0);
        btnIzinkan.setPrefHeight(38.0);
        btnIzinkan.setMaxWidth(Double.MAX_VALUE);
        btnIzinkan.getStyleClass().add("btn-info");
        HBox.setHgrow(btnIzinkan, Priority.ALWAYS);
        btnIzinkan.setOnAction(e -> {
            diizinkan.set(true);
            dialog.close();
        });

        HBox buttonBar = new HBox(12.0, btnTolak, btnIzinkan);
        buttonBar.setAlignment(Pos.CENTER);
        buttonBar.setPadding(new Insets(6.0, 0, 0, 0));

        VBox card = new VBox(14.0, iconCircle, titleLbl, badgeLbl, buttonBar);
        card.setAlignment(Pos.TOP_CENTER);
        card.setPadding(new Insets(24.0, 26.0, 22.0, 26.0));
        card.setPrefWidth(430.0);
        card.getStyleClass().add("dialog-card");

        dialog.setScene(ModalDialogHelper.createTransparentDialogScene(card, dialog, null, () -> {
            diizinkan.set(false);
            dialog.close();
        }, null));
        dialog.showAndWait();
        return diizinkan.get();
    }

    private static void startLiveWebcamStream(
            AtomicBoolean running,
            Process[] holder,
            ImageView cameraView,
            Label statusLbl,
            Stage scanStage,
            Consumer<String> onVoucherDetected) {

        ExecutorService decodeExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "RockPizza-BarcodeDecode");
            t.setDaemon(true);
            return t;
        });

        try {
            String scriptContent = ResourceHelper.readTextResource(CAM_WORKER_SCRIPT_RESOURCE);
            File scriptFile = new File(System.getProperty("java.io.tmpdir"), "rockpizza_cam.ps1");
            Files.write(scriptFile.toPath(), scriptContent.getBytes(StandardCharsets.UTF_8));

            ProcessBuilder pb = new ProcessBuilder(
                    "powershell", "-NoProfile", "-STA", "-ExecutionPolicy", "Bypass",
                    "-WindowStyle", "Hidden", "-File", scriptFile.getAbsolutePath());
            pb.redirectError(ProcessBuilder.Redirect.DISCARD);
            Process proc = pb.start();
            holder[0] = proc;

            boolean kameraSudahAktif = false;
            AtomicBoolean frameUpdating = new AtomicBoolean(false);
            AtomicBoolean decodeBusy = new AtomicBoolean(false);
            byte[] magic = { 0x52, 0x50, 0x4A, 0x47 };
            int matched = 0;

            try (DataInputStream dis = new DataInputStream(proc.getInputStream())) {
                while (running.get() && proc.isAlive()) {
                    int b = dis.read();
                    if (b == -1) {
                        break;
                    }
                    if ((byte) b == magic[matched]) {
                        matched++;
                        if (matched == 4) {
                            matched = 0;
                            int len = dis.readInt();
                            if (len <= 0 || len > 5_000_000) {
                                continue;
                            }
                            byte[] jpgBytes = new byte[len];
                            dis.readFully(jpgBytes);

                            if (!kameraSudahAktif) {
                                kameraSudahAktif = true;
                                Platform.runLater(() -> {
                                    UiComponentFactory.setSingleStyleClass(statusLbl, "status-success-label",
                                            STATUS_CLASSES);
                                    statusLbl.setText(
                                            "Kamera laptop aktif! Arahkan barcode voucher ke tengah kamera...");
                                });
                            }

                            if (frameUpdating.compareAndSet(false, true)) {
                                Image fxImg = new Image(new ByteArrayInputStream(jpgBytes));
                                Platform.runLater(() -> {
                                    applyCoverCameraFrame(cameraView, fxImg);
                                    frameUpdating.set(false);
                                });
                            }

                            // Decode di thread terpisah & lewati jika masih memproses frame sebelumnya
                            if (decodeBusy.compareAndSet(false, true)) {
                                final byte[] frameCopy = jpgBytes;
                                decodeExecutor.submit(() -> {
                                    try {
                                        if (!running.get()) {
                                            return;
                                        }
                                        BufferedImage bImg = ImageIO.read(new ByteArrayInputStream(frameCopy));
                                        String decoded = Code39BarcodeUtil.decodeVoucherCodeFromImage(bImg);
                                        if (decoded != null && decoded.startsWith("VCR-")
                                                && running.compareAndSet(true, false)) {
                                            cleanupCameraResources(proc);
                                            String finalCode = decoded;
                                            Platform.runLater(() -> {
                                                scanStage.close();
                                                onVoucherDetected.accept(finalCode);
                                            });
                                        }
                                    } catch (Exception ignored) {
                                    } finally {
                                        decodeBusy.set(false);
                                    }
                                });
                            }
                        }
                    } else {
                        matched = ((byte) b == magic[0]) ? 1 : 0;
                    }
                }
            }

            if (running.get() && !kameraSudahAktif) {
                int exitCode = proc.waitFor();
                String errMsg = exitCode == 2
                        ? "✖ Kamera tidak terdeteksi di perangkat ini. Gunakan tombol Pilih Gambar Barcode (.PNG)"
                        : "✖ Gagal mengakses kamera (pastikan izin kamera Windows aktif & tidak dipakai aplikasi lain)";
                Platform.runLater(() -> {
                    UiComponentFactory.setSingleStyleClass(statusLbl, "status-error-label", STATUS_CLASSES);
                    statusLbl.setText(errMsg);
                });
            }
        } catch (Exception ignored) {
            if (running.get()) {
                Platform.runLater(() -> {
                    UiComponentFactory.setSingleStyleClass(statusLbl, "status-info-label", STATUS_CLASSES);
                    statusLbl.setText("Gunakan tombol Pilih Gambar Barcode (.PNG) untuk memindai file barcode");
                });
            }
        } finally {
            decodeExecutor.shutdownNow();
        }
    }

    private static void cleanupCameraResources(Process proc) {
        if (proc != null && proc.isAlive()) {
            proc.destroyForcibly();
        }
    }
}