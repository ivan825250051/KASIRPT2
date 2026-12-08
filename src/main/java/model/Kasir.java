package main.java.model;

public class Kasir extends Person implements Login {
    private String username;
    private boolean statusLogin;
    private boolean isPengelola;

    public Kasir(String username, String password, boolean statusLogin, boolean isPengelola) {
        super(password);
        this.username = username;
        this.statusLogin = statusLogin;
        this.isPengelola = isPengelola;
    }

    public Kasir(String username, String password, boolean statusLogin) {
        this(username, password, statusLogin, false);
    }

    public Kasir(String username) {
        super("");
        this.username = username;
    }

    public Kasir() {
        super("");
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getUsername() {
        return username;
    }

    public void setPengelola(boolean isPengelola) {
        this.isPengelola = isPengelola;
    }

    public boolean getIsPengelola() {
        return isPengelola;
    }

    @Override
    public String getIdentifier() {
        return username;
    }

    @Override
    public String getDisplayName() {
        return username;
    }

    @Override
    public String getRole() {
        return isPengelola ? "PENGELOLA" : "KASIR";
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
}