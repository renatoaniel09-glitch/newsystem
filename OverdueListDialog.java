package com.library;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class OverdueListDialog extends JDialog {
    private final BorrowDao borrowDao = new BorrowDao();
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;

    public enum Mode { OVERDUE, DUE_SOON }

    public OverdueListDialog(Window owner, Mode mode) {
        super(owner, mode == Mode.OVERDUE ? "Overdue Items" : "Items Due Soon", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(800, 450);
        setLocationRelativeTo(owner);

        JPanel main = new JPanel(new BorderLayout(8,8));

        DefaultTableModel model = new DefaultTableModel(new String[]{"Borrower","Title","Accession No","Due Date","Status"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };

        JTable table = new JTable(model);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
        JScrollPane sc = new JScrollPane(table);
        main.add(sc, BorderLayout.CENTER);

        JPanel foot = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton close = new JButton("Close");
        close.addActionListener(e -> dispose());
        foot.add(close);
        main.add(foot, BorderLayout.SOUTH);

        add(main);

        SwingUtilities.invokeLater(() -> populate(model, mode));
    }

    private void populate(DefaultTableModel model, Mode mode) {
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
                            model.addRow(new Object[]{ safe(d.borrowerName), safe(it.title), safe(it.accessionNo), DATE_FMT.format(it.dueDate), status });
                        }
                    }
                } catch (SQLException ex) {
                    // skip
                }
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "DB error: " + ex.getMessage(), "Overdue Items", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static String safe(String s) { return s == null ? "" : s.trim(); }
}
