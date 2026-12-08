package main.java.util;

import java.awt.Desktop;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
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
    private static final DateTimeFormatter WAKTU_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private ReceiptPrinterService() {
    }

    public static void showPrintReceiptPopup(Window owner, List<String> stylesheets, Struk struk) {
        File invoiceFile = generateInvoiceHtmlFile(struk);

        Stage printStage = UiHelper.createTransparentModalStage(owner, "Cetak Struk Transaksi - " + struk.getIdTransaksi());

        SVGPath receiptSvg = new SVGPath();
        receiptSvg.setContent(UiHelper.RECEIPT_ICON_PATH);
        receiptSvg.setFill(Color.web("#DF0001"));
        receiptSvg.setScaleX(1.1);
        receiptSvg.setScaleY(1.1);

        StackPane iconCircle = new StackPane(receiptSvg);
        iconCircle.setPrefSize(46.0, 46.0);
        iconCircle.setMaxSize(46.0, 46.0);
        iconCircle.setStyle(
                "-fx-background-color: #fee2e2; -fx-border-color: #fecaca; "
                        + "-fx-border-width: 1.5px; -fx-background-radius: 23px; -fx-border-radius: 23px;");

        Label headerTitle = new Label("CETAK STRUK TRANSAKSI");
        headerTitle.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #0f172a;");

        VBox receiptPaperNode = buildPrintableReceiptNode(struk);
        ScrollPane previewScroll = new ScrollPane(receiptPaperNode);
        previewScroll.setFitToWidth(true);
        previewScroll.setPrefViewportHeight(390.0);
        previewScroll.setStyle("-fx-background-color: transparent; -fx-border-color: #cbd5e1; -fx-border-radius: 8px;");

        Label statusPrintLbl = new Label("✔ File invoice.html telah diperbarui dan siap dicetak.");
        statusPrintLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #16a34a;");

        Button btnHardwarePrint = new Button("🖨 Cetak");
        btnHardwarePrint.getStyleClass().add("btn-primary");
        btnHardwarePrint.setPrefHeight(36.0);
        btnHardwarePrint.setOnAction(e -> {
            PrinterJob job = PrinterJob.createPrinterJob();
            if (job == null) {
                UiHelper.showWarningAlert(printStage, "Printer Tidak Ditemukan",
                        "Tidak ada layanan printer yang terdeteksi di perangkat ini. Anda tetap dapat mencetak melalui invoice.html.");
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
                    UiHelper.showWarningAlert(printStage, "Gagal Mencetak", "Proses pencetakan ke printer dibatalkan atau gagal.");
                }
            }
        });

        Button btnOpenInvoiceHtml = new Button("🌐 Buka di Browser");
        btnOpenInvoiceHtml.getStyleClass().add("btn-success");
        btnOpenInvoiceHtml.setPrefHeight(36.0);
        btnOpenInvoiceHtml.setOnAction(e -> {
            try {
                if (invoiceFile != null && invoiceFile.exists() && Desktop.isDesktopSupported()) {
                    Desktop.getDesktop().open(invoiceFile);
                } else {
                    UiHelper.showWarningAlert(printStage, "Info File", "File tersimpan di: "
                            + (invoiceFile != null ? invoiceFile.getAbsolutePath() : "src/resources/invoice.html"));
                }
            } catch (Exception ex) {
                UiHelper.showWarningAlert(printStage, "Gagal Membuka Browser", ex.getMessage());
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
        root.setStyle(
                "-fx-background-color: #ffffff; -fx-border-color: #cbd5e1; -fx-border-width: 1.5px; "
                        + "-fx-background-radius: 16px; -fx-border-radius: 16px; "
                        + "-fx-effect: dropshadow(three-pass-box, rgba(15, 23, 42, 0.22), 24, 0, 0, 8);");

        printStage.setScene(UiHelper.createTransparentDialogScene(root, printStage, stylesheets, printStage::close, null));
        printStage.setResizable(false);
        printStage.showAndWait();
    }

    public static VBox buildPrintableReceiptNode(Struk struk) {
        VBox paper = new VBox(8.0);
        paper.setPrefWidth(340.0);
        paper.setAlignment(Pos.TOP_CENTER);
        paper.setPadding(new Insets(18.0, 20.0, 18.0, 20.0));
        paper.setStyle("-fx-background-color: #ffffff; -fx-border-color: #e2e8f0; -fx-border-width: 1px;");

        Label restoTitle = new Label("ROCK PIZZA RESTORAN");
        restoTitle.setStyle(
                "-fx-font-family: 'Consolas', monospace; -fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #0f172a;");

        Label restoSub = new Label("Jl. Letjen S. Parman No. 1, Jakarta Barat\nTelp: (021) 555-0199");
        restoSub.setStyle(
                "-fx-font-family: 'Consolas', monospace; -fx-font-size: 11px; -fx-text-fill: #475569; -fx-text-alignment: center;");

        Label dashed1 = new Label("----------------------------------------");
        dashed1.setStyle("-fx-font-family: 'Consolas', monospace; -fx-text-fill: #64748b;");

        String waktuStr = resolveWaktu(struk);

        VBox metaBox = new VBox(3.0);
        metaBox.setAlignment(Pos.CENTER_LEFT);
        metaBox.getChildren().addAll(
                createReceiptMetaLine("No Transaksi", struk.getIdTransaksi()),
                createReceiptMetaLine("Waktu", waktuStr),
                createReceiptMetaLine("Pelanggan", struk.getFormattedPelanggan()));

        Label dashed2 = new Label("----------------------------------------");
        dashed2.setStyle("-fx-font-family: 'Consolas', monospace; -fx-text-fill: #64748b;");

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
                itemTitle.setStyle(
                        "-fx-font-family: 'Consolas', monospace; -fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #0f172a;");

                HBox itemDetail = new HBox();
                Label qtyPrice = new Label("  " + qty + " x Rp " + UiHelper.formatNumber(isGratis ? 0 : hargaSatuan));
                qtyPrice.setStyle(
                        "-fx-font-family: 'Consolas', monospace; -fx-font-size: 11px; -fx-text-fill: #334155;");

                Region spacer = new Region();
                HBox.setHgrow(spacer, Priority.ALWAYS);

                Label subLbl = new Label(isGratis ? "GRATIS" : "Rp " + UiHelper.formatNumber(sub));
                subLbl.setStyle(
                        "-fx-font-family: 'Consolas', monospace; -fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #0f172a;");

                itemDetail.getChildren().addAll(qtyPrice, spacer, subLbl);
                itemsBox.getChildren().addAll(itemTitle, itemDetail);
            }
        } else {
            Label summaryFallback = new Label(struk.getRingkasanPesanan());
            summaryFallback.setWrapText(true);
            summaryFallback.setStyle("-fx-font-family: 'Consolas', monospace; -fx-font-size: 11px; -fx-text-fill: #0f172a;");
            itemsBox.getChildren().add(summaryFallback);
        }

        Label dashed3 = new Label("----------------------------------------");
        dashed3.setStyle("-fx-font-family: 'Consolas', monospace; -fx-text-fill: #64748b;");

        HBox totalLine = new HBox();
        Label totalTitle = new Label("TOTAL BAYAR");
        totalTitle.setStyle(
                "-fx-font-family: 'Consolas', monospace; -fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #0f172a;");

        Region totalSpacer = new Region();
        HBox.setHgrow(totalSpacer, Priority.ALWAYS);

        Label totalVal = new Label(UiHelper.formatRupiah(struk.getTotalHarga()));
        totalVal.setStyle(
                "-fx-font-family: 'Consolas', monospace; -fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #16a34a;");

        totalLine.getChildren().addAll(totalTitle, totalSpacer, totalVal);

        Label footerLbl = new Label("\nTerima Kasih Atas Kunjungan Anda!\nSimpan struk ini sebagai bukti pembayaran.");
        footerLbl.setStyle(
                "-fx-font-family: 'Consolas', monospace; -fx-font-size: 11px; -fx-text-fill: #475569; -fx-text-alignment: center;");

        paper.getChildren().addAll(restoTitle, restoSub, dashed1, metaBox, dashed2, itemsBox, dashed3, totalLine);

        if (struk.isPelangganMember()) {
            Label poinInfo = new Label("Poin Didapat (Member): +" + UiHelper.formatNumber(struk.getPoinDidapat()) + " Poin");
            poinInfo.setStyle("-fx-font-family: 'Consolas', monospace; -fx-font-size: 11px; -fx-text-fill: #334155;");
            paper.getChildren().add(poinInfo);
        }

        paper.getChildren().add(footerLbl);
        return paper;
    }

    public static File generateInvoiceHtmlFile(Struk struk) {
        String waktuStr = resolveWaktu(struk);
        StringBuilder rowsHtml = new StringBuilder();
        List<ItemPesanan> items = struk.getDaftarPesanan();

        if (items != null && !items.isEmpty()) {
            for (ItemPesanan item : items) {
                String rawNama = item.getNamaMenu();
                int qty = item.getJumlah();
                long sub = Math.round(item.getSubtotal());
                long harga = Math.round(item.getHargaSatuan());
                boolean isGratis = item.isGratis();

                rowsHtml.append("<tr>")
                        .append("<td>").append(rawNama).append("</td>")
                        .append("<td style='text-align:center;'>").append(qty).append("</td>")
                        .append("<td style='text-align:right;'>Rp ").append(UiHelper.formatNumber(isGratis ? 0 : harga))
                        .append("</td>")
                        .append("<td style='text-align:right;font-weight:bold;'>")
                        .append(isGratis ? "GRATIS" : "Rp " + UiHelper.formatNumber(sub))
                        .append("</td>")
                        .append("</tr>");
            }
        } else {
            rowsHtml.append("<tr><td colspan='4'>").append(struk.getRingkasanPesanan()).append("</td></tr>");
        }

        long totalBayar = Math.round(struk.getTotalHarga());
        int poinBaru = struk.getPoinDidapat();
        String poinHtmlRow = struk.isPelangganMember()
                ? "      <div class='poin-row'><span>Poin Member Didapat</span><span>+"
                        + UiHelper.formatNumber(poinBaru) + " Poin</span></div>\n"
                : "";

        String htmlContent = "<!DOCTYPE html>\n"
                + "<html lang='id'>\n"
                + "<head>\n"
                + "  <meta charset='UTF-8'>\n"
                + "  <title>Struk Pembayaran - " + struk.getIdTransaksi() + "</title>\n"
                + "  <style>\n"
                + "    body { font-family: 'Segoe UI', Tahoma, sans-serif; background: #f1f5f9; display: flex; flex-direction: column; align-items: center; padding: 28px; margin: 0; }\n"
                + "    .actions { margin-bottom: 16px; display: flex; gap: 10px; }\n"
                + "    .btn-print { background: #DF0001; color: #fff; border: none; padding: 10px 20px; border-radius: 8px; font-weight: bold; cursor: pointer; font-size: 14px; }\n"
                + "    .invoice-card { background: #fff; width: 380px; padding: 24px; border-radius: 12px; box-shadow: 0 4px 20px rgba(0,0,0,0.08); }\n"
                + "    .brand { text-align: center; border-bottom: 2px dashed #cbd5e1; padding-bottom: 12px; margin-bottom: 12px; }\n"
                + "    .brand h2 { margin: 0; color: #DF0001; letter-spacing: 1px; }\n"
                + "    .brand p { margin: 4px 0 0; font-size: 12px; color: #64748b; }\n"
                + "    .meta { font-size: 13px; margin-bottom: 12px; border-bottom: 1px dashed #cbd5e1; padding-bottom: 10px; }\n"
                + "    .meta div { display: flex; justify-content: space-between; margin: 4px 0; }\n"
                + "    table { width: 100%; border-collapse: collapse; font-size: 13px; margin-bottom: 12px; }\n"
                + "    th { text-align: left; border-bottom: 1px solid #e2e8f0; padding: 6px 2px; color: #475569; }\n"
                + "    td { padding: 6px 2px; border-bottom: 1px dashed #f1f5f9; }\n"
                + "    .total-box { border-top: 2px dashed #cbd5e1; padding-top: 10px; margin-top: 8px; }\n"
                + "    .total-row { display: flex; justify-content: space-between; font-size: 16px; font-weight: bold; color: #0f172a; }\n"
                + "    .poin-row { display: flex; justify-content: space-between; font-size: 12px; color: #16a34a; font-weight: bold; margin-top: 4px; }\n"
                + "    .footer { text-align: center; font-size: 12px; color: #64748b; margin-top: 18px; }\n"
                + "    @media print { body { background: #fff; padding: 0; } .actions { display: none; } .invoice-card { box-shadow: none; width: 100%; max-width: 320px; } }\n"
                + "  </style>\n"
                + "</head>\n"
                + "<body>\n"
                + "  <div class='actions'>\n"
                + "    <button class='btn-print' onclick='window.print()'>🖨 Cetak Struk Sekarang</button>\n"
                + "  </div>\n"
                + "  <div class='invoice-card'>\n"
                + "    <div class='brand'>\n"
                + "      <h2>ROCK PIZZA</h2>\n"
                + "      <p>Jl. Letjen S. Parman No. 1, Jakarta Barat<br>Telp: (021) 555-0199</p>\n"
                + "    </div>\n"
                + "    <div class='meta'>\n"
                + "      <div><span>ID Transaksi:</span><strong>" + struk.getIdTransaksi() + "</strong></div>\n"
                + "      <div><span>Waktu:</span><span>" + waktuStr + "</span></div>\n"
                + "      <div><span>Pelanggan:</span><strong>" + struk.getFormattedPelanggan() + "</strong></div>\n"
                + "    </div>\n"
                + "    <table>\n"
                + "      <thead><tr><th>Menu</th><th style='text-align:center;'>Qty</th><th style='text-align:right;'>Harga</th><th style='text-align:right;'>Subtotal</th></tr></thead>\n"
                + "      <tbody>" + rowsHtml + "</tbody>\n"
                + "    </table>\n"
                + "    <div class='total-box'>\n"
                + "      <div class='total-row'><span>TOTAL BAYAR</span><span>Rp " + UiHelper.formatNumber(totalBayar)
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
                : LocalDateTime.now().format(WAKTU_FORMATTER);
    }

    private static HBox createReceiptMetaLine(String label, String value) {
        HBox row = new HBox();
        Label k = new Label(label + ": ");
        k.setStyle("-fx-font-family: 'Consolas', monospace; -fx-font-size: 11px; -fx-text-fill: #475569;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label v = new Label(value != null ? value : "-");
        v.setStyle(
                "-fx-font-family: 'Consolas', monospace; -fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #0f172a;");

        row.getChildren().addAll(k, spacer, v);
        return row;
    }
}