package main.java.util;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.prefs.Preferences;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;

public final class ThemeManager {
    private static final String PREF_KEY_DARK_MODE = "rockpizza_dark_mode";
    private static final String DARK_MODE_CLASS = "dark-mode";
    private static final Preferences PREFS = Preferences.userNodeForPackage(ThemeManager.class);

    private static boolean darkMode = PREFS.getBoolean(PREF_KEY_DARK_MODE, false);
    private static final List<WeakReference<Scene>> REGISTERED_SCENES = new ArrayList<>();
    private static final List<WeakReference<Button>> TOGGLE_BUTTONS = new ArrayList<>();

    private ThemeManager() {
    }

    public static boolean isDarkMode() {
        return darkMode;
    }

    public static void setDarkMode(boolean enabled) {
        if (darkMode == enabled) {
            return;
        }
        darkMode = enabled;
        PREFS.putBoolean(PREF_KEY_DARK_MODE, darkMode);
        refreshAll();
    }

    public static void toggleTheme() {
        setDarkMode(!darkMode);
    }

    public static void registerScene(Scene scene) {
        if (scene == null) {
            return;
        }
        ensureStylesheet(scene);
        applyToRoot(scene.getRoot());

        Iterator<WeakReference<Scene>> it = REGISTERED_SCENES.iterator();
        boolean alreadyRegistered = false;
        while (it.hasNext()) {
            Scene existing = it.next().get();
            if (existing == null) {
                it.remove();
            } else if (existing == scene) {
                alreadyRegistered = true;
            }
        }
        if (!alreadyRegistered) {
            REGISTERED_SCENES.add(new WeakReference<>(scene));
        }
    }

    public static void syncToggleButton(Button button) {
        if (button == null) {
            return;
        }
        updateToggleButtonAppearance(button);

        Iterator<WeakReference<Button>> it = TOGGLE_BUTTONS.iterator();
        boolean alreadyRegistered = false;
        while (it.hasNext()) {
            Button existing = it.next().get();
            if (existing == null) {
                it.remove();
            } else if (existing == button) {
                alreadyRegistered = true;
            }
        }
        if (!alreadyRegistered) {
            TOGGLE_BUTTONS.add(new WeakReference<>(button));
        }
    }

    private static void refreshAll() {
        Runnable task = () -> {
            Iterator<WeakReference<Scene>> sceneIt = REGISTERED_SCENES.iterator();
            while (sceneIt.hasNext()) {
                Scene s = sceneIt.next().get();
                if (s == null) {
                    sceneIt.remove();
                } else {
                    applyToRoot(s.getRoot());
                }
            }

            Iterator<WeakReference<Button>> btnIt = TOGGLE_BUTTONS.iterator();
            while (btnIt.hasNext()) {
                Button b = btnIt.next().get();
                if (b == null) {
                    btnIt.remove();
                } else {
                    updateToggleButtonAppearance(b);
                }
            }
        };

        if (Platform.isFxApplicationThread()) {
            task.run();
        } else {
            Platform.runLater(task);
        }
    }

    private static void applyToRoot(Parent root) {
        if (root == null) {
            return;
        }
        if (darkMode) {
            if (!root.getStyleClass().contains(DARK_MODE_CLASS)) {
                root.getStyleClass().add(DARK_MODE_CLASS);
            }
        } else {
            root.getStyleClass().remove(DARK_MODE_CLASS);
        }
    }

    private static void updateToggleButtonAppearance(Button button) {
        button.setText(darkMode ? "Light Mode" : "Dark Mode");
        button.setGraphic(UiComponentFactory.createSvgIcon(
                darkMode ? IconPaths.SUN_ICON_PATH : IconPaths.MOON_ICON_PATH,
                0.66,
                "theme-icon"));
        button.setGraphicTextGap(7.0);
    }

    private static void ensureStylesheet(Scene scene) {
        try {
            String cssUrl = ResourceHelper.resolveUrlString("/resources/css/style.css");
            if (cssUrl != null && !scene.getStylesheets().contains(cssUrl)) {
                scene.getStylesheets().add(cssUrl);
            }
        } catch (Exception ignored) {
        }
    }
}