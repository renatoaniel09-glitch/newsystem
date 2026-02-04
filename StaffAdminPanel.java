package com.library;

import javax.swing.*;
import java.awt.*;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;

public class StaffAdminPanel extends JPanel {
    private final BorrowDetailsController controller = new BorrowDetailsController();
    private final JTable table = new JTable();
    private final JPanel staffRightPanel = new JPanel(new CardLayout());
    public StaffAdminPanel() {
        setLayout(new BorderLayout(6,6));
        setBorder(BorderFactory.createEmptyBorder(8,8,8,8));

        // Create Transactions tab (table + refresh/delete)
        JTabbedPane tabs = new JTabbedPane();

        JPanel transactionsPanel = new JPanel(new BorderLayout(6,6));
        JPanel txTop = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton refresh = new JButton("Refresh");
        JButton delete = new JButton("Delete Transaction");
        txTop.add(refresh);
        txTop.add(delete);
        transactionsPanel.add(txTop, BorderLayout.NORTH);
        transactionsPanel.add(new JScrollPane(table), BorderLayout.CENTER);

        // Create Staff tab (new user / manage users) with right-side panels
        JPanel staffPanel = new JPanel(new BorderLayout(6,6));
        JPanel staffTop = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton newUser = new JButton("New User");
        JButton manageUsers = new JButton("Manage Users");
        staffTop.add(newUser);
        staffTop.add(manageUsers);

        // right-side card area
        ManageUsersPanel managePanel = new ManageUsersPanel();
        AddAdminUserPanel addPanel = new AddAdminUserPanel();
        staffRightPanel.add(managePanel, "manage");
        staffRightPanel.add(addPanel, "add");

        staffPanel.add(staffTop, BorderLayout.NORTH);
        staffPanel.add(staffRightPanel, BorderLayout.CENTER);

        // Show tabs based on permissions or admin role
        boolean isAdmin = false;
        boolean canViewTransactions = false;
        boolean canManageStaff = false;
        try {
            AdminUser cur = UserContext.getCurrentUser();
            if (cur != null) {
                String role = cur.getRole();
                String uname = cur.getUsername();
                isAdmin = "admin".equalsIgnoreCase(role) || "admin".equalsIgnoreCase(uname);
                java.util.Set<String> perms = cur.getPermissionsSet();
                if (perms != null) {
                    if (perms.contains("transactions")) canViewTransactions = true;
                    if (perms.contains("staff")) canManageStaff = true;
                }
            }
        } catch (Exception ignore) {}

        if (isAdmin || canViewTransactions) tabs.addTab("Transactions", transactionsPanel);
        if (isAdmin || canManageStaff) tabs.addTab("Staff", staffPanel);

        add(tabs, BorderLayout.CENTER);

        // Wire actions
        refresh.addActionListener(e -> loadTransactions());
        delete.addActionListener(e -> deleteSelectedTransaction());
        newUser.addActionListener(e -> openCreateUser());
        manageUsers.addActionListener(e -> openManageUsers());

        // initial load
        loadTransactions();

        // when staff tab is selected, show manage users by default
        tabs.addChangeListener(e -> {
            int idx = tabs.getSelectedIndex();
            if (idx >= 0 && "Staff".equals(tabs.getTitleAt(idx))) {
                CardLayout cl = (CardLayout) staffRightPanel.getLayout();
                cl.show(staffRightPanel, "manage");
            }
        });
    }

    private void openManageUsers() {
        try {
            AdminUser cur = UserContext.getCurrentUser();
            if (cur == null) {
                JOptionPane.showMessageDialog(this, "You don't have permission to manage users.", "Permission", JOptionPane.WARNING_MESSAGE);
                return;
            }
            boolean allowed = false;
            try {
                allowed = "admin".equalsIgnoreCase(cur.getRole()) || cur.getPermissionsSet().contains("staff") || "admin".equalsIgnoreCase(cur.getUsername());
            } catch (Exception ignore) {}
            if (!allowed) {
                JOptionPane.showMessageDialog(this, "You don't have permission to manage users.", "Permission", JOptionPane.WARNING_MESSAGE);
                return;
            }
        } catch (Exception ignore) {}

        CardLayout cl = (CardLayout) staffRightPanel.getLayout();
        cl.show(staffRightPanel, "manage");
    }

    private void openCreateUser() {
        // only allow admin or users with 'staff' permission to create new users
        try {
            AdminUser cur = UserContext.getCurrentUser();
            if (cur == null) {
                JOptionPane.showMessageDialog(this, "You don't have permission to create users.", "Permission", JOptionPane.WARNING_MESSAGE);
                return;
            }
            boolean allowed = false;
            try {
                allowed = "admin".equalsIgnoreCase(cur.getRole()) || cur.getPermissionsSet().contains("staff") || "admin".equalsIgnoreCase(cur.getUsername());
            } catch (Exception ignore) {}
            if (!allowed) {
                String info = String.format("You don't have permission to create new users.\nLogged in as: %s\nRole: %s", cur.getUsername() == null ? "(unknown)" : cur.getUsername(), cur.getRole() == null ? "(none)" : cur.getRole());
                JOptionPane.showMessageDialog(this, info, "Permission", JOptionPane.WARNING_MESSAGE);
                return;
            }
        } catch (Exception ignore) {}

        CardLayout cl = (CardLayout) staffRightPanel.getLayout();
        cl.show(staffRightPanel, "add");
    }

    private void loadTransactions() {
        try {
            java.util.List<BorrowDao.BorrowTransactionSummary> rows = controller.listRecentTransactions(200);
            String[] cols = new String[] {"Borrow ID", "Borrower", "Type", "Borrow Date", "Due Date", "Open Items", "Overdue"};
            javax.swing.table.DefaultTableModel tm = new javax.swing.table.DefaultTableModel(cols, 0) {
                @Override public boolean isCellEditable(int r, int c) { return false; }
            };
            DateTimeFormatter df = DateTimeFormatter.ISO_LOCAL_DATE;
            if (rows != null) {
                for (BorrowDao.BorrowTransactionSummary s : rows) {
                    String bd = s.borrowDate == null ? "" : s.borrowDate.format(df);
                    String dd = s.dueDate == null ? "" : s.dueDate.format(df);
                    tm.addRow(new Object[] { s.borrowId, s.borrowerName, s.borrowerType, bd, dd, s.openItemCount, s.overdueOpenCount });
                }
            }
            table.setModel(tm);
            table.getColumnModel().getColumn(0).setPreferredWidth(80);
            table.getColumnModel().getColumn(1).setPreferredWidth(220);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Error loading transactions: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void deleteSelectedTransaction() {
        int r = table.getSelectedRow();
        if (r < 0) {
            JOptionPane.showMessageDialog(this, "Select a transaction first.", "Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        long id = ((Number) table.getValueAt(r, 0)).longValue();
        int ok = JOptionPane.showConfirmDialog(this, "Delete transaction " + id + " and all its items/payments? This is irreversible.", "Confirm Delete", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok != JOptionPane.YES_OPTION) return;
        try {
            int del = controller.deleteBorrowTransaction(id);
            if (del > 0) {
                JOptionPane.showMessageDialog(this, "Deleted transaction " + id + ".", "Deleted", JOptionPane.INFORMATION_MESSAGE);
                loadTransactions();
            } else {
                JOptionPane.showMessageDialog(this, "Transaction not found or not deleted.", "Info", JOptionPane.INFORMATION_MESSAGE);
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Error deleting transaction: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
