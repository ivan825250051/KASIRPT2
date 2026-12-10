package main.java.util;

import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.Locale;

public final class FormatUtil {
    public static final String MEMBER_PREFIX = "MBR-";
    public static final DateTimeFormatter WAKTU_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final ThreadLocal<NumberFormat> ID_NUMBER_FORMAT = ThreadLocal.withInitial(
            () -> NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID")));

    private FormatUtil() {
    }

    public static String formatNumber(long value) {
        return ID_NUMBER_FORMAT.get().format(value);
    }

    public static String formatRupiah(double value) {
        return "Rp " + formatNumber(Math.round(value));
    }

    public static String formatNumericString(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return "";
        }
        try {
            long val = Long.parseLong(raw.trim().replaceAll("[^0-9]", ""));
            return formatNumber(val);
        } catch (Exception e) {
            return raw;
        }
    }

    public static String nextMemberId(Collection<String> existingIds) {
        int maxNum = 0;
        if (existingIds != null) {
            for (String rawId : existingIds) {
                if (rawId == null) {
                    continue;
                }
                String upper = rawId.trim().toUpperCase();
                if (upper.startsWith(MEMBER_PREFIX)) {
                    try {
                        int n = Integer.parseInt(upper.substring(MEMBER_PREFIX.length()).replaceAll("[^0-9]", ""));
                        if (n > maxNum) {
                            maxNum = n;
                        }
                    } catch (Exception ignored) {
                    }
                }
            }
        }
        return String.format("%s%04d", MEMBER_PREFIX, maxNum + 1);
    }

    public static String escapeHtml(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    public static String safeTrim(String text) {
        return text != null ? text.trim() : "";
    }

    public static String safeLower(String text) {
        return safeTrim(text).toLowerCase();
    }
}