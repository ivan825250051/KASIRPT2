package main.java.util;

import java.io.InputStream;
import java.util.function.Function;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.stage.Screen;
import javafx.util.Duration;

public final class UiComponentFactory {
    private UiComponentFactory() {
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

    public static <T> void configureComboBoxCells(
            ComboBox<T> comboBox,
            String placeholder,
            Function<T, String> listFormatter,
            Function<T, String> buttonFormatter) {
        if (comboBox == null) {
            return;
        }
        configureDownwardDropdown(comboBox);
        if (placeholder != null) {
            comboBox.setPromptText(placeholder);
        }
        comboBox.setCellFactory(param -> new ListCell<T>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(listFormatter.apply(item));
                }
            }
        });
        applyComboButtonCell(comboBox, placeholder, buttonFormatter);
    }

    public static <T> void applyComboButtonCell(
            ComboBox<T> comboBox,
            String placeholder,
            Function<T, String> buttonFormatter) {
        if (comboBox == null) {
            return;
        }
        comboBox.setButtonCell(new ListCell<T>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(placeholder);
                } else {
                    setText(buttonFormatter.apply(item));
                }
            }
        });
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

    public static HBox createNumberStepper(TextField field, int step, int minValue, boolean growField) {
        Button minusBtn = new Button("-");
        minusBtn.getStyleClass().add("stepper-btn");
        Button plusBtn = new Button("+");
        plusBtn.getStyleClass().add("stepper-btn");

        attachHoldAction(minusBtn, () -> InputFilterUtil.adjustNumberField(field, -step, minValue));
        attachHoldAction(plusBtn, () -> InputFilterUtil.adjustNumberField(field, step, minValue));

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

    public static Button createTrashButton(Runnable onAction) {
        SVGPath trashIcon = new SVGPath();
        trashIcon.setContent(IconPaths.TRASH_ICON_PATH);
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
        eyeSvg.setContent(IconPaths.EYE_SLASH_ICON);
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
            eyeSvg.setContent(showPlain ? IconPaths.EYE_OPEN_ICON : IconPaths.EYE_SLASH_ICON);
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

    public static StackPane createLogoCircle(double circleSize, double imageSize, int fallbackFontPx) {
        StackPane logoCircle = new StackPane();
        logoCircle.setPrefSize(circleSize, circleSize);
        logoCircle.setMaxSize(circleSize, circleSize);
        logoCircle.getStyleClass().add("logo-circle");

        try (InputStream logoStream = ResourceHelper.openResourceStream("/resources/logo.png")) {
            if (logoStream != null) {
                ImageView logoView = new ImageView(new Image(logoStream));
                logoView.setFitWidth(imageSize);
                logoView.setFitHeight(imageSize);
                logoView.setPreserveRatio(true);
                logoView.setSmooth(true);
                logoCircle.getChildren().add(logoView);
                return logoCircle;
            }
        } catch (Exception ignored) {
        }

        Label fallbackLogo = new Label("🍕");
        fallbackLogo.setStyle("-fx-font-size: " + fallbackFontPx + "px;");
        logoCircle.getChildren().add(fallbackLogo);
        return logoCircle;
    }
}