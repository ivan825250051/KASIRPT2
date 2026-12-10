package main.java.util;

import java.util.function.BooleanSupplier;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;

public final class InputFilterUtil {
    private InputFilterUtil() {
    }

    public static void applyNumericOnlyFilter(TextField field, int maxDigits) {
        if (field == null) {
            return;
        }
        field.setTextFormatter(new TextFormatter<>(change -> {
            String newText = change.getControlNewText();
            return newText.matches("\\d{0," + maxDigits + "}") ? change : null;
        }));
    }

    public static void applyMemberIdPrefixFilter(TextField field, BooleanSupplier activeCondition) {
        if (field == null) {
            return;
        }
        field.setTextFormatter(new TextFormatter<>(change -> {
            if (!activeCondition.getAsBoolean()) {
                return change;
            }
            String newText = change.getControlNewText();
            if (!newText.matches("MBR-\\d{0,4}")) {
                return null;
            }
            if (change.getCaretPosition() < FormatUtil.MEMBER_PREFIX.length()) {
                change.setCaretPosition(FormatUtil.MEMBER_PREFIX.length());
            }
            if (change.getAnchor() < FormatUtil.MEMBER_PREFIX.length()) {
                change.setAnchor(FormatUtil.MEMBER_PREFIX.length());
            }
            return change;
        }));
    }

    public static void adjustNumberField(TextField field, int delta, int minValue) {
        int current = minValue;
        String text = field.getText() != null ? field.getText().trim() : "";
        if (!text.isEmpty()) {
            try {
                current = Integer.parseInt(text);
            } catch (NumberFormatException ignored) {
            }
        }
        int next = Math.max(minValue, current + delta);
        field.setText(String.valueOf(next));
    }
}