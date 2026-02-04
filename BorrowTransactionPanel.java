package com.library;

import javax.swing.*;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

public class BorrowTransactionPanel extends JPanel {
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;

    private final BorrowDao borrowDao = new BorrowDao();

    private final JTextField borrowerIdField = new JTextField(16);
    private final JTextField borrowerNameField = new JTextField(24);
    private final JTextField sectionField = new JTextField(12);
        private final JTextField borrowerAddressField = new JTextField(24);
        private final JTextField borrowerContactNoField = new JTextField(16);
        private final JTextField borrowerEmailField = new JTextField(24);
    private final JLabel borrowerNameHint = new JLabel("Numbers are not allowed in name");
    private final JLabel lblSurrender = new JLabel("Surrender Type:");
    private final JComboBox<String> cbSurrender = new JComboBox<>(new String[]{"Student ID", "Library Card", "Other"});
    private final JTextField surrenderOtherField = new JTextField(12);
    private final JComboBox<String> borrowerTypeCombo = new JComboBox<>(new String[]{
            "Student",
            "Faculty",
            "Staff",
            "Visitor"
    });
        private final JLabel lblStudentLevel = new JLabel("Student Level:");
        private final JComboBox<String> cbStudentLevel = new JComboBox<>(new String[]{"Senior High","College"});

    private final JLabel borrowDateValue = new JLabel(DATE_FMT.format(LocalDate.now()));
    private final JSpinner loanDaysSpinner = new JSpinner(new SpinnerNumberModel(7, 1, 365, 1));
    private final JTextField dueDateField = new JTextField(12);

    // removed direct accession/title/author text inputs: use Pick From Catalog instead

    // hidden columns to keep optional linkage to accession tables
    private static final int COL_ACCESSION_NO = 0;
    private static final int COL_TITLE = 1;
    private static final int COL_AUTHOR = 2;
    private static final int COL_DUE_DATE = 3;
    private static final int COL_SOURCE_TABLE = 4;
    private static final int COL_ACCESSION_ID = 5;

    private final DefaultTableModel itemsModel;
    private final JTable itemsTable;

    private Runnable onBack;
    private Runnable onPickFromCatalog;
    private java.util.function.Consumer<Long> onSaved;

    public BorrowTransactionPanel() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        add(buildBorrowerPanel(), BorderLayout.NORTH);

        itemsModel = new DefaultTableModel(
                new String[]{"Accession No", "Title", "Author", "Due Date", "Source Table", "Accession ID"},
                0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        itemsTable = new JTable(itemsModel);
        itemsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        add(buildItemsPanel(), BorderLayout.CENTER);
        add(buildButtonsPanel(), BorderLayout.SOUTH);

        hideColumn(COL_SOURCE_TABLE);
        hideColumn(COL_ACCESSION_ID);

        updateDueDateFromLoanDays();
        loanDaysSpinner.addChangeListener(new ChangeListener() {
            @Override
            public void stateChanged(ChangeEvent e) {
                updateDueDateFromLoanDays();
            }
        });

        // default borrower type to Student and show student level selector
        borrowerTypeCombo.setSelectedItem("Student");
        lblStudentLevel.setVisible(true);
        cbStudentLevel.setVisible(true);
        cbStudentLevel.setSelectedIndex(0);

        // default surrender type
        cbSurrender.setSelectedIndex(0);

        // show/hide other surrender input
        cbSurrender.addActionListener(e -> {
            boolean other = "Other".equals(cbSurrender.getSelectedItem());
            surrenderOtherField.setVisible(other);
            if (other) {
                SwingUtilities.invokeLater(() -> surrenderOtherField.requestFocusInWindow());
            }
        });

        // Prevent digits from being typed into the borrower name field.
        try {
            ((AbstractDocument) borrowerNameField.getDocument()).setDocumentFilter(new NameFilter());
        } catch (Exception ignore) {
            // best-effort: if document filter cannot be set, we'll validate on save
        }

        // Show hint when the borrower name field is focused
        borrowerNameField.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent e) {
                borrowerNameHint.setVisible(true);
            }

            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                borrowerNameHint.setVisible(false);
            }
        });

        borrowerTypeCombo.addActionListener(e -> {
            String sel = (String) borrowerTypeCombo.getSelectedItem();
            boolean isStudent = sel != null && sel.toLowerCase().startsWith("student");
            lblStudentLevel.setVisible(isStudent);
            cbStudentLevel.setVisible(isStudent);
        });
    }

    public void setOnBack(Runnable onBack) {
        this.onBack = onBack;
    }

    public void setOnPickFromCatalog(Runnable onPickFromCatalog) {
        this.onPickFromCatalog = onPickFromCatalog;
    }

    public void setOnSaved(java.util.function.Consumer<Long> onSaved) {
        this.onSaved = onSaved;
    }

    public void addFromCatalog(Accession a, String table) {
        if (a == null) return;
        String due = safe(dueDateField.getText());
        if (due.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Due Date is required.", "Missing Due Date", JOptionPane.WARNING_MESSAGE);
            dueDateField.requestFocusInWindow();
            return;
        }

        itemsModel.addRow(new Object[]{
                safe(a.accessionNo),
                safe(a.title),
                safe(a.author),
                due,
                safe(table),
                a.accessionId
        });
    }

    public void resetForm() {
        borrowerIdField.setText("");
        borrowerNameField.setText("");
        borrowerAddressField.setText("");
        borrowerContactNoField.setText("");
        borrowerEmailField.setText("");
        borrowerTypeCombo.setSelectedItem("Student");
        cbStudentLevel.setSelectedIndex(0);
        lblStudentLevel.setVisible(true);
        cbStudentLevel.setVisible(true);
        loanDaysSpinner.setValue(7);
        updateDueDateFromLoanDays();

        // inputs removed; nothing to clear here
        itemsModel.setRowCount(0);

        SwingUtilities.invokeLater(() -> borrowerNameField.requestFocusInWindow());
    }

    private JPanel buildBorrowerPanel() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createTitledBorder("Borrower"));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.anchor = GridBagConstraints.LINE_START;

        // Row 0: Borrower ID and Type
        gbc.gridy = 0;
        gbc.gridx = 0;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;
        p.add(new JLabel("ID Number:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        p.add(borrowerIdField, gbc);

        gbc.gridx = 2;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;
        p.add(new JLabel("Borrower Type:"), gbc);

        gbc.gridx = 3;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        p.add(borrowerTypeCombo, gbc);

        // Row 1: student level (may be hidden) and surrender type
        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;
        p.add(lblStudentLevel, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        p.add(cbStudentLevel, gbc);

        gbc.gridx = 2;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;
        p.add(lblSurrender, gbc);

        gbc.gridx = 3;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        p.add(cbSurrender, gbc);

        // optional 'other' input (hidden by default) - placed below the surrender dropdown
        gbc.gridx = 3;
        gbc.gridy = 2;
        gbc.weightx = 0.5;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        surrenderOtherField.setVisible(false);
        p.add(surrenderOtherField, gbc);

        // Row 3: Borrower Name (span)
        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;
        p.add(new JLabel("Borrower Name:"), gbc);

        gbc.gridx = 1;
        gbc.gridwidth = 3;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        p.add(borrowerNameField, gbc);
        gbc.gridwidth = 1;

        // Hint row under borrower name
        gbc.gridx = 1;
        gbc.gridy = 4;
        gbc.gridwidth = 3;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        borrowerNameHint.setForeground(Color.DARK_GRAY);
        borrowerNameHint.setFont(borrowerNameHint.getFont().deriveFont(Font.ITALIC, 11f));
        borrowerNameHint.setVisible(false);
        p.add(borrowerNameHint, gbc);
        gbc.gridwidth = 1;

        // Row 5: Address
        gbc.gridx = 0;
        gbc.gridy = 5;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;
        p.add(new JLabel("Address:"), gbc);

        gbc.gridx = 1;
        gbc.gridwidth = 3;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        p.add(borrowerAddressField, gbc);
        gbc.gridwidth = 1;

        // Row 6: Section, Contact, Email
        gbc.gridx = 0;
        gbc.gridy = 6;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;
        p.add(new JLabel("Section:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.4;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        p.add(sectionField, gbc);

        gbc.gridx = 2;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;
        p.add(new JLabel("Contact No. :"), gbc);

        gbc.gridx = 3;
        gbc.weightx = 0.6;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        p.add(borrowerContactNoField, gbc);

        // Row 7: Email (full width)
        gbc.gridx = 0;
        gbc.gridy = 7;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;
        p.add(new JLabel("Email:"), gbc);

        gbc.gridx = 1;
        gbc.gridwidth = 3;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        p.add(borrowerEmailField, gbc);
        gbc.gridwidth = 1;

        // Row 8: Borrow Date, Loan Days
        gbc.gridwidth = 1;
        gbc.fill = GridBagConstraints.NONE;

        gbc.gridx = 0;
        gbc.gridy = 8;
        gbc.weightx = 0;
        p.add(new JLabel("Borrow Date:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.4;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        p.add(borrowDateValue, gbc);

        gbc.gridx = 2;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;
        p.add(new JLabel("Borrow Duration (Days):"), gbc);

        gbc.gridx = 3;
        gbc.weightx = 0.6;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        p.add(loanDaysSpinner, gbc);

        // Row 9: Due Date
        gbc.gridx = 0;
        gbc.gridy = 9;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;
        p.add(new JLabel("Due Date (YYYY-MM-DD):"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        p.add(dueDateField, gbc);

        return p;
    }

    private JPanel buildItemsPanel() {
        JPanel p = new JPanel(new BorderLayout(8, 8));
        p.setBorder(BorderFactory.createTitledBorder("Items"));

        JPanel addRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        JButton pickBtn = new JButton("Pick From Catalog");
        JButton removeBtn = new JButton("Remove Selected");
        addRow.add(pickBtn);
        addRow.add(removeBtn);

        // Pick opens the catalog selection (no free-text accession entry)
        pickBtn.addActionListener(e -> pickFromCatalog());
        removeBtn.addActionListener(e -> removeSelectedItem());

        p.add(addRow, BorderLayout.NORTH);
        p.add(new JScrollPane(itemsTable), BorderLayout.CENTER);

        return p;
    }

    private JPanel buildButtonsPanel() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));

        JButton saveBtn = new JButton("Save Borrow Transaction");
        JButton clearBtn = new JButton("Clear");
        JButton backBtn = new JButton("Back");

        saveBtn.addActionListener(e -> onConfirm());
        clearBtn.addActionListener(e -> resetForm());
        backBtn.addActionListener(e -> {
            if (onBack != null) onBack.run();
        });

        p.add(saveBtn);
        p.add(clearBtn);
        p.add(backBtn);

        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                JRootPane rootPane = SwingUtilities.getRootPane(this);
                if (rootPane != null) rootPane.setDefaultButton(saveBtn);
            }
        });

        return p;
    }

    private void updateDueDateFromLoanDays() {
        int days = ((Number) loanDaysSpinner.getValue()).intValue();
        LocalDate due = LocalDate.now().plusDays(days);
        dueDateField.setText(DATE_FMT.format(due));
    }

    private void addItem() {
        // Free-text accession/title/author inputs were removed.
        // Delegate adding items to the catalog picker instead.
        pickFromCatalog();
    }

    private void removeSelectedItem() {
        int row = itemsTable.getSelectedRow();
        if (row < 0) return;
        itemsModel.removeRow(row);
    }

    private void onConfirm() {
        String borrowerName = safe(borrowerNameField.getText());
        if (borrowerName.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Borrower Name is required.", "Missing Borrower", JOptionPane.WARNING_MESSAGE);
            borrowerNameField.requestFocusInWindow();
            return;
        }

        // Validate borrower name does not contain digits
        if (borrowerName.matches(".*\\d.*")) {
            JOptionPane.showMessageDialog(this, "Borrower Name must not contain numbers.", "Invalid Name", JOptionPane.WARNING_MESSAGE);
            borrowerNameField.requestFocusInWindow();
            return;
        }

        // If surrender type is Other, require the other value
        if ("Other".equals(cbSurrender.getSelectedItem())) {
            if (safe(surrenderOtherField.getText()).isEmpty()) {
                JOptionPane.showMessageDialog(this, "Please enter the surrendered ID for 'Other' surrender type.", "Missing Surrender ID", JOptionPane.WARNING_MESSAGE);
                surrenderOtherField.requestFocusInWindow();
                return;
            }
        }

        LocalDate borrowDate = LocalDate.now();
        LocalDate dueDate;
        try {
            dueDate = LocalDate.parse(safe(dueDateField.getText()), DATE_FMT);
        } catch (DateTimeParseException ex) {
            JOptionPane.showMessageDialog(this, "Due Date must be in YYYY-MM-DD format.", "Invalid Due Date", JOptionPane.WARNING_MESSAGE);
            dueDateField.requestFocusInWindow();
            return;
        }

        if (itemsModel.getRowCount() == 0) {
            JOptionPane.showMessageDialog(this, "Please add at least one item.", "No Items", JOptionPane.WARNING_MESSAGE);
            // Open the catalog picker (free-text fields removed)
            pickFromCatalog();
            return;
        }

        int ok = JOptionPane.showConfirmDialog(
                this,
                "Confirm this borrow transaction?\n\nBorrower: " + borrowerName +
                        "\nItems: " + itemsModel.getRowCount() +
                        "\nDue Date: " + safe(dueDateField.getText()),
                "Confirm Save",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE
        );
        if (ok != JOptionPane.YES_OPTION) return;

        List<BorrowDao.BorrowItemInput> items = new ArrayList<>();
        for (int r = 0; r < itemsModel.getRowCount(); r++) {
            BorrowDao.BorrowItemInput it = new BorrowDao.BorrowItemInput();
            it.accessionNo = safe(String.valueOf(itemsModel.getValueAt(r, COL_ACCESSION_NO)));
            it.title = safe(String.valueOf(itemsModel.getValueAt(r, COL_TITLE)));
            it.author = safe(String.valueOf(itemsModel.getValueAt(r, COL_AUTHOR)));

            Object st = itemsModel.getValueAt(r, COL_SOURCE_TABLE);
            it.sourceTable = st == null ? null : String.valueOf(st);

            Object idObj = itemsModel.getValueAt(r, COL_ACCESSION_ID);
            if (idObj instanceof Integer) {
                it.accessionId = (Integer) idObj;
            } else {
                it.accessionId = null;
            }

            try {
                it.dueDate = LocalDate.parse(safe(String.valueOf(itemsModel.getValueAt(r, COL_DUE_DATE))), DATE_FMT);
            } catch (DateTimeParseException ex) {
                JOptionPane.showMessageDialog(this, "Row " + (r + 1) + " has an invalid Due Date.", "Invalid Item", JOptionPane.WARNING_MESSAGE);
                return;
            }

            items.add(it);
        }

        try {
            String borrowerIdValue = safe(borrowerIdField.getText());
            if (borrowerIdValue.isEmpty()) {
                borrowerIdValue = "BRW" + System.currentTimeMillis();
                borrowerIdField.setText(borrowerIdValue);
            }

            long borrowId = borrowDao.createBorrowTransaction(
                    borrowerIdValue,
                    borrowerName,
                    safe(borrowerAddressField.getText()),
                    safe(borrowerContactNoField.getText()),
                    safe(borrowerEmailField.getText()),
                    // include student level when applicable
                    (String.valueOf(borrowerTypeCombo.getSelectedItem()) + (cbStudentLevel.isVisible() && "Student".equals(borrowerTypeCombo.getSelectedItem()) ? " - " + cbStudentLevel.getSelectedItem() : "")),
                    borrowDate,
                    dueDate,
                    ((Number) loanDaysSpinner.getValue()).intValue(),
                    items
            );
            JOptionPane.showMessageDialog(this, "Borrow transaction saved. Transaction ID: " + borrowId, "Saved", JOptionPane.INFORMATION_MESSAGE);
            resetForm();
            if (onSaved != null) onSaved.accept(borrowId);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "DB error: " + ex.getMessage(), "Save Failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    // DocumentFilter that prevents digits from being inserted into the field.
    private static class NameFilter extends DocumentFilter {
        @Override
        public void insertString(FilterBypass fb, int offset, String string, AttributeSet attr) throws BadLocationException {
            if (string == null) return;
            String cleaned = string.replaceAll("\\d", "");
            super.insertString(fb, offset, cleaned, attr);
        }

        @Override
        public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs) throws BadLocationException {
            if (text == null) return;
            String cleaned = text.replaceAll("\\d", "");
            super.replace(fb, offset, length, cleaned, attrs);
        }
    }

    private void pickFromCatalog() {
        if (onPickFromCatalog != null) {
            onPickFromCatalog.run();
            return;
        }

        // Fallback: if not wired to a panel picker, use the dialog.
        Window owner = SwingUtilities.getWindowAncestor(this);
        SelectAccessionDialog dlg = new SelectAccessionDialog(owner);
        dlg.setOnSelected((a, table) -> addFromCatalog(a, table));
        dlg.setVisible(true);
    }

    private void hideColumn(int modelIndex) {
        int viewIndex = itemsTable.convertColumnIndexToView(modelIndex);
        if (viewIndex < 0) return;
        itemsTable.getColumnModel().getColumn(viewIndex).setMinWidth(0);
        itemsTable.getColumnModel().getColumn(viewIndex).setMaxWidth(0);
        itemsTable.getColumnModel().getColumn(viewIndex).setPreferredWidth(0);
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }
}
