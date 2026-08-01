package com.example.evently.data;

/** Password requirements shared by registration and account editing. */
public final class PasswordPolicy {
    private PasswordPolicy() {}
    public static boolean isStrong(String value){return value!=null&&value.length()>=14&&value.matches(".*[a-z].*")&&value.matches(".*[A-Z].*")&&value.matches(".*\\d.*")&&value.matches(".*[^a-zA-Z0-9].*");}
}
