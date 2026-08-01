package com.example.evently.ui;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import java.util.Calendar;

public final class CalendarFilterState {
    public AlertDialog dialog;
    public EditText target;
    public TextView back, title;
    public LinearLayout content;
    public Calendar calendar;
    public int filterScope, level;
}
