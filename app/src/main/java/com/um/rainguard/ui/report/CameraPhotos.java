package com.um.rainguard.ui.report;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.UUID;

/** Files for photos taken with the camera. They stay in the app's private storage. */
final class CameraPhotos {
    private static final int LONGEST_SIDE = 1600;
    private static final int JPEG_QUALITY = 85;

    private CameraPhotos() {
    }

    static File newFile(Context context) throws IOException {
        File folder = new File(context.getFilesDir(), "report_photos");
        if (!folder.isDirectory() && !folder.mkdirs()) {
            throw new IOException("Could not create the photo folder.");
        }
        return new File(folder, UUID.randomUUID() + ".jpg");
    }

    static Uri uriFor(Context context, File file) {
        return FileProvider.getUriForFile(context, context.getPackageName() + ".photos", file);
    }

    /**
     * Makes the photo smaller, because camera photos are usually over the 2 MB limit. Saving it
     * again also removes hidden details such as the GPS position. Call from a background thread.
     */
    static void shrink(File file) throws IOException {
        String path = file.getPath();
        int degrees = rotation(path);

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, options);
        options.inSampleSize = sampleSize(options.outWidth, options.outHeight);
        options.inJustDecodeBounds = false;
        Bitmap photo = BitmapFactory.decodeFile(path, options);
        if (photo == null) throw new IOException("The camera did not save a photo.");

        float scale = Math.min(1f, (float) LONGEST_SIDE / Math.max(photo.getWidth(), photo.getHeight()));
        Matrix change = new Matrix();
        change.postScale(scale, scale);
        change.postRotate(degrees);
        Bitmap small = Bitmap.createBitmap(photo, 0, 0, photo.getWidth(), photo.getHeight(), change, true);
        try (FileOutputStream out = new FileOutputStream(file)) {
            if (!small.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) {
                throw new IOException("Could not save the photo.");
            }
        }
    }

    /** Largest power of two that keeps the photo at least as big as we need. */
    static int sampleSize(int width, int height) {
        int sample = 1;
        while (Math.max(width, height) / (sample * 2) >= LONGEST_SIDE) sample *= 2;
        return sample;
    }

    private static int rotation(String path) throws IOException {
        int orientation = new ExifInterface(path)
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        switch (orientation) {
            case ExifInterface.ORIENTATION_ROTATE_90:
                return 90;
            case ExifInterface.ORIENTATION_ROTATE_180:
                return 180;
            case ExifInterface.ORIENTATION_ROTATE_270:
                return 270;
            default:
                return 0;
        }
    }
}
