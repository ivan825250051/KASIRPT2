package main.java.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import main.java.util.FormatUtil;

public class Struk {
    private final String idTransaksi;
    private final String waktu;
    private final Kasir kasir;
    private final Pelanggan pelanggan;
    private final List<ItemPesanan> daftarPesanan;
    private final double totalHarga;
    private final int poinDidapat;
    private boolean sudahDiambil;
    private boolean poinDiterapkan;

    public Struk(Kasir kasir, Pelanggan pelanggan, List<ItemPesanan> daftarPesanan) {
        this.kasir = kasir;
        this.pelanggan = pelanggan;
        this.daftarPesanan = daftarPesanan != null ? new ArrayList<>(daftarPesanan) : new ArrayList<>();
        this.idTransaksi = "TRX-" + System.currentTimeMillis();
        this.waktu = LocalDateTime.now().format(FormatUtil.WAKTU_FORMATTER);
        this.sudahDiambil = false;
        this.poinDiterapkan = false;
        this.totalHarga = hitungTotal(this.daftarPesanan);
        this.poinDidapat = hitungPoin(this.totalHarga);
    }

    public Struk(String idTransaksi, String waktu, Kasir kasir, Pelanggan pelanggan,
            List<ItemPesanan> daftarPesanan, double totalHarga, int poinDidapat) {
        this(idTransaksi, waktu, kasir, pelanggan, daftarPesanan, totalHarga, poinDidapat, false);
    }

    public Struk(String idTransaksi, String waktu, Kasir kasir, Pelanggan pelanggan,
            List<ItemPesanan> daftarPesanan, double totalHarga, int poinDidapat, boolean sudahDiambil) {
        this.idTransaksi = idTransaksi;
        this.waktu = waktu;
        this.kasir = kasir;
        this.pelanggan = pelanggan;
        this.daftarPesanan = daftarPesanan != null ? new ArrayList<>(daftarPesanan) : new ArrayList<>();
        this.totalHarga = totalHarga;
        this.poinDidapat = poinDidapat;
        this.sudahDiambil = sudahDiambil;
        this.poinDiterapkan = true;
    }

    private double hitungTotal(List<ItemPesanan> items) {
        double total = 0.0;
        for (ItemPesanan item : items) {
            if (item != null) {
                total += item.getSubtotal();
            }
        }
        return total;
    }

    private int hitungPoin(double total) {
        if (isPelangganMember() && total > 0) {
            return (int) (total / 1000);
        }
        return 0;
    }

    public void terapkanPoinKePelanggan() {
        if (!poinDiterapkan && isPelangganMember() && poinDidapat > 0) {
            pelanggan.tambahPoin(poinDidapat);
            poinDiterapkan = true;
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
        if (daftarPesanan.isEmpty()) {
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

    public List<ItemPesanan> getDaftarPesanan() {
        return Collections.unmodifiableList(daftarPesanan);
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