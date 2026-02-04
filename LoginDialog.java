package com.library;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.net.URL;

public class LoginDialog extends JDialog {
    private final JTextField userField = new JTextField(15);
    private final JPasswordField passField = new JPasswordField(15);
    private boolean succeeded = false;

    // Credentials are now stored in the database users table. Use UserDao to verify.

    public LoginDialog(Frame parent) {
        super(parent, "Login", true);
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 8, 8, 8);

        gbc.gridx = 0; gbc.gridy = 0; gbc.anchor = GridBagConstraints.LINE_END;
        panel.add(new JLabel("Username:"), gbc);
        gbc.gridx = 1; gbc.anchor = GridBagConstraints.LINE_START;
        panel.add(userField, gbc);

        gbc.gridx = 0; gbc.gridy = 1; gbc.anchor = GridBagConstraints.LINE_END;
        panel.add(new JLabel("Password:"), gbc);
        gbc.gridx = 1; gbc.anchor = GridBagConstraints.LINE_START;
        panel.add(passField, gbc);

        JButton loginButton = new JButton("Login");
        JButton cancelButton = new JButton("Cancel");
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 20, 0));
        buttons.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
        buttons.add(loginButton);
        buttons.add(cancelButton);

        gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 2; gbc.anchor = GridBagConstraints.LINE_END;
        Insets previousInsets = gbc.insets;
        gbc.insets = new Insets(8, 0, 8, 8); // top, left, bottom, right
        panel.add(buttons, gbc);
        gbc.insets = previousInsets; 

        loginButton.addActionListener(e -> {
            String username = userField.getText().trim();
            String password = new String(passField.getPassword());
            try {
                UserDao ud = new UserDao();
                boolean ok = ud.verifyCredentials(username, password);
                if (ok) {
                    // set UserContext for admin/staff UI actions
                    try {
                        String url = DbConfig.getUrl();
                        String dbUser = DbConfig.getUser();
                        String dbPass = DbConfig.getPassword();
                        try (java.sql.Connection c = java.sql.DriverManager.getConnection(url, dbUser, dbPass)) {
                            AdminDao ad = new AdminDao();
                            AdminUser au = ad.findByUsername(c, username);
                            if (au != null) {
                                UserContext.setCurrentUser(au);
                            } else if ("admin".equalsIgnoreCase(username)) {
                                AdminUser tmp = new AdminUser();
                                tmp.setUsername(username);
                                tmp.setDisplayName("Admin");
                                tmp.setRole("admin");
                                UserContext.setCurrentUser(tmp);
                            }
                        }
                    } catch (Exception ignore) {}
                    // Record successful login to audit log
                    try {
                        new AuditDao().insert(username, "login", "admin_user", username, "Successful login");
                    } catch (Exception ignore) {}
                    succeeded = true;
                    dispose();
                    return;
                }
                // fallthrough -> invalid
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this,
                        "Error checking credentials: " + ex.getMessage(),
                        "Login Error",
                        JOptionPane.ERROR_MESSAGE);
                return;
            }

                // Record failed login attempt
                try {
                new AuditDao().insert(username, "login_failed", "admin_user", username, "Invalid credentials");
                } catch (Exception ignore) {}
                JOptionPane.showMessageDialog(this,
                    "\u274C Invalid username or password.",
                    "Login Failed",
                    JOptionPane.ERROR_MESSAGE);
                userField.setText("");
                passField.setText("");
                userField.requestFocusInWindow();
        });

        // Allow Enter key to submit login from either field.
        getRootPane().setDefaultButton(loginButton);
        userField.addActionListener(e -> loginButton.doClick());
        passField.addActionListener(e -> loginButton.doClick());

        cancelButton.addActionListener(e -> System.exit(0));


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

        JPanel content = new JPanel(new BorderLayout());
        if (logoIcon != null) {
            Image img = logoIcon.getImage();
            Image scaled = img.getScaledInstance(140, -1, Image.SCALE_SMOOTH);
            logoIcon = new ImageIcon(scaled);
            JLabel logoLabel = new JLabel(logoIcon, JLabel.CENTER);
            logoLabel.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));

            // subtitle under the logo
            JLabel subtitle = new JLabel("Library Management System", JLabel.CENTER);
            subtitle.setBorder(BorderFactory.createEmptyBorder(4, 8, 8, 8));
            subtitle.setFont(subtitle.getFont().deriveFont(Font.BOLD, 14f));

            JPanel north = new JPanel(new BorderLayout());
            north.add(logoLabel, BorderLayout.CENTER);
            north.add(subtitle, BorderLayout.SOUTH);

            content.add(north, BorderLayout.NORTH);
        }
        content.add(panel, BorderLayout.CENTER);
        getContentPane().add(content);
        pack();
        setResizable(false);
        setLocationRelativeTo(parent);
    }

    public boolean isSucceeded() { return succeeded; }
    public String getUsername() { return userField.getText().trim(); }
}
