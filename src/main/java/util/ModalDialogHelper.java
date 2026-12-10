package main.java.util;

import java.awt.Toolkit;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.animation.FadeTransition;
import javafx.animation.ScaleTransition;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;
import javafx.stage.WindowEvent;
import javafx.util.Duration;

public final class ModalDialogHelper {
    private ModalDialogHelper() {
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
        showDialog(owner, DialogMode.ALERT, title, msg, null);
    }

    public static void showWarningAlert(Node contextNode, String title, String msg) {
        Window owner = (contextNode != null && contextNode.getScene() != null)
                ? contextNode.getScene().getWindow()
                : null;
        showDialog(owner, DialogMode.ALERT, title, msg, null);
    }

    public static boolean showDialog(Window owner, DialogMode mode, String title, String badgeText,
            String messageText) {
        DialogMode resolvedMode = mode != null ? mode : DialogMode.ALERT;
        AtomicBoolean result = new AtomicBoolean(false);
        boolean isConfirm = resolvedMode.isConfirmDialog();

        String dialogTitle = title != null ? title : resolvedMode.getDefaultStageTitle();
        Stage dialog = createTransparentModalStage(owner, dialogTitle);

        SVGPath iconSvg = new SVGPath();
        iconSvg.setContent(resolvedMode.getIconPath());
        iconSvg.setFill(Color.web(resolvedMode.getIconColorHex()));
        iconSvg.setScaleX(resolvedMode.getIconScale());
        iconSvg.setScaleY(resolvedMode.getIconScale());

        StackPane iconCircle = new StackPane(iconSvg);
        iconCircle.setPrefSize(56.0, 56.0);
        iconCircle.setMaxSize(56.0, 56.0);
        iconCircle.getStyleClass().add(resolvedMode.getIconCircleClass());

        Label titleLbl = new Label(title != null ? title : "Peringatan");
        titleLbl.setWrapText(true);
        titleLbl.setAlignment(Pos.CENTER);
        titleLbl.getStyleClass().add("dialog-title");
        if (resolvedMode.isUseLargeTitle()) {
            titleLbl.setStyle("-fx-font-size: 18px;");
        }

        Label badgeLbl = null;
        if (badgeText != null && !badgeText.trim().isEmpty()) {
            badgeLbl = new Label(badgeText);
            badgeLbl.setWrapText(true);
            badgeLbl.setAlignment(Pos.CENTER);
            badgeLbl.setMaxWidth(Double.MAX_VALUE);
            badgeLbl.getStyleClass().add(resolvedMode.getBadgeClass());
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

            Button btnConfirm = new Button(resolvedMode.getPrimaryButtonText());
            if (resolvedMode.getPrimaryIconPath() != null) {
                btnConfirm.setGraphic(UiComponentFactory.createSvgIcon(
                        resolvedMode.getPrimaryIconPath(), 0.68, resolvedMode.getPrimaryIconClass()));
                btnConfirm.setGraphicTextGap(6.0);
            }
            btnConfirm.setPrefHeight(38.0);
            btnConfirm.setMaxWidth(Double.MAX_VALUE);
            btnConfirm.getStyleClass().add(resolvedMode.getPrimaryButtonClass());
            HBox.setHgrow(btnConfirm, Priority.ALWAYS);
            btnConfirm.setOnAction(e -> {
                result.set(true);
                dialog.close();
            });

            buttonBar = new HBox(12.0, btnBatal, btnConfirm);
        } else {
            Button btnOk = new Button(resolvedMode.getPrimaryButtonText());
            btnOk.setPrefHeight(38.0);
            btnOk.setMinWidth(140.0);
            btnOk.getStyleClass().add(resolvedMode.getPrimaryButtonClass());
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
        card.setPrefWidth(resolvedMode.getCardWidth());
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