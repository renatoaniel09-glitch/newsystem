package com.library;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.sql.Connection;
import java.sql.DriverManager;

public class EditAdminUserDialog extends JDialog {
    private final JTextField tfUsername = new JTextField(24);
    private final JTextField tfFirst = new JTextField(24);
    private final JTextField tfLast = new JTextField(24);
    private final JTextField tfDisplay = new JTextField(24);
    private final JTextArea taAddress = new JTextArea(4, 24);
    private final JPasswordField pfPassword = new JPasswordField(24);
    private final JComboBox<String> cbRole = new JComboBox<>(new String[]{"admin", "staff", "librarian"});
    private final JCheckBox cbCirculation = new JCheckBox("Circulation");
    private final JCheckBox cbCataloging = new JCheckBox("Cataloging");
    private final JCheckBox cbReports = new JCheckBox("Reports");
    private final JCheckBox cbTransactions = new JCheckBox("Transactions");
    private final JCheckBox cbManageStaff = new JCheckBox("Manage Staff");
    private final JCheckBox cbDeleteCatalog = new JCheckBox("Delete Catalog");

    private final AdminUser user;
    private boolean saved = false;

    public EditAdminUserDialog(Window owner, AdminUser user) {
        super(owner, "Edit User", ModalityType.APPLICATION_MODAL);
        this.user = user;
        buildUI();
        loadUser();
        pack();
        setLocationRelativeTo(owner);
    }

    private void buildUI() {
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(2,2,2,2);
        gbc.anchor = GridBagConstraints.WEST;
        int y = 0;
        addRow(form, gbc, y++, "Username:", tfUsername);
        addRow(form, gbc, y++, "First name:", tfFirst);
        addRow(form, gbc, y++, "Last name:", tfLast);
        addRow(form, gbc, y++, "Display name:", tfDisplay);
        addRow(form, gbc, y++, "Role:", cbRole);

        JLabel lblAddr = new JLabel("Address:");
        lblAddr.setHorizontalAlignment(SwingConstants.RIGHT);
        gbc.gridx = 0; gbc.gridy = y; gbc.gridwidth = 1; gbc.fill = GridBagConstraints.NONE; gbc.anchor = GridBagConstraints.EAST; gbc.weighty = 0;
        form.add(lblAddr, gbc);
        gbc.gridx = 1; gbc.gridy = y++; gbc.fill = GridBagConstraints.BOTH; gbc.weightx = 1; gbc.weighty = 0.2;
        form.add(new JScrollPane(taAddress), gbc);

        // Password field with show/hide toggle
        JPanel pwPanel = new JPanel(new BorderLayout(6,0));
        pwPanel.add(pfPassword, BorderLayout.CENTER);
        final char pwEcho = pfPassword.getEchoChar();
        JCheckBox cbShow = new JCheckBox("Show");
        cbShow.addActionListener(e -> {
            if (cbShow.isSelected()) pfPassword.setEchoChar((char)0);
            else pfPassword.setEchoChar(pwEcho);
        });
        pwPanel.add(cbShow, BorderLayout.EAST);
        addRow(form, gbc, y++, "Password:", pwPanel);

        JPanel perms = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        perms.add(cbCirculation);
        perms.add(cbCataloging);
        perms.add(cbReports);
        perms.add(cbTransactions);
        perms.add(cbManageStaff);
        perms.add(cbDeleteCatalog);
        addRow(form, gbc, y++, "Permissions:", perms);

        JPanel centerWrap = new JPanel(new FlowLayout(FlowLayout.CENTER));
        centerWrap.add(form);
        getContentPane().add(centerWrap, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton cancel = new JButton("Cancel");
        JButton save = new JButton("Save");
        buttons.add(cancel);
        buttons.add(save);
        getContentPane().add(buttons, BorderLayout.SOUTH);

        cancel.addActionListener(e -> dispose());
        save.addActionListener(this::onSave);
    }

    private void addRow(JPanel p, GridBagConstraints gbc, int y, String label, Component comp) {
        JLabel lbl = new JLabel(label);
        lbl.setHorizontalAlignment(SwingConstants.RIGHT);
        lbl.setPreferredSize(new Dimension(90, lbl.getPreferredSize().height));
        gbc.gridx = 0; gbc.gridy = y; gbc.weightx = 0; gbc.fill = GridBagConstraints.NONE; gbc.anchor = GridBagConstraints.EAST;
        p.add(lbl, gbc);
        gbc.gridx = 1; gbc.gridy = y; gbc.weightx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.anchor = GridBagConstraints.WEST;
        p.add(comp, gbc);
    }

    private void loadUser() {
        if (user == null) return;
        tfUsername.setText(user.getUsername());
        tfUsername.setEditable(false);
        tfFirst.setText(user.getFirstName());
        tfLast.setText(user.getLastName());
        tfDisplay.setText(user.getDisplayName());
        taAddress.setText(user.getAddress());
        if (user.getRole() != null) cbRole.setSelectedItem(user.getRole());
        java.util.Set<String> perms = user.getPermissionsSet();
        cbCirculation.setSelected(perms.contains("circulation"));
        cbCataloging.setSelected(perms.contains("cataloging"));
        cbReports.setSelected(perms.contains("report"));
        cbTransactions.setSelected(perms.contains("transactions"));
        cbManageStaff.setSelected(perms.contains("staff"));
        cbDeleteCatalog.setSelected(perms.contains("delete_catalog"));
    }

    private void onSave(ActionEvent ev) {
        try {
            user.setFirstName(tfFirst.getText().trim());
            user.setLastName(tfLast.getText().trim());
            user.setDisplayName(tfDisplay.getText().trim());
            user.setAddress(taAddress.getText().trim());
            user.setRole((String)cbRole.getSelectedItem());
            char[] pw = pfPassword.getPassword();
            if (pw != null && pw.length > 0) {
                // update password via UserDao
                try { new UserDao().updatePassword(user.getUsername(), new String(pw)); } catch (Exception ignore) {}
            }
            java.util.List<String> permsList = new java.util.ArrayList<>();
            if (cbCirculation.isSelected()) permsList.add("circulation");
            if (cbCataloging.isSelected()) permsList.add("cataloging");
            if (cbReports.isSelected()) permsList.add("report");
            if (cbTransactions.isSelected()) permsList.add("transactions");
            if (cbManageStaff.isSelected()) permsList.add("staff");
            if (cbDeleteCatalog.isSelected()) permsList.add("delete_catalog");
            user.setPermissions(String.join(",", permsList));

            String url = DbConfig.getUrl();
            String dbUser = DbConfig.getUser();
            String dbPass = DbConfig.getPassword();
            try (Connection c = DriverManager.getConnection(url, dbUser, dbPass)) {
                AdminDao dao = new AdminDao();
                boolean ok = dao.update(c, user);
                if (ok) {
                    saved = true;
                    JOptionPane.showMessageDialog(this, "User updated.", "Saved", JOptionPane.INFORMATION_MESSAGE);
                    dispose();
                    return;
                } else {
                    JOptionPane.showMessageDialog(this, "No changes saved.", "Info", JOptionPane.INFORMATION_MESSAGE);
                }
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error saving user: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    public boolean isSaved() { return saved; }
}
