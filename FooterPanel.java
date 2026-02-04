package com.library;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionListener;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class FooterPanel extends JPanel {
    private final JLabel footerLabel = new JLabel();
    private final JLabel statusLabel = new JLabel();
    private final JButton logoutBtn = new JButton("Logout");

    public FooterPanel(String librarianName, String role) {
        setLayout(new BorderLayout());
        setBackground(Color.LIGHT_GRAY);
        setBorder(BorderFactory.createEmptyBorder(6,10,6,10));

        footerLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        footerLabel.setHorizontalAlignment(SwingConstants.CENTER);
        add(footerLabel, BorderLayout.CENTER);

        statusLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        statusLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        JPanel eastWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        eastWrap.setBackground(getBackground());
        eastWrap.add(statusLabel);
        eastWrap.add(logoutBtn);
        add(eastWrap, BorderLayout.EAST);

        setupClock(librarianName, role);
    }

    private void performLogout() {
        try {
            String uname = UserContext.getCurrentUsername();
            try { new AuditDao().insert(uname, "logout", "admin_user", uname, "User logged out"); } catch (Exception ignore) {}
        } catch (Exception ignore) {}

        // Clear context and restart app login
        try {
            UserContext.setCurrentUser(null);
        } catch (Exception ignore) {}

        // Close the top-level window containing this footer
        try {
            java.awt.Window w = javax.swing.SwingUtilities.getWindowAncestor(this);
            if (w != null) w.dispose();
        } catch (Exception ignore) {}

        // Restart main application login flow on EDT
        try {
            java.awt.EventQueue.invokeLater(() -> LibrarySystemApp.main(new String[0]));
        } catch (Exception ignore) {}
    }

    {
        // wire logout button after constructor initialization
        logoutBtn.addActionListener(e -> {
            Window parent = javax.swing.SwingUtilities.getWindowAncestor(this);
            JOptionPane pane = new JOptionPane("Logout and return to login screen?", JOptionPane.QUESTION_MESSAGE, JOptionPane.YES_NO_OPTION);
            JDialog dialog = (parent == null) ? pane.createDialog("Confirm Logout") : pane.createDialog(parent, "Confirm Logout");
            // ensure dialog centers on parent window
            try { dialog.setLocationRelativeTo(parent); } catch (Exception ignore) {}
            dialog.setModal(true);
            dialog.setVisible(true);
            Object val = pane.getValue();
            if (val instanceof Integer && ((Integer) val) == JOptionPane.YES_OPTION) {
                performLogout();
            }
        });
    }

    public void setStatusText(String text) {
        statusLabel.setText(text == null ? "" : text);
    }

    private void setupClock(String librarianName, String role) {
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("hh:mm:ss a | EEEE, MMMM d, yyyy");
        ActionListener update = e -> {
            LocalDateTime now = LocalDateTime.now();
            String roleText = (role == null || role.isBlank()) ? "" : " (Logged in as: " + role + ")";
            footerLabel.setText("Welcome, " + librarianName + "!" + roleText + " | " + now.format(fmt));
        };
        update.actionPerformed(null);
        new javax.swing.Timer(1000, update).start();
    }
}
