package com.library;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.net.URL;

/**
 * Reusable header panel containing logo, title, welcome clock, borrower type buttons,
 * action buttons and simple notification labels.
 */
public class HeaderPanel extends JPanel {
    private Image originalLogoImage = null;

    public HeaderPanel(String librarianName) {
        setLayout(new BorderLayout(10, 10));
        setBackground(Color.WHITE);
        setBorder(BorderFactory.createEmptyBorder(10,10,10,10));

        // Left: logo + institute name + title
        JPanel left = new JPanel();
        left.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setBackground(Color.WHITE);

        JLabel logo = new JLabel();
        ImageIcon logoIcon = null;
        URL res = getClass().getResource("/com/library/logos/aics_logo.png");
        if (res == null) res = getClass().getResource("/aics_logo.png");
        if (res != null) {
            logoIcon = new ImageIcon(res);
        } else {
            File f1 = new File("src/com/library/logos/aics_logo.png");
            File f2 = new File("aics_logo.png");
            if (f1.exists()) {
                logoIcon = new ImageIcon(f1.getAbsolutePath());
            } else if (f2.exists()) {
                logoIcon = new ImageIcon(f2.getAbsolutePath());
            }
        }
        if (logoIcon != null) {
            Image img = logoIcon.getImage();
            originalLogoImage = img;
            Image scaled = img.getScaledInstance(80, 80, Image.SCALE_SMOOTH);
            logoIcon = new ImageIcon(scaled);
            logo.setIcon(logoIcon);
        } else {
            logo.setText("Logo");
        }
        logo.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Text panel to the right of logo: institute name (small) then title
        JPanel textPanel = new JPanel();
        textPanel.setLayout(new BoxLayout(textPanel, BoxLayout.Y_AXIS));
        textPanel.setBackground(Color.WHITE);

        JLabel institute = new JLabel("ASIAN INSTITUTE OF COMPUTER STUDIES");
        institute.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
        institute.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel title = new JLabel("LIBRARY SYSTEM");
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 20));
        title.setAlignmentX(Component.LEFT_ALIGNMENT);

        textPanel.add(institute);
        textPanel.add(Box.createVerticalStrut(4));
        textPanel.add(title);

        left.add(logo);
        left.add(textPanel);

        add(left, BorderLayout.WEST);

        // Center: placeholder for borrower type and action buttons (kept minimal)
        // Right: welcome clock and simple notification placeholders
        JPanel right = new JPanel();
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));
        right.setBackground(Color.WHITE);

        // welcome/clock moved to FooterPanel

        JPanel notes = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        notes.setBackground(Color.WHITE);
        // Notifications
        try {
            NotificationPanel np = new NotificationPanel();
            notes.add(np);
        } catch (Exception ignore) {
            notes.add(new JLabel(""));
        }
        right.add(Box.createVerticalStrut(6));
        right.add(notes);

        add(right, BorderLayout.EAST);

        // Clock moved to FooterPanel

        // Make logo responsive to header height
        this.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                if (originalLogoImage != null) {
                    int h = Math.max(40, Math.min(getHeight() - 20, 120));
                    int w = (originalLogoImage.getWidth(null) * h) / Math.max(1, originalLogoImage.getHeight(null));
                    Image scaled = originalLogoImage.getScaledInstance(w, h, Image.SCALE_SMOOTH);
                    logo.setIcon(new ImageIcon(scaled));
                }
            }
        });

    }

    // setupClock removed; footer now displays welcome and clock

}
