package main.java.util;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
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
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;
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

    private static final ThreadLocal<NumberFormat> ID_NUMBER_FORMAT = ThreadLocal.withInitial(
            () -> NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID")));

    private UiHelper() {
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
        trashIcon.setFill(Color.web("#dc2626"));
        trashIcon.setScaleX(0.85);
        trashIcon.setScaleY(0.85);

        Button deleteBtn = new Button();
        deleteBtn.setGraphic(trashIcon);
        deleteBtn.getStyleClass().add("trash-btn");
        deleteBtn.setOnMouseEntered(e -> trashIcon.setFill(Color.WHITE));
        deleteBtn.setOnMouseExited(e -> trashIcon.setFill(Color.web("#dc2626")));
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
        eyeSvg.setFill(Color.web("#475569"));
        eyeSvg.setScaleX(0.85);
        eyeSvg.setScaleY(0.85);

        Button toggleBtn = new Button();
        toggleBtn.setGraphic(eyeSvg);
        toggleBtn.setFocusTraversable(false);
        toggleBtn.setPrefSize(38.0, 34.0);
        toggleBtn.setMinSize(38.0, 34.0);
        toggleBtn.setStyle(
                "-fx-background-color: #f8fafc; -fx-border-color: #cbd5e1; "
                        + "-fx-border-radius: 6px; -fx-background-radius: 6px; -fx-cursor: hand;");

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

    public static Stage createTransparentModalStage(Window owner, String title) {
        Stage dialog = new Stage();
        if (owner != null) {
            dialog.initOwner(owner);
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
        makeDialogDraggable(card, dialog);
        StackPane rootWrapper = new StackPane(card);
        rootWrapper.setPadding(new Insets(20.0));
        rootWrapper.setStyle("-fx-background-color: transparent;");

        Scene scene = new Scene(rootWrapper);
        scene.setFill(Color.TRANSPARENT);
        if (stylesheets != null && !stylesheets.isEmpty()) {
            scene.getStylesheets().addAll(stylesheets);
        }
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
        iconSvg.setFill(Color.web(isDelete ? "#dc2626" : "#d97706"));
        double iconScale = isDelete ? 1.35 : 1.25;
        iconSvg.setScaleX(iconScale);
        iconSvg.setScaleY(iconScale);

        StackPane iconCircle = new StackPane(iconSvg);
        iconCircle.setPrefSize(56.0, 56.0);
        iconCircle.setMaxSize(56.0, 56.0);
        iconCircle.setStyle(isDelete
                ? "-fx-background-color: #fee2e2; -fx-border-color: #fecaca; "
                        + "-fx-border-width: 1.5px; -fx-background-radius: 28px; -fx-border-radius: 28px;"
                : "-fx-background-color: #fef3c7; -fx-border-color: #fde68a; "
                        + "-fx-border-width: 1.5px; -fx-background-radius: 28px; -fx-border-radius: 28px;");

        Label titleLbl = new Label(title != null ? title : "Peringatan");
        titleLbl.setWrapText(true);
        titleLbl.setAlignment(Pos.CENTER);
        titleLbl.setStyle("-fx-font-size: " + (isDelete ? "18px" : "16px")
                + "; -fx-font-weight: bold; -fx-text-fill: #0f172a; -fx-text-alignment: center;");

        Label badgeLbl = null;
        if (badgeText != null && !badgeText.trim().isEmpty()) {
            badgeLbl = new Label(badgeText);
            badgeLbl.setWrapText(true);
            badgeLbl.setAlignment(Pos.CENTER);
            badgeLbl.setMaxWidth(Double.MAX_VALUE);
            badgeLbl.setStyle(isDelete
                    ? "-fx-background-color: #fff1f2; -fx-text-fill: #be123c; -fx-font-weight: bold; "
                            + "-fx-font-size: 13px; -fx-padding: 10 14 10 14; -fx-background-radius: 10px; "
                            + "-fx-border-color: #fecdd3; -fx-border-radius: 10px; -fx-text-alignment: center;"
                    : "-fx-background-color: #fffbeb; -fx-text-fill: " + (isUpdate ? "#b45309" : "#92400e")
                            + "; -fx-font-weight: bold; -fx-font-size: 13px; -fx-padding: 10 14 10 14; "
                            + "-fx-background-radius: 10px; -fx-border-color: #fde68a; -fx-border-radius: 10px; -fx-text-alignment: center;");
        }

        Label msgLbl = null;
        if (messageText != null && !messageText.trim().isEmpty()) {
            msgLbl = new Label(messageText);
            msgLbl.setWrapText(true);
            msgLbl.setAlignment(Pos.CENTER);
            msgLbl.setStyle("-fx-font-size: 13px; -fx-text-fill: #475569; -fx-text-alignment: center;");
        }

        HBox buttonBar;
        if (isConfirm) {
            Button btnBatal = new Button("Batal");
            btnBatal.setPrefHeight(38.0);
            btnBatal.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(btnBatal, Priority.ALWAYS);
            String batalNormal = "-fx-background-color: #f1f5f9; -fx-text-fill: #334155; -fx-border-color: #cbd5e1; "
                    + "-fx-border-radius: 8px; -fx-background-radius: 8px; -fx-font-weight: bold; "
                    + "-fx-font-size: 13px; -fx-cursor: hand;";
            String batalHover = "-fx-background-color: #e2e8f0; -fx-text-fill: #0f172a; -fx-border-color: #94a3b8; "
                    + "-fx-border-radius: 8px; -fx-background-radius: 8px; -fx-font-weight: bold; "
                    + "-fx-font-size: 13px; -fx-cursor: hand;";
            btnBatal.setStyle(batalNormal);
            btnBatal.setOnMouseEntered(e -> btnBatal.setStyle(batalHover));
            btnBatal.setOnMouseExited(e -> btnBatal.setStyle(batalNormal));
            btnBatal.setOnAction(e -> {
                result.set(false);
                dialog.close();
            });

            Button btnConfirm = new Button(isDelete ? "🗑 Ya, Hapus Sekarang" : "✔ Ya, Update Sekarang");
            btnConfirm.setPrefHeight(38.0);
            btnConfirm.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(btnConfirm, Priority.ALWAYS);
            String confirmNormal = isDelete
                    ? "-fx-background-color: #dc2626; -fx-text-fill: #ffffff; -fx-background-radius: 8px; -fx-font-weight: bold; -fx-font-size: 13px; -fx-cursor: hand;"
                    : "-fx-background-color: #eab308; -fx-text-fill: #0f172a; -fx-background-radius: 8px; -fx-font-weight: bold; -fx-font-size: 13px; -fx-cursor: hand;";
            String confirmHover = isDelete
                    ? "-fx-background-color: #b91c1c; -fx-text-fill: #ffffff; -fx-background-radius: 8px; -fx-font-weight: bold; -fx-font-size: 13px; -fx-cursor: hand;"
                    : "-fx-background-color: #ca8a04; -fx-text-fill: #ffffff; -fx-background-radius: 8px; -fx-font-weight: bold; -fx-font-size: 13px; -fx-cursor: hand;";
            btnConfirm.setStyle(confirmNormal);
            btnConfirm.setOnMouseEntered(e -> btnConfirm.setStyle(confirmHover));
            btnConfirm.setOnMouseExited(e -> btnConfirm.setStyle(confirmNormal));
            btnConfirm.setOnAction(e -> {
                result.set(true);
                dialog.close();
            });

            buttonBar = new HBox(12.0, btnBatal, btnConfirm);
        } else {
            Button btnOk = new Button("Mengerti");
            btnOk.setPrefHeight(38.0);
            btnOk.setMinWidth(140.0);
            String okNormal = "-fx-background-color: #DF0001; -fx-text-fill: #ffffff; -fx-background-radius: 8px; -fx-font-weight: bold; -fx-font-size: 13px; -fx-cursor: hand;";
            String okHover = "-fx-background-color: #b80001; -fx-text-fill: #ffffff; -fx-background-radius: 8px; -fx-font-weight: bold; -fx-font-size: 13px; -fx-cursor: hand;";
            btnOk.setStyle(okNormal);
            btnOk.setOnMouseEntered(e -> btnOk.setStyle(okHover));
            btnOk.setOnMouseExited(e -> btnOk.setStyle(okNormal));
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
        card.setStyle(
                "-fx-background-color: #ffffff; -fx-border-color: #cbd5e1; -fx-border-width: 1.5px; "
                        + "-fx-background-radius: 16px; -fx-border-radius: 16px; "
                        + "-fx-effect: dropshadow(three-pass-box, rgba(15, 23, 42, 0.22), 24, 0, 0, 8);");

        Runnable onEscape = () -> {
            result.set(false);
            dialog.close();
        };
        Runnable onEnter = isConfirm ? null : () -> {
            result.set(true);
            dialog.close();
        };

        dialog.setScene(createTransparentDialogScene(card, dialog, null, onEscape, onEnter));
        dialog.showAndWait();
        return result.get();
    }
}