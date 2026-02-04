package com.library;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;

public class ManagePaymentsDialog {

    public static void show(Window owner, BorrowDetailsController controller, long borrowItemId, Runnable onUpdated, String borrowerName, java.math.BigDecimal suggestedAmount) {
        try {
            java.util.List<BorrowDao.BorrowPaymentRecord> payments = controller.getPaymentsForBorrowItem(borrowItemId);

            String[] cols = new String[]{"Payment ID", "Amount", "Paid At", "Paid By"};
            DefaultTableModel pm = new DefaultTableModel(cols, 0) {
                @Override public boolean isCellEditable(int r, int c) { return false; }
            };
            for (BorrowDao.BorrowPaymentRecord p : payments) {
                String paidAt = p.paidAt == null ? "" : p.paidAt.toString();
                pm.addRow(new Object[]{p.paymentId, p.amount == null ? "" : p.amount.toPlainString(), paidAt, UIUtils.nvl(p.paidBy)});
            }

            JTable table = new JTable(pm);
            table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            JScrollPane sp = new JScrollPane(table);
            sp.setPreferredSize(new Dimension(540, 240));

            JButton addBtn = new JButton("Add Payment");
            JButton delBtn = new JButton("Delete Payment");
            JButton closeBtn = new JButton("Close");

            JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT));
            btns.add(addBtn); btns.add(delBtn); btns.add(closeBtn);

            JPanel host = new JPanel(new BorderLayout(6,6));
            host.add(sp, BorderLayout.CENTER);
            host.add(btns, BorderLayout.SOUTH);

            final JDialog dlg = new JDialog(owner, "Manage Payments", Dialog.ModalityType.APPLICATION_MODAL);
            dlg.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
            dlg.setContentPane(host);
            dlg.pack();
            dlg.setLocationRelativeTo(owner);

            addBtn.addActionListener(e -> {
                try {
                    // compute fee and outstanding
                    java.math.BigDecimal feeAmt = controller.getBorrowItemFeeAmount(borrowItemId);
                    if ((feeAmt == null || feeAmt.compareTo(java.math.BigDecimal.ZERO) == 0) && suggestedAmount != null) {
                        feeAmt = suggestedAmount;
                    }

                    java.math.BigDecimal sumPayments = java.math.BigDecimal.ZERO;
                    java.util.List<BorrowDao.BorrowPaymentRecord> paysBefore = controller.getPaymentsForBorrowItem(borrowItemId);
                    if (paysBefore != null) {
                        for (BorrowDao.BorrowPaymentRecord p : paysBefore) if (p.amount != null) sumPayments = sumPayments.add(p.amount);
                    }

                    if (feeAmt == null || feeAmt.compareTo(java.math.BigDecimal.ZERO) == 0) {
                        JOptionPane.showMessageDialog(dlg, "No fee recorded for this item. Record fee first before adding payment.", "Payment", JOptionPane.INFORMATION_MESSAGE);
                        return;
                    }

                    java.math.BigDecimal outstanding = feeAmt.subtract(sumPayments);
                    if (outstanding.compareTo(java.math.BigDecimal.ZERO) <= 0) {
                        JOptionPane.showMessageDialog(dlg, "This fee is already fully paid.", "Payment", JOptionPane.INFORMATION_MESSAGE);
                        return;
                    }

                    JPanel panel = new JPanel(new GridBagLayout());
                    GridBagConstraints gbc = new GridBagConstraints();
                    gbc.insets = new Insets(6,6,6,6); gbc.fill = GridBagConstraints.HORIZONTAL;
                    gbc.gridx = 0; gbc.gridy = 0; panel.add(new JLabel("Outstanding:"), gbc);
                    gbc.gridx = 1; JLabel outLbl = new JLabel(outstanding.toPlainString()); panel.add(outLbl, gbc);
                    gbc.gridx = 0; gbc.gridy = 1; panel.add(new JLabel("Amount:"), gbc);
                    gbc.gridx = 1; JTextField amtField = new JTextField(12); panel.add(amtField, gbc);
                    // prefill with outstanding
                    try { amtField.setText(outstanding.toPlainString()); } catch (Exception ignore) {}
                    gbc.gridx = 0; gbc.gridy = 2; panel.add(new JLabel("Paid By:"), gbc);
                    gbc.gridx = 1; JTextField byField = new JTextField(24); byField.setText(borrowerName == null ? "" : borrowerName); panel.add(byField, gbc);

                    int rr = JOptionPane.showConfirmDialog(dlg, panel, "Record Payment", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
                    if (rr != JOptionPane.OK_OPTION) return;
                    java.math.BigDecimal amount;
                    try { amount = new java.math.BigDecimal(amtField.getText().trim()); } catch (Exception ex) { JOptionPane.showMessageDialog(dlg, "Invalid amount.", "Payment", JOptionPane.ERROR_MESSAGE); return; }
                    if (amount.compareTo(java.math.BigDecimal.ZERO) <= 0) { JOptionPane.showMessageDialog(dlg, "Amount must be greater than zero.", "Payment", JOptionPane.ERROR_MESSAGE); return; }
                    // Disallow underpayment and overpayment: payment must equal outstanding
                    if (amount.compareTo(outstanding) < 0) { JOptionPane.showMessageDialog(dlg, "Amount is less than outstanding fee. Enter the full outstanding amount: " + outstanding.toPlainString(), "Payment", JOptionPane.ERROR_MESSAGE); return; }
                    if (amount.compareTo(outstanding) > 0) { JOptionPane.showMessageDialog(dlg, "Amount cannot exceed outstanding fee: " + outstanding.toPlainString(), "Payment", JOptionPane.ERROR_MESSAGE); return; }

                    String paidBy = byField.getText().trim(); if (paidBy.isEmpty()) paidBy = null;
                    controller.recordPaymentForBorrowItem(borrowItemId, amount, paidBy);
                    java.util.List<BorrowDao.BorrowPaymentRecord> updated = controller.getPaymentsForBorrowItem(borrowItemId);
                    pm.setRowCount(0);
                    for (BorrowDao.BorrowPaymentRecord p : updated) pm.addRow(new Object[]{p.paymentId, p.amount == null ? "" : p.amount.toPlainString(), p.paidAt == null ? "" : p.paidAt.toString(), UIUtils.nvl(p.paidBy)});
                    if (onUpdated != null) onUpdated.run();
                } catch (SQLException ex) {
                    JOptionPane.showMessageDialog(dlg, "Error recording payment: " + ex.getMessage(), "Payment", JOptionPane.ERROR_MESSAGE);
                }
            });

            delBtn.addActionListener(e -> {
                int vr = table.getSelectedRow();
                if (vr < 0) { JOptionPane.showMessageDialog(dlg, "Select a payment first.", "Delete", JOptionPane.INFORMATION_MESSAGE); return; }
                int mr = table.convertRowIndexToModel(vr);
                Object pidObj = pm.getValueAt(mr, 0);
                if (pidObj == null) return;
                long pid;
                try { pid = Long.parseLong(String.valueOf(pidObj)); } catch (Exception ex) { return; }
                int rr = JOptionPane.showConfirmDialog(dlg, "Delete payment " + pid + "? This cannot be undone.", "Confirm Delete", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                if (rr != JOptionPane.YES_OPTION) return;
                try {
                    controller.deletePayment(pid);
                    java.util.List<BorrowDao.BorrowPaymentRecord> updated = controller.getPaymentsForBorrowItem(borrowItemId);
                    pm.setRowCount(0);
                    for (BorrowDao.BorrowPaymentRecord p : updated) pm.addRow(new Object[]{p.paymentId, p.amount == null ? "" : p.amount.toPlainString(), p.paidAt == null ? "" : p.paidAt.toString(), UIUtils.nvl(p.paidBy)});
                    if (onUpdated != null) onUpdated.run();
                } catch (SQLException ex) {
                    JOptionPane.showMessageDialog(dlg, "Error deleting payment: " + ex.getMessage(), "Delete", JOptionPane.ERROR_MESSAGE);
                }
            });

            closeBtn.addActionListener(e -> dlg.dispose());

            dlg.setVisible(true);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(owner == null ? null : owner, "Error loading payments: " + ex.getMessage(), "Payments", JOptionPane.ERROR_MESSAGE);
        }
    }
}
