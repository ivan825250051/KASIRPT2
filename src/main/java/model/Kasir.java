package main.java.model;

public class Kasir extends Person {
    private String username;
    private boolean isPengelola;

    public Kasir(String username, String password, boolean statusLogin, boolean isPengelola) {
        super(password, statusLogin);
        this.username = username;
        this.isPengelola = isPengelola;
    }

    public Kasir(String username, String password, boolean statusLogin) {
        this(username, password, statusLogin, false);
    }

    public Kasir(String username) {
        super("", false);
        this.username = username;
    }

    public Kasir() {
        super("", false);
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
}