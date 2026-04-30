package org.opencv.android;

import android.graphics.Bitmap;
import android.graphics.Bitmap.Config;
import org.opencv.core.CvType;
import org.opencv.core.Mat;

public class Utils {
    public static void bitmapToMat(Bitmap bitmap, Mat mat) {
        if (bitmap == null) throw new IllegalArgumentException("bitmap is null");
        if (mat == null) throw new IllegalArgumentException("mat is null");

        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int type = CvType.CV_8UC4;

        if (bitmap.getConfig() == Config.ARGB_8888) {
            type = CvType.CV_8UC4;
        } else if (bitmap.getConfig() == Config.RGB_565) {
            type = CvType.CV_8UC2;
        }

        mat.create(height, width, type);
        int[] pixels = new int[width * height];
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height);

        if (type == CvType.CV_8UC4) {
            byte[] buffer = new byte[width * height * 4];
            mat.get(0, 0, buffer);
            for (int i = 0, j = 0; i < pixels.length; i++) {
                int pixel = pixels[i];
                buffer[j++] = (byte) ((pixel >> 16) & 0xFF); // R
                buffer[j++] = (byte) ((pixel >> 8) & 0xFF);  // G
                buffer[j++] = (byte) (pixel & 0xFF);         // B
                buffer[j++] = (byte) ((pixel >> 24) & 0xFF); // A
            }
            mat.put(0, 0, buffer);
        }
    }

    public static void matToBitmap(Mat mat, Bitmap bitmap) {
        if (mat == null) throw new IllegalArgumentException("mat is null");
        if (bitmap == null) throw new IllegalArgumentException("bitmap is null");

        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int[] pixels = new int[width * height];

        if (mat.type() == CvType.CV_8UC4) {
            byte[] buffer = new byte[width * height * 4];
            mat.get(0, 0, buffer);
            for (int i = 0, j = 0; i < pixels.length; i++) {
                int r = buffer[j++] & 0xFF;
                int g = buffer[j++] & 0xFF;
                int b = buffer[j++] & 0xFF;
                int a = buffer[j++] & 0xFF;
                pixels[i] = (a << 24) | (r << 16) | (g << 8) | b;
            }
        }
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height);
    }
}
