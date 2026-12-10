package main.java.util;

import java.awt.Desktop;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.List;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.print.PageLayout;
import javafx.print.PageOrientation;
import javafx.print.Paper;
import javafx.print.Printer;
import javafx.print.PrinterJob;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.scene.transform.Scale;
import javafx.stage.Stage;
import javafx.stage.Window;
import main.java.model.ItemPesanan;
import main.java.model.Struk;

public final class ReceiptPrinterService {

    private ReceiptPrinterService() {
    }

    public static void showPrintReceiptPopup(Window owner, List<String> stylesheets, Struk struk) {
        File invoiceFile = generateInvoiceHtmlFile(struk);

        Stage printStage = ModalDialogHelper.createTransparentModalStage(owner,
                "Cetak Struk Transaksi - " + struk.getIdTransaksi());

        SVGPath receiptSvg = new SVGPath();
        receiptSvg.setContent(IconPaths.RECEIPT_ICON_PATH);
        receiptSvg.setFill(Color.web("#D9321F"));
        receiptSvg.setScaleX(1.1);
        receiptSvg.setScaleY(1.1);

        StackPane iconCircle = new StackPane(receiptSvg);
        iconCircle.setPrefSize(46.0, 46.0);
        iconCircle.setMaxSize(46.0, 46.0);
        iconCircle.getStyleClass().add("dialog-icon-danger");

        Label headerTitle = new Label("CETAK STRUK TRANSAKSI");
        headerTitle.getStyleClass().add("dialog-title");
        headerTitle.setStyle("-fx-font-size: 15px;");

        VBox receiptPaperNode = buildPreviewReceiptNode(struk);
        ScrollPane previewScroll = new ScrollPane(receiptPaperNode);
        previewScroll.setFitToWidth(true);
        previewScroll.setPrefViewportHeight(390.0);
        previewScroll.getStyleClass().add("receipt-preview-scroll");

        Label statusPrintLbl = new Label("✔ File invoice.html telah diperbarui dan siap dicetak");
        statusPrintLbl.getStyleClass().add("status-success-label");

        Button btnHardwarePrint = new Button("Cetak");
        btnHardwarePrint.setGraphic(UiComponentFactory.createSvgIcon(IconPaths.PRINTER_ICON_PATH, 0.65, "btn-icon-light"));
        btnHardwarePrint.setGraphicTextGap(6.0);
        btnHardwarePrint.getStyleClass().add("btn-primary");
        btnHardwarePrint.setPrefHeight(36.0);
        btnHardwarePrint.setOnAction(e -> {
            PrinterJob job = PrinterJob.createPrinterJob();
            if (job == null) {
                ModalDialogHelper.showWarningAlert(printStage, "Printer Tidak Ditemukan",
                        "Tidak ada layanan printer yang terdeteksi di perangkat ini. Anda tetap dapat mencetak melalui invoice.html");
                return;
            }
            boolean proceed = job.showPrintDialog(printStage);
            if (proceed) {
                VBox nodeToPrint = buildPrintableReceiptNode(struk);
                Printer printer = job.getPrinter();
                PageLayout pageLayout = printer.createPageLayout(Paper.A4, PageOrientation.PORTRAIT,
                        Printer.MarginType.DEFAULT);
                double scaleX = pageLayout.getPrintableWidth() / Math.max(300.0, nodeToPrint.getPrefWidth());
                double scale = Math.min(1.0, scaleX);
                nodeToPrint.getTransforms().add(new Scale(scale, scale));

                if (job.printPage(pageLayout, nodeToPrint)) {
                    job.endJob();
                    statusPrintLbl.setText("✔ Struk berhasil dikirim ke antrean Printer!");
                } else {
                    ModalDialogHelper.showWarningAlert(printStage, "Gagal Mencetak",
                            "Proses pencetakan ke printer dibatalkan atau gagal");
                }
            }
        });

        Button btnOpenInvoiceHtml = new Button("Buka di Browser");
        btnOpenInvoiceHtml.setGraphic(UiComponentFactory.createSvgIcon(IconPaths.GLOBE_ICON_PATH, 0.65, "btn-icon-light"));
        btnOpenInvoiceHtml.setGraphicTextGap(6.0);
        btnOpenInvoiceHtml.getStyleClass().add("btn-success");
        btnOpenInvoiceHtml.setPrefHeight(36.0);
        btnOpenInvoiceHtml.setOnAction(e -> {
            try {
                if (invoiceFile != null && invoiceFile.exists() && Desktop.isDesktopSupported()) {
                    Desktop.getDesktop().open(invoiceFile);
                } else {
                    ModalDialogHelper.showWarningAlert(printStage, "Info File", "File tersimpan di: "
                            + (invoiceFile != null ? invoiceFile.getAbsolutePath() : "src/resources/invoice.html"));
                }
            } catch (Exception ex) {
                ModalDialogHelper.showWarningAlert(printStage, "Gagal Membuka Browser", ex.getMessage());
            }
        });

        Button btnClose = new Button("Tutup");
        btnClose.getStyleClass().add("back-btn");
        btnClose.setPrefHeight(36.0);
        btnClose.setOnAction(e -> printStage.close());

        HBox actionBox = new HBox(10.0, btnHardwarePrint, btnOpenInvoiceHtml, btnClose);
        actionBox.setAlignment(Pos.CENTER);

        VBox root = new VBox(12.0, iconCircle, headerTitle, previewScroll, statusPrintLbl, actionBox);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(20.0, 24.0, 20.0, 24.0));
        root.setPrefWidth(445.0);
        root.getStyleClass().add("dialog-card");

        printStage.setScene(
                ModalDialogHelper.createTransparentDialogScene(root, printStage, stylesheets, printStage::close, null));
        printStage.setResizable(false);
        printStage.showAndWait();
    }

    public static VBox buildPreviewReceiptNode(Struk struk) {
        return buildReceiptNode(struk, false);
    }

    public static VBox buildPrintableReceiptNode(Struk struk) {
        return buildReceiptNode(struk, true);
    }

    private static VBox buildReceiptNode(Struk struk, boolean forceLightForPrint) {
        VBox paper = new VBox(8.0);
        paper.setPrefWidth(340.0);
        paper.setAlignment(Pos.TOP_CENTER);
        paper.setPadding(new Insets(18.0, 20.0, 18.0, 20.0));
        if (forceLightForPrint) {
            paper.setStyle("-fx-background-color: #ffffff; -fx-border-color: #e4d6c4; -fx-border-width: 1px;");
        } else {
            paper.getStyleClass().add("receipt-paper");
        }

        Label restoTitle = new Label("ROCK PIZZA RESTORAN");
        applyReceiptStyle(restoTitle, forceLightForPrint,
                "-fx-font-family: 'Consolas', monospace; -fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c1810;",
                "receipt-title");

        Label restoSub = new Label("Jl. Letjen S. Parman No. 1, Jakarta Barat\nTelp: (021) 555-0199");
        applyReceiptStyle(restoSub, forceLightForPrint,
                "-fx-font-family: 'Consolas', monospace; -fx-font-size: 11px; -fx-text-fill: #5c4334; -fx-text-alignment: center;",
                "receipt-sub");

        Label dashed1 = createDashedLine(forceLightForPrint);
        String waktuStr = resolveWaktu(struk);

        VBox metaBox = new VBox(3.0);
        metaBox.setAlignment(Pos.CENTER_LEFT);
        metaBox.getChildren().addAll(
                createReceiptMetaLine("No Transaksi", struk.getIdTransaksi(), forceLightForPrint),
                createReceiptMetaLine("Waktu", waktuStr, forceLightForPrint),
                createReceiptMetaLine("Pelanggan", struk.getFormattedPelanggan(), forceLightForPrint));

        Label dashed2 = createDashedLine(forceLightForPrint);

        VBox itemsBox = new VBox(6.0);
        itemsBox.setAlignment(Pos.CENTER_LEFT);
        List<ItemPesanan> items = struk.getDaftarPesanan();

        if (items != null && !items.isEmpty()) {
            for (ItemPesanan item : items) {
                String nama = item.getNamaMenu();
                int qty = item.getJumlah();
                long sub = Math.round(item.getSubtotal());
                long hargaSatuan = Math.round(item.getHargaSatuan());
                boolean isGratis = item.isGratis();

                Label itemTitle = new Label(nama);
                applyReceiptStyle(itemTitle, forceLightForPrint,
                        "-fx-font-family: 'Consolas', monospace; -fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #2c1810;",
                        "receipt-item-title");

                HBox itemDetail = new HBox();
                Label qtyPrice = new Label("  " + qty + " x Rp " + FormatUtil.formatNumber(isGratis ? 0 : hargaSatuan));
                applyReceiptStyle(qtyPrice, forceLightForPrint,
                        "-fx-font-family: 'Consolas', monospace; -fx-font-size: 11px; -fx-text-fill: #5c4334;",
                        "receipt-muted");

                Region spacer = new Region();
                HBox.setHgrow(spacer, Priority.ALWAYS);

                Label subLbl = new Label(isGratis ? "GRATIS" : "Rp " + FormatUtil.formatNumber(sub));
                applyReceiptStyle(subLbl, forceLightForPrint,
                        "-fx-font-family: 'Consolas', monospace; -fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #2c1810;",
                        "receipt-value");

                itemDetail.getChildren().addAll(qtyPrice, spacer, subLbl);
                itemsBox.getChildren().addAll(itemTitle, itemDetail);
            }
        } else {
            Label summaryFallback = new Label(struk.getRingkasanPesanan());
            summaryFallback.setWrapText(true);
            applyReceiptStyle(summaryFallback, forceLightForPrint,
                    "-fx-font-family: 'Consolas', monospace; -fx-font-size: 11px; -fx-text-fill: #2c1810;",
                    "receipt-value");
            itemsBox.getChildren().add(summaryFallback);
        }

        Label dashed3 = createDashedLine(forceLightForPrint);

        HBox totalLine = new HBox();
        Label totalTitle = new Label("TOTAL BAYAR");
        applyReceiptStyle(totalTitle, forceLightForPrint,
                "-fx-font-family: 'Consolas', monospace; -fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #2c1810;",
                "receipt-total-label");

        Region totalSpacer = new Region();
        HBox.setHgrow(totalSpacer, Priority.ALWAYS);

        Label totalVal = new Label(FormatUtil.formatRupiah(struk.getTotalHarga()));
        applyReceiptStyle(totalVal, forceLightForPrint,
                "-fx-font-family: 'Consolas', monospace; -fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #38802e;",
                "receipt-total-value");

        totalLine.getChildren().addAll(totalTitle, totalSpacer, totalVal);

        Label footerLbl = new Label("\nTerima Kasih Atas Kunjungan Anda!\nSimpan struk ini sebagai bukti pembayaran");
        applyReceiptStyle(footerLbl, forceLightForPrint,
                "-fx-font-family: 'Consolas', monospace; -fx-font-size: 11px; -fx-text-fill: #5c4334; -fx-text-alignment: center;",
                "receipt-sub");

        paper.getChildren().addAll(restoTitle, restoSub, dashed1, metaBox, dashed2, itemsBox, dashed3, totalLine);

        if (struk.isPelangganMember()) {
            Label poinInfo = new Label(
                    "Poin Didapat (Member): +" + FormatUtil.formatNumber(struk.getPoinDidapat()) + " Poin");
            applyReceiptStyle(poinInfo, forceLightForPrint,
                    "-fx-font-family: 'Consolas', monospace; -fx-font-size: 11px; -fx-text-fill: #5c4334;",
                    "receipt-muted");
            paper.getChildren().add(poinInfo);
        }

        paper.getChildren().add(footerLbl);
        return paper;
    }

    private static void applyReceiptStyle(Label label, boolean forceLightForPrint, String lightInlineStyle,
            String cssClass) {
        if (forceLightForPrint) {
            label.setStyle(lightInlineStyle);
        } else {
            label.getStyleClass().add(cssClass);
        }
    }

    private static Label createDashedLine(boolean forceLightForPrint) {
        Label dashed = new Label("----------------------------------------");
        applyReceiptStyle(dashed, forceLightForPrint,
                "-fx-font-family: 'Consolas', monospace; -fx-text-fill: #8a6f5e;",
                "receipt-dashed");
        return dashed;
    }

    public static File generateInvoiceHtmlFile(Struk struk) {
        String waktuStr = resolveWaktu(struk);
        StringBuilder rowsHtml = new StringBuilder();
        List<ItemPesanan> items = struk.getDaftarPesanan();

        if (items != null && !items.isEmpty()) {
            for (ItemPesanan item : items) {
                String safeNama = FormatUtil.escapeHtml(item.getNamaMenu());
                int qty = item.getJumlah();
                long sub = Math.round(item.getSubtotal());
                long harga = Math.round(item.getHargaSatuan());
                boolean isGratis = item.isGratis();

                rowsHtml.append("<tr>")
                        .append("<td>").append(safeNama).append("</td>")
                        .append("<td style='text-align:center;'>").append(qty).append("</td>")
                        .append("<td style='text-align:right;'>Rp ").append(FormatUtil.formatNumber(isGratis ? 0 : harga))
                        .append("</td>")
                        .append("<td style='text-align:right;font-weight:bold;'>")
                        .append(isGratis ? "GRATIS" : "Rp " + FormatUtil.formatNumber(sub))
                        .append("</td>")
                        .append("</tr>");
            }
        } else {
            rowsHtml.append("<tr><td colspan='4'>")
                    .append(FormatUtil.escapeHtml(struk.getRingkasanPesanan()))
                    .append("</td></tr>");
        }

        long totalBayar = Math.round(struk.getTotalHarga());
        int poinBaru = struk.getPoinDidapat();
        String poinHtmlRow = struk.isPelangganMember()
                ? "      <div class='poin-row'><span>Poin Member Didapat</span><span>+"
                        + FormatUtil.formatNumber(poinBaru) + " Poin</span></div>\n"
                : "";

        String printerSvg = "<svg width='16' height='16' viewBox='0 0 24 24' fill='currentColor' aria-hidden='true'>"
                + "<path d='" + IconPaths.PRINTER_ICON_PATH + "'/></svg>";

        String safeTrxId = FormatUtil.escapeHtml(struk.getIdTransaksi());
        String safeWaktu = FormatUtil.escapeHtml(waktuStr);
        String safePelanggan = FormatUtil.escapeHtml(struk.getFormattedPelanggan());

        String htmlContent = "<!DOCTYPE html>\n"
                + "<html lang='id'>\n"
                + "<head>\n"
                + "  <meta charset='UTF-8'>\n"
                + "  <title>Struk Pembayaran - " + safeTrxId + "</title>\n"
                + "  <style>\n"
                + "    body { font-family: 'Segoe UI', Tahoma, sans-serif; background: #FAF6F0; color: #2C1810; display: flex; flex-direction: column; align-items: center; padding: 28px; margin: 0; }\n"
                + "    .actions { margin-bottom: 16px; display: flex; gap: 10px; }\n"
                + "    .btn-print { background: #D9321F; color: #fff; border: none; padding: 10px 20px; border-radius: 8px; font-weight: bold; cursor: pointer; font-size: 14px; display: inline-flex; align-items: center; gap: 8px; }\n"
                + "    .invoice-card { background: #fff; width: 380px; padding: 24px; border-radius: 14px; border: 1px solid #E4D6C4; box-shadow: 0 4px 20px rgba(61,22,10,0.08); }\n"
                + "    .brand { text-align: center; border-bottom: 2px dashed #DFCEB8; padding-bottom: 12px; margin-bottom: 12px; }\n"
                + "    .brand h2 { margin: 0; color: #D9321F; letter-spacing: 1px; }\n"
                + "    .brand p { margin: 4px 0 0; font-size: 12px; color: #755B4C; }\n"
                + "    .meta { font-size: 13px; margin-bottom: 12px; border-bottom: 1px dashed #DFCEB8; padding-bottom: 10px; }\n"
                + "    .meta div { display: flex; justify-content: space-between; margin: 4px 0; }\n"
                + "    table { width: 100%; border-collapse: collapse; font-size: 13px; margin-bottom: 12px; }\n"
                + "    th { text-align: left; border-bottom: 1px solid #E4D6C4; padding: 6px 2px; color: #5C3D2E; }\n"
                + "    td { padding: 6px 2px; border-bottom: 1px dashed #F2EAE0; }\n"
                + "    .total-box { border-top: 2px dashed #DFCEB8; padding-top: 10px; margin-top: 8px; }\n"
                + "    .total-row { display: flex; justify-content: space-between; font-size: 16px; font-weight: bold; color: #2C1810; }\n"
                + "    .poin-row { display: flex; justify-content: space-between; font-size: 12px; color: #38802E; font-weight: bold; margin-top: 4px; }\n"
                + "    .footer { text-align: center; font-size: 12px; color: #755B4C; margin-top: 18px; }\n"
                + "    @media print { body { background: #fff; padding: 0; } .actions { display: none; } .invoice-card { box-shadow: none; border: none; width: 100%; max-width: 320px; } }\n"
                + "  </style>\n"
                + "</head>\n"
                + "<body>\n"
                + "  <div class='actions'>\n"
                + "    <button class='btn-print' onclick='window.print()'>" + printerSvg + "<span>Cetak Struk Sekarang</span></button>\n"
                + "  </div>\n"
                + "  <div class='invoice-card'>\n"
                + "    <div class='brand'>\n"
                + "      <h2>ROCK PIZZA</h2>\n"
                + "      <p>Jl. Letjen S. Parman No. 1, Jakarta Barat<br>Telp: (021) 555-0199</p>\n"
                + "    </div>\n"
                + "    <div class='meta'>\n"
                + "      <div><span>ID Transaksi:</span><strong>" + safeTrxId + "</strong></div>\n"
                + "      <div><span>Waktu:</span><span>" + safeWaktu + "</span></div>\n"
                + "      <div><span>Pelanggan:</span><strong>" + safePelanggan + "</strong></div>\n"
                + "    </div>\n"
                + "    <table>\n"
                + "      <thead><tr><th>Menu</th><th style='text-align:center;'>Qty</th><th style='text-align:right;'>Harga</th><th style='text-align:right;'>Subtotal</th></tr></thead>\n"
                + "      <tbody>" + rowsHtml + "</tbody>\n"
                + "    </table>\n"
                + "    <div class='total-box'>\n"
                + "      <div class='total-row'><span>TOTAL BAYAR</span><span>Rp " + FormatUtil.formatNumber(totalBayar)
                + "</span></div>\n"
                + poinHtmlRow
                + "    </div>\n"
                + "    <div class='footer'>Terima kasih atas kunjungan Anda!<br>Simpan struk ini sebagai bukti transaksi yang sah.</div>\n"
                + "  </div>\n"
                + "</body>\n"
                + "</html>";

        File targetFile = new File("src/resources/invoice.html");
        try {
            Files.deleteIfExists(new File("invoice.html").toPath());
            if (targetFile.getParentFile() != null && !targetFile.getParentFile().exists()) {
                targetFile.getParentFile().mkdirs();
            }
            Files.write(targetFile.toPath(), htmlContent.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
        return targetFile;
    }

    private static String resolveWaktu(Struk struk) {
        return (struk.getWaktu() != null && !struk.getWaktu().isEmpty())
                ? struk.getWaktu()
                : LocalDateTime.now().format(FormatUtil.WAKTU_FORMATTER);
    }

    private static HBox createReceiptMetaLine(String label, String value, boolean forceLightForPrint) {
        HBox row = new HBox();
        Label k = new Label(label + ": ");
        applyReceiptStyle(k, forceLightForPrint,
                "-fx-font-family: 'Consolas', monospace; -fx-font-size: 11px; -fx-text-fill: #5c4334;",
                "receipt-muted");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label v = new Label(value != null ? value : "-");
        applyReceiptStyle(v, forceLightForPrint,
                "-fx-font-family: 'Consolas', monospace; -fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #2c1810;",
                "receipt-value");

        row.getChildren().addAll(k, spacer, v);
        return row;
    }
}