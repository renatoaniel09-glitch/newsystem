package com.library;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public class BorrowDetailsDialog extends JDialog {
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;

    private static final int COL_DUE_DATE = 3;
    private static final int COL_STATUS = 4;

    public BorrowDetailsDialog(Window owner, BorrowDao.BorrowTransactionDetails details) {
        super(owner, "Borrow Details", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        root.add(buildHeader(details), BorderLayout.NORTH);
        root.add(buildItems(details), BorderLayout.CENTER);
        root.add(buildActions(), BorderLayout.SOUTH);

        setContentPane(root);
        setMinimumSize(new Dimension(820, 520));
        pack();
        setLocationRelativeTo(owner);
    }

    private JComponent buildHeader(BorrowDao.BorrowTransactionDetails d) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createTitledBorder("Transaction"));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.anchor = GridBagConstraints.LINE_START;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        int r = 0;

        // Row 0
        addField(p, gbc, r++, "Transaction ID:", String.valueOf(d.borrowId), "Borrower ID:", nvl(d.borrowerId));
        addField(p, gbc, r++, "Borrower:", nvl(d.borrowerName), "Type:", nvl(d.borrowerType));
        addField(p, gbc, r++, "Address:", nvl(d.borrowerAddress), "Contact No.:", nvl(d.borrowerContactNo));
        addField(p, gbc, r++, "Email:", nvl(d.borrowerEmail), "Borrow Duration (Days):", d.loanDays == null ? "" : String.valueOf(d.loanDays));

        String borrowDate = d.borrowDate == null ? "" : DATE_FMT.format(d.borrowDate);
        String dueDate = d.dueDate == null ? "" : DATE_FMT.format(d.dueDate);
        addField(p, gbc, r, "Borrow Date:", borrowDate, "Due Date:", dueDate);

        return p;
    }

    private static void addField(JPanel p,
                                 GridBagConstraints gbc,
                                 int row,
                                 String label1,
                                 String value1,
                                 String label2,
                                 String value2) {
        gbc.gridy = row;

        gbc.gridx = 0;
        gbc.weightx = 0;
        p.add(new JLabel(label1), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1;
        p.add(BorrowDetailsDialog.readOnly(value1), gbc);

        gbc.gridx = 2;
        gbc.weightx = 0;
        p.add(new JLabel(label2), gbc);

        gbc.gridx = 3;
        gbc.weightx = 1;
        p.add(BorrowDetailsDialog.readOnly(value2), gbc);
    }

    private JComponent buildItems(BorrowDao.BorrowTransactionDetails d) {
        DefaultTableModel model = new DefaultTableModel(
                new String[]{"Accession No", "Title", "Author", "Due Date", "Status", "Return Notes"},
                0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        if (d.items != null) {
            for (BorrowDao.BorrowItemRecord it : d.items) {
                String due = it.dueDate == null ? "" : DATE_FMT.format(it.dueDate);
                String status = it.returnedAt != null ? "Returned" : "Not Returned";
                model.addRow(new Object[]{
                        nvl(it.accessionNo),
                        nvl(it.title),
                        nvl(it.author),
                        due,
                        status,
                        nvl(it.returnNotes)
                });
            }
        }

        JTable table = new JTable(model);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        table.getTableHeader().setReorderingAllowed(false);

        // Status uses default renderer (no coloring) — only Due Date cell is colored.
        table.getColumnModel().getColumn(COL_STATUS).setCellRenderer(new DefaultTableCellRenderer());

        // Color Due Date cell red when overdue, blue when due soon.
        DefaultTableCellRenderer rowColorRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                setForeground(table.getForeground());
                int modelRow = row;
                try { modelRow = table.convertRowIndexToModel(row); } catch (Exception ignore) {}

                String statusRaw = String.valueOf(table.getModel().getValueAt(modelRow, COL_STATUS));
                if (statusRaw == null) statusRaw = "";
                if (!"Returned".equalsIgnoreCase(statusRaw)) {
                    String dueRaw = String.valueOf(table.getModel().getValueAt(modelRow, COL_DUE_DATE));
                    if (dueRaw == null) dueRaw = "";
                    if (!dueRaw.isBlank()) {
                        try {
                            java.time.LocalDate due = java.time.LocalDate.parse(dueRaw.trim(), DATE_FMT);
                            java.time.LocalDate today = java.time.LocalDate.now();
                            if (due.isBefore(today)) {
                                setForeground(Color.RED);
                            } else if (!due.isAfter(today.plusDays(3))) {
                                setForeground(Color.BLUE);
                            }
                        } catch (Exception ignore) {}
                    }
                }

                return c;
            }
        };

        try {
            for (int i = 0; i < table.getColumnCount(); i++) {
                table.getColumnModel().getColumn(i).setCellRenderer(rowColorRenderer);
            }
        } catch (Exception ignore) {}

        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(BorderFactory.createTitledBorder("Items"));
        return sp;
    }

    private JComponent buildActions() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton close = new JButton("Close");
        close.addActionListener(e -> dispose());
        p.add(close);

        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                JRootPane rootPane = SwingUtilities.getRootPane(this);
                if (rootPane != null) rootPane.setDefaultButton(close);
            }
        });

        return p;
    }

    public static void show(Window owner, BorrowDao.BorrowTransactionDetails details) {
        BorrowDetailsDialog dlg = new BorrowDetailsDialog(owner, details);
        dlg.setVisible(true);
    }

    public static JComponent readOnly(String value) {
        JTextField tf = new JTextField(value == null ? "" : value);
        tf.setEditable(false);
        tf.setFocusable(false);
        tf.setBorder(UIManager.getBorder("TextField.border"));
        return tf;
    }

    private static String nvl(String s) {
        return s == null ? "" : s;
    }
}
