package com.library;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class BorrowedNotificationPanel extends JPanel {
    private final BorrowDao borrowDao = new BorrowDao();
    private final DefaultTableModel model = new DefaultTableModel(new String[]{"Borrow ID", "Borrower", "Type", "Open Items", "Titles"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(model);
    private final Runnable onBack;

    public BorrowedNotificationPanel(Runnable onBack) {
        this.onBack = onBack;
        setLayout(new BorderLayout(8,8));
        JPanel head = new JPanel(new BorderLayout());
        head.setBorder(BorderFactory.createEmptyBorder(6,6,6,6));
        head.add(new JLabel("Current Borrowed Items"), BorderLayout.WEST);
        JButton back = new JButton("Back");
        back.addActionListener(e -> { if (this.onBack != null) this.onBack.run(); });
        JPanel h2 = new JPanel(new FlowLayout(FlowLayout.RIGHT,0,0));
        h2.add(back);
        head.add(h2, BorderLayout.EAST);
        add(head, BorderLayout.NORTH);

        table.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
        // hide Borrow ID visually
        table.getColumnModel().getColumn(0).setMinWidth(0);
        table.getColumnModel().getColumn(0).setMaxWidth(0);
        table.getColumnModel().getColumn(0).setPreferredWidth(0);
        table.getColumnModel().getColumn(1).setPreferredWidth(180);
        table.getColumnModel().getColumn(2).setPreferredWidth(80);
        table.getColumnModel().getColumn(3).setPreferredWidth(80);

        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel foot = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(e -> refreshData());
        foot.add(refresh);
        add(foot, BorderLayout.SOUTH);

        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() >= 1) {
                    int row = table.rowAtPoint(e.getPoint());
                    if (row >= 0) {
                        int modelRow = table.convertRowIndexToModel(row);
                        Object idObj = model.getValueAt(modelRow, 0);
                        if (idObj instanceof Number) {
                            long borrowId = ((Number) idObj).longValue();
                            try {
                                BorrowDao.BorrowTransactionDetails details = borrowDao.getBorrowDetails(borrowId);
                                // Open modal dialog containing full BorrowDetailsPanel so status actions are available
                                BorrowDetailsPanel dp = new BorrowDetailsPanel();
                                dp.setDetails(details);
                                // enable status-click handling inside the modal
                                dp.enableStatusClickInDialog();
                                JDialog dlg = new JDialog(SwingUtilities.getWindowAncestor(BorrowedNotificationPanel.this), "Borrow Details", Dialog.ModalityType.APPLICATION_MODAL);
                                dlg.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
                                dlg.setContentPane(dp);
                                dlg.setSize(900, 600);
                                dlg.setLocationRelativeTo(BorrowedNotificationPanel.this);
                                dlg.setVisible(true);
                            } catch (SQLException ex) {
                                JOptionPane.showMessageDialog(BorrowedNotificationPanel.this, "DB error: " + ex.getMessage(), "Borrow Details", JOptionPane.ERROR_MESSAGE);
                            }
                        }
                    }
                }
            }
        });
    }

    public void refreshData() {
        SwingUtilities.invokeLater(() -> {
            model.setRowCount(0);
            try {
                List<BorrowDao.BorrowTransactionSummary> tx = borrowDao.listRecentTransactions(500);
                for (BorrowDao.BorrowTransactionSummary s : tx) {
                    if (s.openItemCount <= 0) continue;
                    try {
                        BorrowDao.BorrowTransactionDetails d = borrowDao.getBorrowDetails(s.borrowId);
                        List<String> openTitles = new ArrayList<>();
                        if (d.items != null) {
                            for (BorrowDao.BorrowItemRecord it : d.items) {
                                if (it.returnedAt == null) {
                                    String t = (it.title == null ? safe(it.accessionNo) : it.title);
                                    openTitles.add(t + (it.accessionNo == null ? "" : " (" + it.accessionNo + ")"));
                                }
                            }
                        }
                        String titles = String.join("; ", openTitles);
                        model.addRow(new Object[]{s.borrowId, safe(d.borrowerName), safe(d.borrowerType), s.openItemCount, titles});
                    } catch (SQLException ex) {
                        // skip
                    }
                }
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(BorrowedNotificationPanel.this, "DB error: " + ex.getMessage(), "Borrowed Items", JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    private static String safe(String s) { return s == null ? "" : s.trim(); }
}
