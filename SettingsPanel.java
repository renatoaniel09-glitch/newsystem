package com.library;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.io.IOException;

public class SettingsPanel extends JPanel {

    private final JTextField libName = new JTextField(30);
    private final JTextField libAddress = new JTextField(30);
    private final JTextField loanDays = new JTextField(4);
    private final JTextField perDayRate = new JTextField(8);
    private final JTextField currency = new JTextField(6);
    private final JCheckBox notifyEnabled = new JCheckBox("Enable notifications");
    private final JTextField notifyPoll = new JTextField(4);

    public SettingsPanel() {
        setLayout(new BorderLayout(6,6));
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6,6,6,6); gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.HORIZONTAL;

        int r = 0;
        addRow(p, gbc, r++, "Library Name:", libName);
        addRow(p, gbc, r++, "Address:", libAddress);
        addRow(p, gbc, r++, "Default Loan (days):", loanDays);
        addRow(p, gbc, r++, "Per-day Penalty:", perDayRate);
        addRow(p, gbc, r++, "Currency:", currency);
        addRow(p, gbc, r++, "", notifyEnabled);
        addRow(p, gbc, r++, "Notification Poll (s):", notifyPoll);

        add(p, BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton save = new JButton("Save");
        JButton reload = new JButton("Reload");
        btns.add(reload); btns.add(save);
        add(btns, BorderLayout.SOUTH);

        save.addActionListener(this::onSave);
        reload.addActionListener(e -> load());

        load();
    }

    private static void addRow(JPanel p, GridBagConstraints gbc, int row, String label, JComponent comp) {
        gbc.gridy = row; gbc.gridx = 0; gbc.weightx = 0; p.add(new JLabel(label), gbc);
        gbc.gridx = 1; gbc.weightx = 1; p.add(comp, gbc);
    }

    private void load() {
        AppSettings s = AppSettings.get();
        libName.setText(s.getLibraryName());
        libAddress.setText(s.getLibraryAddress());
        loanDays.setText(String.valueOf(s.getDefaultLoanDays()));
        perDayRate.setText(s.getPerDayRate());
        currency.setText(s.getCurrency());
        notifyEnabled.setSelected(s.isNotificationsEnabled());
        notifyPoll.setText(String.valueOf(s.getNotificationPollSeconds()));
    }

    private void onSave(ActionEvent ev) {
        AppSettings s = AppSettings.get();
        s.setLibraryName(libName.getText().trim());
        s.setLibraryAddress(libAddress.getText().trim());
        try { s.setDefaultLoanDays(Integer.parseInt(loanDays.getText().trim())); } catch (Exception ignore) {}
        s.setPerDayRate(perDayRate.getText().trim());
        s.setCurrency(currency.getText().trim());
        s.setNotificationsEnabled(notifyEnabled.isSelected());
        try { s.setNotificationPollSeconds(Integer.parseInt(notifyPoll.getText().trim())); } catch (Exception ignore) {}

        try {
            s.save();
            JOptionPane.showMessageDialog(this, "Settings saved.", "Settings", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Failed to save settings: " + ex.getMessage(), "Settings", JOptionPane.ERROR_MESSAGE);
        }
    }
}
