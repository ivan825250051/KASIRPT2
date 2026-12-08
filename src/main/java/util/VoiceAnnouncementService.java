package main.java.util;

import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.application.Platform;
import javafx.scene.control.Button;
import main.java.model.Struk;

public final class VoiceAnnouncementService {
    public static final String STYLE_BTN_PANGGIL_IDLE = "-fx-background-color: #fef3c7; -fx-text-fill: #b45309; -fx-border-color: #fcd34d; "
            + "-fx-border-radius: 6px; -fx-background-radius: 6px; -fx-font-weight: bold; -fx-padding: 6 8 6 8; -fx-cursor: hand;";

    public static final String STYLE_BTN_PANGGIL_ACTIVE = "-fx-background-color: #ea580c; -fx-text-fill: #ffffff; -fx-border-color: #c2410c; "
            + "-fx-border-radius: 6px; -fx-background-radius: 6px; -fx-font-weight: bold; -fx-padding: 6 8 6 8; -fx-cursor: wait;";

    private static final AtomicBoolean isSpeaking = new AtomicBoolean(false);

    private VoiceAnnouncementService() {
    }

    public static void panggilPesanan(Struk struk, Button btnPanggil) {
        if (isSpeaking.get()) {
            return;
        }

        String tigaDigit = extractLast3Digits(struk.getIdTransaksi());
        String namaPelanggan = extractCleanCustomerName(struk);
        String kalimatPanggilan = "Pesanan " + tigaDigit + ", atas nama " + namaPelanggan + ".";

        isSpeaking.set(true);
        btnPanggil.setText("🔊 Memanggil");
        btnPanggil.setStyle(STYLE_BTN_PANGGIL_ACTIVE);

        Thread voiceThread = new Thread(() -> {
            try {
                boolean playedIndonesianAudio = playIndonesianGoogleTts(kalimatPanggilan);
                if (!playedIndonesianAudio) {
                    playWindowsFallbackTts(kalimatPanggilan);
                }
            } finally {
                isSpeaking.set(false);
                Platform.runLater(() -> {
                    btnPanggil.setText("🔊 Panggil");
                    btnPanggil.setStyle(STYLE_BTN_PANGGIL_IDLE);
                });
            }
        });
        voiceThread.setDaemon(true);
        voiceThread.start();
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

    private static boolean playIndonesianGoogleTts(String text) {
        try {
            String encoded = URLEncoder.encode(text, StandardCharsets.UTF_8.name());
            String ttsUrl = "https://translate.google.com/translate_tts?ie=UTF-8&tl=id&client=tw-ob&q=" + encoded;

            HttpURLConnection conn = (HttpURLConnection) URI.create(ttsUrl).toURL().openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)");
            conn.setConnectTimeout(4000);
            conn.setReadTimeout(6000);

            if (conn.getResponseCode() != 200) {
                return false;
            }

            File tempMp3 = new File(System.getProperty("java.io.tmpdir"), "rockpizza_call.mp3");
            try (InputStream in = conn.getInputStream()) {
                Files.copy(in, tempMp3.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }

            long durationByFileSize = (tempMp3.length() * 1000L) / 3200L + 1200L;
            long durationByTextLen = 3200L + (text.length() * 120L);
            long fallbackWaitMs = Math.max(5200L, Math.max(durationByFileSize, durationByTextLen));
            String mp3Path = tempMp3.getAbsolutePath().replace("'", "''");

            String psCommand = "[console]::beep(784, 150); [console]::beep(1046, 220); "
                    + "Add-Type -AssemblyName presentationCore; "
                    + "$player = New-Object System.Windows.Media.MediaPlayer; "
                    + "$player.Open([uri]::new('" + mp3Path + "')); "
                    + "$player.Volume = 1.0; "
                    + "$wait = " + fallbackWaitMs + "; "
                    + "for ($i = 0; $i -lt 15; $i++) { "
                    + "    if ($player.NaturalDuration.HasTimeSpan) { "
                    + "        $wait = [int]$player.NaturalDuration.TimeSpan.TotalMilliseconds + 700; "
                    + "        break; "
                    + "    } "
                    + "    Start-Sleep -Milliseconds 100; "
                    + "} "
                    + "$player.Play(); "
                    + "Start-Sleep -Milliseconds $wait; "
                    + "$player.Close();";

            Process proc = new ProcessBuilder("powershell", "-NoProfile", "-Command", psCommand).start();
            return proc.waitFor() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    private static void playWindowsFallbackTts(String text) {
        try {
            String safeText = text.replace("'", "");
            String psCommand = "[console]::beep(784, 150); [console]::beep(1046, 220); "
                    + "Add-Type -AssemblyName System.Speech; "
                    + "$synth = New-Object System.Speech.Synthesis.SpeechSynthesizer; "
                    + "$synth.Volume = 100; "
                    + "$synth.Rate = -1; "
                    + "$synth.Speak('" + safeText + "');";

            Process proc = new ProcessBuilder("powershell", "-NoProfile", "-Command", psCommand).start();
            proc.waitFor();
        } catch (Exception ignored) {
        }
    }
}