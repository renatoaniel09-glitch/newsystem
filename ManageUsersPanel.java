package com.library;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class ManageUsersPanel extends JPanel {
    private final JTable table = new JTable();
    private final DefaultTableModel tm = new DefaultTableModel(new String[]{"ID","Username","Full Name","Role","Permissions","Created At"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };

    public ManageUsersPanel() {
        setLayout(new BorderLayout(8,8));
        table.setModel(tm);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton refresh = new JButton("Refresh");
        JButton edit = new JButton("Edit Selected");
        JButton delete = new JButton("Delete Selected");
        JButton create = new JButton("New User");
        JButton resetPwd = new JButton("Reset Password");
        buttons.add(refresh);
        buttons.add(create);
        buttons.add(edit);
        buttons.add(resetPwd);
        buttons.add(delete);
        add(buttons, BorderLayout.SOUTH);

        refresh.addActionListener(e -> loadUsers());
        delete.addActionListener(e -> deleteSelected());
        create.addActionListener(e -> openCreateUserDialog());
        edit.addActionListener(e -> editSelected());
        resetPwd.addActionListener(e -> resetSelectedPassword());

        setPreferredSize(new Dimension(700, 400));
        loadUsers();
    }

    private void loadUsers() {
        tm.setRowCount(0);
        String url = DbConfig.getUrl();
        String dbUser = DbConfig.getUser();
        String dbPass = DbConfig.getPassword();
        try (Connection c = DriverManager.getConnection(url, dbUser, dbPass)) {
            AdminDao dao = new AdminDao();
            List<AdminUser> users = dao.listAll(c);
            DateTimeFormatter df = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
            if (users != null) {
                for (AdminUser u : users) {
                    String full = u.getFullName();
                    String created = u.getCreatedAt() == null ? "" : u.getCreatedAt().toString();
                    tm.addRow(new Object[]{u.getAdminId(), u.getUsername(), full, u.getRole(), u.getPermissions() == null ? "" : u.getPermissions(), created});
                }
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Error loading users: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void deleteSelected() {
        int r = table.getSelectedRow();
        if (r < 0) {
            JOptionPane.showMessageDialog(this, "Select a user first.", "Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        long id = ((Number) tm.getValueAt(r, 0)).longValue();
        String uname = (String) tm.getValueAt(r, 1);
        int ok = JOptionPane.showConfirmDialog(this, "Delete user '" + uname + "' (ID=" + id + ")? This is irreversible.", "Confirm Delete", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok != JOptionPane.YES_OPTION) return;

        String url = DbConfig.getUrl();
        String dbUser = DbConfig.getUser();
        String dbPass = DbConfig.getPassword();
        try (Connection c = DriverManager.getConnection(url, dbUser, dbPass)) {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM admin_users WHERE admin_id = ?")) {
                ps.setLong(1, id);
                int del = ps.executeUpdate();
                if (del > 0) {
                    JOptionPane.showMessageDialog(this, "User deleted.", "Deleted", JOptionPane.INFORMATION_MESSAGE);
                    loadUsers();
                } else {
                    JOptionPane.showMessageDialog(this, "User not found or not deleted.", "Info", JOptionPane.INFORMATION_MESSAGE);
                }
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Error deleting user: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void openCreateUserDialog() {
        AddAdminUserPanel add = new AddAdminUserPanel();
        int ok = JOptionPane.showConfirmDialog(this, add, "Create User", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (ok == JOptionPane.OK_OPTION) {
            // trigger create action via panel's onCreate; reflection: call its onCreate by simulating clicking Create button
            // simpler: extract fields and perform create here
            try {
                String username = add.getUsernameValue();
                String pwStr = add.getPasswordValue();
                if (username.isEmpty() || pwStr == null || pwStr.length() == 0) {
                    JOptionPane.showMessageDialog(this, "Username and password are required.", "Validation", JOptionPane.WARNING_MESSAGE);
                    return;
                }
                UserDao ud = new UserDao();
                boolean loginCreated = ud.createUser(username, pwStr);
                if (!loginCreated) { JOptionPane.showMessageDialog(this, "Failed to create login.", "Error", JOptionPane.ERROR_MESSAGE); return; }
                AdminUser u = new AdminUser();
                u.setUsername(username);
                u.setFirstName(add.getFirstNameValue());
                u.setLastName(add.getLastNameValue());
                u.setDisplayName(add.getDisplayNameValue());
                u.setAddress(add.getAddressValue());
                u.setRole(add.getRoleValue());
                java.util.Set<String> perms = add.getPermissionsSet();
                u.setPermissions(String.join(",", perms));

                String url = DbConfig.getUrl();
                String dbUser = DbConfig.getUser();
                String dbPass = DbConfig.getPassword();
                try (java.sql.Connection c = java.sql.DriverManager.getConnection(url, dbUser, dbPass)) {
                    AdminDao dao = new AdminDao();
                    long id = dao.create(c, u);
                    if (id > 0) {
                        JOptionPane.showMessageDialog(this, "User created.", "Created", JOptionPane.INFORMATION_MESSAGE);
                        loadUsers();
                    } else {
                        JOptionPane.showMessageDialog(this, "Failed to create user record.", "Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Error creating user: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void editSelected() {
        int r = table.getSelectedRow();
        if (r < 0) { JOptionPane.showMessageDialog(this, "Select a user first.", "Info", JOptionPane.INFORMATION_MESSAGE); return; }
        long id = ((Number) tm.getValueAt(r, 0)).longValue();
        try {
            String url = DbConfig.getUrl();
            String dbUser = DbConfig.getUser();
            String dbPass = DbConfig.getPassword();
            try (Connection c = java.sql.DriverManager.getConnection(url, dbUser, dbPass)) {
                AdminDao dao = new AdminDao();
                AdminUser u = dao.findById(c, id);
                if (u == null) { JOptionPane.showMessageDialog(this, "User not found.", "Error", JOptionPane.ERROR_MESSAGE); return; }
                EditAdminUserDialog dlg = new EditAdminUserDialog(SwingUtilities.getWindowAncestor(this), u);
                dlg.setVisible(true);
                if (dlg.isSaved()) loadUsers();
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error editing user: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void resetSelectedPassword() {
        int r = table.getSelectedRow();
        if (r < 0) {
            JOptionPane.showMessageDialog(this, "Select a user first.", "Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String username = (String) tm.getValueAt(r, 1);
        JPanel p = new JPanel(new BorderLayout(6,6));
        p.add(new JLabel("Enter new password for user: " + username), BorderLayout.NORTH);
        JPasswordField pf = new JPasswordField();
        JPanel pwPanel = new JPanel(new BorderLayout(6,0));
        pwPanel.add(pf, BorderLayout.CENTER);
        final char echo = pf.getEchoChar();
        JCheckBox show = new JCheckBox("Show");
        show.addActionListener(e -> { if (show.isSelected()) pf.setEchoChar((char)0); else pf.setEchoChar(echo); });
        pwPanel.add(show, BorderLayout.EAST);
        p.add(pwPanel, BorderLayout.CENTER);
        int ok = JOptionPane.showConfirmDialog(this, p, "Reset Password", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (ok != JOptionPane.OK_OPTION) return;
        char[] pw = pf.getPassword();
        if (pw == null || pw.length == 0) {
            JOptionPane.showMessageDialog(this, "Password cannot be empty.", "Validation", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            UserDao ud = new UserDao();
            boolean changed = ud.updatePassword(username, new String(pw));
            if (changed) {
                try { new AuditDao().insert(UserContext.getCurrentUsername(), "reset_password", "admin_user", username, "Admin reset password"); } catch (Exception ignore) {}
                JOptionPane.showMessageDialog(this, "Password updated successfully. Inform the user of the new password.", "Reset", JOptionPane.INFORMATION_MESSAGE);
            } else {
                JOptionPane.showMessageDialog(this, "Failed to update password.", "Error", JOptionPane.ERROR_MESSAGE);
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error resetting password: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
