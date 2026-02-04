package com.library;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class TermsDialog {
    /**
     * Shows a modal Terms and Conditions dialog. Returns true if user accepts.
     */
    public static boolean showTermsDialog(Component parent, String username) {
    return showTermsDialogHtml(
        parent,
        "Terms and Conditions",
        TermsAndConditions.getHtml(),
        "I confirm I am authorized to use this system and I agree to these terms."
    );
    }

    /**
     * Shows a modal Terms dialog using HTML loaded from a classpath resource.
     * Returns true if user accepts.
     */
    public static boolean showTermsDialogFromResource(Component parent, String title, String classpathResource) {
        String html;
        try {
            html = readClasspathUtf8(classpathResource);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(
                    parent,
                    "Unable to load terms file: " + classpathResource + "\n\n" + e.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
            return false;
        }
        return showTermsDialogHtml(parent, title, html, "I have read and agree to the terms.");
    }

    /**
     * Same as {@link #showTermsDialogFromResource(Component, String, String)} but allows customizing the checkbox text.
     */
    public static boolean showTermsDialogFromResource(Component parent, String title, String classpathResource, String acknowledgementText) {
        String html;
        try {
            html = readClasspathUtf8(classpathResource);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(
                    parent,
                    "Unable to load terms file: " + classpathResource + "\n\n" + e.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
            return false;
        }
        return showTermsDialogHtml(parent, title, html, acknowledgementText);
    }

    private static String readClasspathUtf8(String classpathResource) throws IOException {
        String normalized = classpathResource;
        if (normalized == null || normalized.isBlank()) {
            throw new IOException("Resource path is empty.");
        }
        if (!normalized.startsWith("/")) {
            normalized = "/" + normalized;
        }

        try (InputStream in = TermsDialog.class.getResourceAsStream(normalized)) {
            if (in == null) {
                throw new IOException("Resource not found on classpath.");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static boolean showTermsDialogHtml(Component parent, String title, String html, String acknowledgementText) {
        final boolean[] accepted = {false};

        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(parent), title, Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.setSize(600, 420);
        dialog.setLocationRelativeTo(parent);

        JEditorPane termsPane = new JEditorPane("text/html", html);
        termsPane.setEditable(false);
        termsPane.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        termsPane.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        termsPane.setCaretPosition(0);
        JScrollPane scroll = new JScrollPane(termsPane);

        String checkboxText = (acknowledgementText == null || acknowledgementText.isBlank())
            ? "I confirm I have read/explained the terms and agree to proceed."
            : acknowledgementText;
        JCheckBox agreeCb = new JCheckBox(checkboxText);

        JButton acceptBtn = new JButton("Accept");
        JButton declineBtn = new JButton("Decline");
        acceptBtn.setEnabled(false);

        dialog.getRootPane().setDefaultButton(acceptBtn);

        agreeCb.addActionListener(e -> acceptBtn.setEnabled(agreeCb.isSelected()));

        acceptBtn.addActionListener(e -> {
            accepted[0] = true;
            dialog.dispose();
        });

        declineBtn.addActionListener(e -> {
            accepted[0] = false;
            dialog.dispose();
        });

        JPanel bottom = new JPanel(new BorderLayout());
        JPanel centerCheck = new JPanel(new FlowLayout(FlowLayout.CENTER));
        centerCheck.setOpaque(false);
        centerCheck.add(agreeCb);
        bottom.add(centerCheck, BorderLayout.CENTER);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        btns.add(acceptBtn);
        btns.add(declineBtn);
        bottom.add(btns, BorderLayout.SOUTH);

        dialog.getContentPane().setLayout(new BorderLayout(8, 8));
        dialog.getContentPane().add(scroll, BorderLayout.CENTER);
        dialog.getContentPane().add(bottom, BorderLayout.SOUTH);

        // Ensure the content starts at the top when shown.
        SwingUtilities.invokeLater(() -> {
            termsPane.setCaretPosition(0);
            scroll.getVerticalScrollBar().setValue(0);
        });

        dialog.setVisible(true);
        return accepted[0];
    }
}
