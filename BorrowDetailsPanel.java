package com.library;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import java.sql.SQLException;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public class BorrowDetailsPanel extends JPanel {
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final int COL_BORROW_DATE = 3;
    private static final int COL_DUE_DATE = 4;
    private static final int COL_STATUS = 6;
    private final JTextField txIdField = UIUtils.ro(12);
    private final JTextField borrowerIdField = UIUtils.ro(16);
    private final JTextField borrowerNameField = UIUtils.ro(24);
    private final JTextField borrowerTypeField = UIUtils.ro(16);
    private final JTextField addressField = UIUtils.ro(28);
    private final JTextField contactNoField = UIUtils.ro(16);
    private final JTextField emailField = UIUtils.ro(24);
    // borrowDateField and dueDateField moved into the items table per-item view
    private final JTextField loanDaysField = UIUtils.ro(6);
    // per-day penalty rate (editable) and totals
    private final JTextField perDayRateField = new JTextField(8);
    private final JTextField totalOverdueField = UIUtils.ro(12);
    private final JTextField totalLossDamageField = UIUtils.ro(12);
    // fee column removed from table


    private final DefaultTableModel itemsModel = new DefaultTableModel(
                // last hidden column stores borrow_item_id (model-only)
                new String[]{"Accession No", "Title", "Author", "Borrow Date", "Due Date", "Days Late", "Status", "Overdue (\u20B1)", "Loss/Damage (\u20B1)", "Fee Paid", "Notes", "_borrow_item_id"},
            0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    private final JTable itemsTable = new JTable(itemsModel);
    private long currentBorrowId = -1;
    private BorrowDao.BorrowTransactionDetails currentDetails = null;
    private final BorrowDetailsController controller = new BorrowDetailsController();


    private Runnable onBack;
    private Runnable onPickFromCatalog;

    public BorrowDetailsPanel() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        add(buildHeader(), BorderLayout.NORTH);
        add(buildItems(), BorderLayout.CENTER);
        add(buildActions(), BorderLayout.SOUTH);
    }

    public void setOnBack(Runnable onBack) {
        this.onBack = onBack;
    }

    public void setOnPickFromCatalog(Runnable onPickFromCatalog) {
        this.onPickFromCatalog = onPickFromCatalog;
    }

    /**
     * Called by external catalog picker when an accession is selected for this transaction.
     */
    public void addItemFromCatalog(Accession acc, String tableName) {
        if (currentBorrowId <= 0) {
            JOptionPane.showMessageDialog(this, "No transaction selected.", "Add Item", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // Use default due date (7 days) and do not prompt the calendar
        java.time.LocalDate suggested = java.time.LocalDate.now().plusDays(7);
        java.time.LocalDate dueDate = suggested;

        BorrowDao.BorrowItemInput in = new BorrowDao.BorrowItemInput();
        in.accessionId = acc.accessionId;
        in.accessionNo = acc.accessionNo;
        in.title = acc.title;
        in.author = acc.author;
        in.sourceTable = tableName;
        in.dueDate = dueDate;

        try {
            long newId = controller.addItemToBorrow(currentBorrowId, in);
            if (newId > 0) {
                BorrowDao.BorrowTransactionDetails details = controller.getBorrowDetails(currentBorrowId);
                setDetails(details);
                JOptionPane.showMessageDialog(this, "Item added.", "Add Item", JOptionPane.INFORMATION_MESSAGE);
            } else {
                JOptionPane.showMessageDialog(this, "Failed to add item.", "Add Item", JOptionPane.WARNING_MESSAGE);
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Error adding item: " + ex.getMessage(), "Add Item", JOptionPane.ERROR_MESSAGE);
        }
    }

    public void setDetails(BorrowDao.BorrowTransactionDetails d) {
        if (d == null) {
            clear();
            return;
        }

        txIdField.setText(String.valueOf(d.borrowId));
        borrowerIdField.setText(UIUtils.nvl(d.borrowerId));
        borrowerNameField.setText(UIUtils.nvl(d.borrowerName));
        borrowerTypeField.setText(UIUtils.nvl(d.borrowerType));
        addressField.setText(UIUtils.nvl(d.borrowerAddress));
        contactNoField.setText(UIUtils.nvl(d.borrowerContactNo));
        emailField.setText(UIUtils.nvl(d.borrowerEmail));
        // Transaction-level borrow/due dates are now shown per-item in the items table.
        // transaction-level loan days are not shown here

        // determine per-day rate from UI (editable); fallback to 10.00
        java.math.BigDecimal perDayRate = new java.math.BigDecimal("10.00");
        try {
            String ptxt = perDayRateField.getText();
            if (ptxt != null && !ptxt.isBlank()) perDayRate = new java.math.BigDecimal(ptxt.trim());
        } catch (Exception ignore) {}

        currentBorrowId = d.borrowId;
        currentDetails = d;

        itemsModel.setRowCount(0);
        if (d.items != null) {
            for (BorrowDao.BorrowItemRecord it : d.items) {
                String borrowDateStr = d.borrowDate == null ? "" : DATE_FMT.format(d.borrowDate);
                String due = it.dueDate == null ? "" : DATE_FMT.format(it.dueDate);
                String status = it.status != null ? it.status : (it.returnedAt != null ? "Returned" : "Not Returned");
                String paidStr = "";
                if (it.feePaidAt != null) {
                    paidStr = it.feePaidBy == null ? "Yes" : ("Yes (" + UIUtils.nvl(it.feePaidBy) + ")");
                }
                String notesToShow = (it.returnNotes == null || it.returnNotes.isBlank()) ? (it.remarks == null ? "" : it.remarks) : it.returnNotes;

                // compute days late and per-day overdue fee; loss/damage fee is shown in its own column
                String daysLateStr = "";
                String overdueFeeStr = "";
                String lossDamageFeeStr = "";
                try {
                    java.time.LocalDate today = java.time.LocalDate.now();
                    java.time.LocalDate ref = it.returnedAt == null ? today : it.returnedAt.toLocalDate();
                    if (it.dueDate != null) {
                        long daysLate = java.time.temporal.ChronoUnit.DAYS.between(it.dueDate, ref);
                        if (daysLate > 0) {
                            daysLateStr = String.valueOf(daysLate);
                            java.math.BigDecimal overdue = perDayRate.multiply(new java.math.BigDecimal(daysLate));
                            overdueFeeStr = overdue.toPlainString();
                        }
                    }

                    // loss/damage fee (separate): prefer recorded fee_amount, otherwise suggest accession price for Lost/Damaged
                    if (it.feeAmount != null) {
                        lossDamageFeeStr = it.feeAmount.toPlainString();
                    } else if (it.accessionId != null && it.sourceTable != null) {
                        if ("Lost".equalsIgnoreCase(it.status) || "Damaged".equalsIgnoreCase(it.status)) {
                            try {
                                AccessionDao ad = new AccessionDao();
                                java.math.BigDecimal price = ad.findPriceByIdFromTable(it.sourceTable, it.accessionId);
                                if (price != null) lossDamageFeeStr = price.toPlainString();
                            } catch (Exception ignore) {}
                        }
                    }
                } catch (Exception ignore) {
                    // ignore
                }

                itemsModel.addRow(new Object[]{
                    UIUtils.nvl(it.accessionNo),
                    UIUtils.nvl(it.title),
                    UIUtils.nvl(it.author),
                    borrowDateStr,
                    due,
                    daysLateStr,
                    status,
                    overdueFeeStr,
                    lossDamageFeeStr,
                    paidStr,
                    UIUtils.nvl(notesToShow),
                    it.borrowItemId
                });
            }
        }

        // compute totals: sum of overdue fee column (exclude Loss/Damage fees)
        java.math.BigDecimal totalOverdue = java.math.BigDecimal.ZERO;
        java.math.BigDecimal totalLossDamage = java.math.BigDecimal.ZERO;
        try {
            for (int i = 0; i < itemsModel.getRowCount(); i++) {
                String ov = String.valueOf(itemsModel.getValueAt(i, 7));
                if (ov != null && !ov.isBlank()) {
                    try { totalOverdue = totalOverdue.add(new java.math.BigDecimal(ov.trim())); } catch (Exception ignore) {}
                }
                // collect loss/damage totals from column 8
                try {
                    String lf = String.valueOf(itemsModel.getValueAt(i, 8));
                    if (lf != null && !lf.isBlank()) {
                        try { totalLossDamage = totalLossDamage.add(new java.math.BigDecimal(lf.trim())); } catch (Exception ignore) {}
                    }
                } catch (Exception ignore) {}
            }
        } catch (Exception ignore) {}

        totalOverdueField.setText(BorrowPrintUtils.formatAmount(totalOverdue));
        totalLossDamageField.setText(BorrowPrintUtils.formatAmount(totalLossDamage));

        SwingUtilities.invokeLater(() -> itemsTable.requestFocusInWindow());
    }

    public void clear() {
        txIdField.setText("");
        borrowerIdField.setText("");
        borrowerNameField.setText("");
        borrowerTypeField.setText("");
        addressField.setText("");
        contactNoField.setText("");
        emailField.setText("");
        // borrowDateField.setText("");
        // dueDateField.setText("");
        loanDaysField.setText("");
        itemsModel.setRowCount(0);
        totalOverdueField.setText("");
        totalLossDamageField.setText("");
    }

    private JComponent buildHeader() {
        JPanel host = new JPanel(new BorderLayout(8, 8));

        JLabel title = new JLabel("Borrow Details");
        title.setFont(title.getFont().deriveFont(Font.BOLD, title.getFont().getSize2D() + 2f));
        host.add(title, BorderLayout.NORTH);

        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createTitledBorder("Transaction"));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.anchor = GridBagConstraints.LINE_START;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        int r = 0;
        addRow(p, gbc, r++, "Transaction ID:", txIdField, "Borrower ID:", borrowerIdField);
        addRow(p, gbc, r++, "Borrower:", borrowerNameField, "Type:", borrowerTypeField);
        addRow(p, gbc, r++, "Address:", addressField, "Contact No.:", contactNoField);
        addRow(p, gbc, r++, "Email:", emailField, "", new JLabel());
        // per-day penalty rate and totals
        perDayRateField.setText("10.00");
        perDayRateField.setToolTipText("Per-day overdue penalty rate (currency)");
        addRow(p, gbc, r++, "Per-day Penalty (\u20B1):", perDayRateField, "Total Overdue (\u20B1):", totalOverdueField);
        addRow(p, gbc, r++, "Total Loss/Damage (\u20B1):", totalLossDamageField, "", new JLabel());

        host.add(p, BorderLayout.CENTER);
        return host;
    }

    private static void addRow(JPanel p,
                               GridBagConstraints gbc,
                               int row,
                               String label1,
                               JComponent value1,
                               String label2,
                               JComponent value2) {
        gbc.gridy = row;

        gbc.gridx = 0;
        gbc.weightx = 0;
        p.add(new JLabel(label1), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1;
        p.add(value1, gbc);

        gbc.gridx = 2;
        gbc.weightx = 0;
        p.add(new JLabel(label2), gbc);

        gbc.gridx = 3;
        gbc.weightx = 1;
        p.add(value2, gbc);
    }

    private JComponent buildItems() {
        itemsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        itemsTable.setAutoCreateRowSorter(true);
        itemsTable.getTableHeader().setReorderingAllowed(false);

        // Status column renderer: keep default foreground (no coloring) so only Due Date is colored.
        itemsTable.getColumnModel().getColumn(COL_STATUS).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                return c;
            }
        });

        // Color the Due Date cell red when overdue, blue when due soon.
        try {
            itemsTable.getColumnModel().getColumn(COL_STATUS).setCellRenderer(new DefaultTableCellRenderer() {
                @Override
                public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                    Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                    setForeground(table.getForeground());

                    int modelRow = row;
                    try { modelRow = table.convertRowIndexToModel(row); } catch (Exception ignore) {}

                    // Only color due date when the item is not returned.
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
                            } catch (Exception ignore) {
                                // ignore parse errors
                            }
                        }
                    }

                    return c;
                }
            });
        } catch (Exception ignore) {}
        // Shared renderer: color the entire row (all columns) for overdue / due-soon non-returned items.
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
                        } catch (Exception ignore) {
                            // ignore parse errors
                        }
                    }
                }

                return c;
            }
        };

        try {
            for (int i = 0; i < itemsTable.getColumnCount(); i++) {
                itemsTable.getColumnModel().getColumn(i).setCellRenderer(rowColorRenderer);
            }
        } catch (Exception ignore) {}

        JScrollPane sp = new JScrollPane(itemsTable);
        sp.setBorder(BorderFactory.createTitledBorder("Items"));

        // Clicking the "Paid" column will open a payment dialog to record a payment.
        itemsTable.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                int viewCol = itemsTable.columnAtPoint(e.getPoint());
                int viewRow = itemsTable.rowAtPoint(e.getPoint());
                if (viewRow < 0 || viewCol < 0) return;
                // Paid column is at view index 10 (Accession,Title,Author,BorrowDate,DueDate,DaysLate,Status,OverdueFee,Loss/Damage Fee,Paid,...)
                // Paid column clicked -> open payment dialog
                if (viewCol == 9) {
                    int modelRow = itemsTable.convertRowIndexToModel(viewRow);
                    Object idObj = itemsModel.getValueAt(modelRow, itemsModel.getColumnCount() - 1);
                    if (idObj == null) return;
                    long bid;
                    try { bid = Long.parseLong(String.valueOf(idObj)); } catch (Exception ex) { return; }

                    // Open Manage Payments dialog (moved to separate class)
                    Window owner = SwingUtilities.getWindowAncestor(BorrowDetailsPanel.this);
                    // compute suggested outstanding amount = (overdue + loss/damage) - sum(payments)
                    java.math.BigDecimal overdue = java.math.BigDecimal.ZERO;
                    java.math.BigDecimal loss = java.math.BigDecimal.ZERO;
                    try {
                        Object ov = itemsModel.getValueAt(modelRow, 7);
                        if (ov != null && !String.valueOf(ov).isBlank()) overdue = new java.math.BigDecimal(String.valueOf(ov).trim());
                    } catch (Exception ignore) {}
                    try {
                        Object lf = itemsModel.getValueAt(modelRow, 8);
                        if (lf != null && !String.valueOf(lf).isBlank()) loss = new java.math.BigDecimal(String.valueOf(lf).trim());
                    } catch (Exception ignore) {}
                    java.math.BigDecimal totalFee = overdue.add(loss);
                    java.math.BigDecimal sumPayments = java.math.BigDecimal.ZERO;
                    try {
                        java.util.List<BorrowDao.BorrowPaymentRecord> pays = controller.getPaymentsForBorrowItem(bid);
                        if (pays != null) {
                            for (BorrowDao.BorrowPaymentRecord p : pays) {
                                if (p.amount != null) sumPayments = sumPayments.add(p.amount);
                            }
                        }
                    } catch (SQLException ignore) {}
                    java.math.BigDecimal outstanding = totalFee.subtract(sumPayments);
                    if (outstanding.compareTo(java.math.BigDecimal.ZERO) <= 0) outstanding = null;

                    ManagePaymentsDialog.show(owner, controller, bid, () -> {
                        try {
                            if (currentBorrowId > 0) setDetails(controller.getBorrowDetails(currentBorrowId));
                        } catch (SQLException ex) {
                            JOptionPane.showMessageDialog(BorrowDetailsPanel.this, "Error refreshing: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                        }
                    }, borrowerNameField.getText(), outstanding);
                }

                // Status column clicked -> open Update Item Status dialog (same as Update Item Status button)
                if (viewCol == 6) {
                    int modelRow = itemsTable.convertRowIndexToModel(viewRow);
                    // select the row in the table
                    itemsTable.setRowSelectionInterval(viewRow, viewRow);
                    // delegate to existing handler
                    onUpdateSelectedItem();
                }

                // Due Date column clicked -> prompt to change due date
                if (viewCol == COL_DUE_DATE) {
                    int modelRow = itemsTable.convertRowIndexToModel(viewRow);
                    Object idObj = itemsModel.getValueAt(modelRow, itemsModel.getColumnCount() - 1);
                    if (idObj == null) return;
                    long bid;
                    try { bid = Long.parseLong(String.valueOf(idObj)); } catch (Exception ex) { return; }

                    java.time.LocalDate currentDate = null;
                    try {
                        String current = String.valueOf(itemsModel.getValueAt(modelRow, COL_DUE_DATE));
                        if (current != null && !current.isBlank()) currentDate = java.time.LocalDate.parse(current.trim(), DATE_FMT);
                    } catch (Exception ignore) {}
                        java.time.LocalDate newDue = UIUtils.pickDateDialog(BorrowDetailsPanel.this, "Change Due Date", currentDate);
                    if (newDue == null) return;

                    try {
                        int updated = controller.updateDueDateForBorrowItem(bid, newDue);
                        if (updated > 0) {
                            if (currentBorrowId > 0) setDetails(controller.getBorrowDetails(currentBorrowId));
                            JOptionPane.showMessageDialog(BorrowDetailsPanel.this, "Due date updated.", "Change Due Date", JOptionPane.INFORMATION_MESSAGE);
                        } else {
                            JOptionPane.showMessageDialog(BorrowDetailsPanel.this, "No rows updated.", "Change Due Date", JOptionPane.WARNING_MESSAGE);
                        }
                    } catch (SQLException ex) {
                        JOptionPane.showMessageDialog(BorrowDetailsPanel.this, "Error updating due date: " + ex.getMessage(), "Change Due Date", JOptionPane.ERROR_MESSAGE);
                    }
                }

                // Overdue Fee column clicked -> show print preview for that item
                if (viewCol == 7) {
                    int modelRow = itemsTable.convertRowIndexToModel(viewRow);
                    String title = String.valueOf(itemsModel.getValueAt(modelRow, 1));
                    Window owner = SwingUtilities.getWindowAncestor(BorrowDetailsPanel.this);
                    PrintDialogs.showItemPrintDialog(owner, itemsModel, modelRow, perDayRateField.getText(), title);
                }

                // Borrow Date column clicked -> prompt to change transaction-level borrow date
                if (viewCol == COL_BORROW_DATE) {
                    if (currentBorrowId <= 0) {
                        JOptionPane.showMessageDialog(BorrowDetailsPanel.this, "No transaction selected.", "Change Borrow Date", JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                    java.time.LocalDate currentDate = null;
                    try {
                        String current = String.valueOf(itemsModel.getValueAt(itemsTable.convertRowIndexToModel(viewRow), COL_BORROW_DATE));
                        if (current != null && !current.isBlank()) currentDate = java.time.LocalDate.parse(current.trim(), DATE_FMT);
                    } catch (Exception ignore) {}
                    java.time.LocalDate newBorrow = UIUtils.pickDateDialog(BorrowDetailsPanel.this, "Change Borrow Date", currentDate);
                    if (newBorrow == null) return;

                    try {
                        int updated = controller.updateBorrowTransactionDate(currentBorrowId, newBorrow);
                        if (updated > 0) {
                            if (currentBorrowId > 0) setDetails(controller.getBorrowDetails(currentBorrowId));
                            JOptionPane.showMessageDialog(BorrowDetailsPanel.this, "Borrow date updated.", "Change Borrow Date", JOptionPane.INFORMATION_MESSAGE);
                        } else {
                            JOptionPane.showMessageDialog(BorrowDetailsPanel.this, "No rows updated.", "Change Borrow Date", JOptionPane.WARNING_MESSAGE);
                        }
                    } catch (SQLException ex) {
                        JOptionPane.showMessageDialog(BorrowDetailsPanel.this, "Error updating borrow date: " + ex.getMessage(), "Change Borrow Date", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }
        });

        // Hide the model-only borrow_item_id column from the view
        try {
            int lastViewIndex = itemsTable.getColumnCount() - 1;
            if (lastViewIndex >= 0) {
                TableColumn col = itemsTable.getColumnModel().getColumn(lastViewIndex);
                col.setMinWidth(0);
                col.setMaxWidth(0);
                col.setPreferredWidth(0);
                col.setWidth(0);
                col.setResizable(false);
                col.setHeaderValue("");
            }
        } catch (Exception ignore) {
            // best-effort hide
        }
        return sp;
    }

    private JComponent buildActions() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton backBtn = new JButton("Back");
        backBtn.addActionListener(e -> {
            if (onBack != null) onBack.run();
        });
        JButton editTxnBtn = new JButton("Edit Transaction");
        editTxnBtn.addActionListener(e -> onEditTransaction());
        JButton addBtn = new JButton("Add Item");
        addBtn.addActionListener(e -> onAddItem());

        JButton removeBtn = new JButton("Remove Item");
        removeBtn.addActionListener(e -> onRemoveSelectedItem());

        JButton updateStatusBtn = new JButton("Update Item Status");
        updateStatusBtn.addActionListener(e -> onUpdateSelectedItem());

        JButton printOverdueBtn = new JButton("Print");
        printOverdueBtn.addActionListener(e -> {
            Window owner = SwingUtilities.getWindowAncestor(BorrowDetailsPanel.this);
            PrintDialogs.showTotalsDialog(owner, itemsModel, borrowerNameField.getText(), true);
        });

        // fee column removed; only provide Print Overdue

        p.add(editTxnBtn);
        p.add(addBtn);
        p.add(removeBtn);
        p.add(updateStatusBtn);
        p.add(printOverdueBtn);
        
        p.add(backBtn);

        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                JRootPane rootPane = SwingUtilities.getRootPane(this);
                if (rootPane != null) rootPane.setDefaultButton(backBtn);
            }
        });

        return p;
    }

    private void onRemoveSelectedItem() {
        int viewRow = itemsTable.getSelectedRow();
        if (viewRow < 0) {
            JOptionPane.showMessageDialog(this, "Please select an item to remove.", "Remove Item", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int modelRow = itemsTable.convertRowIndexToModel(viewRow);
        Object idObj = itemsModel.getValueAt(modelRow, itemsModel.getColumnCount() - 1);
        if (idObj == null) {
            JOptionPane.showMessageDialog(this, "Unable to determine item id.", "Remove Item", JOptionPane.WARNING_MESSAGE);
            return;
        }
        long bid;
        try { bid = Long.parseLong(String.valueOf(idObj)); } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Invalid item id.", "Remove Item", JOptionPane.ERROR_MESSAGE);
            return;
        }

        int r = JOptionPane.showConfirmDialog(this, "Delete selected borrowed item? This cannot be undone.", "Confirm Delete", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (r != JOptionPane.YES_OPTION) return;

        try {
            int deleted = controller.deleteBorrowItem(bid);
            if (deleted > 0) {
                if (currentBorrowId > 0) {
                    BorrowDao.BorrowTransactionDetails details = controller.getBorrowDetails(currentBorrowId);
                    setDetails(details);
                }
                JOptionPane.showMessageDialog(this, "Item removed.", "Remove Item", JOptionPane.INFORMATION_MESSAGE);
            } else {
                JOptionPane.showMessageDialog(this, "No item removed.", "Remove Item", JOptionPane.WARNING_MESSAGE);
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Error removing item: " + ex.getMessage(), "Remove Item", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onAddItem() {
        if (currentBorrowId <= 0) {
            JOptionPane.showMessageDialog(this, "No transaction selected.", "Add Item", JOptionPane.WARNING_MESSAGE);
            return;
        }
        // Prefer showing the shared catalog picker as a card when wired
        if (onPickFromCatalog != null) {
            onPickFromCatalog.run();
            return;
        }

        // Fallback: Open SelectAccessionPanel as a modal dialog
        SelectAccessionPanel sap = new SelectAccessionPanel();
        sap.setPrimaryActionText("Add");

        JDialog dlg = new JDialog(SwingUtilities.getWindowAncestor(this), "Select Catalog Item", Dialog.ModalityType.APPLICATION_MODAL);
        dlg.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dlg.setContentPane(sap);
        dlg.setSize(900, 600);
        dlg.setLocationRelativeTo(this);

        sap.setOnCancel(() -> SwingUtilities.invokeLater(dlg::dispose));

        sap.setOnSelected((acc, tableName) -> {
            // Prompt for due date (default 7 days)
            java.time.LocalDate suggested = java.time.LocalDate.now().plusDays(7);
            java.time.LocalDate dueDate = UIUtils.pickDateDialog(dlg, "Due Date", suggested);
            if (dueDate == null) return; // cancelled

            BorrowDao.BorrowItemInput in = new BorrowDao.BorrowItemInput();
            in.accessionId = acc.accessionId;
            in.accessionNo = acc.accessionNo;
            in.title = acc.title;
            in.author = acc.author;
            in.sourceTable = tableName;
            in.dueDate = dueDate;

            try {
                long newId = controller.addItemToBorrow(currentBorrowId, in);
                if (newId > 0) {
                    BorrowDao.BorrowTransactionDetails details = controller.getBorrowDetails(currentBorrowId);
                    setDetails(details);
                    JOptionPane.showMessageDialog(this, "Item added.", "Add Item", JOptionPane.INFORMATION_MESSAGE);
                } else {
                    JOptionPane.showMessageDialog(this, "Failed to add item.", "Add Item", JOptionPane.WARNING_MESSAGE);
                }
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(this, "Error adding item: " + ex.getMessage(), "Add Item", JOptionPane.ERROR_MESSAGE);
            } finally {
                SwingUtilities.invokeLater(dlg::dispose);
            }
        });

        SwingUtilities.invokeLater(() -> {
            sap.requestInitialFocus();
            dlg.setVisible(true);
        });
    }

    private void onEditTransaction() {
        if (currentBorrowId <= 0) {
            JOptionPane.showMessageDialog(this, "No transaction selected.", "Edit Transaction", JOptionPane.WARNING_MESSAGE);
            return;
        }

        BorrowTransactionEditor.showDialog(this, controller, currentBorrowId, currentDetails, () -> {
            try {
                if (currentBorrowId > 0) setDetails(controller.getBorrowDetails(currentBorrowId));
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(BorrowDetailsPanel.this, "Error refreshing: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    private void onUpdateSelectedItem() {
        int viewRow = itemsTable.getSelectedRow();
        if (viewRow < 0) {
            JOptionPane.showMessageDialog(this, "Please select an item first.", "Update Item", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int modelRow = itemsTable.convertRowIndexToModel(viewRow);
        Object idObj = itemsModel.getValueAt(modelRow, 0);
        if (idObj == null) {
            JOptionPane.showMessageDialog(this, "Invalid selection.", "Update Item", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // Find borrow_item_id requires reading from the currently set details. We'll prompt for status and notes.
        String[] options = new String[]{"Returned", "Lost", "Damaged"};
        JComboBox<String> combo = new JComboBox<>(options);
        JTextArea notes = new JTextArea(5, 40);
        JScrollPane scroll = new JScrollPane(notes);
        JPanel panel = new JPanel(new BorderLayout(6,6));
        panel.add(combo, BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);

        int r = JOptionPane.showConfirmDialog(this, panel, "Updated Item Status", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (r != JOptionPane.OK_OPTION) return;

        String status = (String) combo.getSelectedItem();
        String noteText = notes.getText();

        Object idObj2 = itemsModel.getValueAt(modelRow, itemsModel.getColumnCount() - 1);
        if (idObj2 == null) {
            JOptionPane.showMessageDialog(this, "Unable to determine item id.", "Update Item", JOptionPane.WARNING_MESSAGE);
            return;
        }

        long bid;
        try {
            bid = Long.parseLong(String.valueOf(idObj2));
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Invalid item id.", "Update Item", JOptionPane.ERROR_MESSAGE);
            return;
        }

        String finalNotes = noteText == null ? "" : noteText.trim();
        if ("Lost".equalsIgnoreCase(status)) finalNotes = "LOST" + (finalNotes.isEmpty() ? "" : ": " + finalNotes);
        if ("Damaged".equalsIgnoreCase(status)) finalNotes = "DAMAGED" + (finalNotes.isEmpty() ? "" : ": " + finalNotes);

        // prepare fee variables (may be filled for Lost/Damaged)
        java.math.BigDecimal feeAmount = null;
        boolean markPaid = false;

        // If Lost/Damaged compute suggested fee from accession price when available and prompt
        if ("Lost".equalsIgnoreCase(status) || "Damaged".equalsIgnoreCase(status)) {
            java.math.BigDecimal suggested = null;
            Integer accId = null;
            String accTable = null;
            if (currentDetails != null && currentDetails.items != null) {
                for (BorrowDao.BorrowItemRecord it : currentDetails.items) {
                    if (it.borrowItemId == bid) {
                        accId = it.accessionId;
                        accTable = it.sourceTable;
                        break;
                    }
                }
            }

            if (accId != null) {
                try {
                    AccessionDao ad = new AccessionDao();
                    java.math.BigDecimal price = ad.findPriceByIdFromTable(accTable, accId);
                    if (price != null) {
                        // Use accession price for both Lost and Damaged (same price)
                        suggested = price;
                    }
                } catch (Exception ignore) {
                    // ignore lookup failures
                }
            }

            // If we have a suggested price, automatically use it and mark as paid (no extra prompt).
            if (suggested != null) {
                feeAmount = suggested;
                markPaid = true;
            } else {
                // fallback: ask user to enter fee and whether to mark paid
                JPanel feePanel = new JPanel(new BorderLayout(6,6));
                JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
                top.add(new JLabel("Amount:"));
                JTextField feeField = new JTextField(12);
                top.add(feeField);
                JCheckBox paidChk = new JCheckBox("Mark as paid now");
                top.add(paidChk);
                feePanel.add(top, BorderLayout.NORTH);
                feePanel.add(new JLabel("Notes:"), BorderLayout.WEST);
                feePanel.add(new JScrollPane(notes), BorderLayout.CENTER);

                int rr = JOptionPane.showConfirmDialog(this, feePanel, "Compute Fee and Payment", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
                if (rr != JOptionPane.OK_OPTION) return;

                String feeText = feeField.getText().trim();
                try {
                    if (!feeText.isEmpty()) feeAmount = new java.math.BigDecimal(feeText);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(this, "Invalid fee amount.", "Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }
                // If fee not entered, try to use accession price from DB for Lost/Damaged
                if (feeAmount == null && accId != null && accTable != null) {
                    try {
                        AccessionDao ad = new AccessionDao();
                        java.math.BigDecimal price = ad.findPriceByIdFromTable(accTable, accId);
                        if (price != null) feeAmount = price;
                    } catch (Exception ignore) {}
                }
                markPaid = paidChk.isSelected();
            }
        }

        try {
            // If marking Returned, compute automatic penalty (per-day) before updating
            if ("Returned".equalsIgnoreCase(status)) {
                java.math.BigDecimal perDay = new java.math.BigDecimal("10.00"); // default per-day penalty
                java.math.BigDecimal penalty = controller.computePenaltyForBorrowItem(bid, perDay);

                int updated = controller.updateReturnForBorrowItem(bid, "Returned", finalNotes);
                if (updated > 0) {
                    try {
                        if (penalty != null && penalty.compareTo(java.math.BigDecimal.ZERO) > 0) {
                            // Automatically record overdue fee (left unpaid).
                            controller.recordFeeForBorrowItem(bid, penalty, false, null);
                            // Ask whether to record payment now.
                            int payNow = JOptionPane.showConfirmDialog(this, "An overdue fee of " + penalty.toPlainString() + " was recorded. Record payment now?", "Record Payment", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
                            if (payNow == JOptionPane.YES_OPTION) {
                                try {
                                    String paidBy = borrowerNameField.getText();
                                    controller.recordPaymentForBorrowItem(bid, penalty, paidBy == null ? null : paidBy.trim());
                                    JOptionPane.showMessageDialog(this, "Payment recorded.", "Payment", JOptionPane.INFORMATION_MESSAGE);
                                } catch (SQLException payEx) {
                                    JOptionPane.showMessageDialog(this, "Error recording payment: " + payEx.getMessage(), "Payment", JOptionPane.ERROR_MESSAGE);
                                }
                            } else {
                                JOptionPane.showMessageDialog(this, "Item updated. Overdue fee of " + penalty.toPlainString() + " recorded (unpaid).", "Update Item", JOptionPane.INFORMATION_MESSAGE);
                            }
                        } else {
                            JOptionPane.showMessageDialog(this, "Item updated.", "Update Item", JOptionPane.INFORMATION_MESSAGE);
                        }
                        if (currentBorrowId > 0) {
                            BorrowDao.BorrowTransactionDetails details = controller.getBorrowDetails(currentBorrowId);
                            setDetails(details);
                        }
                    } catch (SQLException ex) {
                        JOptionPane.showMessageDialog(this, "Error recording overdue fee: " + ex.getMessage(), "Update Item", JOptionPane.ERROR_MESSAGE);
                    }
                } else {
                    JOptionPane.showMessageDialog(this, "No rows updated.", "Update Item", JOptionPane.WARNING_MESSAGE);
                }
                return;
            }

            int updated = controller.updateReturnForBorrowItem(bid, status, finalNotes);
            if (updated > 0) {
                if (("Lost".equalsIgnoreCase(status) || "Damaged".equalsIgnoreCase(status)) && feeAmount != null) {
                    String paidBy = borrowerNameField.getText();
                    // Check existing recorded fee to avoid duplicate charges
                    java.math.BigDecimal existingFee = null;
                    try {
                        existingFee = controller.getBorrowItemFeeAmount(bid);
                    } catch (SQLException ignore) {}

                    // helper: compute sum of payments
                    java.math.BigDecimal sumPayments = java.math.BigDecimal.ZERO;
                    try {
                        java.util.List<BorrowDao.BorrowPaymentRecord> pays = controller.getPaymentsForBorrowItem(bid);
                        if (pays != null) {
                            for (BorrowDao.BorrowPaymentRecord p : pays) {
                                if (p.amount != null) sumPayments = sumPayments.add(p.amount);
                            }
                        }
                    } catch (SQLException ignore) {}

                    if (existingFee != null && feeAmount.compareTo(existingFee) == 0) {
                        // Fee already recorded with same amount
                        java.math.BigDecimal outstanding = existingFee.subtract(sumPayments);
                        if (outstanding.compareTo(java.math.BigDecimal.ZERO) <= 0) {
                            JOptionPane.showMessageDialog(this, "Fee already recorded and fully paid.", "Payment", JOptionPane.INFORMATION_MESSAGE);
                        } else {
                            if (markPaid) {
                                Window owner = SwingUtilities.getWindowAncestor(BorrowDetailsPanel.this);
                                ManagePaymentsDialog.show(owner, controller, bid, () -> {
                                    try {
                                        if (currentBorrowId > 0) setDetails(controller.getBorrowDetails(currentBorrowId));
                                    } catch (SQLException ex) {
                                        JOptionPane.showMessageDialog(BorrowDetailsPanel.this, "Error refreshing: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                                    }
                                }, paidBy == null ? null : paidBy.trim(), outstanding);
                            } else {
                                JOptionPane.showMessageDialog(this, "Fee already recorded: " + BorrowPrintUtils.formatAmount(existingFee), "Payment", JOptionPane.INFORMATION_MESSAGE);
                            }
                        }
                    } else {
                        // record or update fee_amount to the new suggested amount
                        controller.recordFeeForBorrowItem(bid, feeAmount, false, null);

                        // recompute outstanding after recording
                        java.math.BigDecimal outstanding = feeAmount.subtract(sumPayments);
                        if (outstanding.compareTo(java.math.BigDecimal.ZERO) <= 0) outstanding = null;

                        if (markPaid && outstanding != null) {
                            Window owner = SwingUtilities.getWindowAncestor(BorrowDetailsPanel.this);
                            ManagePaymentsDialog.show(owner, controller, bid, () -> {
                                try {
                                    if (currentBorrowId > 0) setDetails(controller.getBorrowDetails(currentBorrowId));
                                } catch (SQLException ex) {
                                    JOptionPane.showMessageDialog(BorrowDetailsPanel.this, "Error refreshing: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                                }
                            }, paidBy == null ? null : paidBy.trim(), outstanding);
                        }
                    }
                }
                JOptionPane.showMessageDialog(this, "Item updated.", "Update Item", JOptionPane.INFORMATION_MESSAGE);
                // refresh details
                if (currentBorrowId > 0) {
                    BorrowDao.BorrowTransactionDetails details = controller.getBorrowDetails(currentBorrowId);
                    setDetails(details);
                }
            } else {
                JOptionPane.showMessageDialog(this, "No rows updated.", "Update Item", JOptionPane.WARNING_MESSAGE);
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Error updating item: " + ex.getMessage(), "Update Item", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * When the details panel is used inside a modal dialog, call this to ensure
     * clicking the Status column triggers the Update Item Status flow.
     */
    public void enableStatusClickInDialog() {
        itemsTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int viewCol = itemsTable.columnAtPoint(e.getPoint());
                int viewRow = itemsTable.rowAtPoint(e.getPoint());
                if (viewRow < 0 || viewCol < 0) return;
                // Status column index (view) is COL_STATUS
                if (viewCol == COL_STATUS) {
                    try {
                        itemsTable.setRowSelectionInterval(viewRow, viewRow);
                    } catch (Exception ignore) {}
                    onUpdateSelectedItem();
                }
            }
        });
    }

}
