package main.java.model;

public class Voucher {
    private String kodeVoucher;
    private Menu menu;
    private boolean isUsed;
    private Pelanggan pelanggan;

    public Voucher(String kodeVoucher, Menu menu) {
        this(kodeVoucher, menu, false, null);
    }

    public Voucher(String kodeVoucher, Menu menu, boolean isUsed) {
        this(kodeVoucher, menu, isUsed, null);
    }

    public Voucher(String kodeVoucher, Menu menu, Pelanggan pelanggan) {
        this(kodeVoucher, menu, false, pelanggan);
    }

    public Voucher(String kodeVoucher, Menu menu, boolean isUsed, Pelanggan pelanggan) {
        this.kodeVoucher = kodeVoucher;
        this.menu = menu;
        this.isUsed = isUsed;
        this.pelanggan = pelanggan;
    }

    public void pakaiVoucher() {
        this.isUsed = true;
    }

    public boolean isAvailable() {
        return !isUsed;
    }

    public String getKodeVoucher() {
        return kodeVoucher;
    }

    public void setKodeVoucher(String kodeVoucher) {
        this.kodeVoucher = kodeVoucher;
    }

    public Menu getMenu() {
        return menu;
    }

    public void setMenu(Menu menu) {
        this.menu = menu;
    }

    public boolean getIsUsed() {
        return isUsed;
    }

    public void setIsUsed(boolean isUsed) {
        this.isUsed = isUsed;
    }

    public Pelanggan getPelanggan() {
        return pelanggan;
    }

    public void setPelanggan(Pelanggan pelanggan) {
        this.pelanggan = pelanggan;
    }

    public String getIdPelanggan() {
        return pelanggan != null ? pelanggan.getIdPelanggan() : null;
    }

    public String getNamaMenu() {
        return menu != null ? menu.getNama() : "-";
    }
}