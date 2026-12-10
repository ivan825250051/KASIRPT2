package main.java.util;

import java.io.File;
import java.util.concurrent.ThreadLocalRandom;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.Window;
import main.java.model.Menu;
import main.java.model.Voucher;

public final class VoucherBarcodeDialog {
    private VoucherBarcodeDialog() {
    }

    public static String generateKodeVoucher(String menuId) {
        int random4Digit = ThreadLocalRandom.current().nextInt(1000, 10000);
        return ("VCR-" + menuId + "-" + random4Digit).toUpperCase();
    }

    public static void show(Window owner, Voucher voucher, Menu menuFallback) {
        Stage popupStage = ModalDialogHelper.createTransparentModalStage(owner,
                "Barcode Voucher - " + voucher.getKodeVoucher());

        String kode = voucher.getKodeVoucher().toUpperCase();
        Menu menuObj = menuFallback != null ? menuFallback : voucher.getMenu();
        String namaMenu = menuObj != null && menuObj.getNama() != null ? menuObj.getNama() : "-";
        Canvas barcodeCanvas = Code39BarcodeUtil.createBarcodeCanvas(kode, namaMenu);

        SVGPath barcodeSvg = new SVGPath();
        barcodeSvg.setContent(IconPaths.BARCODE_ICON_PATH);
        barcodeSvg.setFill(Color.web("#D9321F"));
        barcodeSvg.setScaleX(1.15);
        barcodeSvg.setScaleY(1.15);

        StackPane iconCircle = new StackPane(barcodeSvg);
        iconCircle.setPrefSize(48.0, 48.0);
        iconCircle.setMaxSize(48.0, 48.0);
        iconCircle.getStyleClass().add("dialog-icon-danger");

        Label titleLbl = new Label("BARCODE VOUCHER MENU");
        titleLbl.getStyleClass().add("dialog-title");

        Label subLbl = new Label("Tunjukkan barcode atau kode voucher di bawah ini kepada Kasir:");
        subLbl.getStyleClass().add("dialog-subtitle");

        TextField codeDisplayField = new TextField(kode);
        codeDisplayField.setEditable(false);
        codeDisplayField.setFocusTraversable(false);
        codeDisplayField.setAlignment(Pos.CENTER);
        codeDisplayField.setPrefWidth(230.0);
        codeDisplayField.setPrefHeight(36.0);
        codeDisplayField.getStyleClass().add("code-display-field");

        Label feedbackLabel = new Label("");
        feedbackLabel.getStyleClass().add("status-success-label");

        Button btnCopy = new Button("Salin Kode");
        btnCopy.setPrefHeight(36.0);
        btnCopy.getStyleClass().add("btn-dark");
        btnCopy.setOnAction(e -> {
            ClipboardContent content = new ClipboardContent();
            content.putString(kode);
            Clipboard.getSystemClipboard().setContent(content);
            feedbackLabel.setText("✔ Kode voucher berhasil disalin ke clipboard!");
        });

        HBox copyBox = new HBox(8.0, codeDisplayField, btnCopy);
        copyBox.setAlignment(Pos.CENTER);

        Button btnSaveDevice = new Button("Simpan Barcode ke Device (.PNG)");
        btnSaveDevice.setPrefHeight(38.0);
        btnSaveDevice.getStyleClass().add("btn-success");
        btnSaveDevice.setOnAction(e -> {
            FileChooser fileChooser = new FileChooser();
            fileChooser.setTitle("Simpan Barcode Voucher");
            fileChooser.setInitialFileName("Barcode-" + kode + ".png");
            fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PNG Image (*.png)", "*.png"));

            File file = fileChooser.showSaveDialog(popupStage);
            if (file != null) {
                try {
                    Code39BarcodeUtil.saveCanvasToPng(barcodeCanvas, file);
                    feedbackLabel.setText("✔ Barcode berhasil disimpan ke: " + file.getName());
                } catch (Exception ex) {
                    ModalDialogHelper.showWarningAlert(popupStage, "Gagal Menyimpan Gambar", ex.getMessage());
                }
            }
        });

        Button btnClose = new Button("Tutup");
        btnClose.setPrefHeight(38.0);
        btnClose.getStyleClass().add("back-btn");
        btnClose.setOnAction(e -> popupStage.close());

        HBox actionBox = new HBox(10.0, btnSaveDevice, btnClose);
        actionBox.setAlignment(Pos.CENTER);

        VBox cardBox = new VBox(8.0, barcodeCanvas);
        cardBox.setAlignment(Pos.CENTER);
        cardBox.getStyleClass().add("barcode-card-box");

        VBox root = new VBox(12.0, iconCircle, titleLbl, subLbl, cardBox, copyBox, feedbackLabel, actionBox);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(22.0, 26.0, 22.0, 26.0));
        root.getStyleClass().add("dialog-card");

        popupStage.setScene(
                ModalDialogHelper.createTransparentDialogScene(root, popupStage, null, popupStage::close, null));
        popupStage.setResizable(false);
        popupStage.showAndWait();
    }
}