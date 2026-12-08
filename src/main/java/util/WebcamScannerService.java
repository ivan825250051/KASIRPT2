package main.java.util;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.Window;

public final class WebcamScannerService {
    private WebcamScannerService() {
    }

    public static void openScannerDialog(Window owner, List<String> stylesheets, Consumer<String> onVoucherDetected) {
        boolean izinkanKamera = requestCameraPermission(owner);

        Stage scanStage = UiHelper.createTransparentModalStage(owner, "Scan Barcode Voucher");
        AtomicBoolean running = new AtomicBoolean(true);
        Process[] cameraProcessHolder = new Process[1];

        Label titleLbl = new Label("SCAN BARCODE VOUCHER");
        titleLbl.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #0f172a;");

        Label statusScanLbl = new Label(izinkanKamera
                ? "Menghubungkan ke kamera laptop..."
                : "Akses kamera ditolak. Klik 'Aktifkan Kamera' atau pilih gambar barcode (.PNG).");
        statusScanLbl.setWrapText(true);
        statusScanLbl.setAlignment(Pos.CENTER);
        statusScanLbl.setStyle(izinkanKamera
                ? "-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #0284c7;"
                : "-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #d97706;");

        ImageView cameraView = new ImageView();
        cameraView.setFitWidth(420.0);
        cameraView.setFitHeight(260.0);
        cameraView.setPreserveRatio(true);

        VBox cameraBox = new VBox(cameraView);
        cameraBox.setAlignment(Pos.CENTER);
        cameraBox.setPrefSize(440.0, 275.0);
        cameraBox.setStyle(
                "-fx-background-color: #0f172a; -fx-border-color: #cbd5e1; -fx-border-radius: 10px; -fx-background-radius: 10px;");

        Button btnPilihFile = new Button("📂 Pilih Gambar Barcode (.PNG)");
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
                        statusScanLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #dc2626;");
                        statusScanLbl.setText("✖ Barcode tidak terbaca dari gambar tersebut. Pastikan gambar jelas.");
                    }
                } catch (Exception ex) {
                    UiHelper.showWarningAlert(scanStage, "Gagal Membaca Gambar", ex.getMessage());
                }
            }
        });

        Button btnAktifkanCam = new Button("📷 Aktifkan Kamera");
        btnAktifkanCam.getStyleClass().add("add-paket-item-btn");
        btnAktifkanCam.setPrefHeight(36.0);
        btnAktifkanCam.setStyle("-fx-font-size: 12px; -fx-padding: 6 12 6 12;");
        btnAktifkanCam.setOnAction(e -> {
            if (!requestCameraPermission(scanStage)) {
                return;
            }
            cleanupCameraResources(cameraProcessHolder[0]);
            running.set(true);
            statusScanLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #0284c7;");
            statusScanLbl.setText("Menghubungkan ke kamera laptop...");

            Thread restartCamThread = new Thread(
                    () -> startLiveWebcamStream(running, cameraProcessHolder, cameraView, statusScanLbl, scanStage, onVoucherDetected));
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
        root.setStyle(
                "-fx-background-color: #ffffff; -fx-border-color: #cbd5e1; -fx-border-width: 1.5px; "
                        + "-fx-background-radius: 16px; -fx-border-radius: 16px; "
                        + "-fx-effect: dropshadow(three-pass-box, rgba(15, 23, 42, 0.22), 24, 0, 0, 8);");

        scanStage.setOnCloseRequest(e -> {
            running.set(false);
            cleanupCameraResources(cameraProcessHolder[0]);
        });

        if (izinkanKamera) {
            Thread camThread = new Thread(
                    () -> startLiveWebcamStream(running, cameraProcessHolder, cameraView, statusScanLbl, scanStage, onVoucherDetected));
            camThread.setDaemon(true);
            camThread.start();
        }

        scanStage.setScene(UiHelper.createTransparentDialogScene(root, scanStage, stylesheets, closeScanner, null));
        scanStage.setResizable(false);
        scanStage.showAndWait();
    }

    private static boolean requestCameraPermission(Window owner) {
        AtomicBoolean diizinkan = new AtomicBoolean(false);
        Stage dialog = UiHelper.createTransparentModalStage(owner, "Izin Akses Kamera");

        SVGPath camSvg = new SVGPath();
        camSvg.setContent(UiHelper.CAMERA_ICON_PATH);
        camSvg.setFill(Color.web("#0284c7"));
        camSvg.setScaleX(1.25);
        camSvg.setScaleY(1.25);

        StackPane iconCircle = new StackPane(camSvg);
        iconCircle.setPrefSize(56.0, 56.0);
        iconCircle.setMaxSize(56.0, 56.0);
        iconCircle.setStyle(
                "-fx-background-color: #e0f2fe; -fx-border-color: #bae6fd; "
                        + "-fx-border-width: 1.5px; -fx-background-radius: 28px; -fx-border-radius: 28px;");

        Label titleLbl = new Label("Izinkan Rock Pizza mengakses kamera perangkat?");
        titleLbl.setWrapText(true);
        titleLbl.setAlignment(Pos.CENTER);
        titleLbl.setStyle(
                "-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #0f172a; -fx-text-alignment: center;");

        Label badgeLbl = new Label(
                "Aplikasi memerlukan izin kamera untuk memindai barcode voucher secara langsung di dalam aplikasi\n\n"
                        + "Jika ditolak, Anda tetap dapat memindai barcode melalui file gambar (.PNG)");
        badgeLbl.setWrapText(true);
        badgeLbl.setAlignment(Pos.CENTER);
        badgeLbl.setMaxWidth(Double.MAX_VALUE);
        badgeLbl.setStyle(
                "-fx-background-color: #f0f9ff; -fx-text-fill: #0369a1; -fx-font-weight: bold; "
                        + "-fx-font-size: 12px; -fx-padding: 12 14 12 14; -fx-background-radius: 10px; "
                        + "-fx-border-color: #bae6fd; -fx-border-radius: 10px; -fx-text-alignment: center;");

        Button btnTolak = new Button("Tolak");
        btnTolak.setPrefHeight(38.0);
        btnTolak.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(btnTolak, Priority.ALWAYS);
        String tolakNormal = "-fx-background-color: #f1f5f9; -fx-text-fill: #334155; -fx-border-color: #cbd5e1; "
                + "-fx-border-radius: 8px; -fx-background-radius: 8px; -fx-font-weight: bold; "
                + "-fx-font-size: 13px; -fx-cursor: hand;";
        String tolakHover = "-fx-background-color: #e2e8f0; -fx-text-fill: #0f172a; -fx-border-color: #94a3b8; "
                + "-fx-border-radius: 8px; -fx-background-radius: 8px; -fx-font-weight: bold; "
                + "-fx-font-size: 13px; -fx-cursor: hand;";
        btnTolak.setStyle(tolakNormal);
        btnTolak.setOnMouseEntered(e -> btnTolak.setStyle(tolakHover));
        btnTolak.setOnMouseExited(e -> btnTolak.setStyle(tolakNormal));
        btnTolak.setOnAction(e -> {
            diizinkan.set(false);
            dialog.close();
        });

        Button btnIzinkan = new Button("📷 Izinkan Kamera");
        btnIzinkan.setPrefHeight(38.0);
        btnIzinkan.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(btnIzinkan, Priority.ALWAYS);
        String izinkanNormal = "-fx-background-color: #0284c7; -fx-text-fill: #ffffff; "
                + "-fx-background-radius: 8px; -fx-font-weight: bold; -fx-font-size: 13px; -fx-cursor: hand;";
        String izinkanHover = "-fx-background-color: #0369a1; -fx-text-fill: #ffffff; "
                + "-fx-background-radius: 8px; -fx-font-weight: bold; -fx-font-size: 13px; -fx-cursor: hand;";
        btnIzinkan.setStyle(izinkanNormal);
        btnIzinkan.setOnMouseEntered(e -> btnIzinkan.setStyle(izinkanHover));
        btnIzinkan.setOnMouseExited(e -> btnIzinkan.setStyle(izinkanNormal));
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
        card.setStyle(
                "-fx-background-color: #ffffff; -fx-border-color: #cbd5e1; -fx-border-width: 1.5px; "
                        + "-fx-background-radius: 16px; -fx-border-radius: 16px; "
                        + "-fx-effect: dropshadow(three-pass-box, rgba(15, 23, 42, 0.22), 24, 0, 0, 8);");

        dialog.setScene(UiHelper.createTransparentDialogScene(card, dialog, null, () -> {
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
        try {
            File scriptFile = new File(System.getProperty("java.io.tmpdir"), "rockpizza_cam.ps1");
            Files.write(scriptFile.toPath(), buildNativeDirectShowPsScript().getBytes(StandardCharsets.UTF_8));

            ProcessBuilder pb = new ProcessBuilder(
                    "powershell", "-NoProfile", "-STA", "-ExecutionPolicy", "Bypass",
                    "-WindowStyle", "Hidden", "-File", scriptFile.getAbsolutePath());
            pb.redirectError(ProcessBuilder.Redirect.DISCARD);
            Process proc = pb.start();
            holder[0] = proc;

            boolean kameraSudahAktif = false;
            AtomicBoolean frameUpdating = new AtomicBoolean(false);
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
                                    statusLbl.setStyle(
                                            "-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #16a34a;");
                                    statusLbl.setText(
                                            "📷 Kamera laptop aktif! Arahkan barcode voucher ke tengah kamera...");
                                });
                            }

                            if (frameUpdating.compareAndSet(false, true)) {
                                Image fxImg = new Image(new ByteArrayInputStream(jpgBytes));
                                Platform.runLater(() -> {
                                    cameraView.setImage(fxImg);
                                    frameUpdating.set(false);
                                });
                            }

                            BufferedImage bImg = ImageIO.read(new ByteArrayInputStream(jpgBytes));
                            String decoded = Code39BarcodeUtil.decodeVoucherCodeFromImage(bImg);
                            if (decoded != null && decoded.startsWith("VCR-")) {
                                running.set(false);
                                cleanupCameraResources(proc);
                                String finalCode = decoded;
                                Platform.runLater(() -> {
                                    scanStage.close();
                                    onVoucherDetected.accept(finalCode);
                                });
                                break;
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
                        ? "✖ Kamera tidak terdeteksi di perangkat ini. Gunakan tombol Pilih Gambar Barcode (.PNG)."
                        : "✖ Gagal mengakses kamera (pastikan izin kamera Windows aktif & tidak dipakai aplikasi lain).";
                Platform.runLater(() -> {
                    statusLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #dc2626;");
                    statusLbl.setText(errMsg);
                });
            }
        } catch (Exception ignored) {
            if (running.get()) {
                Platform.runLater(() -> {
                    statusLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #d97706;");
                    statusLbl.setText("Gunakan tombol Pilih Gambar Barcode (.PNG) untuk memindai file barcode.");
                });
            }
        }
    }

    private static void cleanupCameraResources(Process proc) {
        if (proc != null && proc.isAlive()) {
            proc.destroyForcibly();
        }
    }

    private static String buildNativeDirectShowPsScript() {
        return "$ProgressPreference = 'SilentlyContinue'\n"
                + "$code = @'\n"
                + "using System;\n"
                + "using System.Drawing;\n"
                + "using System.Drawing.Imaging;\n"
                + "using System.IO;\n"
                + "using System.Runtime.InteropServices;\n"
                + "using System.Runtime.InteropServices.ComTypes;\n"
                + "using System.Threading;\n"
                + "\n"
                + "public static class RockPizzaCam {\n"
                + "    [ComImport, Guid(\"29840822-5B84-11D0-BD3B-00A0C911CE86\"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]\n"
                + "    public interface ICreateDevEnum {\n"
                + "        [PreserveSig] int CreateClassEnumerator([In] ref Guid pType, out IEnumMoniker ppEnumMoniker, [In] int dwFlags);\n"
                + "    }\n"
                + "    [ComImport, Guid(\"56A86895-0AD4-11CE-B03A-0020AF0BA770\"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]\n"
                + "    public interface IBaseFilter { }\n"
                + "    [ComImport, Guid(\"56A868A9-0AD4-11CE-B03A-0020AF0BA770\"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]\n"
                + "    public interface IGraphBuilder {\n"
                + "        [PreserveSig] int AddFilter([In] IBaseFilter pFilter, [In, MarshalAs(UnmanagedType.LPWStr)] string pName);\n"
                + "    }\n"
                + "    [ComImport, Guid(\"93E5A4E0-2D50-11D2-ABFA-00A0C9C6E38D\"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]\n"
                + "    public interface ICaptureGraphBuilder2 {\n"
                + "        [PreserveSig] int SetFiltergraph([In] IGraphBuilder pfg);\n"
                + "        [PreserveSig] int GetFiltergraph(out IGraphBuilder ppfg);\n"
                + "        [PreserveSig] int SetOutputFileName([In] ref Guid pType, [In, MarshalAs(UnmanagedType.LPWStr)] string lpstrFile, out IBaseFilter ppbf, out IntPtr ppSink);\n"
                + "        [PreserveSig] int FindInterface([In] IntPtr pCategory, [In] IntPtr pType, [In] IBaseFilter pbf, [In] ref Guid riid, [MarshalAs(UnmanagedType.IUnknown)] out object ppint);\n"
                + "        [PreserveSig] int RenderStream([In] IntPtr pCategory, [In] IntPtr pType, [In, MarshalAs(UnmanagedType.IUnknown)] object pSource, [In] IBaseFilter pfCompressor, [In] IBaseFilter pfRenderer);\n"
                + "    }\n"
                + "    [ComImport, Guid(\"6B652FFF-11FE-4FCE-92AD-0266B5D7C78F\"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]\n"
                + "    public interface ISampleGrabber {\n"
                + "        [PreserveSig] int SetOneShot([In, MarshalAs(UnmanagedType.Bool)] bool OneShot);\n"
                + "        [PreserveSig] int SetMediaType([In, MarshalAs(UnmanagedType.LPStruct)] AMMediaType pmt);\n"
                + "        [PreserveSig] int GetConnectedMediaType([Out, MarshalAs(UnmanagedType.LPStruct)] AMMediaType pmt);\n"
                + "        [PreserveSig] int SetBufferSamples([In, MarshalAs(UnmanagedType.Bool)] bool BufferThem);\n"
                + "        [PreserveSig] int GetCurrentBuffer(ref int pBufferSize, IntPtr pBuffer);\n"
                + "        [PreserveSig] int GetCurrentSample(out IntPtr ppSample);\n"
                + "        [PreserveSig] int SetCallback(IntPtr pCallback, int WhichMethodToCallback);\n"
                + "    }\n"
                + "    [ComImport, Guid(\"56A868B1-0AD4-11CE-B03A-0020AF0BA770\"), InterfaceType(ComInterfaceType.InterfaceIsDual)]\n"
                + "    public interface IMediaControl {\n"
                + "        [PreserveSig] int Run();\n"
                + "        [PreserveSig] int Pause();\n"
                + "        [PreserveSig] int Stop();\n"
                + "    }\n"
                + "    [StructLayout(LayoutKind.Sequential)]\n"
                + "    public class AMMediaType {\n"
                + "        public Guid majorType;\n"
                + "        public Guid subType;\n"
                + "        [MarshalAs(UnmanagedType.Bool)] public bool fixedSizeSamples;\n"
                + "        [MarshalAs(UnmanagedType.Bool)] public bool temporalCompression;\n"
                + "        public int sampleSize;\n"
                + "        public Guid formatType;\n"
                + "        public IntPtr unkPtr;\n"
                + "        public int formatSize;\n"
                + "        public IntPtr formatPtr;\n"
                + "    }\n"
                + "    [StructLayout(LayoutKind.Sequential)] public struct Rect { public int left, top, right, bottom; }\n"
                + "    [StructLayout(LayoutKind.Sequential)]\n"
                + "    public struct BitmapInfoHeader {\n"
                + "        public int size, width, height;\n"
                + "        public short planes, bitCount;\n"
                + "        public int compression, imageSize, xPelsPerMeter, yPelsPerMeter, clrUsed, clrImportant;\n"
                + "    }\n"
                + "    [StructLayout(LayoutKind.Sequential)]\n"
                + "    public struct VideoInfoHeader {\n"
                + "        public Rect srcRect, targetRect;\n"
                + "        public int bitRate, bitErrorRate;\n"
                + "        public long avgTimePerFrame;\n"
                + "        public BitmapInfoHeader bmiHeader;\n"
                + "    }\n"
                + "    public static int Run() {\n"
                + "        IMediaControl mc = null;\n"
                + "        IntPtr bufPtr = IntPtr.Zero;\n"
                + "        try {\n"
                + "            ICreateDevEnum devEnum = (ICreateDevEnum)Activator.CreateInstance(Type.GetTypeFromCLSID(new Guid(\"62BE5D10-60EB-11D0-BD3B-00A0C911CE86\")));\n"
                + "            Guid videoCat = new Guid(\"860BB310-5D01-11D0-BD3B-00A0C911CE86\");\n"
                + "            IEnumMoniker enumMon;\n"
                + "            if (devEnum.CreateClassEnumerator(ref videoCat, out enumMon, 0) != 0 || enumMon == null) return 2;\n"
                + "            IMoniker[] mons = new IMoniker[1];\n"
                + "            if (enumMon.Next(1, mons, IntPtr.Zero) != 0 || mons[0] == null) return 2;\n"
                + "            Guid iidFilter = new Guid(\"56A86895-0AD4-11CE-B03A-0020AF0BA770\");\n"
                + "            object capObj;\n"
                + "            mons[0].BindToObject(null, null, ref iidFilter, out capObj);\n"
                + "            IBaseFilter capFilter = (IBaseFilter)capObj;\n"
                + "            IGraphBuilder graph = (IGraphBuilder)Activator.CreateInstance(Type.GetTypeFromCLSID(new Guid(\"E436EBB3-524F-11CE-9F53-0020AF0BA770\")));\n"
                + "            ICaptureGraphBuilder2 capGraph = (ICaptureGraphBuilder2)Activator.CreateInstance(Type.GetTypeFromCLSID(new Guid(\"BF87B6E1-8C27-11D0-B3F0-00AA003761C5\")));\n"
                + "            capGraph.SetFiltergraph(graph);\n"
                + "            object grabObj = Activator.CreateInstance(Type.GetTypeFromCLSID(new Guid(\"C1F400A0-3F08-11D3-9F0B-006008039E37\")));\n"
                + "            ISampleGrabber grabber = (ISampleGrabber)grabObj;\n"
                + "            IBaseFilter grabFilter = (IBaseFilter)grabObj;\n"
                + "            IBaseFilter nullRenderer = (IBaseFilter)Activator.CreateInstance(Type.GetTypeFromCLSID(new Guid(\"C1F400A4-3F08-11D3-9F0B-006008039E37\")));\n"
                + "            AMMediaType mt = new AMMediaType();\n"
                + "            mt.majorType = new Guid(\"73646976-0000-0010-8000-00AA00389B71\");\n"
                + "            mt.subType = new Guid(\"E436EB7D-524F-11CE-9F53-0020AF0BA770\");\n"
                + "            mt.formatType = Guid.Empty;\n"
                + "            grabber.SetMediaType(mt);\n"
                + "            grabber.SetBufferSamples(true);\n"
                + "            grabber.SetOneShot(false);\n"
                + "            graph.AddFilter(capFilter, \"Cam\");\n"
                + "            graph.AddFilter(grabFilter, \"Grabber\");\n"
                + "            graph.AddFilter(nullRenderer, \"Null\");\n"
                + "            Guid catCap = new Guid(\"FB6C4281-0353-11D1-905F-0000C0CC16BA\");\n"
                + "            Guid catPrev = new Guid(\"FB6C4282-0353-11D1-905F-0000C0CC16BA\");\n"
                + "            Guid medVid = new Guid(\"73646976-0000-0010-8000-00AA00389B71\");\n"
                + "            GCHandle hCap = GCHandle.Alloc(catCap, GCHandleType.Pinned);\n"
                + "            GCHandle hPrev = GCHandle.Alloc(catPrev, GCHandleType.Pinned);\n"
                + "            GCHandle hVid = GCHandle.Alloc(medVid, GCHandleType.Pinned);\n"
                + "            int hr;\n"
                + "            try {\n"
                + "                hr = capGraph.RenderStream(hCap.AddrOfPinnedObject(), hVid.AddrOfPinnedObject(), capFilter, grabFilter, nullRenderer);\n"
                + "                if (hr < 0) hr = capGraph.RenderStream(hPrev.AddrOfPinnedObject(), hVid.AddrOfPinnedObject(), capFilter, grabFilter, nullRenderer);\n"
                + "                if (hr < 0) hr = capGraph.RenderStream(IntPtr.Zero, hVid.AddrOfPinnedObject(), capFilter, grabFilter, nullRenderer);\n"
                + "            } finally {\n"
                + "                hCap.Free(); hPrev.Free(); hVid.Free();\n"
                + "            }\n"
                + "            if (hr < 0) return 3;\n"
                + "            AMMediaType connMt = new AMMediaType();\n"
                + "            grabber.GetConnectedMediaType(connMt);\n"
                + "            if (connMt.formatPtr == IntPtr.Zero) return 3;\n"
                + "            VideoInfoHeader vih = (VideoInfoHeader)Marshal.PtrToStructure(connMt.formatPtr, typeof(VideoInfoHeader));\n"
                + "            Marshal.FreeCoTaskMem(connMt.formatPtr);\n"
                + "            int w = vih.bmiHeader.width;\n"
                + "            int rawH = vih.bmiHeader.height;\n"
                + "            int h = Math.Abs(rawH);\n"
                + "            if (w <= 0 || h <= 0) return 3;\n"
                + "            int stride = ((w * 3) + 3) & ~3;\n"
                + "            mc = (IMediaControl)graph;\n"
                + "            if (mc.Run() < 0) return 3;\n"
                + "            Stream stdout = Console.OpenStandardOutput();\n"
                + "            int allocSize = 0;\n"
                + "            while (true) {\n"
                + "                int size = 0;\n"
                + "                if (grabber.GetCurrentBuffer(ref size, IntPtr.Zero) == 0 && size >= stride * h) {\n"
                + "                    if (size > allocSize) {\n"
                + "                        if (bufPtr != IntPtr.Zero) Marshal.FreeHGlobal(bufPtr);\n"
                + "                        bufPtr = Marshal.AllocHGlobal(size);\n"
                + "                        allocSize = size;\n"
                + "                    }\n"
                + "                    if (grabber.GetCurrentBuffer(ref size, bufPtr) == 0) {\n"
                + "                        using (Bitmap bmp = new Bitmap(w, h, stride, PixelFormat.Format24bppRgb, bufPtr)) {\n"
                + "                            if (rawH > 0) bmp.RotateFlip(RotateFlipType.RotateNoneFlipY);\n"
                + "                            using (MemoryStream ms = new MemoryStream()) {\n"
                + "                                bmp.Save(ms, ImageFormat.Jpeg);\n"
                + "                                byte[] jpg = ms.ToArray();\n"
                + "                                byte[] hdr = new byte[8];\n"
                + "                                hdr[0] = 0x52; hdr[1] = 0x50; hdr[2] = 0x4A; hdr[3] = 0x47;\n"
                + "                                hdr[4] = (byte)((jpg.Length >> 24) & 0xFF);\n"
                + "                                hdr[5] = (byte)((jpg.Length >> 16) & 0xFF);\n"
                + "                                hdr[6] = (byte)((jpg.Length >> 8) & 0xFF);\n"
                + "                                hdr[7] = (byte)(jpg.Length & 0xFF);\n"
                + "                                stdout.Write(hdr, 0, 8);\n"
                + "                                stdout.Write(jpg, 0, jpg.Length);\n"
                + "                                stdout.Flush();\n"
                + "                            }\n"
                + "                        }\n"
                + "                    }\n"
                + "                }\n"
                + "                Thread.Sleep(55);\n"
                + "            }\n"
                + "        } catch (IOException) {\n"
                + "            return 0;\n"
                + "        } catch {\n"
                + "            return 3;\n"
                + "        } finally {\n"
                + "            if (mc != null) { try { mc.Stop(); } catch { } }\n"
                + "            if (bufPtr != IntPtr.Zero) Marshal.FreeHGlobal(bufPtr);\n"
                + "        }\n"
                + "    }\n"
                + "}\n"
                + "'@\n"
                + "Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition $code\n"
                + "exit ([RockPizzaCam]::Run())\n";
    }
}