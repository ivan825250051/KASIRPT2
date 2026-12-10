package main.java.controller;

public enum RiwayatViewMode {
    KASIR_RIWAYAT(
            "RIWAYAT TRANSAKSI",
            "Daftar transaksi yang Anda layani",
            "Belum ada data riwayat struk transaksi untuk akun kasir Anda"),
    KELOLA_TRANSAKSI(
            "KELOLA TRANSAKSI KASIR",
            "Daftar seluruh transaksi dari masing-masing kasir",
            "Tidak ada data transaksi kasir yang ditemukan"),
    MEMBER_RIWAYAT(
            "RIWAYAT PESANAN SAYA",
            "Daftar seluruh riwayat pesanan Anda sebagai member",
            "Belum ada riwayat pesanan untuk akun member Anda");

    private final String title;
    private final String subtitle;
    private final String emptyMessage;

    RiwayatViewMode(String title, String subtitle, String emptyMessage) {
        this.title = title;
        this.subtitle = subtitle;
        this.emptyMessage = emptyMessage;
    }

    public String getTitle() {
        return title;
    }

    public String getSubtitle() {
        return subtitle;
    }

    public String getEmptyMessage() {
        return emptyMessage;
    }
}