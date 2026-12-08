package main.java.model;

public interface Login {
    void setPassword(String password);
    void setStatusLogin(boolean statusLogin);
    String getPassword();
    boolean prosesLogin();
    boolean getStatusLogin();
}