package com.library;

import java.awt.*;
import java.io.InputStream;

public final class FontUtils {
    private FontUtils() {}

    /**
     * Attempts to load a TrueType font from the classpath (resourcePath) or filesystem.
     * Returns a derived font at the requested size, or null if loading fails.
     *
     * Example resourcePath: "fonts/Inter-Regular.ttf" placed under src/main/resources.
     */
    public static Font getFont(String resourcePath, float size) {
        if (resourcePath == null || resourcePath.isBlank()) return null;
        try {
            // Try classpath resource first
            InputStream is = FontUtils.class.getClassLoader().getResourceAsStream(resourcePath);
            if (is != null) {
                try (InputStream nis = is) {
                    Font f = Font.createFont(Font.TRUETYPE_FONT, nis);
                    return f.deriveFont(size);
                }
            }
        } catch (Exception ignore) {}

        try {
            // Try loading directly from file path as a fallback
            Font f = Font.createFont(Font.TRUETYPE_FONT, new java.io.File(resourcePath));
            return f.deriveFont(size);
        } catch (Exception ignore) {}

        return null;
    }
}
