package main.java.util;

import main.java.model.Kasir;
import main.java.model.Pelanggan;
import main.java.model.Person;

public final class SessionManager {

    private static Kasir activeKasir;
    private static Pelanggan activeMember;
    private static String activeRole = "";

    private SessionManager() {
    }

    public static void loginKasir(Kasir kasir) {
        activeKasir = kasir;
        activeMember = null;
        activeRole = (kasir != null && kasir.getRole() != null) ? kasir.getRole() : "";
    }

    public static void loginMember(Pelanggan member) {
        activeMember = member;
        activeKasir = null;
        activeRole = (member != null && member.getRole() != null) ? member.getRole() : "";
    }

    public static void updateActiveMember(Pelanggan member) {
        activeMember = member;
    }

    public static void clear() {
        activeKasir = null;
        activeMember = null;
        activeRole = "";
    }

    public static Kasir getActiveKasir() {
        return activeKasir;
    }

    public static Pelanggan getActiveMember() {
        return activeMember;
    }

    public static String getActiveRole() {
        return activeRole != null ? activeRole : "";
    }

    public static Person getActivePerson() {
        return activeKasir != null ? activeKasir : activeMember;
    }

    public static boolean isKasir() {
        return "KASIR".equalsIgnoreCase(getActiveRole());
    }

    public static boolean isPengelola() {
        return "PENGELOLA".equalsIgnoreCase(getActiveRole());
    }

    public static boolean isMember() {
        return "MEMBER".equalsIgnoreCase(getActiveRole());
    }
}