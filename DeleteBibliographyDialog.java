package com.library;

import javax.swing.*;
import java.awt.*;

public final class DeleteBibliographyDialog extends JDialog {

    private DeleteBibliographyDialog(Window owner) {
        super(owner, "Delete Bibliography", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(8, 8));

        JPanel top = new JPanel(new BorderLayout());
        top.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));
        JLabel title = new JLabel("Select Record to Delete", SwingConstants.LEFT);
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
        top.add(title, BorderLayout.WEST);
        add(top, BorderLayout.NORTH);

        SelectAccessionPanel pick = new SelectAccessionPanel();
        pick.setPrimaryActionText("Delete");
        pick.setOnCancel(this::dispose);
        pick.setOnSelected((selected, selectedTable) -> {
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

                int deleted = new AccessionDao().deleteByIdFromTable(selectedTable, selected.accessionId);
                // log the deletion attempt regardless of outcome
                try {
                    new DeleteAuditDao().insertAudit(selected.accessionId, selected.accessionNo, selectedTable, username, reason);
                } catch (Exception ae) {
                    // non-fatal: show warning but continue
                    JOptionPane.showMessageDialog(this, "Warning: could not record delete audit: " + ae.getMessage(), "Audit Warning", JOptionPane.WARNING_MESSAGE);
                }

                if (deleted > 0) {
                    JOptionPane.showMessageDialog(this, "Deleted successfully.", "Delete Bibliography", JOptionPane.INFORMATION_MESSAGE);
                } else {
                    JOptionPane.showMessageDialog(this, "Nothing deleted (record not found).", "Delete Bibliography", JOptionPane.WARNING_MESSAGE);
                }
                pick.refreshData();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Delete failed: " + ex.getMessage(), "Delete Bibliography", JOptionPane.ERROR_MESSAGE);
            }
        });

        add(pick, BorderLayout.CENTER);

        setMinimumSize(new Dimension(900, 520));
        setLocationRelativeTo(owner);
    }

    public static void show(Component parent) {
        Window owner = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        DeleteBibliographyDialog d = new DeleteBibliographyDialog(owner);
        d.setVisible(true);
    }
}
