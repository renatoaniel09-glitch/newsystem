package com.library;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

public class NotificationPanel extends JPanel {
    private final JLabel bell = new JLabel();
    private final JLabel countLabel = new JLabel("");
    private String lastSeenSnapshot = null;
    private ImageIcon normalIcon = null;
    private ImageIcon redIcon = null;

    public NotificationPanel() {
        setLayout(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        setBackground(Color.WHITE);
        // Ensure a visible fallback first (emoji or ASCII), then try to load an icon
        bell.setText("🔔");
        try { bell.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 18)); } catch (Exception ignoreFont) { try { bell.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14)); } catch (Exception ignore2) {} }
        bell.setHorizontalAlignment(SwingConstants.CENTER);
        bell.setPreferredSize(new Dimension(28, 24));

        // Try to load bell icons from resources (optional). If found, use icons instead of text.
        try {
            java.net.URL res = getClass().getResource("/com/library/logos/bell.png");
            if (res == null) {
                java.io.File f = new java.io.File("bell.png");
                if (f.exists()) res = f.toURI().toURL();
            }
            if (res != null) {
                ImageIcon ic = new ImageIcon(res);
                Image img = ic.getImage().getScaledInstance(20, 20, Image.SCALE_SMOOTH);
                normalIcon = new ImageIcon(img);
            }
            java.net.URL resRed = getClass().getResource("/com/library/logos/bell_red.png");
            if (resRed == null) {
                java.io.File f2 = new java.io.File("bell_red.png");
                if (f2.exists()) resRed = f2.toURI().toURL();
            }
            if (resRed != null) {
                ImageIcon ic2 = new ImageIcon(resRed);
                Image img2 = ic2.getImage().getScaledInstance(20, 20, Image.SCALE_SMOOTH);
                redIcon = new ImageIcon(img2);
            }
            if (this.normalIcon != null) {
                bell.setIcon(this.normalIcon);
                bell.setText("");
            }
        } catch (Exception ignoreRes) {
            // ignore and keep text fallback
        }

        bell.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        bell.setToolTipText("Notifications");
        add(bell);

        // Keep count label unobtrusive: transparent background, dark text for readability
        countLabel.setOpaque(false);
        countLabel.setForeground(Color.BLACK);
        countLabel.setBorder(BorderFactory.createEmptyBorder(2,6,2,6));
        countLabel.setFont(countLabel.getFont().deriveFont(Font.BOLD));
        countLabel.setHorizontalAlignment(SwingConstants.CENTER);
        add(countLabel);

        bell.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                showNotificationsDialog();
            }
        });

        // Poll every 15 seconds for new notifications
        Timer t = new Timer(15000, ev -> poll());
        t.setInitialDelay(1000);
        t.start();
    }

    private void poll() {
        String username = UserContext.getCurrentUsername();
        if (username == null) return;
        SwingWorker<Integer, Void> w = new SwingWorker<>() {
            @Override
            protected Integer doInBackground() throws Exception {
                NotificationDao nd = new NotificationDao();
                List<Notification> unread = nd.fetchUnreadForUser(username);
                return unread == null ? 0 : unread.size();
            }

            @Override
            protected void done() {
                try {
                    int c = get();
                    if (c > 0) {
                        countLabel.setText("(" + c + ")");
                        // prefer red icon when available, otherwise tint text red
                        if (NotificationPanel.this.redIcon != null) {
                            bell.setIcon(NotificationPanel.this.redIcon);
                            bell.setText("");
                        } else {
                            bell.setIcon(null);
                            bell.setText("🔔");
                        }
                        // ensure foreground is red when indicating unread
                        bell.setForeground(Color.RED);
                        bell.setOpaque(false);
                        bell.setBackground(null);
                        bell.setBorder(null);
                    } else {
                        countLabel.setText("");
                        // revert to normal icon or black emoji/text
                        if (NotificationPanel.this.normalIcon != null) {
                            bell.setIcon(NotificationPanel.this.normalIcon);
                            bell.setText("");
                            bell.setForeground(Color.BLACK);
                        } else {
                            bell.setIcon(null);
                            bell.setText("🔔");
                            bell.setForeground(Color.BLACK);
                        }
                        bell.setOpaque(false);
                        bell.setBackground(null);
                        bell.setBorder(null);
                    }
                } catch (Exception ignore) {}
            }
        };
        w.execute();
    }

    private void showNotificationsDialog() {
        String username = UserContext.getCurrentUsername();
        if (username == null) {
            JOptionPane.showMessageDialog(this, "No user context.", "Notifications", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        SwingWorker<List<Notification>, Void> w = new SwingWorker<>() {
            @Override
            protected List<Notification> doInBackground() throws Exception {
                NotificationDao nd = new NotificationDao();
                return nd.fetchUnreadForUser(username);
            }

            @Override
            protected void done() {
                try {
                    List<Notification> list = get();
                    if (list == null || list.isEmpty()) {
                        JOptionPane.showMessageDialog(NotificationPanel.this, "No new notifications.", "Notifications", JOptionPane.INFORMATION_MESSAGE);
                        return;
                    }
                    StringBuilder sb = new StringBuilder();
                    for (Notification n : list) {
                        sb.append("From: ").append(n.userFrom == null ? "system" : n.userFrom).append("\n");
                        sb.append(n.message == null ? "" : n.message).append("\n");
                        if (n.accessionNo != null) sb.append("Accession: ").append(n.accessionNo).append("\n");
                        sb.append("---\n");
                    }
                    JOptionPane.showMessageDialog(NotificationPanel.this, sb.toString(), "Notifications", JOptionPane.INFORMATION_MESSAGE);
                    // mark read
                    try { new NotificationDao().markAllReadForUser(username); } catch (Exception ignore) {}
                    countLabel.setText("");
                    // reset bell style after marking read: prefer normal icon, fallback to black emoji
                    if (NotificationPanel.this.normalIcon != null) {
                        bell.setIcon(NotificationPanel.this.normalIcon);
                        bell.setText("");
                        bell.setForeground(Color.BLACK);
                    } else {
                        bell.setIcon(null);
                        bell.setText("🔔");
                        bell.setForeground(Color.BLACK);
                    }
                    bell.setOpaque(false);
                    bell.setBackground(null);
                    bell.setBorder(null);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(NotificationPanel.this, "Failed to load notifications: " + ex.getMessage(), "Notifications", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        w.execute();
    }
}
