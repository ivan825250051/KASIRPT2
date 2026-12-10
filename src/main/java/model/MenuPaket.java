package main.java.model;

import java.util.Map;

public class MenuPaket extends Menu {
    private String daftarMenu;

    public MenuPaket(String id, String nama, float harga, String deskripsi, String daftarMenu, boolean statusTersedia) {
        super(id, nama, harga, deskripsi, statusTersedia);
        this.daftarMenu = daftarMenu;
    }

    public MenuPaket() {
    }

    public String getDaftarMenu() {
        return daftarMenu;
    }

    public void setDaftarMenu(String daftarMenu) {
        this.daftarMenu = daftarMenu;
    }

    @Override
    public boolean isPaket() {
        return true;
    }

    @Override
    public String getInfoSpesifik() {
        return "Isi Paket: " + daftarMenu;
    }

    @Override
    public String getTipeMenu() {
        return "Paket";
    }

    @Override
    public String getKodePrefix() {
        return "P";
    }

    @Override
    public String getSpesifikValue() {
        return daftarMenu != null ? daftarMenu : "";
    }

    @Override
    public String formatSpesifikDisplay(Map<String, String> satuanNameMap) {
        if (daftarMenu == null || daftarMenu.trim().isEmpty()) {
            return "-";
        }
        StringBuilder sb = new StringBuilder();
        for (String code : daftarMenu.split("[;,]")) {
            String trimmed = code.trim().toUpperCase();
            if (!trimmed.isEmpty()) {
                if (sb.length() > 0) {
                    sb.append("\n");
                }
                String mName = satuanNameMap != null
                        ? satuanNameMap.getOrDefault(trimmed, trimmed)
                        : trimmed;
                sb.append("• ").append(mName);
            }
        }
        return sb.length() > 0 ? sb.toString() : "-";
    }

    @Override
    public boolean isSpesifikChanged(String originalSpesifik) {
        String prev = originalSpesifik != null ? originalSpesifik : "";
        return !getSpesifikValue().equalsIgnoreCase(prev);
    }
}