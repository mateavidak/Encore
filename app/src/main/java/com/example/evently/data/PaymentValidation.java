package com.example.evently.data;

import java.util.Calendar;

/** Shared validation and normalization for card forms. */
public final class PaymentValidation {
    private PaymentValidation() {}
    public static boolean validHolder(String value){return value!=null&&value.trim().replaceAll("\\s+"," ").matches("\\p{L}+(?:[ '-]\\p{L}+)+");}
    public static boolean validCard(String value){return value!=null&&value.replace(" ","").matches("\\d{16}");}
    public static boolean futureExpiry(String value){String digits=value==null?"":value.replaceAll("\\D","");if(!digits.matches("\\d{4}"))return false;int month=Integer.parseInt(digits.substring(0,2)),year=2000+Integer.parseInt(digits.substring(2));Calendar now=Calendar.getInstance();return month>=1&&month<=12&&(year>now.get(Calendar.YEAR)||(year==now.get(Calendar.YEAR)&&month>=now.get(Calendar.MONTH)+1));}
    public static String normalizeExpiry(String value){String digits=value==null?"":value.replaceAll("\\D","");return digits.length()==4?digits.substring(0,2)+"/"+digits.substring(2):value;}
}
