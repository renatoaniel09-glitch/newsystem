package com.library;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class BorrowedNotificationDialog extends JDialog {
    private final BorrowDao borrowDao = new BorrowDao();

    public BorrowedNotificationDialog(Window owner) {
        super(owner, "Current Borrowed Items", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(700, 400);
        setLocationRelativeTo(owner);

        JPanel main = new JPanel(new BorderLayout(8,8));

        DefaultTableModel model = new DefaultTableModel(new String[]{"Borrow ID", "Borrower", "Type", "Open Items", "Titles"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };
        JTable table = new JTable(model);
        // hide borrow id column (model index 0)
        table.getColumnModel().addColumnModelListener(new javax.swing.event.TableColumnModelListener() {
            @Override public void columnAdded(javax.swing.event.TableColumnModelEvent e) {}
            @Override public void columnRemoved(javax.swing.event.TableColumnModelEvent e) {}
            @Override public void columnMoved(javax.swing.event.TableColumnModelEvent e) {}
            @Override public void columnMarginChanged(javax.swing.event.ChangeEvent e) {}
            @Override public void columnSelectionChanged(javax.swing.event.ListSelectionEvent e) {}
        });
        table.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
        // hide the Borrow ID column visually
        table.getColumnModel().getColumn(0).setMinWidth(0);
        table.getColumnModel().getColumn(0).setMaxWidth(0);
        table.getColumnModel().getColumn(0).setPreferredWidth(0);
        table.getColumnModel().getColumn(1).setPreferredWidth(180);
        table.getColumnModel().getColumn(2).setPreferredWidth(80);
        table.getColumnModel().getColumn(3).setPreferredWidth(80);

        main.add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel foot = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton close = new JButton("Close");
        close.addActionListener(e -> dispose());
        foot.add(close);
        main.add(foot, BorderLayout.SOUTH);

        add(main);

        // Populate rows from DB
        SwingUtilities.invokeLater(() -> {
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
                        // skip this transaction if details fail
                    }
                }
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(this, "DB error: " + ex.getMessage(), "Borrowed Items", JOptionPane.ERROR_MESSAGE);
            }
            // make rows double-clickable to view details
            table.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseClicked(java.awt.event.MouseEvent e) {
                    if (e.getClickCount() == 2) {
                        int row = table.rowAtPoint(e.getPoint());
                        if (row >= 0) {
                            int modelRow = table.convertRowIndexToModel(row);
                            Object idObj = model.getValueAt(modelRow, 0);
                            if (idObj instanceof Number) {
                                long borrowId = ((Number) idObj).longValue();
                                try {
                                    BorrowDao.BorrowTransactionDetails details = borrowDao.getBorrowDetails(borrowId);
                                    BorrowDetailsDialog.show(BorrowedNotificationDialog.this, details);
                                } catch (SQLException ex) {
                                    JOptionPane.showMessageDialog(BorrowedNotificationDialog.this, "DB error: " + ex.getMessage(), "Borrow Details", JOptionPane.ERROR_MESSAGE);
                                }
                            }
                        }
                    }
                }
            });
        });
    }

    private static String safe(String s) { return s == null ? "" : s.trim(); }
}
