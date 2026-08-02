package com.example.evently.data;

import java.text.NumberFormat;
import java.util.Locale;

public final class RsdFormatter {
    private RsdFormatter() {}
    public static String format(double amount){NumberFormat value=NumberFormat.getNumberInstance(new Locale("sr","RS"));value.setMinimumFractionDigits(amount%1==0?0:2);value.setMaximumFractionDigits(2);return value.format(amount)+" RSD";}
}
