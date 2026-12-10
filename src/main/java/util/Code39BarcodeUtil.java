package main.java.util;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

public final class Code39BarcodeUtil {
    private static final Map<Character, String> CODE39_MAP = new HashMap<>();
    private static final Map<String, Character> CODE39_REVERSE_MAP = new HashMap<>();

    static {
        CODE39_MAP.put('0', "nnnwwnwnn");
        CODE39_MAP.put('1', "wnnwnnnnw");
        CODE39_MAP.put('2', "nnwwnnnnw");
        CODE39_MAP.put('3', "wnwwnnnnn");
        CODE39_MAP.put('4', "nnnwwnnnw");
        CODE39_MAP.put('5', "wnnwwnnnn");
        CODE39_MAP.put('6', "nnwwwnnnn");
        CODE39_MAP.put('7', "nnnwnnwnw");
        CODE39_MAP.put('8', "wnnwnnwnn");
        CODE39_MAP.put('9', "nnwwnnwnn");
        CODE39_MAP.put('A', "wnnnnwnnw");
        CODE39_MAP.put('B', "nnwnnwnnw");
        CODE39_MAP.put('C', "wnwnnwnnn");
        CODE39_MAP.put('D', "nnnnwwnnw");
        CODE39_MAP.put('E', "wnnnwwnnn");
        CODE39_MAP.put('F', "nnwnwwnnn");
        CODE39_MAP.put('G', "nnnnnwwnw");
        CODE39_MAP.put('H', "wnnnnwwnn");
        CODE39_MAP.put('I', "nnwnnwwnn");
        CODE39_MAP.put('J', "nnnnwwwnn");
        CODE39_MAP.put('K', "wnnnnnnww");
        CODE39_MAP.put('L', "nnwnnnnww");
        CODE39_MAP.put('M', "wnwnnnnwn");
        CODE39_MAP.put('N', "nnnnwnnww");
        CODE39_MAP.put('O', "wnnnwnnwn");
        CODE39_MAP.put('P', "nnwnwnnwn");
        CODE39_MAP.put('Q', "nnnnnnwww");
        CODE39_MAP.put('R', "wnnnnnwwn");
        CODE39_MAP.put('S', "nnwnnnwwn");
        CODE39_MAP.put('T', "nnnnwnwwn");
        CODE39_MAP.put('U', "wwnnnnnnw");
        CODE39_MAP.put('V', "nwwnnnnnw");
        CODE39_MAP.put('W', "wwwnnnnnn");
        CODE39_MAP.put('X', "nwnnwnnnw");
        CODE39_MAP.put('Y', "wwnnwnnnn");
        CODE39_MAP.put('Z', "nwwnwnnnn");
        CODE39_MAP.put('-', "nwnnnnwnw");
        CODE39_MAP.put('*', "nwnnwnwnn");

        for (Map.Entry<Character, String> entry : CODE39_MAP.entrySet()) {
            CODE39_REVERSE_MAP.put(entry.getValue(), entry.getKey());
        }
    }

    private Code39BarcodeUtil() {
    }

    public static Canvas createBarcodeCanvas(String rawCode, String menuName) {
        String cleanCode = rawCode.toUpperCase().replaceAll("[^0-9A-Z\\-]", "");
        String fullCode = "*" + cleanCode + "*";

        int narrowWidth = 2;
        int wideWidth = 5;
        int quietZone = 24;
        int totalBarsWidth = 0;

        for (int i = 0; i < fullCode.length(); i++) {
            String pattern = CODE39_MAP.getOrDefault(fullCode.charAt(i), CODE39_MAP.get('-'));
            for (int j = 0; j < pattern.length(); j++) {
                totalBarsWidth += (pattern.charAt(j) == 'w') ? wideWidth : narrowWidth;
            }
            if (i < fullCode.length() - 1) {
                totalBarsWidth += narrowWidth;
            }
        }

        double canvasWidth = Math.max(360, totalBarsWidth + (quietZone * 2));
        double canvasHeight = 165;

        Canvas canvas = new Canvas(canvasWidth, canvasHeight);
        GraphicsContext gc = canvas.getGraphicsContext2D();

        gc.setFill(Color.WHITE);
        gc.fillRect(0, 0, canvasWidth, canvasHeight);

        gc.setFill(Color.web("#0f172a"));
        gc.setFont(Font.font("Segoe UI", FontWeight.BOLD, 13));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.fillText("VOUCHER MENU: " + menuName.toUpperCase(), canvasWidth / 2.0, 24);

        double startX = (canvasWidth - totalBarsWidth) / 2.0;
        double barTop = 36;
        double barHeight = 92;
        double currentX = startX;

        for (int i = 0; i < fullCode.length(); i++) {
            String pattern = CODE39_MAP.getOrDefault(fullCode.charAt(i), CODE39_MAP.get('-'));
            for (int j = 0; j < pattern.length(); j++) {
                boolean isBar = (j % 2 == 0);
                int w = (pattern.charAt(j) == 'w') ? wideWidth : narrowWidth;
                if (isBar) {
                    gc.setFill(Color.BLACK);
                    gc.fillRect(currentX, barTop, w, barHeight);
                }
                currentX += w;
            }
            currentX += narrowWidth;
        }

        gc.setFill(Color.web("#1e293b"));
        gc.setFont(Font.font("Consolas", FontWeight.BOLD, 15));
        gc.fillText(cleanCode, canvasWidth / 2.0, barTop + barHeight + 22);

        return canvas;
    }

    public static void saveCanvasToPng(Canvas canvas, File file) throws Exception {
        int width = (int) Math.ceil(canvas.getWidth());
        int height = (int) Math.ceil(canvas.getHeight());

        WritableImage writableImage = new WritableImage(width, height);
        canvas.snapshot(null, writableImage);
        PixelReader pixelReader = writableImage.getPixelReader();

        BufferedImage bufferedImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                bufferedImage.setRGB(x, y, pixelReader.getArgb(x, y));
            }
        }
        ImageIO.write(bufferedImage, "png", file);
    }

    public static String decodeVoucherCodeFromImage(BufferedImage img) {
        if (img == null) {
            return null;
        }
        int height = img.getHeight();
        double[] ratios = { 0.50, 0.45, 0.55, 0.40, 0.60, 0.35, 0.65, 0.30, 0.70 };
        for (double r : ratios) {
            int y = (int) (height * r);
            if (y < 0 || y >= height) {
                continue;
            }
            String res = decodeScanline(img, y);
            if (res != null && res.startsWith("VCR-")) {
                return res;
            }
        }
        return null;
    }

    public static String extractVoucherCodeFromFileName(String fileName) {
        if (fileName == null) {
            return null;
        }
        String upper = fileName.toUpperCase();
        if (upper.startsWith("BARCODE-VCR-") && upper.endsWith(".PNG")) {
            return upper.substring("BARCODE-".length(), upper.length() - 4);
        }
        return null;
    }

    private static String decodeScanline(BufferedImage img, int y) {
        int width = img.getWidth();
        if (width <= 0) {
            return null;
        }

        int[] lums = new int[width];
        for (int x = 0; x < width; x++) {
            int rgb = img.getRGB(x, y);
            int r = (rgb >> 16) & 0xFF;
            int g = (rgb >> 8) & 0xFF;
            int b = rgb & 0xFF;
            lums[x] = (r * 299 + g * 587 + b * 114) / 1000;
        }

        // Sliding window min/max menggunakan monotonic deque -> kompleksitas O(W)
        boolean[] isBlack = new boolean[width];
        int windowRadius = Math.max(24, width / 12);
        int[] minDeque = new int[width];
        int[] maxDeque = new int[width];
        int minHead = 0, minTail = 0;
        int maxHead = 0, maxTail = 0;

        int initialRight = Math.min(width - 1, windowRadius);
        for (int k = 0; k <= initialRight; k++) {
            int v = lums[k];
            while (minTail > minHead && lums[minDeque[minTail - 1]] >= v) {
                minTail--;
            }
            minDeque[minTail++] = k;

            while (maxTail > maxHead && lums[maxDeque[maxTail - 1]] <= v) {
                maxTail--;
            }
            maxDeque[maxTail++] = k;
        }

        for (int x = 0; x < width; x++) {
            if (x > 0) {
                int right = x + windowRadius;
                if (right < width) {
                    int v = lums[right];
                    while (minTail > minHead && lums[minDeque[minTail - 1]] >= v) {
                        minTail--;
                    }
                    minDeque[minTail++] = right;

                    while (maxTail > maxHead && lums[maxDeque[maxTail - 1]] <= v) {
                        maxTail--;
                    }
                    maxDeque[maxTail++] = right;
                }

                int leftBound = x - windowRadius;
                while (minHead < minTail && minDeque[minHead] < leftBound) {
                    minHead++;
                }
                while (maxHead < maxTail && maxDeque[maxHead] < leftBound) {
                    maxHead++;
                }
            }

            int minL = lums[minDeque[minHead]];
            int maxL = lums[maxDeque[maxHead]];
            int threshold = (maxL - minL > 35) ? (minL + maxL) / 2 : 128;
            isBlack[x] = lums[x] < threshold;
        }

        int[] runs = new int[width];
        boolean[] runColors = new boolean[width];
        int runCount = 0;
        int x = 0;

        while (x < width) {
            boolean color = isBlack[x];
            int count = 0;
            while (x < width && isBlack[x] == color) {
                count++;
                x++;
            }
            runs[runCount] = count;
            runColors[runCount] = color;
            runCount++;
        }

        if (runCount < 29) {
            return null;
        }

        for (int startIdx = 0; startIdx + 29 < runCount; startIdx++) {
            if (!runColors[startIdx]) {
                continue;
            }
            Character firstChar = decodeSingleSymbol(runs, runCount, startIdx);
            if (firstChar == null || firstChar != '*') {
                continue;
            }

            StringBuilder decoded = new StringBuilder();
            int cursor = startIdx + 10;
            while (cursor + 8 < runCount) {
                Character ch = decodeSingleSymbol(runs, runCount, cursor);
                if (ch == null) {
                    break;
                }
                if (ch == '*') {
                    String candidate = decoded.toString();
                    if (candidate.startsWith("VCR-") && candidate.length() >= 8) {
                        return candidate;
                    }
                    break;
                }
                decoded.append(ch);
                cursor += 10;
            }
        }
        return null;
    }

    private static Character decodeSingleSymbol(int[] runs, int runCount, int index) {
        if (index + 8 >= runCount) {
            return null;
        }

        int minW = Integer.MAX_VALUE;
        int maxW = Integer.MIN_VALUE;
        for (int j = 0; j < 9; j++) {
            int w = runs[index + j];
            if (w < minW) {
                minW = w;
            }
            if (w > maxW) {
                maxW = w;
            }
        }

        if (minW <= 0 || maxW > minW * 8) {
            return null;
        }

        double mid = (minW + maxW) / 2.0;
        char[] pattern = new char[9];
        int wideCount = 0;

        for (int j = 0; j < 9; j++) {
            if (runs[index + j] > mid) {
                pattern[j] = 'w';
                wideCount++;
            } else {
                pattern[j] = 'n';
            }
        }

        return wideCount == 3 ? CODE39_REVERSE_MAP.get(new String(pattern)) : null;
    }
}