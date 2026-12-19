package com.example.texturemapping;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.io.IOException;
import java.io.InputStream;

/**
 * Bounds-first sampled bitmap decoding for a selected content URI.
 * Call decode() on a worker thread. This class makes no OpenGL calls.
 */
public final class TextureBitmapDecoder {
    private TextureBitmapDecoder() { }

    public static Bitmap decode(
            ContentResolver resolver,
            Uri uri,
            int maxDimension
    ) throws IOException {
        if (resolver == null || uri == null || maxDimension <= 0) {
            throw new IllegalArgumentException("resolver, uri and positive maxDimension are required");
        }

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;

        try (InputStream input = resolver.openInputStream(uri)) {
            if (input == null) {
                throw new IOException("The selected image could not be opened");
            }
            BitmapFactory.decodeStream(input, null, bounds);
        }

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("The selected document is not a decodable bitmap");
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = calculateInSampleSize(
                bounds.outWidth,
                bounds.outHeight,
                maxDimension
        );
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        options.inScaled = false;

        try (InputStream input = resolver.openInputStream(uri)) {
            if (input == null) {
                throw new IOException("The selected image could not be reopened");
            }
            Bitmap bitmap = BitmapFactory.decodeStream(input, null, options);
            if (bitmap == null) {
                throw new IOException("Bitmap decoding failed");
            }
            return bitmap;
        }
    }

    static int calculateInSampleSize(int width, int height, int maxDimension) {
        if (width <= 0 || height <= 0 || maxDimension <= 0) {
            throw new IllegalArgumentException("image dimensions and maximum must be positive");
        }

        int sample = 1;
        while (Math.max(width / sample, height / sample) > maxDimension
                && sample <= (1 << 29)) {
            sample *= 2;
        }
        return sample;
    }
}
