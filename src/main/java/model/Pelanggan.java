package main.java.model;

public class Pelanggan extends Person implements Login {
    private String idPelanggan;
    private String nama;
    private int noMeja;
    private int poin;
    private int akumulasiPoin;
    private boolean statusLogin;

    public Pelanggan(String nama, int noMeja) {
        this("-", nama, "", noMeja, 0, 0);
    }

    public Pelanggan(String idPelanggan, String nama, int poin, int akumulasiPoin) {
        this(idPelanggan, nama, "", 0, poin, akumulasiPoin);
    }

    public Pelanggan(String idPelanggan, String nama, int noMeja, int poin, int akumulasiPoin) {
        this(idPelanggan, nama, "", noMeja, poin, akumulasiPoin);
    }

    public Pelanggan(String idPelanggan, String nama, String password, int noMeja, int poin, int akumulasiPoin) {
        super(password);
        this.idPelanggan = idPelanggan;
        this.nama = nama;
        this.noMeja = noMeja;
        this.poin = poin;
        this.akumulasiPoin = akumulasiPoin;
        this.statusLogin = false;
    }

    public boolean isMember() {
        return idPelanggan != null
                && !idPelanggan.trim().isEmpty()
                && !"-".equals(idPelanggan.trim());
    }

    public void tambahPoin(int poinTambahan) {
        if (poinTambahan > 0) {
            this.poin += poinTambahan;
            this.akumulasiPoin += poinTambahan;
        }
    }

    public String getFormattedPelanggan() {
        String displayNama = (nama != null && !nama.isEmpty()) ? nama : "Pelanggan Umum";
        if (noMeja > 0) {
            return displayNama + " (Meja " + noMeja + ")";
        }
        return displayNama + " (Takeaway)";
    }

    public void setIdPelanggan(String idPelanggan) {
        this.idPelanggan = idPelanggan;
    }

    public void setNama(String nama) {
        this.nama = nama;
    }

    public void setNoMeja(int noMeja) {
        this.noMeja = noMeja;
    }

    public void setPoin(int poin) {
        this.poin = poin;
    }

    public void setAkumulasiPoin(int akumulasiPoin) {
        this.akumulasiPoin = akumulasiPoin;
    }

    public String getIdPelanggan() {
        return idPelanggan;
    }

    public String getNama() {
        return nama;
    }

    public int getNoMeja() {
        return noMeja;
    }

    public int getPoin() {
        return poin;
    }

    public int getAkumulasiPoin() {
        return akumulasiPoin;
    }

    @Override
    public String getIdentifier() {
        return idPelanggan;
    }

    @Override
    public String getDisplayName() {
        return nama;
    }

    @Override
    public String getRole() {
        return isMember() ? "MEMBER" : "NON_MEMBER";
    }

    @Override
    public void setPassword(String password) {
        super.setPassword(password);
    }

    @Override
    public String getPassword() {
        return super.getPassword();
    }

    @Override
    public boolean prosesLogin() {
        this.statusLogin = true;
        return true;
    }

    @Override
    public void setStatusLogin(boolean statusLogin) {
        this.statusLogin = statusLogin;
    }

    @Override
    public boolean getStatusLogin() {
        return statusLogin;
    }

    @Override
    public String toString() {
        return idPelanggan + " - " + nama + " (Poin: " + poin + ")";
    }
}