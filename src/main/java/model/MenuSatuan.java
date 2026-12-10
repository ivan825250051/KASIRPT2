package main.java.model;

import java.util.Map;

public class MenuSatuan extends Menu {
    private String kategori;

    public MenuSatuan(String id, String nama, float harga, String deskripsi, String kategori, boolean statusTersedia) {
        super(id, nama, harga, deskripsi, statusTersedia);
        this.kategori = kategori;
    }

    public MenuSatuan() {
    }

    public String getKategori() {
        return kategori;
    }

    public void setKategori(String kategori) {
        this.kategori = kategori;
    }

    @Override
    public String getInfoSpesifik() {
        return "Kategori: " + kategori;
    }

    @Override
    public String getTipeMenu() {
        return "Satuan";
    }

    @Override
    public String getKodePrefix() {
        return "M";
    }

    @Override
    public String getSpesifikValue() {
        return kategori != null ? kategori : "";
    }

    @Override
    public String formatSpesifikDisplay(Map<String, String> satuanNameMap) {
        return kategori != null ? kategori : "-";
    }

    @Override
    public boolean isSpesifikChanged(String originalSpesifik) {
        String prev = originalSpesifik != null ? originalSpesifik : "";
        return !getSpesifikValue().equals(prev);
    }
}