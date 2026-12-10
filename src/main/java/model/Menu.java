package main.java.model;

import java.util.Map;

public abstract class Menu {
    private String id;
    private String nama;
    private float harga;
    private String deskripsi;
    private boolean statusTersedia;

    public Menu(String id, String nama, float harga, String deskripsi, boolean statusTersedia) {
        this.id = id;
        this.nama = nama;
        this.harga = harga;
        this.deskripsi = deskripsi;
        this.statusTersedia = statusTersedia;
    }

    public Menu() {
    }

    public void setId(String id) {
        this.id = id;
    }

    public void setNama(String nama) {
        this.nama = nama;
    }

    public void setHarga(float harga) {
        this.harga = harga;
    }

    public void setDeskripsi(String deskripsi) {
        this.deskripsi = deskripsi;
    }

    public void setStatusTersedia(boolean statusTersedia) {
        this.statusTersedia = statusTersedia;
    }

    public String getId() {
        return id;
    }

    public String getNama() {
        return nama;
    }

    public float getHarga() {
        return harga;
    }

    public String getDeskripsi() {
        return deskripsi;
    }

    public boolean getStatus() {
        return statusTersedia;
    }

    public boolean isPaket() {
        return false;
    }

    public abstract String getInfoSpesifik();

    public abstract String getTipeMenu();

    public abstract String getKodePrefix();

    public abstract String getSpesifikValue();

    public abstract String formatSpesifikDisplay(Map<String, String> satuanNameMap);

    public abstract boolean isSpesifikChanged(String originalSpesifik);

    @Override
    public String toString() {
        return id + " - " + nama + " (Rp" + String.format("%,.0f", harga) + ")";
    }
}