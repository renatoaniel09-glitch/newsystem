package com.library;

import javax.swing.*;
import java.awt.*;
import java.sql.SQLException;

public class BorrowTransactionEditor extends JDialog {
    private final BorrowDetailsController controller;
    private final long borrowId;

    private final JTextField tfBorrowerId = new JTextField(16);
    private final JTextField tfBorrowerName = new JTextField(24);
    private final JComboBox<String> cbType = new JComboBox<>(new String[]{"Student","Faculty","Staff","Visitor"});
    private final JComboBox<String> cbStudentLevel = new JComboBox<>(new String[]{"Senior High","College"});
    private final JTextField tfContact = new JTextField(16);
    private final JTextField tfEmail = new JTextField(24);

    public BorrowTransactionEditor(Window owner, BorrowDetailsController controller, long borrowId, BorrowDao.BorrowTransactionDetails details, Runnable onSaved) {
        super(owner, "Edit Transaction", ModalityType.APPLICATION_MODAL);
        this.controller = controller;
        this.borrowId = borrowId;

        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6,6,6,6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        int r = 0;
        gbc.gridx = 0; gbc.gridy = r; p.add(new JLabel("Borrower ID:"), gbc);
        gbc.gridx = 1; p.add(tfBorrowerId, gbc);
        r++;
        gbc.gridx = 0; gbc.gridy = r; p.add(new JLabel("Borrower Name:"), gbc);
        gbc.gridx = 1; p.add(tfBorrowerName, gbc);
        r++;
        gbc.gridx = 0; gbc.gridy = r; p.add(new JLabel("Type:"), gbc);
        gbc.gridx = 1; p.add(cbType, gbc);
        r++;
        JLabel lblStudentLevel = new JLabel("Student Level:");
        gbc.gridx = 0; gbc.gridy = r; p.add(lblStudentLevel, gbc);
        gbc.gridx = 1; p.add(cbStudentLevel, gbc);
        r++;
        gbc.gridx = 0; gbc.gridy = r; p.add(new JLabel("Contact No.:"), gbc);
        gbc.gridx = 1; p.add(tfContact, gbc);
        r++;
        gbc.gridx = 0; gbc.gridy = r; p.add(new JLabel("Email:"), gbc);
        gbc.gridx = 1; p.add(tfEmail, gbc);

        cbStudentLevel.setVisible(false);
        lblStudentLevel.setVisible(false);

        cbType.addActionListener(e -> {
            String sel = (String) cbType.getSelectedItem();
            boolean isStudent = sel != null && sel.toLowerCase().startsWith("student");
            cbStudentLevel.setVisible(isStudent);
            lblStudentLevel.setVisible(isStudent);
            if (!isStudent) cbStudentLevel.setSelectedIndex(0);
            pack();
        });

        if (details != null) {
            tfBorrowerId.setText(UIUtils.nvl(details.borrowerId));
            tfBorrowerName.setText(UIUtils.nvl(details.borrowerName));
            tfContact.setText(UIUtils.nvl(details.borrowerContactNo));
            tfEmail.setText(UIUtils.nvl(details.borrowerEmail));
            if (details.borrowerType != null) {
                String bt = details.borrowerType.trim();
                if (bt.toLowerCase().startsWith("student")) {
                    cbType.setSelectedItem("Student");
                    cbStudentLevel.setVisible(true);
                    lblStudentLevel.setVisible(true);
                    // parse possible level "Student - Senior High" or "Student - College"
                    String[] parts = bt.split("-", 2);
                    if (parts.length > 1) {
                        String lvl = parts[1].trim();
                        try { cbStudentLevel.setSelectedItem(lvl); } catch (Exception ignore) {}
                    }
                } else {
                    try { cbType.setSelectedItem(bt); } catch (Exception ignore) { cbType.setSelectedItem("Visitor"); }
                    cbStudentLevel.setVisible(false);
                    lblStudentLevel.setVisible(false);
                }
            }
        }

        JPanel foot = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton save = new JButton("Save");
        JButton cancel = new JButton("Cancel");
        foot.add(cancel); foot.add(save);

        cancel.addActionListener(a -> dispose());

        save.addActionListener(a -> {
            String newId = tfBorrowerId.getText().trim();
            String newName = tfBorrowerName.getText().trim();
            String newType = (String) cbType.getSelectedItem();
            if ("Student".equalsIgnoreCase(newType) && cbStudentLevel.isVisible()) {
                String lvl = (String) cbStudentLevel.getSelectedItem();
                if (lvl != null && !lvl.isBlank()) newType = "Student - " + lvl;
            }
            String newContact = tfContact.getText().trim();
            String newEmail = tfEmail.getText().trim();

            if (newName.isEmpty()) {
                JOptionPane.showMessageDialog(BorrowTransactionEditor.this, "Borrower name is required.", "Validation", JOptionPane.WARNING_MESSAGE);
                return;
            }

            try {
                int updated = controller.updateBorrowTransactionInfo(borrowId, newId, newName, newType, newContact, newEmail);
                if (updated > 0) {
                    if (onSaved != null) onSaved.run();
                    JOptionPane.showMessageDialog(BorrowTransactionEditor.this, "Transaction updated.", "Edit Transaction", JOptionPane.INFORMATION_MESSAGE);
                    dispose();
                } else {
                    JOptionPane.showMessageDialog(BorrowTransactionEditor.this, "No rows updated.", "Edit Transaction", JOptionPane.WARNING_MESSAGE);
                }
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(BorrowTransactionEditor.this, "Error updating transaction: " + ex.getMessage(), "Edit Transaction", JOptionPane.ERROR_MESSAGE);
            }
        });

        JPanel host = new JPanel(new BorderLayout(6,6));
        host.setBorder(BorderFactory.createEmptyBorder(12,12,12,12));
        host.add(p, BorderLayout.CENTER);
        host.add(foot, BorderLayout.SOUTH);

        setContentPane(host);
        pack();
        setLocationRelativeTo(owner);
    }

    public static void showDialog(Component parent, BorrowDetailsController controller, long borrowId, BorrowDao.BorrowTransactionDetails details, Runnable onSaved) {
        Window owner = SwingUtilities.getWindowAncestor(parent);
        BorrowTransactionEditor dlg = new BorrowTransactionEditor(owner, controller, borrowId, details, onSaved);
        dlg.setVisible(true);
    }
}
