package com.library;

import javax.swing.*;
import java.awt.*;
import java.sql.SQLException;

public class AdminSummaryPanel extends JPanel {
    private final JLabel lblActiveTx = new JLabel("—");
    private final JLabel lblOverdue = new JLabel("—");
    private final JLabel lblOutstanding = new JLabel("—");
    private final JLabel lblSettled = new JLabel("—");

    private final BorrowDetailsController controller = new BorrowDetailsController();
    private final DefaultListModel<String> topBorrowersModel = new DefaultListModel<>();
    private final JTable paymentsTable = new JTable();
    private final DefaultListModel<String> activeTxModel = new DefaultListModel<>();

    public AdminSummaryPanel() {
        setLayout(new BorderLayout(6,6));
        JPanel top = new JPanel(new GridLayout(1,4,8,8));
        top.setBorder(BorderFactory.createTitledBorder("Summary"));
        top.add(createMetricPanel("Active Transactions", lblActiveTx));
        top.add(createMetricPanel("Overdue Items", lblOverdue));
        top.add(createMetricPanel("Unpaid Fees (PHP)", lblOutstanding));
        top.add(createMetricPanel("Settled Fees (PHP)", lblSettled));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton refresh = new JButton("Refresh");
        JButton managePayments = new JButton("Manage Payments (MP)");
        actions.add(refresh);
        actions.add(managePayments);

        // center area: top overdue borrowers and recent payments
        JPanel center = new JPanel(new GridLayout(1,3,8,8));
        JPanel left = new JPanel(new BorderLayout());
        left.setBorder(BorderFactory.createTitledBorder("Top Overdue Borrowers"));
        JList<String> topList = new JList<>(topBorrowersModel);
        left.add(new JScrollPane(topList), BorderLayout.CENTER);

        JPanel mid = new JPanel(new BorderLayout());
        mid.setBorder(BorderFactory.createTitledBorder("Active Transactions"));
        JList<String> activeList = new JList<>(activeTxModel);
        mid.add(new JScrollPane(activeList), BorderLayout.CENTER);

        JPanel right = new JPanel(new BorderLayout());
        right.setBorder(BorderFactory.createTitledBorder("Recent Payments"));
        right.add(new JScrollPane(paymentsTable), BorderLayout.CENTER);

        center.add(left);
        center.add(mid);
        center.add(right);

        add(top, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
        add(actions, BorderLayout.SOUTH);

        refresh.addActionListener(e -> refreshMetrics());
        managePayments.addActionListener(e -> openManagePayments());

        // initial load
        refreshMetrics();

        // click to open details for active transaction
        activeList.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int idx = activeList.locationToIndex(e.getPoint());
                    if (idx >= 0) {
                        String val = activeTxModel.get(idx);
                        // value format: "#ID — Name — N items"
                        String[] parts = val.split(" — ");
                        try {
                            long borrowId = Long.parseLong(parts[0].replace("#", "").trim());
                            Window owner = SwingUtilities.getWindowAncestor(AdminSummaryPanel.this);
                            BorrowDao.BorrowTransactionDetails details = controller.getBorrowDetails(borrowId);
                            BorrowDetailsDialog.show(owner, details);
                        } catch (java.sql.SQLException ex) {
                            JOptionPane.showMessageDialog(AdminSummaryPanel.this, "Error loading details: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                        } catch (Exception ex) {
                            // ignore parse/open errors
                        }
                    }
                }
            }
        });
    }

    private JPanel createMetricPanel(String title, JLabel value) {
        JPanel p = new JPanel(new BorderLayout());
        JLabel t = new JLabel(title, SwingConstants.CENTER);
        t.setFont(t.getFont().deriveFont(Font.BOLD));
        value.setHorizontalAlignment(SwingConstants.CENTER);
        value.setFont(value.getFont().deriveFont(14f));
        p.add(t, BorderLayout.NORTH);
        p.add(value, BorderLayout.CENTER);
        return p;
    }

    private void refreshMetrics() {
        try {
            int active = controller.countActiveTransactions();
            int overdue = controller.countOverdueItems();
            java.math.BigDecimal out = controller.sumOutstandingFees();
            java.math.BigDecimal paid = controller.sumPaidFees();
            lblActiveTx.setText(String.valueOf(active));
            lblOverdue.setText(String.valueOf(overdue));
            lblOutstanding.setText(out == null ? "0.00" : out.toPlainString());
            lblSettled.setText(paid == null ? "0.00" : paid.toPlainString());

            // top overdue borrowers
            topBorrowersModel.clear();
            java.util.List<BorrowDao.OverdueBorrowerRecord> top = controller.getTopOverdueBorrowers(5);
            if (top != null) {
                for (BorrowDao.OverdueBorrowerRecord r : top) {
                    String name = r.borrowerName == null ? (r.borrowerId == null ? "(unknown)" : r.borrowerId) : r.borrowerName;
                    String outAmt = r.outstanding == null ? "0.00" : r.outstanding.toPlainString();
                    topBorrowersModel.addElement(name + " — " + r.overdueCount + " items — PHP " + outAmt);
                }
            }

            // recent payments table
            java.util.List<BorrowDao.RecentPaymentRecord> pays = controller.getRecentPayments(10);
            String[] cols = new String[] {"Paid At", "Amount", "Paid By", "Accession", "Title"};
            javax.swing.table.DefaultTableModel tm = new javax.swing.table.DefaultTableModel(cols, 0) {
                @Override public boolean isCellEditable(int r, int c) { return false; }
            };
            if (pays != null) {
                for (BorrowDao.RecentPaymentRecord p : pays) {
                    String paidAt = p.paidAt == null ? "" : p.paidAt.toString();
                    String amt = p.amount == null ? "0.00" : p.amount.toPlainString();
                    tm.addRow(new Object[] { paidAt, "PHP " + amt, p.paidBy, p.accessionNo, p.title });
                }
            }
            paymentsTable.setModel(tm);

            // active transactions (from recent transactions where openItemCount > 0)
            activeTxModel.clear();
            java.util.List<BorrowDao.BorrowTransactionSummary> recents = controller.listRecentTransactions(100);
            if (recents != null) {
                for (BorrowDao.BorrowTransactionSummary s : recents) {
                    if (s.openItemCount > 0) {
                        String borrower = s.borrowerName == null ? (s.borrowerId == null ? "(unknown)" : s.borrowerId) : s.borrowerName;
                        activeTxModel.addElement("#" + s.borrowId + " — " + borrower + " — " + s.openItemCount + " items");
                    }
                }
            }
        } catch (SQLException ex) {
            lblActiveTx.setText("err");
            lblOverdue.setText("err");
            lblOutstanding.setText("err");
        }
    }

    private void openManagePayments() {
        String idStr = JOptionPane.showInputDialog(this, "Enter borrow_item_id to manage payments:", "Manage Payments", JOptionPane.PLAIN_MESSAGE);
        if (idStr == null) return;
        long id;
        try { id = Long.parseLong(idStr.trim()); } catch (Exception ex) { JOptionPane.showMessageDialog(this, "Invalid id."); return; }

        // compute suggested outstanding via controller
        java.math.BigDecimal fee = null;
        java.math.BigDecimal sumPayments = java.math.BigDecimal.ZERO;
        try {
            fee = controller.getBorrowItemFeeAmount(id);
            java.util.List<BorrowDao.BorrowPaymentRecord> pays = controller.getPaymentsForBorrowItem(id);
            if (pays != null) for (BorrowDao.BorrowPaymentRecord p : pays) if (p.amount != null) sumPayments = sumPayments.add(p.amount);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Error computing outstanding: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        java.math.BigDecimal outstanding = null;
        if (fee != null) {
            outstanding = fee.subtract(sumPayments);
            if (outstanding.compareTo(java.math.BigDecimal.ZERO) <= 0) outstanding = null;
        }

        Window owner = SwingUtilities.getWindowAncestor(this);
        ManagePaymentsDialog.show(owner, controller, id, () -> {}, null, outstanding);
    }
}
