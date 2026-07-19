package com.example.evently;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.util.HashSet;
import java.util.Set;

public class SeatMapView extends View {
    public interface OnSeatSelectionChangedListener {
        void onSeatSelectionChanged(Set<Integer> selectedSeats);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Set<Integer> occupiedSeats = new HashSet<>();
    private final Set<Integer> selectedSeats = new HashSet<>();
    private int capacity;
    private int columns = 16;
    private int seatSize;
    private int gap;
    private int topPadding;
    private int currentPage;
    private int rowsPerPage = 12;
    private int firstZoneRow;
    private int zoneRowCount;
    private int firstVisibleColumn;
    private int visibleColumnCount = 16;
    private OnSeatSelectionChangedListener listener;

    public SeatMapView(Context context, AttributeSet attrs) {
        super(context, attrs);
        gap = dp(9);
        seatSize = dp(30);
        topPadding = dp(10);
        paint.setTextAlign(Paint.Align.CENTER);
        setBackgroundColor(0x00FFFFFF);
    }

    public void configure(int capacity, Set<Integer> occupiedSeats,
                          OnSeatSelectionChangedListener listener) {
        this.capacity = Math.max(0, capacity);
        this.occupiedSeats.clear();
        this.occupiedSeats.addAll(occupiedSeats);
        this.selectedSeats.clear();
        this.currentPage = 0;
        this.firstZoneRow = 0;
        this.zoneRowCount = getTotalRows();
        this.firstVisibleColumn = 0;
        this.visibleColumnCount = columns;
        this.listener = listener;
        requestLayout();
        invalidate();
    }

    public int rowForSeat(int seatIndex) {
        return seatIndex / columns + 1;
    }

    public int numberInRow(int seatIndex) {
        return seatIndex % columns + 1;
    }

    public int zoneForSeat(int seatIndex) {
        int rows = Math.max(1, (int) Math.ceil(capacity / (double) columns));
        int row = seatIndex / columns;
        return Math.min(2, (row * 3) / rows);
    }

    public int getPageCount() {
        return Math.max(1, (int) Math.ceil(zoneRowCount / (double) rowsPerPage));
    }

    public int getCurrentPage() {
        return currentPage;
    }

    public int getFirstVisibleRow() {
        return firstZoneRow + currentPage * rowsPerPage + 1;
    }

    public int getLastVisibleRow() {
        return Math.min(firstZoneRow + zoneRowCount,
                firstZoneRow + (currentPage + 1) * rowsPerPage);
    }

    public void setPage(int page) {
        currentPage = Math.max(0, Math.min(getPageCount() - 1, page));
        requestLayout();
        invalidate();
    }

    public void showZone(int zone) {
        int totalRows = getTotalRows();
        int firstBoundary = (int) Math.ceil(totalRows / 3d);
        int secondBoundary = (int) Math.ceil(totalRows * 2 / 3d);
        firstZoneRow = zone == 0 ? 0 : zone == 1 ? firstBoundary : secondBoundary;
        int endRow = zone == 0 ? firstBoundary : zone == 1 ? secondBoundary : totalRows;
        zoneRowCount = Math.max(1, endRow - firstZoneRow);
        rowsPerPage = zoneRowCount;
        currentPage = 0;
        requestLayout();
        invalidate();
    }

    public void showRows(int startRow, int endRow) {
        firstZoneRow = Math.max(0, startRow - 1);
        zoneRowCount = Math.max(1, endRow - startRow + 1);
        rowsPerPage = zoneRowCount;
        currentPage = 0;
        requestLayout();
        invalidate();
    }

    public void showColumns(int section) {
        int sideCount = columns / 3;
        firstVisibleColumn = section == 0 ? 0 : section == 1 ? sideCount : columns - sideCount;
        visibleColumnCount = section == 1 ? columns - sideCount * 2 : sideCount;
        requestLayout();
        invalidate();
    }

    public void setSelectedSeats(Set<Integer> seats) {
        selectedSeats.clear();
        for (int seat : seats) {
            if (seat >= 0 && seat < capacity && !occupiedSeats.contains(seat)) {
                selectedSeats.add(seat);
            }
        }
        invalidate();
        if (listener != null) listener.onSeatSelectionChanged(new HashSet<>(selectedSeats));
    }

    public int getTotalRows() {
        return Math.max(1, (int) Math.ceil(capacity / (double) columns));
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int rows = Math.min(rowsPerPage, zoneRowCount - currentPage * rowsPerPage);
        int contentWidth = dp(52) + visibleColumnCount * seatSize
                + Math.max(0, visibleColumnCount - 1) * gap;
        int requestedWidth = MeasureSpec.getSize(widthMeasureSpec);
        int width = Math.max(contentWidth, requestedWidth);
        int height = topPadding + rows * (seatSize + gap) + dp(16);
        setMeasuredDimension(width, height);
    }

    private float seatStartX() {
        return dp(44);
    }

    private float seatStep() {
        if (visibleColumnCount <= 1) return 0;
        float usableWidth = getMeasuredWidth() - seatStartX() - dp(14) - seatSize;
        return usableWidth / (visibleColumnCount - 1);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int totalRows = getTotalRows();
        int visibleRows = Math.min(rowsPerPage, zoneRowCount - currentPage * rowsPerPage);
        int firstRow = firstZoneRow + currentPage * rowsPerPage;
        int zoneOneEnd = (int) Math.ceil(totalRows / 3d);
        int zoneTwoEnd = (int) Math.ceil(totalRows * 2 / 3d);
        for (int localRow = 0; localRow < visibleRows; localRow++) {
            int row = firstRow + localRow;
            if (row == zoneOneEnd || row == zoneTwoEnd) {
                paint.setColor(0xFFE4D7F8);
                canvas.drawLine(0, topPadding + localRow * (seatSize + gap) - gap / 2f,
                        getMeasuredWidth(), topPadding + localRow * (seatSize + gap) - gap / 2f, paint);
            }
            for (int localColumn = 0; localColumn < visibleColumnCount; localColumn++) {
                int column = firstVisibleColumn + localColumn;
                int index = row * columns + column;
                if (index >= capacity) {
                    break;
                }
                float left = seatStartX() + localColumn * seatStep();
                float top = topPadding + localRow * (seatSize + gap);
                paint.setColor(occupiedSeats.contains(index)
                        ? 0xFFB9B2C8
                        : selectedSeats.contains(index) ? 0xFF7C3AED : 0xFFDCC8FA);
                canvas.drawRoundRect(left, top, left + seatSize, top + seatSize,
                        dp(8), dp(8), paint);
                paint.setColor(occupiedSeats.contains(index) || selectedSeats.contains(index)
                        ? 0xFFFFFFFF : 0xFF24164D);
                paint.setTextSize(dp(9));
                paint.setTypeface(Typeface.DEFAULT_BOLD);
                canvas.drawText(String.valueOf(column + 1), left + seatSize / 2f,
                        top + seatSize / 2f - (paint.ascent() + paint.descent()) / 2f, paint);
            }
            paint.setColor(0xFF6E6292);
            paint.setTextSize(dp(10));
            paint.setTypeface(Typeface.DEFAULT);
            canvas.drawText(String.valueOf(row + 1), dp(13),
                    topPadding + localRow * (seatSize + gap) + seatSize / 2f
                            - (paint.ascent() + paint.descent()) / 2f, paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() != MotionEvent.ACTION_UP) {
            return true;
        }
        int localColumn = visibleColumnCount <= 1 ? 0
                : Math.round((event.getX() - seatStartX()) / seatStep());
        int localRow = (int) ((event.getY() - topPadding) / (seatSize + gap));
        if (localColumn < 0 || localColumn >= visibleColumnCount
                || localRow < 0 || localRow >= rowsPerPage) {
            return true;
        }
        int column = firstVisibleColumn + localColumn;
        int row = firstZoneRow + currentPage * rowsPerPage + localRow;
        int index = row * columns + column;
        if (index >= capacity || occupiedSeats.contains(index)) {
            return true;
        }
        if (!selectedSeats.remove(index)) {
            selectedSeats.add(index);
        }
        invalidate();
        if (listener != null) {
            listener.onSeatSelectionChanged(new HashSet<>(selectedSeats));
        }
        return true;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
