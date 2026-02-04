package com.library;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.FileWriter;
import java.io.File;
import java.util.List;

public final class ReportsHelpers {
    private ReportsHelpers() {}

    public static String escapeCsv(String s) {
        if (s == null) return "";
        boolean needsQuotes = s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r");
        if (!needsQuotes) return s;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    public static String safeText(Object v) {
        return v == null ? "" : v.toString();
    }

    public static void appendField(StringBuilder sb, String label, Object value) {
        sb.append(String.format("%-16s %s%n", label + ":", safeText(value)));
    }

    public static void setPhotoLabel(JLabel target, byte[] bytes) {
        if (target == null) return;
        if (bytes == null || bytes.length == 0) {
            target.setIcon(null);
            target.setText("No photo");
            return;
        }
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
            if (img == null) {
                target.setIcon(null);
                target.setText("No photo");
                return;
            }
            Dimension targetSize = ImageUtils.resolveTargetSize(target, 160, 200);
            BufferedImage scaled = ImageUtils.coverResize(img, targetSize.width, targetSize.height);
            if (scaled == null) {
                target.setIcon(null);
                target.setText("No photo");
                return;
            }
            target.setText(null);
            target.setIcon(new ImageIcon(scaled));
        } catch (Exception ex) {
            target.setIcon(null);
            target.setText("No photo");
        }
    }

    public static void showDetailsDialog(Accession a, AccessionDao dao, String currentTableName, Component parent) {
        if (a == null) return;

        StringBuilder sb = new StringBuilder();
        appendField(sb, "Accession No", a.accessionNo);
        appendField(sb, "Date", a.dateReceived == null ? "" : a.dateReceived.toString());
        appendField(sb, "Title", a.title);
        appendField(sb, "Author", a.author);
        appendField(sb, "Subject", a.subject);
        appendField(sb, "Call No", a.callNo);
        appendField(sb, "Edition", a.edition);
        appendField(sb, "Volume", a.vols);
        appendField(sb, "Pages", a.pages);
        appendField(sb, "Fund Source", a.sourceOfFund);
        appendField(sb, "Price", a.price);
        appendField(sb, "Publisher", a.publisher);
        appendField(sb, "Year", a.pubYear);
        appendField(sb, "ISBN", a.isbn);
        appendField(sb, "Location", a.location);
        appendField(sb, "Copies", a.copies);
        appendField(sb, "Penalty", a.penalty);
        appendField(sb, "Strand", a.strand);
        appendField(sb, "Grade", a.grade);
        appendField(sb, "Quarter", a.quarter);
        appendField(sb, "Copyright", a.copyright);
        appendField(sb, "Remarks", a.remarks);
        appendField(sb, "Edu Level", a.educationLevel);

        JTextArea ta = new JTextArea(sb.toString());
        ta.setEditable(false);
        ta.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 10));

        Font baseFont = UIManager.getFont("TextArea.font");
        int fontSize = baseFont == null ? 13 : baseFont.getSize();
        Font preferred = new Font("Consolas", Font.PLAIN, fontSize);
        if (preferred.getFamily() == null || "Dialog".equalsIgnoreCase(preferred.getFamily())) {
            preferred = new Font(Font.MONOSPACED, Font.PLAIN, fontSize);
        }
        ta.setFont(preferred);
        ta.setLineWrap(true);
        ta.setWrapStyleWord(true);
        ta.setCaretPosition(0);
        JScrollPane sp = new JScrollPane(ta);

        JLabel photo1 = new JLabel("No photo", SwingConstants.CENTER);
        JLabel photo2 = new JLabel("No photo", SwingConstants.CENTER);
        Dimension previewSize = new Dimension(160, 200);
        for (JLabel l : new JLabel[]{photo1, photo2}) {
            l.setPreferredSize(previewSize);
            l.setMinimumSize(previewSize);
            l.setMaximumSize(previewSize);
            l.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        }

        try {
            if (a.accessionId != null) {
                try {
                    byte[][] photos = dao.findPhotosByIdFromTable(currentTableName, a.accessionId);
                    if (photos != null) {
                        setPhotoLabel(photo1, photos.length > 0 ? photos[0] : null);
                        setPhotoLabel(photo2, photos.length > 1 ? photos[1] : null);
                    }
                } catch (Exception ex) {
                    byte[] p1 = dao.findPhotoByIdFromTable(currentTableName, a.accessionId);
                    setPhotoLabel(photo1, p1);
                    setPhotoLabel(photo2, null);
                }
            }
        } catch (Exception ignore) {
            // keep details usable
        }

        JPanel photosPanel = new JPanel(new GridLayout(2, 1, 6, 6));
        photosPanel.setBorder(BorderFactory.createTitledBorder("Photos"));
        photosPanel.add(photo1);
        photosPanel.add(photo2);

        sp.setPreferredSize(new Dimension(520, 360));
        JPanel content = new JPanel(new BorderLayout(10, 0));
        content.add(sp, BorderLayout.CENTER);
        content.add(photosPanel, BorderLayout.EAST);
        JOptionPane.showMessageDialog(parent, content, "Accession Details", JOptionPane.INFORMATION_MESSAGE);
    }
}
