package main.java.model;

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
}