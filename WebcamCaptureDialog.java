package com.library;

import com.github.sarxos.webcam.Webcam;
import com.github.sarxos.webcam.WebcamPanel;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

final class WebcamCaptureDialog {
    private WebcamCaptureDialog() {
    }

    static final class CapturedPhoto {
        final BufferedImage image;
        final byte[] jpegBytes;

        CapturedPhoto(BufferedImage image, byte[] jpegBytes) {
            this.image = image;
            this.jpegBytes = jpegBytes;
        }
    }

    /**
     * Opens a modal webcam dialog and returns the captured photo, or null if cancelled.
     */
    static CapturedPhoto capture(Component relativeTo, JLabel previewTarget) {
        Webcam webcam;
        try {
            webcam = Webcam.getDefault();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(relativeTo, "Unable to access webcam: " + ex.getMessage(), "Camera", JOptionPane.ERROR_MESSAGE);
            return null;
        }

        if (webcam == null) {
            JOptionPane.showMessageDialog(relativeTo, "No webcam detected.", "Camera", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }

        try {
            // Pick a reasonable default view size.
            Dimension[] sizes = webcam.getViewSizes();
            Dimension preferredLandscape = new Dimension(640, 480);
            Dimension preferredPortrait = new Dimension(480, 640);
            if (sizes != null && sizes.length > 0) {
                Dimension chosen = sizes[0];

                // Prefer a portrait resolution if the camera supports it.
                for (Dimension s : sizes) {
                    if (s == null) continue;
                    if (s.width == preferredPortrait.width && s.height == preferredPortrait.height) {
                        chosen = s;
                        break;
                    }
                }

                // Otherwise prefer a common landscape resolution.
                if (chosen.width != preferredPortrait.width || chosen.height != preferredPortrait.height) {
                    for (Dimension s : sizes) {
                        if (s == null) continue;
                        if (s.width == preferredLandscape.width && s.height == preferredLandscape.height) {
                            chosen = s;
                            break;
                        }
                    }
                }

                for (Dimension s : sizes) {
                    if (s == null) continue;
                    // Fallback: pick the largest available size (helps preview clarity).
                    if ((s.width * s.height) > (chosen.width * chosen.height)) {
                        chosen = s;
                    }
                }
                webcam.setViewSize(chosen);
            }
        } catch (Exception ignore) {
            // best-effort
        }

        final CapturedPhoto[] result = new CapturedPhoto[1];

        Window owner = relativeTo == null ? null : SwingUtilities.getWindowAncestor(relativeTo);
        final JDialog dialog = new JDialog(owner, "Take Photo", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

        final WebcamPanel panel = new WebcamPanel(webcam);
        panel.setMirrored(true);
        panel.setPreferredSize(new Dimension(360, 480));

        // Force portrait preview even if the webcam produces landscape frames.
        panel.setPainter(new WebcamPanel.Painter() {
            @Override
            public void paintPanel(WebcamPanel p, Graphics2D g2) {
                int w = p.getWidth();
                int h = p.getHeight();
                g2.setColor(Color.BLACK);
                g2.fillRect(0, 0, w, h);
            }

            @Override
            public void paintImage(WebcamPanel p, BufferedImage image, Graphics2D g2) {
                if (image == null) return;

                int w = p.getWidth();
                int h = p.getHeight();
                if (w <= 0 || h <= 0) return;

                int iw = image.getWidth();
                int ih = image.getHeight();
                if (iw <= 0 || ih <= 0) return;

                double scale = Math.max((double) w / (double) iw, (double) h / (double) ih);
                int sw = Math.max(1, (int) Math.ceil(iw * scale));
                int sh = Math.max(1, (int) Math.ceil(ih * scale));
                int dx = (w - sw) / 2;
                int dy = (h - sh) / 2;

                g2.drawImage(image, dx, dy, sw, sh, null);
            }
        });

        JButton captureBtn = new JButton("Capture");
        JButton cancelBtn = new JButton("Cancel");
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        btns.add(captureBtn);
        btns.add(cancelBtn);

        captureBtn.addActionListener(ev -> {
            try {
                BufferedImage img = webcam.getImage();
                if (img == null) {
                    JOptionPane.showMessageDialog(dialog, "Failed to capture image. Try again.", "Camera", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                // Make captured photo match the preview box size (cover + center-crop).
                Dimension target = ImageUtils.resolveTargetSize(previewTarget, 100, 150);
                BufferedImage previewImg = ImageUtils.coverResize(img, target.width, target.height);
                byte[] bytes = ImageUtils.toJpegBytes(previewImg != null ? previewImg : img);

                result[0] = new CapturedPhoto(previewImg != null ? previewImg : img, bytes);
                dialog.dispose();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dialog, "Capture failed: " + ex.getMessage(), "Camera", JOptionPane.ERROR_MESSAGE);
            }
        });

        cancelBtn.addActionListener(ev -> dialog.dispose());

        dialog.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                try {
                    panel.stop();
                } catch (Exception ignore) {
                }
                try {
                    webcam.close();
                } catch (Exception ignore) {
                }
            }
        });

        dialog.getContentPane().setLayout(new BorderLayout());
        dialog.getContentPane().add(panel, BorderLayout.CENTER);
        dialog.getContentPane().add(btns, BorderLayout.SOUTH);
        dialog.pack();
        dialog.setLocationRelativeTo(relativeTo);
        dialog.setVisible(true);

        return result[0];
    }
}
