package com.library;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.net.URL;


public class LibrarySystemApp {
    public static void main(String[] args) {
        EventQueue.invokeLater(() -> {
            JFrame dummy = new JFrame(); // parent for dialogs
            dummy.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            dummy.setUndecorated(true);
            applyAppIcon(dummy);
            dummy.setVisible(false);

            LoginDialog loginDlg = new LoginDialog(dummy);
            loginDlg.setVisible(true);

            if (loginDlg.isSucceeded()) {
                String username = loginDlg.getUsername();

                // Show Terms & Conditions and require acceptance to proceed
                boolean accepted = TermsDialog.showTermsDialog(dummy, username);
                if (!accepted) {
                    JOptionPane.showMessageDialog(dummy, "You must accept the Terms and Conditions to use this application.", "Terms Required", JOptionPane.WARNING_MESSAGE);
                    System.exit(0);
                }

                JFrame main = new JFrame("Library System - Logged in as: " + username);
                main.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
                applyAppIcon(main);
                main.setSize(900, 600);
                main.setMinimumSize(new Dimension(700, 400));
                main.setLocationRelativeTo(null);
                // start maximized
                main.setExtendedState(JFrame.MAXIMIZED_BOTH);
                main.setResizable(true);

                String displayName = "admin".equalsIgnoreCase(username) ? "Admin" : username;
                // Try to load admin user (staff) details and set into UserContext if present
                try {
                    String url = DbConfig.getUrl();
                    String dbUser = DbConfig.getUser();
                    String dbPass = DbConfig.getPassword();
                    try (java.sql.Connection c = java.sql.DriverManager.getConnection(url, dbUser, dbPass)) {
                        AdminDao ad = new AdminDao();
                        AdminUser au = ad.findByUsername(c, username);
                        if (au != null) {
                            UserContext.setCurrentUser(au);
                            if (au.getFullName() != null && !au.getFullName().isEmpty()) displayName = au.getFullName();
                        } else {
                            // fallback: if no admin_users row exists but the logged-in username is 'admin', treat as admin
                            if (username != null && "admin".equalsIgnoreCase(username)) {
                                AdminUser tmp = new AdminUser();
                                tmp.setUsername(username);
                                tmp.setDisplayName("Admin");
                                tmp.setRole("admin");
                                UserContext.setCurrentUser(tmp);
                                displayName = tmp.getFullName();
                            }
                        }
                    }
                } catch (Exception ignore) {}
                // Add the header at the top, main content center, and footer at the bottom
                HeaderPanel header = new HeaderPanel(displayName);
                main.getContentPane().add(header, BorderLayout.NORTH);

                String role = null;
                try { role = UserContext.getCurrentUser() == null ? null : UserContext.getCurrentUser().getRole(); } catch (Exception ignore) {}
                FooterPanel footer = new FooterPanel(displayName, role);
                main.getContentPane().add(footer, BorderLayout.SOUTH);

                MainContentPanel content = new MainContentPanel(footer);
                main.getContentPane().add(content, BorderLayout.CENTER);

                main.setVisible(true);
            } else {
                // If login not succeeded, exit
                System.exit(0);
            }
        });
    }

    private static void applyAppIcon(Window w) {
        try {
            Image img = loadAppIconImage();
            if (img == null) return;
            if (w instanceof Frame) {
                ((Frame) w).setIconImage(img);
            } else if (w instanceof Dialog) {
                ((Dialog) w).setIconImage(img);
            }
        } catch (Exception ignore) {
            // best-effort
        }
    }

    private static Image loadAppIconImage() {
        URL res = LibrarySystemApp.class.getResource("/com/library/logos/aics_logo.png");
        if (res == null) res = LibrarySystemApp.class.getResource("/aics_logo.png");
        if (res != null) {
            return new ImageIcon(res).getImage();
        }

        File f1 = new File("src/com/library/logos/aics_logo.png");
        if (f1.exists()) {
            return new ImageIcon(f1.getAbsolutePath()).getImage();
        }
        File f2 = new File("aics_logo.png");
        if (f2.exists()) {
            return new ImageIcon(f2.getAbsolutePath()).getImage();
        }
        return null;
    }

}
