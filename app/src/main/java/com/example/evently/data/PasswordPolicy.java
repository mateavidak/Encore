package com.example.evently.data;

public final class PasswordPolicy {
    private PasswordPolicy() {}
    public static boolean isStrong(String value){return value!=null&&value.length()>=14&&value.matches(".*[a-z].*")&&value.matches(".*[A-Z].*")&&value.matches(".*\\d.*")&&value.matches(".*[^a-zA-Z0-9].*");}
}
