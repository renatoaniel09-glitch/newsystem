package com.library;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.sql.Connection;
import java.sql.DriverManager;

public class AddAdminUserDialog extends JDialog {
    private final JTextField tfUsername = new JTextField(24);
    private final JTextField tfFirst = new JTextField(24);
    private final JTextField tfLast = new JTextField(24);
    private final JTextField tfDisplay = new JTextField(24);
    private final JTextArea taAddress = new JTextArea(4, 24);
    private final JPasswordField pfPassword = new JPasswordField(24);
    private final JComboBox<String> cbRole = new JComboBox<>(new String[]{"admin", "staff", "librarian"});

    private boolean succeeded = false;

    public AddAdminUserDialog(Window owner) {
        super(owner, "Create New User", ModalityType.APPLICATION_MODAL);
        setLayout(new BorderLayout(8,8));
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

        // Address row: use right-aligned label and textarea that fills both axes
        JLabel lblAddr = new JLabel("Address:");
        lblAddr.setHorizontalAlignment(SwingConstants.RIGHT);
        gbc.gridx = 0; gbc.gridy = y; gbc.gridwidth = 1; gbc.fill = GridBagConstraints.NONE; gbc.anchor = GridBagConstraints.EAST;
        form.add(lblAddr, gbc);
        gbc.gridx = 1; gbc.gridy = y++; gbc.fill = GridBagConstraints.BOTH; gbc.weightx = 1; gbc.weighty = 0.2;
        form.add(new JScrollPane(taAddress), gbc);

        addRow(form, gbc, y++, "Password:", pfPassword);

        JPanel centerWrap = new JPanel(new FlowLayout(FlowLayout.CENTER));
        centerWrap.add(form);
        add(centerWrap, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton ok = new JButton("Create");
        JButton cancel = new JButton("Cancel");
        buttons.add(cancel);
        buttons.add(ok);
        add(buttons, BorderLayout.SOUTH);

        ok.addActionListener((ActionEvent e) -> onCreate());
        cancel.addActionListener(e -> { succeeded = false; setVisible(false); });

        pack();
        setLocationRelativeTo(owner);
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
            // create login in users table (salted+SHA256) so account can log in immediately
            UserDao ud = new UserDao();
            boolean loginCreated = false;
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

            // save into admin_users table
            String url = "jdbc:postgresql://localhost:5432/librarydb";
            String dbUser = DbConfig.getUser();
            String dbPass = DbConfig.getPassword();
            try (Connection c = DriverManager.getConnection(url, dbUser, dbPass)) {
                AdminDao dao = new AdminDao();
                long id = dao.create(c, u);
                if (id > 0) {
                    JOptionPane.showMessageDialog(this, "User created.", "Created", JOptionPane.INFORMATION_MESSAGE);
                    succeeded = true;
                    setVisible(false);
                    return;
                } else {
                    JOptionPane.showMessageDialog(this, "Failed to create user record.", "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error creating user: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
    }

    public boolean isSucceeded() { return succeeded; }
}
