package com.library;

import javax.swing.*;
import javax.swing.border.Border;
import java.awt.*;
import java.awt.print.Printable;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;

final class StickerPrinter {
    private StickerPrinter() {
    }

    static void printSticker(Component parent, JComponent sticker) {
        PrinterJob job = PrinterJob.getPrinterJob();
        job.setJobName("Sticker");

        job.setPrintable((graphics, pageFormat, pageIndex) -> {
            if (pageIndex > 0) return Printable.NO_SUCH_PAGE;

            Graphics2D g2 = (Graphics2D) graphics;
            g2.translate(pageFormat.getImageableX(), pageFormat.getImageableY());

            Dimension preferred = sticker.getPreferredSize();
            Dimension original = sticker.getSize();
            if (original.width <= 0 || original.height <= 0) {
                sticker.setSize(preferred);
            }

            double targetPoints = 72.0; // ~1 inch
            double stickerW = sticker.getWidth() > 0 ? sticker.getWidth() : preferred.width;
            double stickerH = sticker.getHeight() > 0 ? sticker.getHeight() : preferred.height;
            if (stickerW <= 0) stickerW = 1;
            if (stickerH <= 0) stickerH = 1;

            double scale = Math.min(targetPoints / stickerW, targetPoints / stickerH);

            double x = Math.max(0, (pageFormat.getImageableWidth() - targetPoints) / 2.0);
            double y = Math.max(0, (pageFormat.getImageableHeight() - targetPoints) / 2.0);
            g2.translate(x, y);

            // Print content scaled to 1x1 inch, but draw the border in page coordinates
            // so it stays at least ~0.5mm thick on paper.
            Border oldBorder = sticker.getBorder();
            try {
                sticker.setBorder(null);
                Graphics2D gContent = (Graphics2D) g2.create();
                gContent.scale(scale, scale);
                sticker.printAll(gContent);
                gContent.dispose();
            } finally {
                sticker.setBorder(oldBorder);
            }

            // 0.5mm ~= 1.417pt at 72pt/in
            g2.setColor(Color.BLACK);
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawRect(0, 0, (int) Math.round(targetPoints), (int) Math.round(targetPoints));

            sticker.setSize(original);
            return Printable.PAGE_EXISTS;
        });

        if (!job.printDialog()) return;
        try {
            job.print();
        } catch (PrinterException ex) {
            JOptionPane.showMessageDialog(parent, "Print failed: " + ex.getMessage(), "Print Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
