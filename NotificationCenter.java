package com.library;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseListener;

/**
 * Global notification center UI. Singleton panel added to the app header.
 */
public class NotificationCenter extends JPanel {
    private static NotificationCenter instance;

    private final JLabel summaryLabel = new JLabel("");
    private final JLabel nearestDueLabel = new JLabel("");
    private final JLabel overdueLink = new JLabel("");
    private final JLabel dueSoonLink = new JLabel("");

    private NotificationCenter() {
        setLayout(new FlowLayout(FlowLayout.CENTER, 8, 6));
        setOpaque(false);

        summaryLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        summaryLabel.setOpaque(false);
        add(summaryLabel);
        add(vsep());

        nearestDueLabel.setForeground(Color.DARK_GRAY);
        nearestDueLabel.setOpaque(false);
        add(nearestDueLabel);
        add(vsep());

        overdueLink.setForeground(Color.RED);
        overdueLink.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        overdueLink.setOpaque(false);
        add(overdueLink);
        add(vsep());

        dueSoonLink.setForeground(new Color(11,61,145));
        dueSoonLink.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        dueSoonLink.setOpaque(false);
        add(dueSoonLink);

        // Default click handlers (open dialogs). These can be overridden via onXClick()
        summaryLabel.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() >= 1) {
                    Window owner = SwingUtilities.getWindowAncestor(NotificationCenter.this);
                    BorrowedNotificationDialog dlg = new BorrowedNotificationDialog(owner);
                    dlg.setVisible(true);
                }
            }
        });

        overdueLink.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() >= 1) {
                    Window owner = SwingUtilities.getWindowAncestor(NotificationCenter.this);
                    OverdueListDialog dlg = new OverdueListDialog(owner, OverdueListDialog.Mode.OVERDUE);
                    dlg.setVisible(true);
                }
            }
        });

        dueSoonLink.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() >= 1) {
                    Window owner = SwingUtilities.getWindowAncestor(NotificationCenter.this);
                    OverdueListDialog dlg = new OverdueListDialog(owner, OverdueListDialog.Mode.DUE_SOON);
                    dlg.setVisible(true);
                }
            }
        });
    }

    public static synchronized NotificationCenter getInstance() {
        if (instance == null) instance = new NotificationCenter();
        return instance;
    }

    private Component vsep() {
        JSeparator s = new JSeparator(SwingConstants.VERTICAL);
        s.setPreferredSize(new Dimension(8, 20));
        s.setForeground(Color.LIGHT_GRAY);
        return s;
    }

    public void setSummary(String text) { summaryLabel.setText(text == null ? "" : text); }
    public void setNearestDue(String text) { nearestDueLabel.setText(text == null ? "" : text); }
    public void setOverdueCountText(String text) { overdueLink.setText(text == null ? "" : text); }
    public void setDueSoonText(String text) { dueSoonLink.setText(text == null ? "" : text); }

    public void onSummaryClick(MouseListener l) { for (MouseListener m : summaryLabel.getMouseListeners()) summaryLabel.removeMouseListener(m); if (l!=null) summaryLabel.addMouseListener(l); }
    public void onNearestDueClick(MouseListener l) { for (MouseListener m : nearestDueLabel.getMouseListeners()) nearestDueLabel.removeMouseListener(m); if (l!=null) nearestDueLabel.addMouseListener(l); }
    public void onOverdueClick(MouseListener l) { for (MouseListener m : overdueLink.getMouseListeners()) overdueLink.removeMouseListener(m); if (l!=null) overdueLink.addMouseListener(l); }
    public void onDueSoonClick(MouseListener l) { for (MouseListener m : dueSoonLink.getMouseListeners()) dueSoonLink.removeMouseListener(m); if (l!=null) dueSoonLink.addMouseListener(l); }
}
