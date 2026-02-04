package com.library;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class CirculationPanel extends JPanel {
    private final CardLayout cards = new CardLayout();
    private final JPanel cardHost = new JPanel(cards);
    private final BorrowTransactionPanel borrowPanel = new BorrowTransactionPanel();
    private final BorrowDetailsPanel detailsPanel = new BorrowDetailsPanel();
    private final SelectAccessionPanel selectRecordPanel = new SelectAccessionPanel();
    private java.util.function.BiConsumer<Accession, String> currentSelectHandler;
    private Runnable currentCancelAction;
    private final BorrowedNotificationPanel notificationsPanel = new BorrowedNotificationPanel(() -> cards.show(cardHost, "home"));
    private final OverdueListPanel overduePanel = new OverdueListPanel(OverdueListPanel.Mode.OVERDUE, () -> cards.show(cardHost, "home"));
    private final OverdueListPanel dueSoonPanel = new OverdueListPanel(OverdueListPanel.Mode.DUE_SOON, () -> cards.show(cardHost, "home"));

    private final BorrowDao borrowDao = new BorrowDao();

    private final DefaultTableModel historyModel = new DefaultTableModel(
            new String[]{"Transaction ID", "Borrower", "Type", "Borrow Date", "Due Date", "Items"},
            0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable historyTable = new JTable(historyModel);
    // notification labels are now provided by the global NotificationCenter

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;

    private static final int COL_DUE_DATE = 4;

    public CirculationPanel() {
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel top = new JPanel(new BorderLayout(6, 0));
        JPanel leftTop = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        JButton borrowBtn = new JButton("Borrow Book");
        leftTop.add(borrowBtn);
        top.add(leftTop, BorderLayout.WEST);

        // show notification center to the right of the borrow button
        top.add(NotificationCenter.getInstance(), BorderLayout.EAST);

        add(top, BorderLayout.NORTH);

        // Home view
        JPanel home = buildHomePanel();

        borrowPanel.setOnBack(() -> {
            cards.show(cardHost, "home");
            refreshHistory();
        });

        // When a new borrow transaction is saved in the borrow panel, show its details
        borrowPanel.setOnSaved(borrowId -> {
            SwingUtilities.invokeLater(() -> {
                try {
                    BorrowDao.BorrowTransactionDetails d = borrowDao.getBorrowDetails(borrowId);
                    detailsPanel.setDetails(d);
                    cards.show(cardHost, "details");
                } catch (SQLException ex) {
                    JOptionPane.showMessageDialog(this, "Saved but failed to load details: " + ex.getMessage(), "Borrow Details", JOptionPane.ERROR_MESSAGE);
                    refreshHistory();
                }
            });
        });

        borrowPanel.setOnPickFromCatalog(() -> {
            currentSelectHandler = (a, table) -> {
                borrowPanel.addFromCatalog(a, table);
                cards.show(cardHost, "borrow");
            };
            currentCancelAction = () -> cards.show(cardHost, "borrow");
            selectRecordPanel.refreshData();
            cards.show(cardHost, "selectRecord");
            SwingUtilities.invokeLater(() -> selectRecordPanel.requestInitialFocus());
        });

        detailsPanel.setOnBack(() -> {
            cards.show(cardHost, "home");
            refreshHistory();
        });

        detailsPanel.setOnPickFromCatalog(() -> {
            currentSelectHandler = (a, table) -> {
                detailsPanel.addItemFromCatalog(a, table);
                cards.show(cardHost, "details");
            };
            currentCancelAction = () -> cards.show(cardHost, "details");
            selectRecordPanel.refreshData();
            cards.show(cardHost, "selectRecord");
            SwingUtilities.invokeLater(() -> selectRecordPanel.requestInitialFocus());
        });

        selectRecordPanel.setOnSelected((a, table) -> {
            if (currentSelectHandler != null) {
                try { currentSelectHandler.accept(a, table); } finally { currentSelectHandler = null; }
            } else {
                borrowPanel.addFromCatalog(a, table);
                cards.show(cardHost, "borrow");
            }
        });
        selectRecordPanel.setOnCancel(() -> {
            if (currentCancelAction != null) {
                try { currentCancelAction.run(); } finally { currentCancelAction = null; }
            } else {
                cards.show(cardHost, "home");
            }
        });

        cardHost.add(home, "home");
        cardHost.add(borrowPanel, "borrow");
        cardHost.add(detailsPanel, "details");
        cardHost.add(selectRecordPanel, "selectRecord");
        cardHost.add(notificationsPanel, "notifications");
        cardHost.add(overduePanel, "overdue");
        cardHost.add(dueSoonPanel, "dueSoon");
        add(cardHost, BorderLayout.CENTER);

        borrowBtn.addActionListener(e -> onBorrow());

        // Wire global NotificationCenter clicks to local dialog actions
        NotificationCenter nc = NotificationCenter.getInstance();
        nc.onSummaryClick(new java.awt.event.MouseAdapter() { @Override public void mouseClicked(java.awt.event.MouseEvent e) { if (e.getClickCount() >= 1) showBorrowedNotificationDialog(); }});
        nc.onNearestDueClick(new java.awt.event.MouseAdapter() { @Override public void mouseClicked(java.awt.event.MouseEvent e) { if (e.getClickCount() >= 1) showDueSoonDialog(); }});
        nc.onOverdueClick(new java.awt.event.MouseAdapter() { @Override public void mouseClicked(java.awt.event.MouseEvent e) { if (e.getClickCount() >= 1) showOverdueDialog(); }});
        nc.onDueSoonClick(new java.awt.event.MouseAdapter() { @Override public void mouseClicked(java.awt.event.MouseEvent e) { if (e.getClickCount() >= 1) showDueSoonDialog(); }});

        refreshHistory();
    }

    private JPanel buildHomePanel() {
        JPanel home = new JPanel(new BorderLayout(8, 8));

        JPanel header = new JPanel(new BorderLayout(6, 6));
        JLabel hint = new JLabel("Use Borrow Book to start a borrowing transaction.");
        hint.setHorizontalAlignment(SwingConstants.LEFT);
        header.add(hint, BorderLayout.WEST);

        // notification is shown in the global NotificationCenter (header)

        home.add(header, BorderLayout.NORTH);

        historyTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        // Status column removed; visual emphasis now handled in details view

        JScrollPane scroll = new JScrollPane(historyTable);
        scroll.setBorder(BorderFactory.createTitledBorder("Borrow History (Recent)"));
        home.add(scroll, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton refreshBtn = new JButton("Refresh");
        JButton detailsBtn = new JButton("View Details");
        actions.add(refreshBtn);
        actions.add(detailsBtn);
        home.add(actions, BorderLayout.SOUTH);

        refreshBtn.addActionListener(e -> refreshHistory());
        detailsBtn.addActionListener(e -> showSelectedHistoryDetails());

        // Double-click for details
        historyTable.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) {
                    showSelectedHistoryDetails();
                }
            }
        });

        return home;
    }

    private void refreshHistory() {
        SwingUtilities.invokeLater(() -> {
            historyModel.setRowCount(0);
            try {
                List<BorrowDao.BorrowTransactionSummary> rows = borrowDao.listRecentTransactions(50);

                int totalOverdue = 0;
                int totalDueSoon = 0;
                int totalOpenItems = 0;
                LocalDate nearestOpenDue = null;

                for (BorrowDao.BorrowTransactionSummary r : rows) {
                    String status;
                    if (r.itemCount <= 0) {
                        status = "";
                    } else if (r.openItemCount <= 0 || r.returnedCount >= r.itemCount) {
                        status = "Returned";
                    } else if (r.overdueOpenCount > 0) {
                        status = "Overdue";
                    } else if (r.dueSoonOpenCount > 0) {
                        status = "Due Soon";
                    } else {
                        status = "Borrowed";
                    }

                    totalOverdue += Math.max(0, r.overdueOpenCount);
                    totalDueSoon += Math.max(0, r.dueSoonOpenCount);
                    totalOpenItems += Math.max(0, r.openItemCount);
                    if (r.minOpenDueDate != null) {
                        if (nearestOpenDue == null || r.minOpenDueDate.isBefore(nearestOpenDue)) {
                            nearestOpenDue = r.minOpenDueDate;
                        }
                    }

                        historyModel.addRow(new Object[]{
                            r.borrowId,
                            r.borrowerName == null ? "" : r.borrowerName,
                            r.borrowerType == null ? "" : r.borrowerType,
                            r.borrowDate == null ? "" : DATE_FMT.format(r.borrowDate),
                            r.dueDate == null ? "" : DATE_FMT.format(r.dueDate),
                            r.itemCount
                        });
                }

                // update global NotificationCenter
                NotificationCenter nc = NotificationCenter.getInstance();
                String summary = "Current borrowed items: " + totalOpenItems;
                nc.setSummary(summary);
                if (nearestOpenDue != null) nc.setNearestDue("nearest open due: " + DATE_FMT.format(nearestOpenDue)); else nc.setNearestDue("");
                if (totalOverdue > 0) nc.setOverdueCountText(totalOverdue + (totalOverdue == 1 ? " overdue item" : " overdue items")); else nc.setOverdueCountText("");
                if (totalDueSoon > 0) nc.setDueSoonText(totalDueSoon + (totalDueSoon == 1 ? " item due soon" : " items due soon")); else nc.setDueSoonText("");
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(this, "DB error: " + ex.getMessage(), "Borrow History", JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    // createVSeparator removed; NotificationCenter provides separators in header

    private void showBorrowedNotificationDialog() {
        notificationsPanel.refreshData();
        cards.show(cardHost, "notifications");
    }

    private void showOverdueDialog() {
        overduePanel.refreshData();
        cards.show(cardHost, "overdue");
    }

    private void showDueSoonDialog() {
        dueSoonPanel.refreshData();
        cards.show(cardHost, "dueSoon");
    }

    private void showSelectedHistoryDetails() {
        int viewRow = historyTable.getSelectedRow();
        if (viewRow < 0) {
            JOptionPane.showMessageDialog(this, "Please select a transaction first.", "Borrow History", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int modelRow = historyTable.convertRowIndexToModel(viewRow);
        Object idObj = historyModel.getValueAt(modelRow, 0);
        if (!(idObj instanceof Number)) {
            JOptionPane.showMessageDialog(this, "Invalid selection.", "Borrow History", JOptionPane.WARNING_MESSAGE);
            return;
        }
        long borrowId = ((Number) idObj).longValue();

        try {
            BorrowDao.BorrowTransactionDetails d = borrowDao.getBorrowDetails(borrowId);
            detailsPanel.setDetails(d);
            cards.show(cardHost, "details");
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "DB error: " + ex.getMessage(), "Borrow Details", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onBorrow() {
        // Require borrow-specific terms acceptance before proceeding.
        boolean accepted = TermsDialog.showTermsDialogFromResource(
            this,
            "Borrowing Terms and Conditions",
            "/com/library/terms/borrow_terms.html",
            "I confirm that I (the librarian) have read and explained the borrowing terms to the borrower."
        );
        if (!accepted) return;

        borrowPanel.resetForm();
        cards.show(cardHost, "borrow");
    }

    private static String escapeHtml(String s) {
        if (s == null || s.isEmpty()) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }
}
