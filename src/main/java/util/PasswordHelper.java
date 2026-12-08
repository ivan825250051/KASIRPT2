package main.java.util;

import org.mindrot.jbcrypt.BCrypt;

public final class PasswordHelper {
    private static final int BCRYPT_COST = 12;

    private PasswordHelper() {
    }

    public static boolean isHashed(String password) {
        if (password == null) {
            return false;
        }
        return password.startsWith("$2a$") || password.startsWith("$2b$") || password.startsWith("$2y$");
    }

    public static String hash(String plainPassword) {
        return BCrypt.hashpw(plainPassword, BCrypt.gensalt(BCRYPT_COST));
    }

    public static String hashIfNeeded(String password) {
        if (password == null || password.isEmpty() || isHashed(password)) {
            return password;
        }
        return hash(password);
    }

    public static boolean verify(String inputPassword, String dbPassword) {
        if (inputPassword == null || dbPassword == null) {
            return false;
        }
        if (isHashed(dbPassword)) {
            try {
                return BCrypt.checkpw(inputPassword, dbPassword);
            } catch (Exception e) {
                return false;
            }
        }
        return inputPassword.equals(dbPassword);
    }
}