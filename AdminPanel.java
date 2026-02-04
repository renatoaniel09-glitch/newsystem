package com.library;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

public class AdminPanel extends JPanel {
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel cardArea = new JPanel(cardLayout);

    public AdminPanel() {
        setLayout(new BorderLayout(6,6));

        String[] buttons = new String[] {
            "Admin Summary", "Staff Admin", "Library Setting", "Member Types",
            "Member Fields", "Copy Fields", "Material Fields", "Collection",
            "Checkout Privs", "Theme", "Helps"
        };

        JPanel topButtons = new JPanel();
        topButtons.setLayout(new BoxLayout(topButtons, BoxLayout.X_AXIS));
        topButtons.setBorder(BorderFactory.createEmptyBorder(8,8,8,8));

        for (String name : buttons) {
            JButton b = new JButton(name);
            b.setActionCommand(name.replaceAll("\\s+","_").toUpperCase());
            b.setFocusable(false);
            topButtons.add(b);
            topButtons.add(Box.createRigidArea(new Dimension(8,0)));

            // create panel for each section; use real AdminSummaryPanel for Admin Summary
            JPanel p;
            if ("Admin Summary".equals(name)) {
                p = new AdminSummaryPanel();
            } else if ("Staff Admin".equals(name)) {
                p = new StaffAdminPanel();
            } else {
                p = new JPanel(new BorderLayout());
                p.setBorder(BorderFactory.createEmptyBorder(12,12,12,12));
                JLabel lbl = new JLabel(name, SwingConstants.CENTER);
                lbl.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
                p.add(lbl, BorderLayout.CENTER);
            }
            cardArea.add(p, b.getActionCommand());

            b.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    cardLayout.show(cardArea, e.getActionCommand());
                }
            });
        }

        // Put the horizontal buttons in a scroll pane in case they overflow
        JScrollPane topScroll = new JScrollPane(topButtons, JScrollPane.VERTICAL_SCROLLBAR_NEVER, JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        topScroll.setBorder(null);
        topScroll.setPreferredSize(new Dimension(100, 56));

        add(topScroll, BorderLayout.NORTH);
        add(cardArea, BorderLayout.CENTER);

        // show first card by default
        if (buttons.length > 0) {
            cardLayout.show(cardArea, buttons[0].replaceAll("\\s+","_").toUpperCase());
        }
    }
}
