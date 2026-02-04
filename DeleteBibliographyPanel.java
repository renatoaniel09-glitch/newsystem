package com.library;

import javax.swing.*;
import java.awt.*;

public final class DeleteBibliographyPanel extends JPanel {

    private final SelectAccessionPanel picker = new SelectAccessionPanel();

    private Runnable onDeleted;
    private Runnable onClose;

    public DeleteBibliographyPanel() {
        setLayout(new BorderLayout(8, 8));

        picker.setPrimaryActionText("Delete");
        picker.setOnCancel(() -> {
            if (onClose != null) onClose.run();
        });

        picker.setOnSelected((selected, selectedTable) -> {
            if (selected == null || selectedTable == null) return;
            if (selected.accessionId == null) {
                JOptionPane.showMessageDialog(this, "Missing record ID; cannot delete.", "Delete Bibliography", JOptionPane.ERROR_MESSAGE);
                return;
            }

            String label = (selected.accessionNo == null || selected.accessionNo.isBlank())
                    ? "ID " + selected.accessionId
                    : ("Accession No: " + selected.accessionNo);
            String titleText = (selected.title == null || selected.title.isBlank()) ? "" : ("\nTitle: " + selected.title);

            int confirm = JOptionPane.showConfirmDialog(
                    this,
                    "Delete this bibliography record?\n\n" + label + titleText + "\n\nTable: " + selectedTable,
                    "Confirm Delete",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE
            );
            if (confirm != JOptionPane.YES_OPTION) return;

            // Prompt for username, password, and required reason before deleting
            JTextField userField = new JTextField(15);
            JPasswordField passField = new JPasswordField(15);
            JTextArea reasonArea = new JTextArea(4, 36);
            reasonArea.setLineWrap(true);
            reasonArea.setWrapStyleWord(true);
            JScrollPane reasonScroll = new JScrollPane(reasonArea,
                    JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                    JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);

            JPanel input = new JPanel(new GridBagLayout());
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.insets = new Insets(6, 6, 6, 6);
            gbc.gridx = 0; gbc.gridy = 0; gbc.anchor = GridBagConstraints.LINE_END;
            input.add(new JLabel("Username:"), gbc);
            gbc.gridx = 1; gbc.anchor = GridBagConstraints.LINE_START;
            input.add(userField, gbc);

            gbc.gridx = 0; gbc.gridy = 1; gbc.anchor = GridBagConstraints.LINE_END;
            input.add(new JLabel("Password:"), gbc);
            gbc.gridx = 1; gbc.anchor = GridBagConstraints.LINE_START;
            input.add(passField, gbc);

            gbc.gridx = 0; gbc.gridy = 2; gbc.anchor = GridBagConstraints.FIRST_LINE_END;
            input.add(new JLabel("Reason (required):"), gbc);
            gbc.gridx = 1; gbc.anchor = GridBagConstraints.LINE_START;
            input.add(reasonScroll, gbc);

            int auth = JOptionPane.showConfirmDialog(this, input, "Confirm Delete - Enter credentials and reason", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (auth != JOptionPane.OK_OPTION) return;

            String username = userField.getText().trim();
            String password = new String(passField.getPassword());
            String reason = reasonArea.getText().trim();
            if (reason.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Delete reason is required.", "Delete Bibliography", JOptionPane.ERROR_MESSAGE);
                return;
            }

                try {
                UserDao ud = new UserDao();
                boolean ok = ud.verifyCredentials(username, password);
                if (!ok) {
                    JOptionPane.showMessageDialog(this, "Invalid username or password.", "Delete Bibliography", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                // Check that the authenticated user has permission to delete catalog entries
                boolean allowed = false;
                try {
                    AdminDao ad = new AdminDao();
                    String url = DbConfig.getUrl();
                    String dbUser = DbConfig.getUser();
                    String dbPass = DbConfig.getPassword();
                    try (java.sql.Connection conn = java.sql.DriverManager.getConnection(url, dbUser, dbPass)) {
                        AdminUser au = ad.findByUsername(conn, username);
                        if (au != null) {
                            String role = au.getRole();
                            if ("admin".equalsIgnoreCase(role) || "admin".equalsIgnoreCase(au.getUsername())) allowed = true;
                            if (!allowed) {
                                java.util.Set<String> p = au.getPermissionsSet();
                                if (p != null && p.contains("delete_catalog")) allowed = true;
                            }
                        }
                    }
                } catch (Exception ignore) {}

                if (!allowed) {
                    JOptionPane.showMessageDialog(this, "You don't have permission to delete catalog entries.", "Permission Denied", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                int deleted = new AccessionDao().deleteByIdFromTable(selectedTable, selected.accessionId);
                try {
                    new DeleteAuditDao().insertAudit(selected.accessionId, selected.accessionNo, selectedTable, username, reason);
                } catch (Exception ae) {
                    JOptionPane.showMessageDialog(this, "Warning: could not record delete audit: " + ae.getMessage(), "Audit Warning", JOptionPane.WARNING_MESSAGE);
                }

                if (deleted > 0) {
                    JOptionPane.showMessageDialog(this, "Deleted successfully.", "Delete Bibliography", JOptionPane.INFORMATION_MESSAGE);
                } else {
                    JOptionPane.showMessageDialog(this, "Nothing deleted (record not found).", "Delete Bibliography", JOptionPane.WARNING_MESSAGE);
                }
                picker.refreshData();
                if (onDeleted != null) onDeleted.run();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Delete failed: " + ex.getMessage(), "Delete Bibliography", JOptionPane.ERROR_MESSAGE);
            }
        });

        add(picker, BorderLayout.CENTER);
    }

    public void setOnDeleted(Runnable onDeleted) {
        this.onDeleted = onDeleted;
    }

    public void setOnClose(Runnable onClose) {
        this.onClose = onClose;
    }

    public void requestInitialFocus() {
        picker.requestInitialFocus();
    }

    public void refreshData() {
        picker.refreshData();
    }
}
