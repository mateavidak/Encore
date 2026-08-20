package com.example.evently.data;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

public final class EventImageCodec {
    private static final int MAX_DIMENSION = 1200;
    private static final int MAX_BYTES = 500000;

    private EventImageCodec() {}

    public static String encode(ContentResolver resolver, Uri uri) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = resolver.openInputStream(uri)) {
            BitmapFactory.decodeStream(input, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw new IllegalArgumentException();
        int sample = 1;
        while (bounds.outWidth / sample > MAX_DIMENSION * 2 || bounds.outHeight / sample > MAX_DIMENSION * 2) sample *= 2;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        Bitmap source;
        try (InputStream input = resolver.openInputStream(uri)) {
            source = BitmapFactory.decodeStream(input, null, options);
        }
        if (source == null) throw new IllegalArgumentException();
        float scale = Math.min(1f, Math.min((float) MAX_DIMENSION / source.getWidth(), (float) MAX_DIMENSION / source.getHeight()));
        Bitmap bitmap = scale < 1f ? Bitmap.createScaledBitmap(source, Math.round(source.getWidth() * scale), Math.round(source.getHeight() * scale), true) : source;
        if (bitmap != source) source.recycle();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        int quality = 82;
        do {
            output.reset();
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output);
            quality -= 7;
        } while (output.size() > MAX_BYTES && quality >= 33);
        bitmap.recycle();
        if (output.size() > MAX_BYTES) throw new IllegalArgumentException();
        return "data:image/jpeg;base64," + Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP);
    }
}
