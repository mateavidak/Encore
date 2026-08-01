package com.example.evently.ui;

import android.graphics.Bitmap;
import android.graphics.Color;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;

/** Central QR rendering used by ticket presentation screens. */
public final class QrBitmapGenerator {
    private QrBitmapGenerator() {}
    public static Bitmap create(String content,int size){
        try{BitMatrix matrix=new MultiFormatWriter().encode(content, BarcodeFormat.QR_CODE,size,size);Bitmap bitmap=Bitmap.createBitmap(size,size,Bitmap.Config.RGB_565);for(int x=0;x<size;x++)for(int y=0;y<size;y++)bitmap.setPixel(x,y,matrix.get(x,y)?Color.BLACK:Color.WHITE);return bitmap;}catch(Exception error){return Bitmap.createBitmap(1,1,Bitmap.Config.RGB_565);}
    }
}
