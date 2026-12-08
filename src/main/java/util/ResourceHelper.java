package main.java.util;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.URL;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;

public final class ResourceHelper {
    private ResourceHelper() {
    }

    public static URL resolveResource(String path) throws Exception {
        File srcFile = new File("src" + path);
        if (srcFile.exists()) {
            return srcFile.toURI().toURL();
        }
        return ResourceHelper.class.getResource(path);
    }

    public static String resolveUrlString(String path) throws Exception {
        URL url = resolveResource(path);
        return url != null ? url.toExternalForm() : null;
    }

    public static InputStream openResourceStream(String path) throws Exception {
        File srcFile = new File("src" + path);
        if (srcFile.exists()) {
            return new FileInputStream(srcFile);
        }
        return ResourceHelper.class.getResourceAsStream(path);
    }

    public static Parent loadFxml(FXMLLoader loader, String path) throws Exception {
        File srcFile = new File("src" + path);
        if (srcFile.exists()) {
            loader.setLocation(srcFile.toURI().toURL());
            try (InputStream is = new FileInputStream(srcFile)) {
                return loader.load(is);
            }
        }
        URL resourceUrl = ResourceHelper.class.getResource(path);
        if (resourceUrl == null) {
            throw new IllegalStateException("File " + path + " tidak ditemukan.");
        }
        loader.setLocation(resourceUrl);
        return loader.load();
    }
}