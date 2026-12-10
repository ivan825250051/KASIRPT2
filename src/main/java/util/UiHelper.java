package main.java.util;

import java.awt.Toolkit;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.stage.Modality;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;
import javafx.stage.WindowEvent;
import javafx.util.Duration;

public final class UiHelper {
    public static final String MEMBER_PREFIX = "MBR-";
    public static final String TRASH_ICON_PATH = "M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z";
    public static final String WARNING_ICON_PATH = "M1 21h22L12 2 1 21zm12-3h-2v-2h2v2zm0-4h-2v-4h2v4z";
    public static final String EYE_OPEN_ICON = "M12 4.5C7 4.5 2.73 7.61 1 12c1.73 4.39 6 7.5 11 7.5s9.27-3.11 11-7.5c-1.73-4.39-6-7.5-11-7.5zM12 17c-2.76 0-5-2.24-5-5s2.24-5 5-5 5 2.24 5 5-2.24 5-5 5zm0-8c-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3-1.34-3-3-3z";
    public static final String EYE_SLASH_ICON = "M12 7c2.76 0 5 2.24 5 5 0 .65-.13 1.26-.36 1.83l2.92 2.92c1.51-1.26 2.7-2.89 3.43-4.75-1.73-4.39-6-7.5-11-7.5-1.4 0-2.74.25-3.98.7l2.16 2.16C10.74 7.13 11.35 7 12 7zM2 4.27l2.28 2.28.46.46C3.08 8.3 1.78 10.02 1 12c1.73 4.39 6 7.5 11 7.5 1.55 0 3.03-.3 4.38-.84l.42.42L19.73 22 21 20.73 3.27 3 2 4.27zM7.53 9.8l1.55 1.55c-.05.21-.08.43-.08.65 0 1.66 1.34 3 3 3 .22 0 .44-.03.65-.08l1.55 1.55c-.67.33-1.41.53-2.2.53-2.76 0-5-2.24-5-5 0-.79.2-1.53.53-2.2zm4.31-.78l3.15 3.15.02-.16c0-1.66-1.34-3-3-3l-.17.01z";
    public static final String CAMERA_ICON_PATH = "M9 2L7.17 4H4c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2h-3.17L15 2H9zm3 15c-2.76 0-5-2.24-5-5s2.24-5 5-5 5 2.24 5 5-2.24 5-5 5zm0-8c-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3-1.34-3-3-3z";
    public static final String QR_ICON_PATH = "M3 11h8V3H3v8zm2-6h4v4H5V5zM3 21h8v-8H3v8zm2-6h4v4H5v-4zM13 3v8h8V3h-8zm6 6h-4V5h4v4zM13 13h2v2h-2v-2zm2 2h2v2h-2v-2zm2-2h2v2h-2v-2zm0 4h2v2h-2v-2zm-4 2h2v2h-2v-2zm6-2h2v4h-4v-2h2v-2z";
    public static final String RECEIPT_ICON_PATH = "M18 17H6v-2h12v2zm0-4H6v-2h12v2zm0-4H6V7h12v2zM3 22l1.5-1.5L6 22l1.5-1.5L9 22l1.5-1.5L12 22l1.5-1.5L15 22l1.5-1.5L18 22l1.5-1.5L21 22V2l-1.5 1.5L18 2l-1.5 1.5L15 2l-1.5 1.5L12 2l-1.5 1.5L9 2 7.5 3.5 6 2 4.5 3.5 3 2v20z";
    public static final String BARCODE_ICON_PATH = "M2 6h2v12H2V6zm3 0h1v12H5V6zm2 0h3v12H7V6zm4 0h1v12h-1V6zm3 0h2v12h-2V6zm3 0h1v12h-1V6zm2 0h3v12h-3V6z";
    public static final String SPEAKER_ICON_PATH = "M3 9v6h4l5 5V4L7 9H3zm13.5 3c0-1.77-1.02-3.29-2.5-4.03v8.05c1.48-.73 2.5-2.25 2.5-4.02zM14 3.23v2.06c2.89.86 5 3.54 5 6.71s-2.11 5.85-5 6.71v2.06c4.01-.91 7-4.49 7-8.77s-2.99-7.86-7-8.77z";
    public static final String QUEUE_ICON_PATH = "M11.99 2C6.47 2 2 6.48 2 12s4.47 10 9.99 10C17.52 22 22 17.52 22 12S17.52 2 11.99 2zM12 20c-4.42 0-8-3.58-8-8s3.58-8 8-8 8 3.58 8 8-3.58 8-8 8zm.5-13H11v6l5.25 3.15.75-1.23-4.5-2.67V7z";
    public static final String PRINTER_ICON_PATH = "M19 8H5c-1.66 0-3 1.34-3 3v6h4v4h12v-4h4v-6c0-1.66-1.34-3-3-3zm-3 11H8v-5h8v5zm3-7c-.55 0-1-.45-1-1s.45-1 1-1 1 .45 1 1-.45 1-1 1zm-1-9H6v4h12V3z";
    public static final String GLOBE_ICON_PATH = "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-1 17.93c-3.95-.49-7-3.85-7-7.93 0-.62.08-1.21.21-1.79L9 15v1c0 1.1.9 2 2 2v1.93zm6.9-2.54c-.26-.81-1-1.39-1.9-1.39h-1v-3c0-.55-.45-1-1-1H8v-2h2c.55 0 1-.45 1-1V7h2c1.1 0 2-.9 2-2v-.41c2.93 1.19 5 4.06 5 7.41 0 2.08-.8 3.97-2.1 5.39z";
    public static final String FOLDER_ICON_PATH = "M10 4H4c-1.1 0-1.99.9-1.99 2L2 18c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2h-8l-2-2z";
    public static final String SUN_ICON_PATH = "M12 7c-2.76 0-5 2.24-5 5s2.24 5 5 5 5-2.24 5-5-2.24-5-5-5zM2 13h2c.55 0 1-.45 1-1s-.45-1-1-1H2c-.55 0-1 .45-1 1s.45 1 1 1zm18 0h2c.55 0 1-.45 1-1s-.45-1-1-1h-2c-.55 0-1 .45-1 1s.45 1 1 1zM11 2v2c0 .55.45 1 1 1s1-.45 1-1V2c0-.55-.45-1-1-1s-1 .45-1 1zm0 18v2c0 .55.45 1 1 1s1-.45 1-1v-2c0-.55-.45-1-1-1s-1 .45-1 1zM5.99 4.58c-.39-.39-1.03-.39-1.41 0-.39.39-.39 1.03 0 1.41l1.06 1.06c.39.39 1.03.39 1.41 0s.39-1.03 0-1.41L5.99 4.58zm12.37 12.37c-.39-.39-1.03-.39-1.41 0-.39.39-.39 1.03 0 1.41l1.06 1.06c.39.39 1.03.39 1.41 0 .39-.39.39-1.03 0-1.41l-1.06-1.06zm1.06-10.96c.39-.39.39-1.03 0-1.41-.39-.39-1.03-.39-1.41 0l-1.06 1.06c-.39.39-.39 1.03 0 1.41s1.03.39 1.41 0l1.06-1.06zM7.05 18.36c.39-.39.39-1.03 0-1.41-.39-.39-1.03-.39-1.41 0l-1.06 1.06c-.39.39-.39 1.03 0 1.41s1.03.39 1.41 0l1.06-1.06z";
    public static final String MOON_ICON_PATH = "M12 3c-4.97 0-9 4.03-9 9s4.03 9 9 9 9-4.03 9-9c0-.46-.04-.92-.1-1.36-.98 1.37-2.58 2.26-4.4 2.26-2.98 0-5.4-2.42-5.4-5.4 0-1.81.89-3.42 2.26-4.4-.44-.06-.9-.1-1.36-.1z";
    public static final String CHECK_ICON_PATH = "M9 16.17L4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z";
    public static final String MONITOR_ICON_PATH = "M21 2H3c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h7v2H8v2h8v-2h-2v-2h7c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zm0 14H3V4h18v12z";
    public static final String MONITOR_OFF_ICON_PATH = "M23 16c0 1.1-.9 2-2 2h-1l-2-2h3V4H6L4 2h17c1.1 0 2 .9 2 2v12zM14.9 18l6 6 1.3-1.3-4.7-4.7-2-2L1.2 1.8 0 3.1l1 1V16c0 1.1.9 2 2 2h7v2H8v2h8v-2h-2v-2h.9zM3 16V6.1l9.9 9.9H3z";

    private static final ThreadLocal<NumberFormat> ID_NUMBER_FORMAT = ThreadLocal.withInitial(
            () -> NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID")));

    private UiHelper() {
    }

    public static Group createSvgIcon(String svgPath, double scale, String styleClass) {
        SVGPath icon = new SVGPath();
        icon.setContent(svgPath);
        icon.setScaleX(scale);
        icon.setScaleY(scale);
        if (styleClass != null && !styleClass.isEmpty()) {
            icon.getStyleClass().add(styleClass);
        }
        return new Group(icon);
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

    public static void setSingleStyleClass(Node node, String targetClass, String... candidates) {
        if (node == null) {
            return;
        }
        node.getStyleClass().removeAll(candidates);
        if (targetClass != null && !targetClass.isEmpty() && !node.getStyleClass().contains(targetClass)) {
            node.getStyleClass().add(targetClass);
        }
    }

    public static void configureDownwardDropdown(ComboBox<?> comboBox) {
        if (comboBox == null) {
            return;
        }
        comboBox.setVisibleRowCount(6);
        comboBox.addEventHandler(ComboBox.ON_SHOWING, e -> {
            if (comboBox.getScene() == null || comboBox.getScene().getWindow() == null) {
                return;
            }
            Bounds screenBounds = comboBox.localToScreen(comboBox.getBoundsInLocal());
            if (screenBounds == null) {
                return;
            }
            Screen targetScreen = Screen.getPrimary();
            for (Screen s : Screen.getScreensForRectangle(
                    screenBounds.getMinX(), screenBounds.getMinY(),
                    Math.max(1.0, screenBounds.getWidth()), Math.max(1.0, screenBounds.getHeight()))) {
                targetScreen = s;
                break;
            }
            double availableBelow = targetScreen.getVisualBounds().getMaxY() - screenBounds.getMaxY() - 24.0;
            int maxRowsBelow = (int) Math.floor(availableBelow / 36.0);
            int rows = Math.max(2, Math.min(7, maxRowsBelow));
            comboBox.setVisibleRowCount(rows);
        });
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
            if (change.getCaretPosition() < MEMBER_PREFIX.length()) {
                change.setCaretPosition(MEMBER_PREFIX.length());
            }
            if (change.getAnchor() < MEMBER_PREFIX.length()) {
                change.setAnchor(MEMBER_PREFIX.length());
            }
            return change;
        }));
    }

    public static void attachHoldAction(Button btn, Runnable action) {
        PauseTransition initialDelay = new PauseTransition(Duration.millis(320));
        Timeline repeatTimeline = new Timeline(new KeyFrame(Duration.millis(55), e -> action.run()));
        repeatTimeline.setCycleCount(Timeline.INDEFINITE);
        initialDelay.setOnFinished(e -> repeatTimeline.playFromStart());

        btn.setOnMousePressed(e -> {
            action.run();
            initialDelay.playFromStart();
        });
        btn.setOnMouseReleased(e -> {
            initialDelay.stop();
            repeatTimeline.stop();
        });
        btn.setOnMouseExited(e -> {
            initialDelay.stop();
            repeatTimeline.stop();
        });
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

    public static HBox createNumberStepper(TextField field, int step, int minValue, boolean growField) {
        Button minusBtn = new Button("-");
        minusBtn.getStyleClass().add("stepper-btn");
        Button plusBtn = new Button("+");
        plusBtn.getStyleClass().add("stepper-btn");

        attachHoldAction(minusBtn, () -> adjustNumberField(field, -step, minValue));
        attachHoldAction(plusBtn, () -> adjustNumberField(field, step, minValue));

        field.setAlignment(Pos.CENTER);
        if (growField) {
            HBox.setHgrow(field, Priority.ALWAYS);
        }

        HBox box = new HBox(4.0, minusBtn, field, plusBtn);
        box.setAlignment(Pos.CENTER);
        if (growField) {
            box.setMaxWidth(Double.MAX_VALUE);
        }
        return box;
    }

    public static void applyPlaceholderCell(ComboBox<String> comboBox, String placeholder) {
        comboBox.setPromptText(placeholder);
        comboBox.setButtonCell(new ListCell<String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null || item.trim().isEmpty()) {
                    setText(placeholder);
                } else {
                    setText(item);
                }
            }
        });
    }

    public static Button createTrashButton(Runnable onAction) {
        SVGPath trashIcon = new SVGPath();
        trashIcon.setContent(TRASH_ICON_PATH);
        trashIcon.setFill(Color.web("#D9321F"));
        trashIcon.setScaleX(0.85);
        trashIcon.setScaleY(0.85);

        Button deleteBtn = new Button();
        deleteBtn.setGraphic(trashIcon);
        deleteBtn.getStyleClass().add("trash-btn");
        deleteBtn.setOnMouseEntered(e -> trashIcon.setFill(Color.WHITE));
        deleteBtn.setOnMouseExited(e -> trashIcon.setFill(Color.web("#D9321F")));
        deleteBtn.setOnAction(e -> onAction.run());
        return deleteBtn;
    }

    public static Label createReadOnlyLabel(String text, boolean center) {
        Label lbl = new Label(text);
        lbl.setWrapText(true);
        lbl.setAlignment(center ? Pos.CENTER : Pos.CENTER_LEFT);
        lbl.setMaxWidth(Double.MAX_VALUE);
        lbl.setMaxHeight(Double.MAX_VALUE);
        lbl.getStyleClass().add("menu-id-readonly");
        return lbl;
    }

    public static HBox createPasswordFieldWithEye(PasswordField pf, TextField tf, String prompt) {
        pf.setPromptText(prompt);
        pf.getStyleClass().add("menu-input");
        pf.setMaxWidth(Double.MAX_VALUE);

        tf.setPromptText(prompt);
        tf.getStyleClass().add("menu-input");
        tf.setMaxWidth(Double.MAX_VALUE);
        tf.setVisible(false);
        tf.setManaged(false);
        tf.textProperty().bindBidirectional(pf.textProperty());

        StackPane fieldStack = new StackPane(pf, tf);
        HBox.setHgrow(fieldStack, Priority.ALWAYS);

        SVGPath eyeSvg = new SVGPath();
        eyeSvg.setContent(EYE_SLASH_ICON);
        eyeSvg.getStyleClass().add("eye-icon");
        eyeSvg.setScaleX(0.85);
        eyeSvg.setScaleY(0.85);

        Button toggleBtn = new Button();
        toggleBtn.setGraphic(eyeSvg);
        toggleBtn.setFocusTraversable(false);
        toggleBtn.setPrefSize(38.0, 34.0);
        toggleBtn.setMinSize(38.0, 34.0);
        toggleBtn.getStyleClass().add("eye-btn");

        toggleBtn.setOnAction(e -> {
            boolean showPlain = !tf.isVisible();
            tf.setVisible(showPlain);
            tf.setManaged(showPlain);
            pf.setVisible(!showPlain);
            pf.setManaged(!showPlain);
            eyeSvg.setContent(showPlain ? EYE_OPEN_ICON : EYE_SLASH_ICON);
            if (showPlain) {
                tf.requestFocus();
                tf.positionCaret(tf.getText().length());
            } else {
                pf.requestFocus();
                pf.positionCaret(pf.getText().length());
            }
        });

        HBox box = new HBox(6.0, fieldStack, toggleBtn);
        box.setAlignment(Pos.CENTER_LEFT);
        GridPane.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    public static void makeDialogDraggable(Node card, Stage stage) {
        final double[] offset = new double[2];
        card.setOnMousePressed(e -> {
            offset[0] = e.getSceneX();
            offset[1] = e.getSceneY();
        });
        card.setOnMouseDragged(e -> {
            stage.setX(e.getScreenX() - offset[0]);
            stage.setY(e.getScreenY() - offset[1]);
        });
    }

    private static void makeCardDraggableInsideBackdrop(Node card, StackPane backdrop) {
        final double[] dragStart = new double[4];
        card.setOnMousePressed(e -> {
            dragStart[0] = e.getSceneX();
            dragStart[1] = e.getSceneY();
            dragStart[2] = card.getTranslateX();
            dragStart[3] = card.getTranslateY();
        });
        card.setOnMouseDragged(e -> {
            double dx = e.getSceneX() - dragStart[0];
            double dy = e.getSceneY() - dragStart[1];
            double maxX = Math.max(0.0, (backdrop.getWidth() - card.getBoundsInLocal().getWidth()) / 2.0 - 16.0);
            double maxY = Math.max(0.0, (backdrop.getHeight() - card.getBoundsInLocal().getHeight()) / 2.0 - 16.0);
            double nextX = Math.max(-maxX, Math.min(maxX, dragStart[2] + dx));
            double nextY = Math.max(-maxY, Math.min(maxY, dragStart[3] + dy));
            card.setTranslateX(nextX);
            card.setTranslateY(nextY);
        });
    }

    private static Window findActiveShowingWindow(Window exclude) {
        Window fallback = null;
        for (Window w : Window.getWindows()) {
            if (w == null || w == exclude || !w.isShowing()) {
                continue;
            }
            if (w.isFocused()) {
                return w;
            }
            if (fallback == null) {
                fallback = w;
            }
        }
        return fallback;
    }

    private static Bounds resolveOwnerClientBounds(Window owner) {
        if (owner == null || !owner.isShowing() || owner.getScene() == null || owner.getScene().getRoot() == null) {
            return null;
        }
        Parent ownerRoot = owner.getScene().getRoot();
        Bounds bounds = ownerRoot.localToScreen(ownerRoot.getBoundsInLocal());
        if (bounds == null || bounds.getWidth() <= 0 || bounds.getHeight() <= 0) {
            return null;
        }
        return bounds;
    }

    public static Stage createTransparentModalStage(Window owner, String title) {
        Stage dialog = new Stage();
        Window resolvedOwner = (owner != null && owner.isShowing()) ? owner : findActiveShowingWindow(dialog);
        if (resolvedOwner != null) {
            dialog.initOwner(resolvedOwner);
            dialog.initModality(Modality.WINDOW_MODAL);
        } else {
            dialog.initModality(Modality.APPLICATION_MODAL);
        }
        dialog.initStyle(StageStyle.TRANSPARENT);
        if (title != null) {
            dialog.setTitle(title);
        }
        return dialog;
    }

    public static Scene createTransparentDialogScene(Node card, Stage dialog, List<String> stylesheets,
            Runnable onEscape, Runnable onEnter) {
        if (card instanceof Region) {
            Region region = (Region) card;
            region.setMaxWidth(Region.USE_PREF_SIZE);
            region.setMaxHeight(Region.USE_PREF_SIZE);
        }

        Window owner = dialog.getOwner();
        Bounds ownerBounds = resolveOwnerClientBounds(owner);
        boolean useBackdrop = ownerBounds != null;

        StackPane rootWrapper = new StackPane(card);
        rootWrapper.setAlignment(Pos.CENTER);
        rootWrapper.setPadding(new Insets(20.0));
        rootWrapper.getStyleClass().add(useBackdrop ? "dialog-backdrop" : "dialog-root-wrapper");

        Scene scene;
        if (useBackdrop) {
            makeCardDraggableInsideBackdrop(card, rootWrapper);

            ScaleTransition pulse = new ScaleTransition(Duration.millis(75), card);
            pulse.setFromX(1.0);
            pulse.setFromY(1.0);
            pulse.setToX(1.018);
            pulse.setToY(1.018);
            pulse.setCycleCount(2);
            pulse.setAutoReverse(true);

            rootWrapper.setOnMousePressed(e -> {
                if (e.getTarget() == rootWrapper) {
                    Toolkit.getDefaultToolkit().beep();
                    pulse.stop();
                    card.setScaleX(1.0);
                    card.setScaleY(1.0);
                    pulse.playFromStart();
                }
            });

            scene = new Scene(rootWrapper, ownerBounds.getWidth(), ownerBounds.getHeight());
            dialog.setX(ownerBounds.getMinX());
            dialog.setY(ownerBounds.getMinY());
            dialog.setWidth(ownerBounds.getWidth());
            dialog.setHeight(ownerBounds.getHeight());

            dialog.addEventHandler(WindowEvent.WINDOW_SHOWING, ev -> {
                Bounds freshBounds = resolveOwnerClientBounds(owner);
                if (freshBounds != null) {
                    dialog.setX(freshBounds.getMinX());
                    dialog.setY(freshBounds.getMinY());
                    dialog.setWidth(freshBounds.getWidth());
                    dialog.setHeight(freshBounds.getHeight());
                }
                rootWrapper.setOpacity(0.0);
                FadeTransition fadeIn = new FadeTransition(Duration.millis(130), rootWrapper);
                fadeIn.setFromValue(0.0);
                fadeIn.setToValue(1.0);
                fadeIn.play();
            });
        } else {
            makeDialogDraggable(card, dialog);
            scene = new Scene(rootWrapper);
        }

        scene.setFill(Color.TRANSPARENT);
        if (stylesheets != null && !stylesheets.isEmpty()) {
            for (String css : stylesheets) {
                if (!scene.getStylesheets().contains(css)) {
                    scene.getStylesheets().add(css);
                }
            }
        }
        ThemeManager.registerScene(scene);

        scene.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE && onEscape != null) {
                onEscape.run();
            } else if (e.getCode() == KeyCode.ENTER && onEnter != null) {
                onEnter.run();
            }
        });
        return scene;
    }

    public static void showWarningAlert(Window owner, String title, String msg) {
        showDialog(owner, "ALERT", title, msg, null);
    }

    public static void showWarningAlert(Node contextNode, String title, String msg) {
        Window owner = (contextNode != null && contextNode.getScene() != null)
                ? contextNode.getScene().getWindow()
                : null;
        showDialog(owner, "ALERT", title, msg, null);
    }

    public static boolean showDialog(Window owner, String mode, String title, String badgeText, String messageText) {
        AtomicBoolean result = new AtomicBoolean(false);
        boolean isDelete = "DELETE".equalsIgnoreCase(mode);
        boolean isUpdate = "UPDATE".equalsIgnoreCase(mode);
        boolean isConfirm = isDelete || isUpdate;

        String dialogTitle = title != null ? title : (isUpdate ? "Konfirmasi Update Database" : "Peringatan");
        Stage dialog = createTransparentModalStage(owner, dialogTitle);

        SVGPath iconSvg = new SVGPath();
        iconSvg.setContent(isDelete ? TRASH_ICON_PATH : WARNING_ICON_PATH);
        iconSvg.setFill(Color.web(isDelete ? "#D9321F" : "#D97724"));
        double iconScale = isDelete ? 1.35 : 1.25;
        iconSvg.setScaleX(iconScale);
        iconSvg.setScaleY(iconScale);

        StackPane iconCircle = new StackPane(iconSvg);
        iconCircle.setPrefSize(56.0, 56.0);
        iconCircle.setMaxSize(56.0, 56.0);
        iconCircle.getStyleClass().add(isDelete ? "dialog-icon-danger" : "dialog-icon-warn");

        Label titleLbl = new Label(title != null ? title : "Peringatan");
        titleLbl.setWrapText(true);
        titleLbl.setAlignment(Pos.CENTER);
        titleLbl.getStyleClass().add("dialog-title");
        if (isDelete) {
            titleLbl.setStyle("-fx-font-size: 18px;");
        }

        Label badgeLbl = null;
        if (badgeText != null && !badgeText.trim().isEmpty()) {
            badgeLbl = new Label(badgeText);
            badgeLbl.setWrapText(true);
            badgeLbl.setAlignment(Pos.CENTER);
            badgeLbl.setMaxWidth(Double.MAX_VALUE);
            badgeLbl.getStyleClass().add(isDelete ? "dialog-badge-danger" : "dialog-badge-warn");
        }

        Label msgLbl = null;
        if (messageText != null && !messageText.trim().isEmpty()) {
            msgLbl = new Label(messageText);
            msgLbl.setWrapText(true);
            msgLbl.setAlignment(Pos.CENTER);
            msgLbl.getStyleClass().add("dialog-message");
        }

        HBox buttonBar;
        if (isConfirm) {
            Button btnBatal = new Button("Batal");
            btnBatal.setPrefHeight(38.0);
            btnBatal.setMaxWidth(Double.MAX_VALUE);
            btnBatal.getStyleClass().add("back-btn");
            HBox.setHgrow(btnBatal, Priority.ALWAYS);
            btnBatal.setOnAction(e -> {
                result.set(false);
                dialog.close();
            });

            Button btnConfirm = new Button(isDelete ? "Ya, Hapus Sekarang" : "Ya, Update Sekarang");
            btnConfirm.setGraphic(createSvgIcon(
                    isDelete ? TRASH_ICON_PATH : CHECK_ICON_PATH,
                    0.68,
                    isDelete ? "btn-icon-light" : "btn-icon-dark"));
            btnConfirm.setGraphicTextGap(6.0);
            btnConfirm.setPrefHeight(38.0);
            btnConfirm.setMaxWidth(Double.MAX_VALUE);
            btnConfirm.getStyleClass().add(isDelete ? "btn-danger" : "btn-warning");
            HBox.setHgrow(btnConfirm, Priority.ALWAYS);
            btnConfirm.setOnAction(e -> {
                result.set(true);
                dialog.close();
            });

            buttonBar = new HBox(12.0, btnBatal, btnConfirm);
        } else {
            Button btnOk = new Button("Mengerti");
            btnOk.setPrefHeight(38.0);
            btnOk.setMinWidth(140.0);
            btnOk.getStyleClass().add("btn-primary");
            btnOk.setOnAction(e -> {
                result.set(true);
                dialog.close();
            });
            buttonBar = new HBox(btnOk);
        }
        buttonBar.setAlignment(Pos.CENTER);
        buttonBar.setPadding(new Insets(6.0, 0, 0, 0));

        VBox card = new VBox(14.0);
        card.getChildren().addAll(iconCircle, titleLbl);
        if (badgeLbl != null) {
            card.getChildren().add(badgeLbl);
        }
        if (msgLbl != null) {
            card.getChildren().add(msgLbl);
        }
        card.getChildren().add(buttonBar);

        card.setAlignment(Pos.TOP_CENTER);
        card.setPadding(new Insets(24.0, 26.0, 22.0, 26.0));
        card.setPrefWidth(isConfirm ? 430.0 : 410.0);
        card.getStyleClass().add("dialog-card");

        Runnable onEscape = () -> {
            result.set(false);
            dialog.close();
        };
        Runnable onEnter = isConfirm ? null : () -> {
            result.set(true);
            dialog.close();
        };

        dialog.setScene(createTransparentDialogScene(card, dialog, null, onEscape, onEnter));
        if (!isConfirm) {
            Toolkit.getDefaultToolkit().beep();
        }
        dialog.showAndWait();
        return result.get();
    }
}