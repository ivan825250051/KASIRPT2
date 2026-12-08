package main.java.model;

public class ItemPesanan {
    private Menu menu;
    private int jumlah;
    private double subtotal;

    public ItemPesanan(Menu menu, int jumlah) {
        this.menu = menu;
        this.jumlah = jumlah;
        this.subtotal = menu != null ? menu.getHarga() * jumlah : 0.0;
    }

    public Menu getMenu() {
        return menu;
    }

    public String getNamaMenu() {
        return menu != null && menu.getNama() != null ? menu.getNama() : "Item Menu";
    }

    public double getHargaSatuan() {
        return menu != null ? menu.getHarga() : 0.0;
    }

    public int getJumlah() {
        return jumlah;
    }

    public double getSubtotal() {
        return subtotal;
    }

    public boolean isGratis() {
        return Math.round(subtotal) == 0 || getNamaMenu().toLowerCase().contains("voucher");
    }
}