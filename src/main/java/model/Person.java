package main.java.model;

public abstract class Person implements Login {
    private String password;
    private boolean statusLogin;

    protected Person() {
        this("", false);
    }

    protected Person(String password) {
        this(password, false);
    }

    protected Person(String password, boolean statusLogin) {
        this.password = password != null ? password : "";
        this.statusLogin = statusLogin;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public void setPassword(String password) {
        this.password = password != null ? password : "";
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

    public abstract String getIdentifier();
    public abstract String getDisplayName();
    public abstract String getRole();
}