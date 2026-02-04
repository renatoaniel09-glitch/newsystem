package com.library;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

final class ImageUtils {
    private ImageUtils() {
    }

    static Dimension resolveTargetSize(Component target, int defaultWidth, int defaultHeight) {
        int w = target == null ? 0 : target.getWidth();
        int h = target == null ? 0 : target.getHeight();

        if (w <= 0 || h <= 0) {
            Dimension pref = target == null ? null : target.getPreferredSize();
            if (pref != null) {
                w = pref.width;
                h = pref.height;
            }
        }

        w = w > 0 ? w : defaultWidth;
        h = h > 0 ? h : defaultHeight;

        return new Dimension(Math.max(1, w), Math.max(1, h));
    }

    /**
     * Scales an image to fill the target area ("cover") and crops overflow, centered.
     * Output is exactly targetWidth x targetHeight.
     */
    static BufferedImage coverResize(BufferedImage src, int targetWidth, int targetHeight) {
        if (src == null) return null;
        int iw = src.getWidth();
        int ih = src.getHeight();
        if (iw <= 0 || ih <= 0) return null;

        int tw = Math.max(1, targetWidth);
        int th = Math.max(1, targetHeight);

        double scale = Math.max((double) tw / (double) iw, (double) th / (double) ih);
        int sw = Math.max(1, (int) Math.ceil(iw * scale));
        int sh = Math.max(1, (int) Math.ceil(ih * scale));

        int dx = (tw - sw) / 2;
        int dy = (th - sh) / 2;

        BufferedImage out = new BufferedImage(tw, th, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, tw, th);
            g.drawImage(src, dx, dy, sw, sh, null);
        } finally {
            g.dispose();
        }

        return out;
    }

    static byte[] toJpegBytes(BufferedImage img) throws Exception {
        if (img == null) return null;
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            boolean ok = ImageIO.write(img, "jpg", baos);
            if (!ok) {
                throw new IllegalStateException("No JPEG writer available");
            }
            return baos.toByteArray();
        }
    }

    static BufferedImage rotate90Clockwise(BufferedImage src) {
        if (src == null) return null;
        int w = src.getWidth();
        int h = src.getHeight();
        if (w <= 0 || h <= 0) return null;

        BufferedImage out = new BufferedImage(h, w, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, h, w);
            g.translate(h, 0);
            g.rotate(Math.PI / 2);
            g.drawImage(src, 0, 0, null);
        } finally {
            g.dispose();
        }

        return out;
    }

    static BufferedImage rotate90CounterClockwise(BufferedImage src) {
        if (src == null) return null;
        int w = src.getWidth();
        int h = src.getHeight();
        if (w <= 0 || h <= 0) return null;

        BufferedImage out = new BufferedImage(h, w, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, h, w);
            g.translate(0, w);
            g.rotate(-Math.PI / 2);
            g.drawImage(src, 0, 0, null);
        } finally {
            g.dispose();
        }

        return out;
    }
}
