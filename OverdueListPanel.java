package com.library;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class OverdueListPanel extends JPanel {
    private final BorrowDao borrowDao = new BorrowDao();
    private final DefaultTableModel model;
    private final JTable table;
    private final Mode mode;
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;

    public enum Mode { OVERDUE, DUE_SOON }

    public OverdueListPanel(Mode mode, Runnable onBack) {
        this.mode = mode;
        setLayout(new BorderLayout(8,8));
        JPanel head = new JPanel(new BorderLayout());
        head.setBorder(BorderFactory.createEmptyBorder(6,6,6,6));
        head.add(new JLabel(mode == Mode.OVERDUE ? "Overdue Items" : "Items Due Soon"), BorderLayout.WEST);
        JButton back = new JButton("Back");
        back.addActionListener(e -> { if (onBack != null) onBack.run(); });
        JPanel h2 = new JPanel(new FlowLayout(FlowLayout.RIGHT,0,0));
        h2.add(back);
        head.add(h2, BorderLayout.EAST);
        add(head, BorderLayout.NORTH);

        model = new DefaultTableModel(new String[]{"Borrow ID","Borrower","Title","Accession No","Due Date","Status"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };

        table = new JTable(model);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
        // hide Borrow ID
        table.getColumnModel().getColumn(0).setMinWidth(0);
        table.getColumnModel().getColumn(0).setMaxWidth(0);
        table.getColumnModel().getColumn(0).setPreferredWidth(0);
        table.getColumnModel().getColumn(1).setPreferredWidth(140);
        table.getColumnModel().getColumn(2).setPreferredWidth(260);
        table.getColumnModel().getColumn(3).setPreferredWidth(120);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel foot = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(e -> refreshData());
        foot.add(refresh);
        add(foot, BorderLayout.SOUTH);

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
                                // open modal dialog using BorrowDetailsPanel so status clicks trigger update
                                BorrowDetailsPanel dp = new BorrowDetailsPanel();
                                dp.setDetails(details);
                                JDialog dlg = new JDialog(SwingUtilities.getWindowAncestor(OverdueListPanel.this), "Borrow Details", Dialog.ModalityType.APPLICATION_MODAL);
                                dlg.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
                                dlg.setContentPane(dp);
                                dlg.setSize(900, 600);
                                dlg.setLocationRelativeTo(OverdueListPanel.this);
                                dlg.setVisible(true);
                            } catch (SQLException ex) {
                                JOptionPane.showMessageDialog(OverdueListPanel.this, "DB error: " + ex.getMessage(), "Borrow Details", JOptionPane.ERROR_MESSAGE);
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
                List<BorrowDao.BorrowTransactionSummary> tx = borrowDao.listRecentTransactions(1000);
                LocalDate today = LocalDate.now();
                for (BorrowDao.BorrowTransactionSummary s : tx) {
                    if (s.openItemCount <= 0) continue;
                    try {
                        BorrowDao.BorrowTransactionDetails d = borrowDao.getBorrowDetails(s.borrowId);
                        if (d.items == null) continue;
                        for (BorrowDao.BorrowItemRecord it : d.items) {
                            if (it.returnedAt != null) continue;
                            if (it.dueDate == null) continue;
                            long days = java.time.temporal.ChronoUnit.DAYS.between(today, it.dueDate);
                            boolean isOverdue = days < 0;
                            boolean isDueSoon = days >= 0 && days <= 3;
                            if ((mode == Mode.OVERDUE && isOverdue) || (mode == Mode.DUE_SOON && isDueSoon)) {
                                String status = mode == Mode.OVERDUE ? (Math.abs(days) + " days late") : (days + " days left");
                                model.addRow(new Object[]{ s.borrowId, safe(d.borrowerName), safe(it.title), safe(it.accessionNo), DATE_FMT.format(it.dueDate), status });
                            }
                        }
                    } catch (SQLException ex) {
                        // skip this transaction
                    }
                }
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(this, "DB error: " + ex.getMessage(), "Overdue Items", JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    private static String safe(String s) { return s == null ? "" : s.trim(); }
}
