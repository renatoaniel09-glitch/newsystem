package com.library;

import javax.swing.*;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public class BorrowTransactionDialog extends JDialog {
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;

    private final JTextField borrowerIdField = new JTextField(16);
    private final JTextField borrowerNameField = new JTextField(24);
    private final JComboBox<String> borrowerTypeCombo = new JComboBox<>(new String[]{
            "Student",
            "Faculty",
            "Staff",
            "Visitor"
    });

    private final JLabel borrowDateValue = new JLabel(DATE_FMT.format(LocalDate.now()));
    private final JSpinner loanDaysSpinner = new JSpinner(new SpinnerNumberModel(7, 1, 365, 1));
    private final JTextField dueDateField = new JTextField(12);

    private final JTextField accessionNoField = new JTextField(12);
    private final JTextField titleField = new JTextField(24);
    private final JTextField authorField = new JTextField(18);

    private final DefaultTableModel itemsModel;
    private final JTable itemsTable;

    private boolean confirmed;

    public static boolean showDialog(Component parent) {
        Window owner = SwingUtilities.getWindowAncestor(parent);
        BorrowTransactionDialog dlg = new BorrowTransactionDialog(owner);
        dlg.setLocationRelativeTo(parent);
        dlg.setVisible(true);
        return dlg.confirmed;
    }

    private BorrowTransactionDialog(Window owner) {
        super(owner, "Borrow Book", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel content = new JPanel(new BorderLayout(10, 10));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        setContentPane(content);

        content.add(buildBorrowerPanel(), BorderLayout.NORTH);
        content.add(buildItemsPanel(), BorderLayout.CENTER);
        content.add(buildButtonsPanel(), BorderLayout.SOUTH);

        itemsModel = new DefaultTableModel(new String[]{"Accession No", "Title", "Author", "Due Date"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        itemsTable = new JTable(itemsModel);
        itemsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        // Replace placeholder in the center with the real table.
        JPanel center = (JPanel) content.getComponent(1);
        center.remove(1);
        center.add(new JScrollPane(itemsTable), BorderLayout.CENTER);

        dueDateField.setEditable(true);
        updateDueDateFromLoanDays();

        loanDaysSpinner.addChangeListener(new ChangeListener() {
            @Override
            public void stateChanged(ChangeEvent e) {
                updateDueDateFromLoanDays();
            }
        });

        getRootPane().setDefaultButton(findButton(content, "Confirm Borrow"));

        pack();
        setMinimumSize(new Dimension(860, 520));
    }

    private JPanel buildBorrowerPanel() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createTitledBorder("Borrower"));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.anchor = GridBagConstraints.LINE_START;

        gbc.gridx = 0;
        gbc.gridy = 0;
        p.add(new JLabel("Borrower ID:"), gbc);

        gbc.gridx = 1;
        p.add(borrowerIdField, gbc);

        gbc.gridx = 2;
        p.add(new JLabel("Borrower Type:"), gbc);

        gbc.gridx = 3;
        p.add(borrowerTypeCombo, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        p.add(new JLabel("Borrower Name:"), gbc);

        gbc.gridx = 1;
        gbc.gridwidth = 3;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        p.add(borrowerNameField, gbc);

        gbc.gridwidth = 1;
        gbc.fill = GridBagConstraints.NONE;

        gbc.gridx = 0;
        gbc.gridy = 2;
        p.add(new JLabel("Borrow Date:"), gbc);

        gbc.gridx = 1;
        p.add(borrowDateValue, gbc);

        gbc.gridx = 2;
        p.add(new JLabel("Loan Days:"), gbc);

        gbc.gridx = 3;
        p.add(loanDaysSpinner, gbc);

        gbc.gridx = 0;
        gbc.gridy = 3;
        p.add(new JLabel("Due Date (YYYY-MM-DD):"), gbc);

        gbc.gridx = 1;
        p.add(dueDateField, gbc);

        return p;
    }

    private JPanel buildItemsPanel() {
        JPanel p = new JPanel(new BorderLayout(8, 8));
        p.setBorder(BorderFactory.createTitledBorder("Items"));

        JPanel addRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        addRow.add(new JLabel("Accession No:"));
        addRow.add(accessionNoField);
        addRow.add(new JLabel("Title:"));
        addRow.add(titleField);
        addRow.add(new JLabel("Author:"));
        addRow.add(authorField);

        JButton addBtn = new JButton("Add Item");
        JButton removeBtn = new JButton("Remove Selected");
        addRow.add(addBtn);
        addRow.add(removeBtn);

        addBtn.addActionListener(e -> addItem());
        removeBtn.addActionListener(e -> removeSelectedItem());

        // Placeholder table (real JTable injected after model init)
        JPanel tableHolder = new JPanel(new BorderLayout());
        tableHolder.add(new JLabel("No items yet."), BorderLayout.CENTER);

        p.add(addRow, BorderLayout.NORTH);
        p.add(tableHolder, BorderLayout.CENTER);

        return p;
    }

    private JPanel buildButtonsPanel() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));

        JButton confirmBtn = new JButton("Confirm Borrow");
        JButton cancelBtn = new JButton("Cancel");

        confirmBtn.addActionListener(e -> onConfirm());
        cancelBtn.addActionListener(e -> {
            confirmed = false;
            dispose();
        });

        p.add(confirmBtn);
        p.add(cancelBtn);
        return p;
    }

    private void updateDueDateFromLoanDays() {
        int days = ((Number) loanDaysSpinner.getValue()).intValue();
        LocalDate due = LocalDate.now().plusDays(days);
        dueDateField.setText(DATE_FMT.format(due));
    }

    private void addItem() {
        String accession = safe(accessionNoField.getText());
        String title = safe(titleField.getText());
        String author = safe(authorField.getText());
        String due = safe(dueDateField.getText());

        if (accession.isEmpty() && title.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter at least Accession No or Title.", "Missing Item Info", JOptionPane.WARNING_MESSAGE);
            accessionNoField.requestFocusInWindow();
            return;
        }
        if (due.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Due Date is required.", "Missing Due Date", JOptionPane.WARNING_MESSAGE);
            dueDateField.requestFocusInWindow();
            return;
        }

        itemsModel.addRow(new Object[]{accession, title, author, due});

        accessionNoField.setText("");
        titleField.setText("");
        authorField.setText("");
        accessionNoField.requestFocusInWindow();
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
        if (itemsModel.getRowCount() == 0) {
            JOptionPane.showMessageDialog(this, "Please add at least one item.", "No Items", JOptionPane.WARNING_MESSAGE);
            accessionNoField.requestFocusInWindow();
            return;
        }

        // Preview-only confirmation (no DB yet)
        int ok = JOptionPane.showConfirmDialog(
                this,
                "Confirm this borrow transaction?\n\nBorrower: " + borrowerName + "\nItems: " + itemsModel.getRowCount() + "\nDue Date: " + safe(dueDateField.getText()),
                "Confirm Borrow",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE
        );
        if (ok != JOptionPane.YES_OPTION) return;

        confirmed = true;
        dispose();
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }

    private static JButton findButton(Container root, String text) {
        for (Component c : root.getComponents()) {
            if (c instanceof JButton) {
                JButton b = (JButton) c;
                if (text.equals(b.getText())) return b;
            }
            if (c instanceof Container) {
                Container child = (Container) c;
                JButton found = findButton(child, text);
                if (found != null) return found;
            }
        }
        return null;
    }
}
