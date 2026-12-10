package main.java.util;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.application.Platform;
import javafx.scene.Group;
import javafx.scene.control.Button;
import javafx.scene.shape.SVGPath;
import main.java.model.Struk;

public final class VoiceAnnouncementService {

    public static final String CLASS_BTN_PANGGIL_IDLE = "btn-panggil";
    public static final String CLASS_BTN_PANGGIL_ACTIVE = "btn-panggil-active";
    public static final String CLASS_BTN_PANGGIL_QUEUED = "btn-panggil-queued";

    private static final String[] ALL_BTN_CLASSES = {
            CLASS_BTN_PANGGIL_IDLE, CLASS_BTN_PANGGIL_ACTIVE, CLASS_BTN_PANGGIL_QUEUED
    };

    private static final Object QUEUE_LOCK = new Object();
    private static final Object WORKER_LOCK = new Object();

    private static final Deque<QueueItem> PENDING_QUEUE = new ArrayDeque<>();
    private static final Map<String, Button> BUTTON_REGISTRY = new HashMap<>();
    private static QueueItem currentItem = null;

    private static final ExecutorService QUEUE_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "RockPizza-VoiceQueue");
        t.setDaemon(true);
        return t;
    });

    private static final ExecutorService PREFETCH_EXECUTOR = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "RockPizza-VoicePrefetch");
        t.setDaemon(true);
        return t;
    });

    private static final ExecutorService WORKER_IO_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "RockPizza-VoiceWorkerIO");
        t.setDaemon(true);
        return t;
    });

    private static final AtomicBoolean WARMED_UP = new AtomicBoolean(false);
    private static final AtomicBoolean SHUTDOWN_HOOK_ADDED = new AtomicBoolean(false);

    private static Process workerProcess;
    private static BufferedWriter workerWriter;
    private static BufferedReader workerReader;

    private static final class QueueItem {
        final String idTransaksi;
        final String kalimat;
        final CompletableFuture<File> audioFuture;

        QueueItem(String idTransaksi, String kalimat, CompletableFuture<File> audioFuture) {
            this.idTransaksi = idTransaksi;
            this.kalimat = kalimat;
            this.audioFuture = audioFuture;
        }
    }

    private VoiceAnnouncementService() {
    }

    public static void warmUp() {
        if (!WARMED_UP.compareAndSet(false, true)) {
            return;
        }
        registerShutdownHook();
        PREFETCH_EXECUTOR.submit(() -> {
            try {
                InetAddress.getByName("translate.google.com");
            } catch (Exception ignored) {
            }
        });
        PREFETCH_EXECUTOR.submit(() -> {
            synchronized (WORKER_LOCK) {
                ensureAudioWorkerReady();
            }
        });
    }

    public static void applyIdleStyle(Button btnPanggil) {
        applyButtonState(btnPanggil, "Panggil", CLASS_BTN_PANGGIL_IDLE, UiHelper.SPEAKER_ICON_PATH);
    }

    public static void bindButton(String idTransaksi, Button btnPanggil) {
        if (btnPanggil == null) {
            return;
        }
        if (idTransaksi == null || idTransaksi.trim().isEmpty()) {
            applyIdleStyle(btnPanggil);
            return;
        }
        String key = idTransaksi.trim();
        synchronized (QUEUE_LOCK) {
            BUTTON_REGISTRY.put(key, btnPanggil);
        }
        refreshButtonStates();
    }

    public static void panggilPesanan(Struk struk, Button btnPanggil) {
        if (struk == null) {
            return;
        }
        registerShutdownHook();

        String idTrx = struk.getIdTransaksi() != null ? struk.getIdTransaksi().trim() : "";
        String tigaDigit = extractLast3Digits(idTrx);
        String namaPelanggan = extractCleanCustomerName(struk);
        String kalimatPanggilan = "Pesanan " + tigaDigit + ", atas nama " + namaPelanggan + ".";

        synchronized (QUEUE_LOCK) {
            if (!idTrx.isEmpty() && btnPanggil != null) {
                BUTTON_REGISTRY.put(idTrx, btnPanggil);
            }
            if (isAlreadyActiveOrQueued(idTrx)) {
                refreshButtonStatesLocked();
                return;
            }

            CompletableFuture<File> audioFuture = CompletableFuture.supplyAsync(
                    () -> downloadOrGetCachedTts(kalimatPanggilan), PREFETCH_EXECUTOR);
            PENDING_QUEUE.addLast(new QueueItem(idTrx, kalimatPanggilan, audioFuture));
            refreshButtonStatesLocked();
        }

        QUEUE_EXECUTOR.submit(VoiceAnnouncementService::processNextInQueue);
    }

    public static void batalkanAntrean(String idTransaksi) {
        if (idTransaksi == null || idTransaksi.trim().isEmpty()) {
            return;
        }
        String key = idTransaksi.trim();
        boolean removed = false;
        synchronized (QUEUE_LOCK) {
            Iterator<QueueItem> it = PENDING_QUEUE.iterator();
            while (it.hasNext()) {
                if (key.equals(it.next().idTransaksi)) {
                    it.remove();
                    removed = true;
                }
            }
            if (removed) {
                refreshButtonStatesLocked();
            }
        }
    }

    public static void clearQueue() {
        synchronized (QUEUE_LOCK) {
            PENDING_QUEUE.clear();
            BUTTON_REGISTRY.clear();
            refreshButtonStatesLocked();
        }
    }

    private static Group createIcon(String svgPath) {
        SVGPath icon = new SVGPath();
        icon.setContent(svgPath);
        icon.setScaleX(0.62);
        icon.setScaleY(0.62);
        icon.getStyleClass().add("panggil-icon");
        return new Group(icon);
    }

    private static void applyButtonState(Button btn, String text, String styleClass, String svgPath) {
        if (btn == null) {
            return;
        }
        btn.setText(text);
        btn.setGraphic(createIcon(svgPath));
        btn.setGraphicTextGap(6.0);
        UiHelper.setSingleStyleClass(btn, styleClass, ALL_BTN_CLASSES);
    }

    private static boolean isAlreadyActiveOrQueued(String idTrx) {
        if (idTrx == null || idTrx.isEmpty()) {
            return false;
        }
        if (currentItem != null && idTrx.equals(currentItem.idTransaksi)) {
            return true;
        }
        for (QueueItem item : PENDING_QUEUE) {
            if (idTrx.equals(item.idTransaksi)) {
                return true;
            }
        }
        return false;
    }

    private static void processNextInQueue() {
        QueueItem next;
        synchronized (QUEUE_LOCK) {
            if (currentItem != null || PENDING_QUEUE.isEmpty()) {
                return;
            }
            next = PENDING_QUEUE.pollFirst();
            currentItem = next;
            refreshButtonStatesLocked();
        }

        try {
            File mp3File = null;
            try {
                mp3File = next.audioFuture.get(16, TimeUnit.SECONDS);
            } catch (Exception ignored) {
            }

            boolean playedIndonesianAudio = mp3File != null && mp3File.exists() && playMp3WithRetry(mp3File);
            if (!playedIndonesianAudio) {
                playWindowsFallbackTts(next.kalimat);
            }

            boolean hasMore;
            synchronized (QUEUE_LOCK) {
                hasMore = !PENDING_QUEUE.isEmpty();
            }
            if (hasMore) {
                try {
                    Thread.sleep(350);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            }
        } finally {
            boolean scheduleNext;
            synchronized (QUEUE_LOCK) {
                currentItem = null;
                refreshButtonStatesLocked();
                scheduleNext = !PENDING_QUEUE.isEmpty();
            }
            if (scheduleNext) {
                QUEUE_EXECUTOR.submit(VoiceAnnouncementService::processNextInQueue);
            }
        }
    }

    private static void refreshButtonStates() {
        synchronized (QUEUE_LOCK) {
            refreshButtonStatesLocked();
        }
    }

    private static void refreshButtonStatesLocked() {
        String activeId = currentItem != null ? currentItem.idTransaksi : null;
        Map<String, Integer> queuePositions = new HashMap<>();
        int pos = 1;
        for (QueueItem item : PENDING_QUEUE) {
            if (item.idTransaksi != null && !item.idTransaksi.isEmpty()) {
                queuePositions.put(item.idTransaksi, pos++);
            }
        }
        Map<String, Button> snapshot = new HashMap<>(BUTTON_REGISTRY);

        Runnable uiTask = () -> {
            for (Map.Entry<String, Button> entry : snapshot.entrySet()) {
                String id = entry.getKey();
                Button btn = entry.getValue();
                if (btn == null) {
                    continue;
                }
                if (id.equals(activeId)) {
                    applyButtonState(btn, "Memanggil", CLASS_BTN_PANGGIL_ACTIVE, UiHelper.SPEAKER_ICON_PATH);
                } else if (queuePositions.containsKey(id)) {
                    applyButtonState(btn, "Antrean #" + queuePositions.get(id), CLASS_BTN_PANGGIL_QUEUED,
                            UiHelper.QUEUE_ICON_PATH);
                } else {
                    applyButtonState(btn, "Panggil", CLASS_BTN_PANGGIL_IDLE, UiHelper.SPEAKER_ICON_PATH);
                }
            }
        };

        if (Platform.isFxApplicationThread()) {
            uiTask.run();
        } else {
            Platform.runLater(uiTask);
        }
    }

    private static String extractLast3Digits(String idTransaksi) {
        if (idTransaksi == null) {
            return "000";
        }
        String digitsOnly = idTransaksi.replaceAll("\\D+", "");
        if (digitsOnly.length() >= 3) {
            return digitsOnly.substring(digitsOnly.length() - 3);
        }
        return digitsOnly.isEmpty() ? idTransaksi : digitsOnly;
    }

    private static String extractCleanCustomerName(Struk s) {
        if (s != null && s.getPelanggan() != null && s.getPelanggan().getNama() != null) {
            String raw = s.getPelanggan().getNama().trim();
            if (!raw.isEmpty()) {
                return raw;
            }
        }
        String formatted = s != null ? s.getFormattedPelanggan() : "Pelanggan Umum";
        int idx = formatted.indexOf(" (Meja");
        if (idx > 0) {
            return formatted.substring(0, idx).trim();
        }
        idx = formatted.indexOf(" (Takeaway)");
        if (idx > 0) {
            return formatted.substring(0, idx).trim();
        }
        return formatted.trim();
    }

    private static File downloadOrGetCachedTts(String text) {
        try {
            File cacheDir = new File(System.getProperty("java.io.tmpdir"), "rockpizza_tts_cache");
            if (!cacheDir.exists()) {
                cacheDir.mkdirs();
            }

            File cacheFile = new File(cacheDir, "tts_" + sha256Short(text) + ".mp3");
            if (cacheFile.exists() && cacheFile.length() > 512) {
                return cacheFile;
            }

            String encoded = URLEncoder.encode(text, StandardCharsets.UTF_8.name());
            String[] endpoints = {
                    "https://translate.google.com/translate_tts?ie=UTF-8&tl=id&client=tw-ob&q=" + encoded,
                    "https://translate.googleapis.com/translate_tts?ie=UTF-8&tl=id&client=gtx&q=" + encoded,
                    "https://translate.google.com/translate_tts?ie=UTF-8&tl=id&client=tw-ob&q=" + encoded
            };

            for (int i = 0; i < endpoints.length; i++) {
                byte[] audioBytes = fetchAudioBytes(endpoints[i]);
                if (audioBytes != null && audioBytes.length > 512 && audioBytes[0] != '<') {
                    File tmp = File.createTempFile("tts_dl_", ".mp3", cacheDir);
                    Files.write(tmp.toPath(), audioBytes);
                    try {
                        Files.move(tmp.toPath(), cacheFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                        return cacheFile;
                    } catch (Exception moveEx) {
                        return tmp;
                    }
                }
                if (i < endpoints.length - 1) {
                    try {
                        Thread.sleep(250);
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static byte[] fetchAudioBytes(String urlStr) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) URI.create(urlStr).toURL().openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36");
            conn.setRequestProperty("Accept", "audio/mpeg, audio/*;q=0.9, */*;q=0.8");
            conn.setRequestProperty("Referer", "https://translate.google.com/");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(8000);

            if (conn.getResponseCode() != 200) {
                return null;
            }

            try (InputStream in = conn.getInputStream();
                    ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                }
                return out.toByteArray();
            }
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static String sha256Short(String text) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] digest = md.digest(text.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder(16);
        for (int i = 0; i < 8; i++) {
            sb.append(String.format("%02x", digest[i]));
        }
        return sb.toString();
    }

    private static boolean playMp3WithRetry(File mp3File) {
        String path = mp3File.getAbsolutePath();
        if (sendWorkerCommand("PLAY", path)) {
            return true;
        }
        synchronized (WORKER_LOCK) {
            resetAudioWorker();
        }
        return sendWorkerCommand("PLAY", path);
    }

    private static void playWindowsFallbackTts(String text) {
        if (sendWorkerCommand("SPEAK", text)) {
            return;
        }
        synchronized (WORKER_LOCK) {
            resetAudioWorker();
        }
        sendWorkerCommand("SPEAK", text);
    }

    private static boolean sendWorkerCommand(String command, String payload) {
        synchronized (WORKER_LOCK) {
            if (!ensureAudioWorkerReady()) {
                return false;
            }
            try {
                String encodedPayload = Base64.getEncoder()
                        .encodeToString(payload.getBytes(StandardCharsets.UTF_8));
                workerWriter.write(command + "|" + encodedPayload);
                workerWriter.newLine();
                workerWriter.flush();

                BufferedReader readerRef = workerReader;
                CompletableFuture<String> responseFuture = CompletableFuture.supplyAsync(() -> {
                    try {
                        return readerRef.readLine();
                    } catch (Exception e) {
                        return null;
                    }
                }, WORKER_IO_EXECUTOR);

                String response = responseFuture.get(22, TimeUnit.SECONDS);
                if ("OK".equals(response)) {
                    return true;
                }
                if (response == null) {
                    resetAudioWorker();
                }
                return false;
            } catch (Exception e) {
                resetAudioWorker();
                return false;
            }
        }
    }

    private static boolean ensureAudioWorkerReady() {
        if (workerProcess != null && workerProcess.isAlive() && workerWriter != null && workerReader != null) {
            return true;
        }
        resetAudioWorker();
        try {
            File scriptFile = new File(System.getProperty("java.io.tmpdir"), "rockpizza_voice_worker.ps1");
            Files.write(scriptFile.toPath(), buildPersistentAudioWorkerScript().getBytes(StandardCharsets.UTF_8));

            ProcessBuilder pb = new ProcessBuilder(
                    "powershell", "-NoProfile", "-STA", "-ExecutionPolicy", "Bypass",
                    "-WindowStyle", "Hidden", "-File", scriptFile.getAbsolutePath());
            pb.redirectError(ProcessBuilder.Redirect.DISCARD);
            Process proc = pb.start();

            BufferedWriter writer = new BufferedWriter(
                    new OutputStreamWriter(proc.getOutputStream(), StandardCharsets.UTF_8));
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8));

            CompletableFuture<String> readyFuture = CompletableFuture.supplyAsync(() -> {
                try {
                    return reader.readLine();
                } catch (Exception e) {
                    return null;
                }
            }, WORKER_IO_EXECUTOR);

            String readySignal = readyFuture.get(12, TimeUnit.SECONDS);
            if ("READY".equals(readySignal)) {
                workerProcess = proc;
                workerWriter = writer;
                workerReader = reader;
                return true;
            }
            proc.destroyForcibly();
        } catch (Exception ignored) {
        }
        return false;
    }

    private static void resetAudioWorker() {
        if (workerWriter != null) {
            try {
                workerWriter.close();
            } catch (Exception ignored) {
            }
            workerWriter = null;
        }
        if (workerReader != null) {
            try {
                workerReader.close();
            } catch (Exception ignored) {
            }
            workerReader = null;
        }
        if (workerProcess != null) {
            if (workerProcess.isAlive()) {
                workerProcess.destroyForcibly();
            }
            workerProcess = null;
        }
    }

    private static void registerShutdownHook() {
        if (SHUTDOWN_HOOK_ADDED.compareAndSet(false, true)) {
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                synchronized (WORKER_LOCK) {
                    resetAudioWorker();
                }
            }));
        }
    }

    private static String buildPersistentAudioWorkerScript() {
        return "$ProgressPreference = 'SilentlyContinue'\n"
                + "Add-Type -AssemblyName PresentationCore\n"
                + "Add-Type -AssemblyName WindowsBase\n"
                + "Add-Type -AssemblyName System.Speech\n"
                + "$script:synth = New-Object System.Speech.Synthesis.SpeechSynthesizer\n"
                + "$script:synth.Volume = 100\n"
                + "$script:synth.Rate = -1\n"
                + "foreach ($v in $script:synth.GetInstalledVoices()) {\n"
                + "    if ($v.Enabled -and $v.VoiceInfo.Culture.Name -like 'id*') {\n"
                + "        $script:synth.SelectVoice($v.VoiceInfo.Name)\n"
                + "        break\n"
                + "    }\n"
                + "}\n"
                + "function Invoke-PlayMp3([string]$path) {\n"
                + "    [Console]::Beep(784, 150)\n"
                + "    [Console]::Beep(1046, 220)\n"
                + "    $script:playOk = $false\n"
                + "    $script:playFinished = $false\n"
                + "    $script:activeFrame = New-Object System.Windows.Threading.DispatcherFrame\n"
                + "    $script:activePlayer = New-Object System.Windows.Media.MediaPlayer\n"
                + "    $script:activePlayer.Volume = 1.0\n"
                + "    $script:activePlayer.add_MediaOpened({\n"
                + "        if ($script:activePlayer -ne $null) { $script:activePlayer.Play() }\n"
                + "    })\n"
                + "    $script:activePlayer.add_MediaEnded({\n"
                + "        $script:playOk = $true\n"
                + "        $script:playFinished = $true\n"
                + "        if ($script:activeFrame -ne $null) { $script:activeFrame.Continue = $false }\n"
                + "    })\n"
                + "    $script:activePlayer.add_MediaFailed({\n"
                + "        $script:playOk = $false\n"
                + "        $script:playFinished = $true\n"
                + "        if ($script:activeFrame -ne $null) { $script:activeFrame.Continue = $false }\n"
                + "    })\n"
                + "    $timer = New-Object System.Windows.Threading.DispatcherTimer\n"
                + "    $timer.Interval = [TimeSpan]::FromSeconds(18)\n"
                + "    $timer.add_Tick({\n"
                + "        param($s, $e)\n"
                + "        $s.Stop()\n"
                + "        $script:playFinished = $true\n"
                + "        if ($script:activeFrame -ne $null) { $script:activeFrame.Continue = $false }\n"
                + "    })\n"
                + "    try {\n"
                + "        $timer.Start()\n"
                + "        $script:activePlayer.Open([uri]::new($path))\n"
                + "        if (-not $script:playFinished) {\n"
                + "            [System.Windows.Threading.Dispatcher]::PushFrame($script:activeFrame)\n"
                + "        }\n"
                + "    } finally {\n"
                + "        $timer.Stop()\n"
                + "        if ($script:activePlayer -ne $null) {\n"
                + "            $script:activePlayer.Stop()\n"
                + "            $script:activePlayer.Close()\n"
                + "            $script:activePlayer = $null\n"
                + "        }\n"
                + "        $script:activeFrame = $null\n"
                + "    }\n"
                + "}\n"
                + "[Console]::Out.WriteLine('READY')\n"
                + "[Console]::Out.Flush()\n"
                + "while ($null -ne ($line = [Console]::In.ReadLine())) {\n"
                + "    if ([string]::IsNullOrWhiteSpace($line)) { continue }\n"
                + "    $idx = $line.IndexOf('|')\n"
                + "    if ($idx -le 0) { continue }\n"
                + "    $cmd = $line.Substring(0, $idx)\n"
                + "    $payload = [System.Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($line.Substring($idx + 1)))\n"
                + "    if ($cmd -eq 'PLAY') {\n"
                + "        try {\n"
                + "            Invoke-PlayMp3 $payload | Out-Null\n"
                + "            [Console]::Out.WriteLine($(if ($script:playOk) { 'OK' } else { 'ERR' }))\n"
                + "        } catch {\n"
                + "            [Console]::Out.WriteLine('ERR')\n"
                + "        }\n"
                + "        [Console]::Out.Flush()\n"
                + "    } elseif ($cmd -eq 'SPEAK') {\n"
                + "        try {\n"
                + "            [Console]::Beep(784, 150)\n"
                + "            [Console]::Beep(1046, 220)\n"
                + "            $script:synth.Speak($payload)\n"
                + "            [Console]::Out.WriteLine('OK')\n"
                + "        } catch {\n"
                + "            [Console]::Out.WriteLine('ERR')\n"
                + "        }\n"
                + "        [Console]::Out.Flush()\n"
                + "    }\n"
                + "}\n";
    }
}