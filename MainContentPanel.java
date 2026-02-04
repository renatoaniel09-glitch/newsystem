package com.library;

import javax.swing.*;
import java.awt.*;
import java.util.Locale;
import javax.swing.border.Border;

import java.awt.event.ActionListener;

public class MainContentPanel extends JPanel {
    private final CardLayout cards = new CardLayout();
    private final JPanel cardHolder = new ScrollableCardHolder(cards);
    private final FooterPanel footer;
    private final JScrollPane contentScroll;
    private ReportsPanel reportsPanel;

    private JButton[] navButtons;
    private Border navDefaultBorder;
    private Border navSelectedBorder;
    private Font navDefaultFont;
    private Font navSelectedFont;

    public MainContentPanel(FooterPanel footer) {
        this.footer = footer;
        setLayout(new BorderLayout(8,8));
        // Left navigation buttons (now scrollable and resizable via JSplitPane)
        JPanel nav = new JPanel();
        nav.setLayout(new BoxLayout(nav, BoxLayout.Y_AXIS));
        nav.setBorder(BorderFactory.createEmptyBorder(10,10,10,10));

        // Determine permissions for current user and only show allowed features
        AdminUser cur = null;
        try { cur = UserContext.getCurrentUser(); } catch (Exception ignore) {}
        boolean isAdmin = false;
        java.util.Set<String> perms = new java.util.HashSet<>();
        try {
            if (cur != null) {
                isAdmin = "admin".equalsIgnoreCase(cur.getRole()) || "admin".equalsIgnoreCase(cur.getUsername());
                perms = cur.getPermissionsSet();
            }
        } catch (Exception ignore) {}

        java.util.List<JButton> buttonsList = new java.util.ArrayList<>();
        java.util.List<String> cardNames = new java.util.ArrayList<>();

        Dimension btnSize = new Dimension(140, 34);
        navDefaultBorder = BorderFactory.createEmptyBorder();
        navSelectedBorder = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(UIManager.getColor("Separator.foreground"), 2),
            BorderFactory.createEmptyBorder(2, 6, 2, 6)
        );
        navDefaultFont = UIManager.getFont("Button.font");
        navSelectedFont = navDefaultFont == null ? null : navDefaultFont.deriveFont(Font.BOLD);

        // Admin (manage users/administration) - require admin role or 'staff' permission
        if (isAdmin || perms.contains("staff")) {
            JButton adminBtn = new JButton("Admin");
            adminBtn.setMaximumSize(btnSize);
            buttonsList.add(adminBtn);
            cardNames.add("ADMIN");
        }
        // Circulation
        if (isAdmin || perms.contains("circulation")) {
            JButton circBtn = new JButton("Circulation");
            circBtn.setMaximumSize(btnSize);
            if (!buttonsList.isEmpty()) buttonsList.add(null); // placeholder to maintain spacing handled below
            buttonsList.add(circBtn);
            cardNames.add("CIRCULATION");
        }
        // Cataloging
        if (isAdmin || perms.contains("cataloging")) {
            JButton catalogBtn = new JButton("Cataloging");
            catalogBtn.setMaximumSize(btnSize);
            buttonsList.add(catalogBtn);
            cardNames.add("CATALOGING");
        }
        // Reports
        if (isAdmin || perms.contains("report")) {
            JButton reportsBtn = new JButton("Reports");
            reportsBtn.setMaximumSize(btnSize);
            buttonsList.add(reportsBtn);
            cardNames.add("REPORTS");
        }

        // If no features allowed, fall back to showing Admin for safety
        if (buttonsList.isEmpty()) {
            JButton adminBtn = new JButton("Admin");
            adminBtn.setMaximumSize(btnSize);
            buttonsList.add(adminBtn);
            cardNames.add("ADMIN");
        }

        // Add buttons to nav panel with spacing
        for (int i = 0; i < buttonsList.size(); i++) {
            JButton b = buttonsList.get(i);
            if (b == null) {
                nav.add(Box.createVerticalStrut(8));
                continue;
            }
            nav.add(b);
            nav.add(Box.createVerticalStrut(8));
        }

        navButtons = buttonsList.stream().filter(java.util.Objects::nonNull).toArray(JButton[]::new);

        JScrollPane navScroll = new JScrollPane(nav);
        navScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        navScroll.setBorder(BorderFactory.createEmptyBorder());


        // Add card panels only for visible nav buttons
        for (Component comp : nav.getComponents()) {
            if (!(comp instanceof JButton)) continue;
            JButton b = (JButton) comp;
            String t = b.getText();
            switch (t) {
                case "Admin": cardHolder.add(new AdminPanel(), "ADMIN"); break;
                case "Circulation": cardHolder.add(new CirculationPanel(), "CIRCULATION"); break;
                case "Cataloging": cardHolder.add(new CatalogingPanel(), "CATALOGING"); break;
                case "Reports":
                    reportsPanel = new ReportsPanel(footer);
                    cardHolder.add(reportsPanel, "REPORTS");
                    break;
            }
        }

        // Use JSplitPane so user can resize/collapse nav area and content adapts.
        contentScroll = new JScrollPane(cardHolder);
        contentScroll.setBorder(BorderFactory.createEmptyBorder());
        contentScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        contentScroll.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, navScroll, contentScroll);
        split.setContinuousLayout(true);
        split.setOneTouchExpandable(true);
        split.setDividerLocation(160);
        // allow the right/content to take extra space when resizing
        split.setResizeWeight(0.15);

        // make divider adjust proportionally when container is resized
        this.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                int w = getWidth();
                int desired = Math.max(120, (int)(w * 0.18));
                split.setDividerLocation(desired);
            }
        });

        add(split, BorderLayout.CENTER);

        ActionListener al = e -> {
            String cmd = e.getActionCommand();
            switch (cmd) {
                case "Admin": cards.show(cardHolder, "ADMIN"); break;
                case "Circulation": cards.show(cardHolder, "CIRCULATION"); break;
                case "Cataloging": cards.show(cardHolder, "CATALOGING"); break;
                case "Reports": cards.show(cardHolder, "REPORTS"); break;
            }
            setNavSelected(cmd);
            contentScroll.getViewport().setViewPosition(new Point(0, 0));

            // Clear footer status when leaving Reports.
            if (this.footer != null && !"Reports".equals(cmd)) {
                this.footer.setStatusText("");
            }
        };

        // Wire action listeners for visible buttons
        for (JButton b : navButtons) {
            if (b == null) continue;
            b.setActionCommand(b.getText());
            b.addActionListener(al);
        }

        // Listen for navigation requests from other components (e.g., open Reports after save)
        AppEvents.addNavigationListener(target -> {
            if (target == null) return;
            String t = target.trim();

            // If exactly 'reports' (case-insensitive), just show the Reports card.
            if (t.equalsIgnoreCase("reports")) {
                cards.show(cardHolder, "REPORTS");
                setNavSelected("Reports");
                contentScroll.getViewport().setViewPosition(new Point(0, 0));
                return;
            }

            // Support 'reports:<table>' (case-insensitive) to open Reports and select a specific table.
            String lower = t.toLowerCase(Locale.ROOT);
            if (lower.startsWith("reports:")) {
                String payload = t.substring(t.indexOf(':') + 1).trim();
                String table = payload;
                String accession = null;
                // support Reports:table:accessionNo
                if (payload.contains(":")) {
                    String[] p = payload.split(":", 2);
                    table = p[0].trim();
                    accession = p[1].trim();
                }
                cards.show(cardHolder, "REPORTS");
                setNavSelected("Reports");
                contentScroll.getViewport().setViewPosition(new Point(0, 0));
                if (reportsPanel != null && table != null && !table.isEmpty()) {
                    if (accession != null && !accession.isEmpty()) reportsPanel.selectTableAndHighlight(table, accession);
                    else reportsPanel.selectTableByName(table);
                }
                return;
            }

            // Also accept forms like 'reports <table>' or 'reports-<table>' as fallback.
            if (lower.startsWith("reports ") || lower.startsWith("reports-")) {
                String table = t.substring(t.indexOf(' ') + 1).trim();
                if (table.contains("-")) table = table.substring(table.indexOf('-') + 1).trim();
                cards.show(cardHolder, "REPORTS");
                setNavSelected("Reports");
                contentScroll.getViewport().setViewPosition(new Point(0, 0));
                if (reportsPanel != null && table != null && !table.isEmpty()) reportsPanel.selectTableByName(table);
            }
        });

        // Default selection on startup: first visible button
        if (navButtons.length > 0) {
            setNavSelected(navButtons[0].getActionCommand());
            // show corresponding card
            cards.show(cardHolder, navButtons[0].getActionCommand().toUpperCase());
        }
    }

    private void setNavSelected(String actionCommand) {
        if (navButtons == null) return;

        Color selectedBg = UIManager.getColor("ToggleButton.select");
        if (selectedBg == null) selectedBg = UIManager.getColor("Button.select");

        for (JButton b : navButtons) {
            if (b == null) continue;
            boolean selected = actionCommand != null && actionCommand.equals(b.getActionCommand());

            b.setFont(selected && navSelectedFont != null ? navSelectedFont : navDefaultFont);
            b.setBorder(selected ? navSelectedBorder : navDefaultBorder);

            // Background highlight (best-effort, uses Look&Feel colors)
            if (selected && selectedBg != null) {
                b.setOpaque(true);
                b.setBackground(selectedBg);
            } else {
                b.setOpaque(false);
                b.setBackground(null);
            }
        }
        revalidate();
        repaint();
    }

    private static class ScrollableCardHolder extends JPanel implements Scrollable {
        ScrollableCardHolder(LayoutManager layout) {
            super(layout);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 64;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return true;
        }
    }

    private JPanel makePanel(String title) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(BorderFactory.createEmptyBorder(20,20,20,20));
        JLabel lbl = new JLabel(title, SwingConstants.CENTER);
        lbl.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
        p.add(lbl, BorderLayout.CENTER);
        return p;
    }
}
