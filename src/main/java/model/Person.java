package main.java.model;

public abstract class Person {
    private String password;

    protected Person() {
        this.password = "";
    }

    protected Person(String password) {
        this.password = password != null ? password : "";
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password != null ? password : "";
    }

    public abstract String getIdentifier();
    public abstract String getDisplayName();
    public abstract String getRole();
}