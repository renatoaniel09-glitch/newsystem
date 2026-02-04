package com.library;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

final class PhotoPreviewUtils {
    private PhotoPreviewUtils() {
    }

    static void setCoverPreview(JLabel target, BufferedImage img, int defaultWidth, int defaultHeight) {
        if (target == null) return;
        if (img == null) {
            target.setIcon(null);
            return;
        }

        Dimension targetSize = ImageUtils.resolveTargetSize(target, defaultWidth, defaultHeight);
        BufferedImage scaled = ImageUtils.coverResize(img, targetSize.width, targetSize.height);
        if (scaled == null) {
            target.setIcon(null);
            return;
        }
        target.setIcon(new ImageIcon(scaled));
    }
}
