package com.example.evently.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import com.example.evently.R;
import java.text.DateFormatSymbols;
import java.util.Calendar;
import java.util.Locale;
import java.util.function.Consumer;

/** Shared day/month/year chooser used by event and ticket lists. */
public final class DateFilterDialog {
    private DateFilterDialog() {}
    public static void show(Activity activity, Consumer<String> selected) {
        String[] choices={activity.getString(R.string.date_filter_day),activity.getString(R.string.date_filter_month),activity.getString(R.string.date_filter_year),activity.getString(R.string.date_filter_clear)};
        new AlertDialog.Builder(activity).setTitle(R.string.date_filter_title).setItems(choices,(dialog,which)->{
            if(which==0)showDay(activity,selected);else if(which==1)showMonth(activity,selected);else if(which==2)showYear(activity,0,selected);else selected.accept("");
        }).show();
    }
    private static void showDay(Activity activity,Consumer<String> selected){Calendar now=Calendar.getInstance();new DatePickerDialog(activity,(view,year,month,day)->selected.accept(String.format(Locale.US,"%02d/%02d/%04d",day,month+1,year)),now.get(Calendar.YEAR),now.get(Calendar.MONTH),now.get(Calendar.DAY_OF_MONTH)).show();}
    private static void showMonth(Activity activity,Consumer<String> selected){String[] source=new DateFormatSymbols(Locale.getDefault()).getMonths();String[] months=new String[12];System.arraycopy(source,0,months,0,12);new AlertDialog.Builder(activity).setTitle(R.string.date_filter_month).setItems(months,(dialog,month)->showYear(activity,month+1,selected)).show();}
    private static void showYear(Activity activity,int month,Consumer<String> selected){int current=Calendar.getInstance().get(Calendar.YEAR);String[] years=new String[13];for(int i=0;i<years.length;i++)years[i]=String.valueOf(current-2+i);new AlertDialog.Builder(activity).setTitle(R.string.date_filter_year).setItems(years,(dialog,which)->selected.accept(month==0?years[which]:String.format(Locale.US,"%02d/%s",month,years[which]))).show();}
}
