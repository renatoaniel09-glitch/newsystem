package com.library;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.sql.Connection;
import java.sql.DriverManager;

public class AddAdminUserPanel extends JPanel {
    private final JTextField tfUsername = new JTextField(24);
    private final JTextField tfFirst = new JTextField(24);
    private final JTextField tfLast = new JTextField(24);
    private final JTextField tfDisplay = new JTextField(24);
    private final JTextArea taAddress = new JTextArea(4, 24);
    private final JPasswordField pfPassword = new JPasswordField(24);
    private final JComboBox<String> cbRole = new JComboBox<>(new String[]{"admin", "staff", "librarian"});
    // Permission checkboxes
    private final JCheckBox cbCirculation = new JCheckBox("Circulation");
    private final JCheckBox cbCataloging = new JCheckBox("Cataloging");
    private final JCheckBox cbReports = new JCheckBox("Reports");
    private final JCheckBox cbTransactions = new JCheckBox("Transactions");
    private final JCheckBox cbManageStaff = new JCheckBox("Manage Staff");
    private final JCheckBox cbDeleteCatalog = new JCheckBox("Delete Catalog");

    public AddAdminUserPanel() {
        setLayout(new BorderLayout(8,8));
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(2,2,2,2);
        gbc.anchor = GridBagConstraints.WEST;

        // Initialize row counter
        int y = 0;
        addRow(form, gbc, y++, "Username:", tfUsername);
        addRow(form, gbc, y++, "First name:", tfFirst);
        addRow(form, gbc, y++, "Last name:", tfLast);
        addRow(form, gbc, y++, "Display name:", tfDisplay);
        addRow(form, gbc, y++, "Role:", cbRole);

        // Address row: label right-aligned, textarea fills both directions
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

        // Permission checkboxes row
        JPanel perms = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        perms.add(cbCirculation);
        perms.add(cbCataloging);
        perms.add(cbReports);
        perms.add(cbTransactions);
        perms.add(cbManageStaff);
        perms.add(cbDeleteCatalog);
        addRow(form, gbc, y++, "Permissions:", perms);

        // center the form inside the panel
        JPanel centerWrap = new JPanel(new FlowLayout(FlowLayout.CENTER));
        centerWrap.add(form);
        add(centerWrap, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton cancel = new JButton("Clear");
        JButton ok = new JButton("Create");
        buttons.add(cancel);
        buttons.add(ok);
        add(buttons, BorderLayout.SOUTH);

        ok.addActionListener((ActionEvent e) -> onCreate());
        cancel.addActionListener(e -> onCancel());
    }

    // Public getters to access entered values when used as a dialog
    public String getUsernameValue() { return tfUsername.getText().trim(); }
    public String getPasswordValue() { return new String(pfPassword.getPassword()); }
    public String getFirstNameValue() { return tfFirst.getText().trim(); }
    public String getLastNameValue() { return tfLast.getText().trim(); }
    public String getDisplayNameValue() { return tfDisplay.getText().trim(); }
    public String getAddressValue() { return taAddress.getText().trim(); }
    public String getRoleValue() { return (String) cbRole.getSelectedItem(); }
    public java.util.Set<String> getPermissionsSet() {
        java.util.Set<String> s = new java.util.HashSet<>();
        if (cbCirculation.isSelected()) s.add("circulation");
        if (cbCataloging.isSelected()) s.add("cataloging");
        if (cbReports.isSelected()) s.add("report");
        if (cbTransactions.isSelected()) s.add("transactions");
        if (cbManageStaff.isSelected()) s.add("staff");
        return s;
    }

    private void addRow(JPanel p, GridBagConstraints gbc, int y, String label, Component comp) {
        JLabel lbl = new JLabel(label);
        lbl.setHorizontalAlignment(SwingConstants.RIGHT);
        // tighten label width so it stays close to field
        lbl.setPreferredSize(new Dimension(90, lbl.getPreferredSize().height));
        gbc.gridx = 0; gbc.gridy = y; gbc.weightx = 0; gbc.fill = GridBagConstraints.NONE; gbc.anchor = GridBagConstraints.EAST;
        p.add(lbl, gbc);
        gbc.gridx = 1; gbc.gridy = y; gbc.weightx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.anchor = GridBagConstraints.WEST;
        p.add(comp, gbc);
    }

    private void onCancel() {
        tfUsername.setText("");
        tfFirst.setText("");
        tfLast.setText("");
        tfDisplay.setText("");
        taAddress.setText("");
        pfPassword.setText("");
        cbRole.setSelectedIndex(0);
    }

    private void onCreate() {
        String username = tfUsername.getText().trim();
        String first = tfFirst.getText().trim();
        String last = tfLast.getText().trim();
        String display = tfDisplay.getText().trim();
        String address = taAddress.getText().trim();
        String role = (String) cbRole.getSelectedItem();
        char[] pw = pfPassword.getPassword();
        if (username.isEmpty() || pw == null || pw.length == 0) {
            JOptionPane.showMessageDialog(this, "Username and password are required.", "Validation", JOptionPane.WARNING_MESSAGE);
            return;
        }

        try {
            UserDao ud = new UserDao();
            boolean loginCreated;
            try {
                loginCreated = ud.createUser(username, new String(pw));
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Failed to create login: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }

            if (!loginCreated) {
                JOptionPane.showMessageDialog(this, "Failed to create login for user.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }

            AdminUser u = new AdminUser();
            u.setUsername(username);
            u.setFirstName(first);
            u.setLastName(last);
            u.setDisplayName(display);
            u.setAddress(address);
            u.setRole(role);
            u.setPasswordHash(null);
            // collect permissions selected
            java.util.List<String> permsList = new java.util.ArrayList<>();
            if (cbCirculation.isSelected()) permsList.add("circulation");
            if (cbCataloging.isSelected()) permsList.add("cataloging");
            if (cbReports.isSelected()) permsList.add("report");
            if (cbTransactions.isSelected()) permsList.add("transactions");
            if (cbManageStaff.isSelected()) permsList.add("staff");
            if (cbDeleteCatalog.isSelected()) permsList.add("delete_catalog");
            String permsCsv = String.join(",", permsList);
            u.setPermissions(permsCsv);

            String url = DbConfig.getUrl();
            String dbUser = DbConfig.getUser();
            String dbPass = DbConfig.getPassword();
            try (Connection c = DriverManager.getConnection(url, dbUser, dbPass)) {
                AdminDao dao = new AdminDao();
                long id = dao.create(c, u);
                if (id > 0) {
                    JOptionPane.showMessageDialog(this, "User created.", "Created", JOptionPane.INFORMATION_MESSAGE);
                    onCancel();
                    return;
                } else {
                    JOptionPane.showMessageDialog(this, "Failed to create user record.", "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error creating user: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
