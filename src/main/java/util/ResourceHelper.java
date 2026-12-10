package main.java.util;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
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

    public static String readTextResource(String path) throws Exception {
        try (InputStream is = openResourceStream(path)) {
            if (is == null) {
                throw new IllegalStateException("File resource " + path + " tidak ditemukan");
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = is.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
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
            throw new IllegalStateException("File " + path + " tidak ditemukan");
        }
        loader.setLocation(resourceUrl);
        return loader.load();
    }
}