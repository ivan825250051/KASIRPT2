package main.java.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;

public class Struk {
    private static final DateTimeFormatter WAKTU_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private String idTransaksi;
    private String waktu;
    private Kasir kasir;
    private Pelanggan pelanggan;
    private ArrayList<ItemPesanan> daftarPesanan;
    private double totalHarga;
    private int poinDidapat;
    private boolean sudahDiambil;

    public Struk(Kasir kasir, Pelanggan pelanggan, ArrayList<ItemPesanan> daftarPesanan) {
        this.kasir = kasir;
        this.pelanggan = pelanggan;
        this.daftarPesanan = daftarPesanan != null ? daftarPesanan : new ArrayList<>();
        this.idTransaksi = "TRX-" + System.currentTimeMillis();
        this.waktu = LocalDateTime.now().format(WAKTU_FORMATTER);
        this.sudahDiambil = false;
        calculateTotal();
        calculatePoints();
    }

    public Struk(String idTransaksi, String waktu, Kasir kasir, Pelanggan pelanggan,
            ArrayList<ItemPesanan> daftarPesanan, double totalHarga, int poinDidapat) {
        this(idTransaksi, waktu, kasir, pelanggan, daftarPesanan, totalHarga, poinDidapat, false);
    }

    public Struk(String idTransaksi, String waktu, Kasir kasir, Pelanggan pelanggan,
            ArrayList<ItemPesanan> daftarPesanan, double totalHarga, int poinDidapat, boolean sudahDiambil) {
        this.idTransaksi = idTransaksi;
        this.waktu = waktu;
        this.kasir = kasir;
        this.pelanggan = pelanggan;
        this.daftarPesanan = daftarPesanan != null ? daftarPesanan : new ArrayList<>();
        this.totalHarga = totalHarga;
        this.poinDidapat = poinDidapat;
        this.sudahDiambil = sudahDiambil;
    }

    private void calculateTotal() {
        this.totalHarga = 0;
        for (ItemPesanan item : daftarPesanan) {
            if (item != null) {
                this.totalHarga += item.getSubtotal();
            }
        }
    }

    private void calculatePoints() {
        if (isPelangganMember() && this.totalHarga > 0) {
            this.poinDidapat = (int) (this.totalHarga / 1000);
            pelanggan.tambahPoin(this.poinDidapat);
        } else {
            this.poinDidapat = 0;
        }
    }

    public boolean isPelangganMember() {
        return pelanggan != null && pelanggan.isMember();
    }

    public String getNamaKasir() {
        return (kasir != null && kasir.getUsername() != null) ? kasir.getUsername() : "-";
    }

    public String getFormattedPelanggan() {
        return pelanggan != null ? pelanggan.getFormattedPelanggan() : "Pelanggan Umum (Takeaway)";
    }

    public String getRingkasanPesanan() {
        if (daftarPesanan == null || daftarPesanan.isEmpty()) {
            return "-";
        }
        StringBuilder sb = new StringBuilder();
        for (ItemPesanan item : daftarPesanan) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(item.getNamaMenu()).append(" x").append(item.getJumlah());
        }
        return sb.toString();
    }

    public String getIdTransaksi() {
        return idTransaksi;
    }

    public String getWaktu() {
        return waktu;
    }

    public Kasir getKasir() {
        return kasir;
    }

    public Pelanggan getPelanggan() {
        return pelanggan;
    }

    public ArrayList<ItemPesanan> getDaftarPesanan() {
        return daftarPesanan;
    }

    public double getTotalHarga() {
        return totalHarga;
    }

    public int getPoinDidapat() {
        return poinDidapat;
    }

    public boolean isSudahDiambil() {
        return sudahDiambil;
    }

    public void setSudahDiambil(boolean sudahDiambil) {
        this.sudahDiambil = sudahDiambil;
    }
}