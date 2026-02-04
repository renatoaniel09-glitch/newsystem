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

public class ManageUsersDialog extends JDialog {
    private final JTable table = new JTable();
    private final DefaultTableModel tm = new DefaultTableModel(new String[]{"ID","Username","Full Name","Role","Created At"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };

    public ManageUsersDialog(Window owner) {
        super(owner, "Manage Users", ModalityType.APPLICATION_MODAL);
        setLayout(new BorderLayout(8,8));

        table.setModel(tm);
        JScrollPane sp = new JScrollPane(table);
        add(sp, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton refresh = new JButton("Refresh");
        JButton delete = new JButton("Delete Selected");
        JButton close = new JButton("Close");
        buttons.add(refresh);
        buttons.add(delete);
        buttons.add(close);
        add(buttons, BorderLayout.SOUTH);

        refresh.addActionListener(e -> loadUsers());
        delete.addActionListener(e -> deleteSelected());
        close.addActionListener(e -> setVisible(false));

        setPreferredSize(new Dimension(700, 400));
        pack();
        setLocationRelativeTo(owner);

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
                    tm.addRow(new Object[]{u.getAdminId(), u.getUsername(), full, u.getRole(), created});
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

        String url = "jdbc:postgresql://localhost:5432/librarydb";
        String dbUser = "library_user";
        String dbPass = "secret";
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
}
