package com.library;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import java.io.File;

public class BibliographyPanel extends JPanel {
    private final JTextField titleField = new JTextField(30);
    private final JTextField authorField = new JTextField(30);
    private final JTextField yearField = new JTextField(8);
    private final JTextField publisherField = new JTextField(30);
    private final JTextArea notesArea = new JTextArea(6, 40);
    private final JLabel photoPreview = new JLabel();
    private File photoFile;

    // private final JPanel form;
    // private final JPanel actions;
    private Runnable onCloseCallback;

    public void showForm(boolean show) {
        // form.setVisible(show);
        // actions.setVisible(show);
        // revalidate();
        // repaint();
    }

    public void setOnClose(Runnable onCloseCallback) {
        this.onCloseCallback = onCloseCallback;
    }

    private void clearFields() {
        titleField.setText(""); authorField.setText(""); yearField.setText(""); publisherField.setText(""); notesArea.setText(""); photoPreview.setIcon(null); photoFile = null;
    }

    private void onEditPhotos(ActionEvent e) {
        JFileChooser fc = new JFileChooser();
        fc.setFileSelectionMode(JFileChooser.FILES_ONLY);
        int r = fc.showOpenDialog(this);
        if (r == JFileChooser.APPROVE_OPTION) {
            photoFile = fc.getSelectedFile();
            try {
                BufferedImage img = ImageIO.read(photoFile);
                if (img != null) {
                    Dimension targetSize = ImageUtils.resolveTargetSize(photoPreview, 140, 180);
                    BufferedImage scaled = ImageUtils.coverResize(img, targetSize.width, targetSize.height);
                    photoPreview.setIcon(scaled == null ? null : new ImageIcon(scaled));
                }
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Failed to load image: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }
}
