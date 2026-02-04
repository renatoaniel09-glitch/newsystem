package com.library;

import javax.swing.*;
import javax.imageio.ImageIO;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import javax.swing.table.TableColumnModel;
import javax.swing.table.TableRowSorter;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.TableColumnModelEvent;
import javax.swing.event.TableColumnModelListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.FileWriter;
import java.io.File;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ReportsPanel extends JPanel {
    private final AccessionDao dao = new AccessionDao();
    private final FooterPanel footer;
    private final DefaultTableModel model;
    private final JTable table;
    private final Map<Integer, TableColumn> allColumnsByModelIndex = new HashMap<>();
    private final TableRowSorter<DefaultTableModel> sorter;

    // Remembers the user's preferred *view* order (by modelIndex), so dragging columns won't be undone
    // by auto hide/show (e.g., College/Senior High column rules).
    private final List<Integer> preferredViewOrderByModelIndex = new ArrayList<>();
    private boolean suppressColumnOrderTracking;

    private List<Accession> cachedAccessions;

    private final DefaultTableModel inventoryModel;
    private final JTable inventoryTable;
    private final TableRowSorter<DefaultTableModel> inventorySorter;
    private final DefaultTableModel logsModel;
    private final JTable logsTable;
    private final JScrollPane logsScrollPane;
    private DefaultTableModel combinedLogsModel;
    private JTable combinedLogsTable;
    private JScrollPane combinedLogsScrollPane;

    private final Map<Integer, JCheckBox> columnCheckboxesByModelIndex = new HashMap<>();
    private final Map<Integer, Boolean> savedColumnSelectionBeforeCollege = new HashMap<>();
    private JCheckBox columnsSelectAllCb;
    private boolean suppressColumnCheckboxEvents;

    private static final String EDU_COLLEGE = "COLLEGE";
    private static final String EDU_SENIOR_HIGH = "SENIOR_HIGH";
    private static final Set<String> COLLEGE_HIDDEN_COLUMNS = Set.of("Strand", "Grade", "Quarter");
    private JTextField searchField;
    private String currentEducationFilter;
    private String currentSearchQuery;

    private static final String REPORT_CARD_EMPTY = "EMPTY";
    private static final String REPORT_CARD_TABLE = "TABLE";
    private static final String REPORT_CARD_LOGS = "LOGS";
    private static final String REPORT_CARD_INVENTORY = "INVENTORY";
    private static final String REPORT_CARD_LOADING = "LOADING";
    private JPanel reportDetailsPanel;
    private CardLayout reportDetailsCards;
    private JScrollPane tableScrollPane;
    private JScrollPane inventoryScrollPane;
    private JScrollPane columnsChooser;
    private String currentReportCard = REPORT_CARD_TABLE;
    private volatile boolean isLoading;
    private SwingWorker<List<Accession>, Void> activeLoadWorker;
    private volatile boolean pendingAutoRefresh;
    private static final String TABLE_ACCESSION_RECORDS = "accession_records";
    private static final String TABLE_BOOK_CLASSIFICATION = "book_classification_records";
    private static final String TABLE_BOOK_CLASSIFICATION_SHEET_1 = "book_classification_college_sheet1";
    private static final String TABLE_BOOK_CLASSIFICATION_SHEET_2 = "book_classification_college_sheet2";
    private static final String TABLE_BOOK_CLASSIFICATION_UPDATED_INVENTORY_2024 = "book_classification_college_updated_inventory_2024";
    private static final String TABLE_ACCESSION_RECORDS_SHS_COMMONWEALTH = "accession_records_shs_commonwealth";
    private static final String TABLE_ACCESSION_RECORDS_SHS_SUBJ_CORE = "accession_records_shs_subj_core";
    private static final String TABLE_ACCESSION_RECORDS_SHS_PURCHASED = "accession_records_shs_purchased";
    private static final String TABLE_ACCESSION_RECORDS_SHS_TEACHING_GUIDE = "accession_records_shs_teaching_guide";
    private static final String TABLE_ACCESSION_RECORDS_SHS_INVENTORY = "accession_records_shs_inventory";
    private static final String TABLE_ACCESSION_RECORDS_SHS_FICTION = "accession_records_shs_fiction";
    private String currentTableName = TABLE_ACCESSION_RECORDS;
    private JComboBox<String> shsSheetCombo;
    private JComboBox<String> bookClassificationSheetCombo;
    private JComboBox<String> accessionCombo;
    private JButton searchBtnField;
    private JButton exportBtnField;
    private JLabel shsSheetLabel;
    private JLabel searchLabel;
    private JLabel bookClassificationLabel;
    private static final Pattern FIRST_NUMBER = Pattern.compile("(\\d+)");
    public ReportsPanel() {
        this(null);
    }

    /**
     * Selects the appropriate report table by its DB table name and refreshes the view.
     * Accepts names like `accession_records`, `accession_records_shs_commonwealth`,
     * or the book classification table names.
     */
    public void selectTableByName(String tableName) {
        if (tableName == null || tableName.isBlank()) return;
        String t = tableName.trim();
        // Match accession (college)
        if (TABLE_ACCESSION_RECORDS.equalsIgnoreCase(t)) {
            // select accession combo (only one option currently)
            if (accessionCombo != null) accessionCombo.setSelectedIndex(0);
            currentTableName = TABLE_ACCESSION_RECORDS;
            applyEducationLevelFilter(EDU_COLLEGE);
            currentReportCard = REPORT_CARD_TABLE;
            refresh();
            updateReportDetailsVisibility();
            return;
        }

        // Match SHS tables
        if (TABLE_ACCESSION_RECORDS_SHS_COMMONWEALTH.equalsIgnoreCase(t)) {
            if (shsSheetCombo != null) shsSheetCombo.setSelectedIndex(0);
            currentTableName = TABLE_ACCESSION_RECORDS_SHS_COMMONWEALTH;
            applyEducationLevelFilter(EDU_SENIOR_HIGH);
            currentReportCard = REPORT_CARD_TABLE;
            refresh();
            updateReportDetailsVisibility();
            return;
        }
        if (TABLE_ACCESSION_RECORDS_SHS_SUBJ_CORE.equalsIgnoreCase(t)) {
            if (shsSheetCombo != null) shsSheetCombo.setSelectedIndex(1);
            currentTableName = TABLE_ACCESSION_RECORDS_SHS_SUBJ_CORE;
            applyEducationLevelFilter(EDU_SENIOR_HIGH);
            currentReportCard = REPORT_CARD_TABLE;
            refresh();
            updateReportDetailsVisibility();
            return;
        }
        if (TABLE_ACCESSION_RECORDS_SHS_PURCHASED.equalsIgnoreCase(t)) {
            if (shsSheetCombo != null) shsSheetCombo.setSelectedIndex(2);
            currentTableName = TABLE_ACCESSION_RECORDS_SHS_PURCHASED;
            applyEducationLevelFilter(EDU_SENIOR_HIGH);
            currentReportCard = REPORT_CARD_TABLE;
            refresh();
            updateReportDetailsVisibility();
            return;
        }
        if (TABLE_ACCESSION_RECORDS_SHS_TEACHING_GUIDE.equalsIgnoreCase(t)) {
            if (shsSheetCombo != null) shsSheetCombo.setSelectedIndex(3);
            currentTableName = TABLE_ACCESSION_RECORDS_SHS_TEACHING_GUIDE;
            applyEducationLevelFilter(EDU_SENIOR_HIGH);
            currentReportCard = REPORT_CARD_TABLE;
            refresh();
            updateReportDetailsVisibility();
            return;
        }
        if (TABLE_ACCESSION_RECORDS_SHS_INVENTORY.equalsIgnoreCase(t)) {
            if (shsSheetCombo != null) shsSheetCombo.setSelectedIndex(4);
            currentTableName = TABLE_ACCESSION_RECORDS_SHS_INVENTORY;
            applyEducationLevelFilter(EDU_SENIOR_HIGH);
            currentReportCard = REPORT_CARD_TABLE;
            refresh();
            updateReportDetailsVisibility();
            return;
        }
        if (TABLE_ACCESSION_RECORDS_SHS_FICTION.equalsIgnoreCase(t)) {
            if (shsSheetCombo != null) shsSheetCombo.setSelectedIndex(5);
            currentTableName = TABLE_ACCESSION_RECORDS_SHS_FICTION;
            applyEducationLevelFilter(EDU_SENIOR_HIGH);
            currentReportCard = REPORT_CARD_TABLE;
            refresh();
            updateReportDetailsVisibility();
            return;
        }

        // Book classification tables
        if (TABLE_BOOK_CLASSIFICATION_SHEET_1.equalsIgnoreCase(t)) {
            if (bookClassificationSheetCombo != null) bookClassificationSheetCombo.setSelectedIndex(0);
            currentTableName = TABLE_BOOK_CLASSIFICATION_SHEET_1;
            applyEducationLevelFilter(EDU_COLLEGE);
            currentReportCard = REPORT_CARD_TABLE;
            refresh();
            updateReportDetailsVisibility();
            return;
        }
        if (TABLE_BOOK_CLASSIFICATION_SHEET_2.equalsIgnoreCase(t)) {
            if (bookClassificationSheetCombo != null) bookClassificationSheetCombo.setSelectedIndex(1);
            currentTableName = TABLE_BOOK_CLASSIFICATION_SHEET_2;
            applyEducationLevelFilter(EDU_COLLEGE);
            currentReportCard = REPORT_CARD_TABLE;
            refresh();
            updateReportDetailsVisibility();
            return;
        }
        if (TABLE_BOOK_CLASSIFICATION_UPDATED_INVENTORY_2024.equalsIgnoreCase(t)) {
            if (bookClassificationSheetCombo != null) bookClassificationSheetCombo.setSelectedIndex(2);
            currentTableName = TABLE_BOOK_CLASSIFICATION_UPDATED_INVENTORY_2024;
            applyEducationLevelFilter(EDU_COLLEGE);
            currentReportCard = REPORT_CARD_TABLE;
            refresh();
            updateReportDetailsVisibility();
            return;
        }
    }

    public ReportsPanel(FooterPanel footer) {
        this.footer = footer;
        setLayout(new BorderLayout(6,6));

        // Auto-refresh when records change (no manual Refresh needed).
        AppEvents.addAccessionChangedListener(() -> {
            pendingAutoRefresh = true;
            if (isShowing()) {
                pendingAutoRefresh = false;
                refresh();
            }
        });

        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                if (pendingAutoRefresh) {
                    pendingAutoRefresh = false;
                    refresh();
                }
            }
        });

        // NOTE: Column order here controls the default visible order in the report table.
        // User request: move Date near the end (before Level).
        String[] cols = new String[]{
            "ID","Accession No","Title","Author","Subject","Call No","Edition","Volume","Pages","Source of Fund","Price","Publisher","Year","ISBN","Location","Copies","Penalty","Strand","Grade","Quarter","Copyright","Remarks","Date","Level"
        };
        model = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int col) { return false; }
        };
        table = new JTable(model);

        sorter = new TableRowSorter<>(model);
        // Accession No column = model index 1
        sorter.setComparator(1, (a, b) -> compareAccessionNo(a, b));
        table.setRowSorter(sorter);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        // Capture the original TableColumn objects so we can hide/show columns later.
        TableColumnModel cm = table.getColumnModel();
        for (int i = 0; i < cm.getColumnCount(); i++) {
            TableColumn c = cm.getColumn(i);
            allColumnsByModelIndex.put(c.getModelIndex(), c);
        }

        // Hide the internal DB ID column from the UI (keep it in the model for actions/export).
        hideIdColumnIfVisible();

        // Track and preserve user-dragged column order.
        capturePreferredColumnOrderFromCurrentView();
        table.getColumnModel().addColumnModelListener(new TableColumnModelListener() {
            @Override
            public void columnAdded(TableColumnModelEvent e) {
                // ignore
            }

            @Override
            public void columnRemoved(TableColumnModelEvent e) {
                // ignore
            }

            @Override
            public void columnMoved(TableColumnModelEvent e) {
                if (suppressColumnOrderTracking) return;
                // user dragged a column -> snapshot the new preferred order
                capturePreferredColumnOrderFromCurrentView();
            }

            @Override
            public void columnMarginChanged(javax.swing.event.ChangeEvent e) {
                // ignore
            }

            @Override
            public void columnSelectionChanged(javax.swing.event.ListSelectionEvent e) {
                // ignore
            }
        });

        // Center area: show an empty state until user selects Senior High / College.
        tableScrollPane = new JScrollPane(table);

        String[] invCols = new String[]{
            "Count",
            "Title",
            "Author",
            "Publisher",
            "Year",
            "ISBN",
            "Copyright",
            "Level",
            "Remarks"
        };
        inventoryModel = new DefaultTableModel(invCols, 0) {
            @Override
            public boolean isCellEditable(int row, int col) { return false; }
        };
        inventoryTable = new JTable(inventoryModel);
        inventorySorter = new TableRowSorter<>(inventoryModel);
        inventorySorter.setComparator(0, (a, b) -> Integer.compare(parseIntSafe(a), parseIntSafe(b)));
        inventoryTable.setRowSorter(inventorySorter);
        inventoryScrollPane = new JScrollPane(inventoryTable);

        String[] logCols = new String[]{"ID","Accession ID","Accession No","Table","Deleted By","Reason","Deleted At"};
        logsModel = new DefaultTableModel(logCols, 0) {
            @Override
            public boolean isCellEditable(int row, int col) { return false; }
        };
        logsTable = new JTable(logsModel);
        logsTable.setAutoCreateRowSorter(true);
        logsScrollPane = new JScrollPane(logsTable);

        // Combined model for delete + activity logs (columns aligned with AuditLogsPanel)
        String[] combinedCols = new String[]{"Timestamp","Event Type","User","Action","Object","Object ID","Details"};
        combinedLogsModel = new DefaultTableModel(combinedCols, 0) {
            @Override public boolean isCellEditable(int row, int col) { return false; }
        };
        combinedLogsTable = new JTable(combinedLogsModel);
        combinedLogsTable.setAutoCreateRowSorter(true);
        combinedLogsScrollPane = new JScrollPane(combinedLogsTable);

        reportDetailsCards = new CardLayout();
        reportDetailsPanel = new JPanel(reportDetailsCards);
        reportDetailsPanel.setBorder(BorderFactory.createTitledBorder("Report Details"));

        JPanel emptyState = new JPanel(new GridBagLayout());
        emptyState.add(new JLabel("Select a dataset to view reports."));

        JPanel loadingState = new JPanel(new GridBagLayout());
        JPanel loadingInner = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        JProgressBar pb = new JProgressBar();
        pb.setIndeterminate(true);
        loadingInner.add(pb);
        loadingInner.add(new JLabel("Loading..."));
        loadingState.add(loadingInner);

        reportDetailsPanel.add(emptyState, REPORT_CARD_EMPTY);
        reportDetailsPanel.add(loadingState, REPORT_CARD_LOADING);
        reportDetailsPanel.add(tableScrollPane, REPORT_CARD_TABLE);
        reportDetailsPanel.add(inventoryScrollPane, REPORT_CARD_INVENTORY);
        // Unified Logs card using dedicated AuditLogsPanel for nicer UI
        JPanel logsCard = new JPanel(new BorderLayout());
        try {
            AuditLogsPanel alp = new AuditLogsPanel();
            logsCard.add(alp, BorderLayout.CENTER);
        } catch (Exception ex) {
            logsCard.add(combinedLogsScrollPane, BorderLayout.CENTER);
        }
        reportDetailsPanel.add(logsCard, REPORT_CARD_LOGS);
        add(reportDetailsPanel, BorderLayout.CENTER);

        JPanel topContainer = new JPanel(new BorderLayout());

        JPanel topBar = new JPanel(new BorderLayout());

        JPanel leftStack = new JPanel();
        leftStack.setLayout(new BoxLayout(leftStack, BoxLayout.Y_AXIS));

        shsSheetCombo = new JComboBox<>(new String[]{
            "SHS - COMMONWEALTH",
            "subj.core",
            "shs-purchased",
            "TEACHING GUIDE",
            "INVENTORY",
            "fiction"
        });

        JPanel leftActions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
        this.accessionCombo = new JComboBox<>(new String[]{
            "Accession Record (College)"
        });
        leftActions.add(this.accessionCombo);
        shsSheetLabel = new JLabel("SHS Sheet:");
        leftActions.add(shsSheetLabel);
        leftActions.add(shsSheetCombo);

        JPanel searchRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        searchLabel = new JLabel("Search:");
        searchRow.add(searchLabel);
        searchField = new JTextField(22);
        this.searchBtnField = new JButton("Search");
        searchRow.add(searchField);
        searchRow.add(this.searchBtnField);

        leftStack.add(leftActions);
        leftStack.add(searchRow);

        JPanel rightActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 6));
        bookClassificationSheetCombo = new JComboBox<>(new String[]{
            "Sheet1",
            "Sheet2",
            "Updated Inventory 2024"
        });
        JButton refresh = new JButton("Refresh");
        JButton logBtn = new JButton("Log");
        JButton activityBtn = new JButton("Activity");
        this.exportBtnField = new JButton("Export CSV");

        bookClassificationLabel = new JLabel("Book Classification Sheet:");
        rightActions.add(bookClassificationLabel);
        rightActions.add(bookClassificationSheetCombo);
        rightActions.add(refresh);
        rightActions.add(logBtn);
        rightActions.add(activityBtn);
        rightActions.add(this.exportBtnField);

        topBar.add(leftStack, BorderLayout.WEST);
        topBar.add(rightActions, BorderLayout.EAST);

        topContainer.add(topBar, BorderLayout.NORTH);

        this.columnsChooser = buildColumnsChooser(cols);
        topContainer.add(this.columnsChooser, BorderLayout.CENTER);

        add(topContainer, BorderLayout.NORTH);

        refresh.addActionListener(e -> refresh());
        accessionCombo.addActionListener(e -> {
            // Currently only one option, but kept as a dropdown for consistency.
            currentTableName = TABLE_ACCESSION_RECORDS;
            applyEducationLevelFilter(EDU_COLLEGE);
            currentReportCard = REPORT_CARD_TABLE;
            refresh();
            updateReportDetailsVisibility();
        });

        shsSheetCombo.addActionListener(e -> {
            String selected = shsSheetCombo.getSelectedItem() == null ? "" : shsSheetCombo.getSelectedItem().toString();
            currentTableName = shsTableForSelection(selected);
            applyEducationLevelFilter(EDU_SENIOR_HIGH);
            currentReportCard = REPORT_CARD_TABLE;
            refresh();
            updateReportDetailsVisibility();
        });

        bookClassificationSheetCombo.addActionListener(e -> {
            String selected = bookClassificationSheetCombo.getSelectedItem() == null ? "" : bookClassificationSheetCombo.getSelectedItem().toString();
            currentTableName = bookClassificationTableForSelection(selected);
            applyEducationLevelFilter(EDU_COLLEGE);
            currentReportCard = REPORT_CARD_TABLE;
            refresh();
            updateReportDetailsVisibility();
        });
        logBtn.addActionListener(e -> {
            try {
                loadCombinedLogs();
                currentReportCard = REPORT_CARD_LOGS;
                updateReportDetailsVisibility();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Unable to load logs: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });
        activityBtn.addActionListener(e -> {
            try {
                AuditPanel ap = new AuditPanel();
                JOptionPane.showMessageDialog(this, ap, "Activity Log", JOptionPane.PLAIN_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Unable to open activity log: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });
        this.searchBtnField.addActionListener(e -> applySearchQueryFromField());
        searchField.addActionListener(e -> applySearchQueryFromField());

        // Search-as-you-type with debounce to avoid filtering on every keystroke.
        final Timer searchDebounceTimer = new Timer(250, e -> applySearchQueryFromField());
        searchDebounceTimer.setRepeats(false);
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) { onChange(); }

            @Override
            public void removeUpdate(DocumentEvent e) { onChange(); }

            @Override
            public void changedUpdate(DocumentEvent e) { onChange(); }

            private void onChange() {
                searchDebounceTimer.restart();
            }
        });
        this.exportBtnField.addActionListener(e -> exportCsv());

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) openSelectedDetails();
            }
        });

        refresh();
        updateReportDetailsVisibility();
        updateCountsLabel();
    }

    void showTableCard() {
        this.currentReportCard = REPORT_CARD_TABLE;
        updateReportDetailsVisibility();
    }

    private void updateReportDetailsVisibility() {
        if (reportDetailsCards == null) return;
        // Dataset selection (Accession / Book Classification / SHS sheet) controls what data is loaded.
        // Always allow showing the table/inventory cards.
        if (isLoading) {
            reportDetailsCards.show(reportDetailsPanel, REPORT_CARD_LOADING);
        } else {
            if (currentReportCard == null || currentReportCard.isBlank()) currentReportCard = REPORT_CARD_TABLE;
            reportDetailsCards.show(reportDetailsPanel, currentReportCard);
        }
        updateCountsLabel();
        // Show/hide the columns chooser and top controls depending on which report card is active.
        try {
            boolean showColumns = REPORT_CARD_TABLE.equals(currentReportCard);
            if (columnsChooser != null) columnsChooser.setVisible(showColumns);

            // Top controls to hide when viewing logs
            boolean showTopControls = !REPORT_CARD_LOGS.equals(currentReportCard);
            if (this.accessionCombo != null) this.accessionCombo.setVisible(showTopControls);
            if (this.shsSheetCombo != null) this.shsSheetCombo.setVisible(showTopControls);
            if (this.bookClassificationSheetCombo != null) this.bookClassificationSheetCombo.setVisible(showTopControls);
            if (this.searchField != null) this.searchField.setVisible(showTopControls);
            if (this.searchBtnField != null) this.searchBtnField.setVisible(showTopControls);
            if (this.exportBtnField != null) this.exportBtnField.setVisible(showTopControls);
            if (this.shsSheetLabel != null) this.shsSheetLabel.setVisible(showTopControls);
            if (this.searchLabel != null) this.searchLabel.setVisible(showTopControls);
            if (this.bookClassificationLabel != null) this.bookClassificationLabel.setVisible(showTopControls);
        } catch (Exception ignore) {}
        // Update titled border text depending on active card (Report Details vs Log Details)
        try {
            String title = REPORT_CARD_LOGS.equals(currentReportCard) ? "Log Details" : "Report Details";
            javax.swing.border.Border b = reportDetailsPanel.getBorder();
            if (b instanceof javax.swing.border.TitledBorder) {
                ((javax.swing.border.TitledBorder) b).setTitle(title);
                reportDetailsPanel.repaint();
            }
        } catch (Exception ignore) {}
    }

    private void loadCombinedLogs() throws Exception {
        combinedLogsModel.setRowCount(0);
        // Collect rows from DeleteAudit and AuditDao
        java.util.List<java.util.Map.Entry<Long, Object[]>> rows = new java.util.ArrayList<>();

        try {
            List<DeleteAudit> audits = new DeleteAuditDao().fetchAll();
                for (DeleteAudit da : audits) {
                long epoch = 0L;
                try {
                    if (da.getDeletedAt() != null) epoch = da.getDeletedAt().toInstant().toEpochMilli();
                } catch (Exception ignore) {}
                String time = da.getDeletedAt() == null ? "" : da.getDeletedAt().toString();
                String objId = da.getAccessionNo() == null ? String.valueOf(da.getAccessionId()) : da.getAccessionNo();
                String eventType = (da.getTableName() != null && da.getTableName().toLowerCase().contains("accession")) ? "Book deleted" : "Delete";
                Object[] r = new Object[]{time, eventType, da.getDeletedBy(), "delete", da.getTableName(), objId, da.getReason()};
                rows.add(new java.util.AbstractMap.SimpleEntry<>(epoch, r));
            }
        } catch (Exception ignore) {}

        try {
            AuditDao ad = new AuditDao();
            List<AuditDao.AuditRecord> al = ad.listLatest(500);
            for (AuditDao.AuditRecord a : al) {
                long epoch = 0L;
                try { if (a.eventTime != null) epoch = a.eventTime.toInstant().toEpochMilli(); } catch (Exception ignore) {}
                String time = a.eventTime == null ? "" : a.eventTime.toString();
                String action = a.action == null ? "" : a.action.toLowerCase();
                String objType = a.objectType == null ? "" : a.objectType.toLowerCase();
                String eventType;
                if (action.contains("create") && objType.contains("accession")) eventType = "Book added";
                else if (action.contains("delete") && objType.contains("accession")) eventType = "Book deleted";
                else if (action.contains("add_borrow_item") || action.contains("addborrow") || action.contains("add_borrow")) eventType = "Added to borrower";
                else if (action.contains("create_borrow_transaction") || action.contains("create_borrow") || action.contains("borrow") || action.contains("transaction")) eventType = "Book borrowed";
                else if (action.contains("payment")) eventType = "Payment";
                else if (action.contains("login")) eventType = "Login";
                else if (action.contains("logout")) eventType = "Logout";
                else if (action.contains("complete") || action.contains("completed")) eventType = "Transaction completed";
                else if (action.contains("update") || action.contains("edit") || action.contains("modify")) eventType = objType.contains("borrow") ? "Borrow details edited" : "Book edited";
                else eventType = "Activity";

                Object[] r = new Object[]{time, eventType, a.actor, a.action, a.objectType, a.objectId, a.details};
                rows.add(new java.util.AbstractMap.SimpleEntry<>(epoch, r));
            }
        } catch (Exception ignore) {}

        // Sort by epoch desc
        rows.sort((a,b) -> Long.compare(b.getKey(), a.getKey()));
        for (java.util.Map.Entry<Long,Object[]> e : rows) combinedLogsModel.addRow(e.getValue());
    }

    private void updateCountsLabel() {
        if (footer == null) return;

        if (isLoading) {
            footer.setStatusText("Loading...");
            return;
        }

        int totalRecords = cachedAccessions == null ? 0 : cachedAccessions.size();
        footer.setStatusText("Records: " + totalRecords);
    }

    private static String shsTableForSelection(String selected) {
        if (selected == null) return TABLE_ACCESSION_RECORDS_SHS_COMMONWEALTH;
        String s = selected.trim().toLowerCase();
        if (s.contains("subj")) return TABLE_ACCESSION_RECORDS_SHS_SUBJ_CORE;
        if (s.contains("purchased")) return TABLE_ACCESSION_RECORDS_SHS_PURCHASED;
        if (s.contains("teaching")) return TABLE_ACCESSION_RECORDS_SHS_TEACHING_GUIDE;
        if (s.contains("inventory")) return TABLE_ACCESSION_RECORDS_SHS_INVENTORY;
        if (s.contains("fiction")) return TABLE_ACCESSION_RECORDS_SHS_FICTION;
        return TABLE_ACCESSION_RECORDS_SHS_COMMONWEALTH;
    }

    private static String bookClassificationTableForSelection(String selected) {
        if (selected == null) return TABLE_BOOK_CLASSIFICATION_SHEET_1;
        String s = selected.trim().toLowerCase();
        if (s.contains("sheet2")) return TABLE_BOOK_CLASSIFICATION_SHEET_2;
        if (s.contains("updated") || s.contains("inventory") || s.contains("2024")) return TABLE_BOOK_CLASSIFICATION_UPDATED_INVENTORY_2024;
        if (s.contains("sheet1")) return TABLE_BOOK_CLASSIFICATION_SHEET_1;
        return TABLE_BOOK_CLASSIFICATION_SHEET_1;
    }

    private static int parseIntSafe(Object v) {
        if (v == null) return 0;
        if (v instanceof Number) return ((Number) v).intValue();
        try {
            return Integer.parseInt(v.toString().trim());
        } catch (Exception ignored) {
            return 0;
        }
    }

    private void applySearchQueryFromField() {
        String q = searchField == null ? null : searchField.getText();
        applySearchFilter(q);
    }

    private void applyEducationLevelFilter(String educationLevel) {
        currentEducationFilter = (educationLevel == null || educationLevel.isBlank()) ? null : educationLevel.trim();
        applyEducationColumnRules();
        applyCombinedFilters();
        refreshInventoryFromCache();
        applyInventoryFilters();
    }

    private void applyEducationColumnRules() {
        boolean isCollege = EDU_COLLEGE.equalsIgnoreCase(currentEducationFilter);
        boolean isSeniorHigh = EDU_SENIOR_HIGH.equalsIgnoreCase(currentEducationFilter);

        int strandCol = findModelColumnIndex("Strand");
        int gradeCol = findModelColumnIndex("Grade");
        int quarterCol = findModelColumnIndex("Quarter");

        int[] restrictedCols = new int[]{strandCol, gradeCol, quarterCol};
        for (int mi : restrictedCols) {
            if (mi < 0) continue;

            JCheckBox cb = columnCheckboxesByModelIndex.get(mi);

            if (isCollege) {
                boolean currentSelected = cb != null ? cb.isSelected() : isColumnVisible(mi);
                savedColumnSelectionBeforeCollege.put(mi, currentSelected);
                if (cb != null) {
                    cb.setSelected(false);
                    cb.setEnabled(false);
                }
                setColumnVisible(mi, false);
                continue;
            }

            // Not college: columns should be usable again.
            if (cb != null) cb.setEnabled(true);

            if (isSeniorHigh) {
                if (cb != null) cb.setSelected(true);
                setColumnVisible(mi, true);
            } else {
                // If we are returning from College (or any state where we saved), restore what the user had.
                Boolean restoreSelected = savedColumnSelectionBeforeCollege.get(mi);
                if (restoreSelected != null) {
                    if (cb != null) cb.setSelected(restoreSelected);
                    setColumnVisible(mi, restoreSelected);
                }
            }
        }

        if (!isCollege) {
            // Clear any saved state once we're out of college mode.
            savedColumnSelectionBeforeCollege.clear();
        }
    }

    private void applySearchFilter(String query) {
        String trimmed = query == null ? null : query.trim();
        currentSearchQuery = (trimmed == null || trimmed.isEmpty()) ? null : trimmed;
        applyCombinedFilters();
        applyInventoryFilters();
    }

    private void applyCombinedFilters() {
        int levelCol = findModelColumnIndex("Level");
        if (levelCol < 0) {
            sorter.setRowFilter(null);
            updateCountsLabel();
            return;
        }

        String expectedEdu = currentEducationFilter;
        String q = currentSearchQuery;
        final String qLower = q == null ? null : q.toLowerCase();

        if ((expectedEdu == null || expectedEdu.isBlank()) && (qLower == null || qLower.isBlank())) {
            sorter.setRowFilter(null);
            updateCountsLabel();
            return;
        }

        // Search in a few key columns
        final int accessionNoCol = findModelColumnIndex("Accession No");
        final int titleCol = findModelColumnIndex("Title");
        final int authorCol = findModelColumnIndex("Author");
        final int subjectCol = findModelColumnIndex("Subject");
        final int callNoCol = findModelColumnIndex("Call No");
        final int sourceOfFundCol = findModelColumnIndex("Source of Fund");
        final int isbnCol = findModelColumnIndex("ISBN");
        final int locationCol = findModelColumnIndex("Location");

        sorter.setRowFilter(new RowFilter<>() {
            @Override
            public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> entry) {
                if (expectedEdu != null && !expectedEdu.isBlank()) {
                    String actual = entry.getStringValue(levelCol);
                    if (actual == null || !expectedEdu.equalsIgnoreCase(actual.trim())) return false;
                }

                if (qLower == null || qLower.isBlank()) return true;

                return contains(entry, accessionNoCol, qLower)
                    || contains(entry, titleCol, qLower)
                    || contains(entry, authorCol, qLower)
                    || contains(entry, subjectCol, qLower)
                    || contains(entry, callNoCol, qLower)
                    || contains(entry, sourceOfFundCol, qLower)
                    || contains(entry, isbnCol, qLower)
                    || contains(entry, locationCol, qLower);
            }

            private boolean contains(Entry<? extends DefaultTableModel, ? extends Integer> entry, int col, String qLower) {
                if (col < 0) return false;
                String v = entry.getStringValue(col);
                return v != null && v.toLowerCase().contains(qLower);
            }
        });

        updateCountsLabel();
    }

    private void applyInventoryFilters() {
        if (inventorySorter == null) return;

        String q = currentSearchQuery;
        final String qLower = q == null ? null : q.toLowerCase();

        if (qLower == null || qLower.isBlank()) {
            inventorySorter.setRowFilter(null);
            updateCountsLabel();
            return;
        }

        // Inventory columns: 0 Count, 1 Title, 2 Author, 3 Publisher, 4 Year, 5 ISBN, 6 Copyright, 7 Level, 8 Remarks
        inventorySorter.setRowFilter(new RowFilter<>() {
            @Override
            public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> entry) {
                return contains(entry, 1, qLower)
                    || contains(entry, 2, qLower)
                    || contains(entry, 3, qLower)
                    || contains(entry, 4, qLower)
                    || contains(entry, 5, qLower)
                    || contains(entry, 6, qLower)
                    || contains(entry, 7, qLower)
                    || contains(entry, 8, qLower);
            }

            private boolean contains(Entry<? extends DefaultTableModel, ? extends Integer> entry, int col, String qLower) {
                String v = entry.getStringValue(col);
                return v != null && v.toLowerCase().contains(qLower);
            }
        });

        updateCountsLabel();
    }

    private void refreshInventoryFromCache() {
        if (inventoryModel == null) return;
        inventoryModel.setRowCount(0);
        if (cachedAccessions == null || cachedAccessions.isEmpty()) {
            updateCountsLabel();
            return;
        }

        class InvRow {
            int count;
            String title;
            String author;
            String publisher;
            String year;
            String isbn;
            String copyright;
            String level;
            String remarks;
        }

        Map<String, InvRow> byTitle = new LinkedHashMap<>();
        for (Accession a : cachedAccessions) {
            if (a == null) continue;

            if (currentEducationFilter != null && !currentEducationFilter.isBlank()) {
                String actual = a.educationLevel;
                if (actual == null || !currentEducationFilter.equalsIgnoreCase(actual.trim())) continue;
            }

            String rawTitle = a.title == null ? "" : a.title.trim();
            String key = rawTitle.toLowerCase();
            if (key.isBlank()) key = "<no title>";

            InvRow r = byTitle.get(key);
            if (r == null) {
                r = new InvRow();
                r.title = rawTitle.isBlank() ? "<No Title>" : rawTitle;
                r.author = ReportsHelpers.safeText(a.author);
                r.publisher = ReportsHelpers.safeText(a.publisher);
                r.year = a.pubYear == null ? "" : a.pubYear.toString();
                r.isbn = ReportsHelpers.safeText(a.isbn);
                r.copyright = ReportsHelpers.safeText(a.copyright);
                r.level = ReportsHelpers.safeText(a.educationLevel);
                r.remarks = ReportsHelpers.safeText(a.remarks);
                byTitle.put(key, r);
            } else {
                if (r.author.isBlank()) r.author = ReportsHelpers.safeText(a.author);
                if (r.publisher.isBlank()) r.publisher = ReportsHelpers.safeText(a.publisher);
                if (r.year.isBlank()) r.year = a.pubYear == null ? "" : a.pubYear.toString();
                if (r.isbn.isBlank()) r.isbn = ReportsHelpers.safeText(a.isbn);
                if (r.copyright.isBlank()) r.copyright = ReportsHelpers.safeText(a.copyright);
                if (r.level.isBlank()) r.level = ReportsHelpers.safeText(a.educationLevel);
                if (r.remarks.isBlank()) r.remarks = ReportsHelpers.safeText(a.remarks);
            }

            int copies = a.copies == null ? 1 : a.copies;
            r.count += Math.max(copies, 0);
        }

        for (InvRow r : byTitle.values()) {
            inventoryModel.addRow(new Object[]{
                r.count,
                r.title,
                r.author,
                r.publisher,
                r.year,
                r.isbn,
                r.copyright,
                r.level,
                r.remarks
            });

            // Expose method to programmatically select a table by name
        }

        inventorySorter.setSortKeys(List.of(new RowSorter.SortKey(0, SortOrder.DESCENDING)));
        inventorySorter.sort();

        updateCountsLabel();
    }

    private int findModelColumnIndex(String columnName) {
        if (columnName == null) return -1;
        for (int i = 0; i < model.getColumnCount(); i++) {
            String n = model.getColumnName(i);
            if (n != null && n.equalsIgnoreCase(columnName)) return i;
        }
        return -1;
    }

    private static int compareAccessionNo(Object a, Object b) {
        String sa = a == null ? "" : a.toString().trim();
        String sb = b == null ? "" : b.toString().trim();

        Long na = extractFirstNumber(sa);
        Long nb = extractFirstNumber(sb);
        if (na != null && nb != null) {
            int c = Long.compare(na, nb);
            if (c != 0) return c;
        }
        return sa.compareToIgnoreCase(sb);
    }

    private static Long extractFirstNumber(String s) {
        Matcher m = FIRST_NUMBER.matcher(s);
        if (!m.find()) return null;
        try {
            return Long.parseLong(m.group(1));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private void applyDefaultSort() {
        // Default: Accession No (model index 1) descending
        sorter.setSortKeys(List.of(new RowSorter.SortKey(1, SortOrder.DESCENDING)));
        sorter.sort();
    }

    private JScrollPane buildColumnsChooser(String[] cols) {
        // modelIndex 0 = internal ID column; keep it hidden always.
        JPanel grid = new JPanel(new GridLayout(0, 4, 10, 4));

        columnsSelectAllCb = new JCheckBox("Select All", true);
        columnsSelectAllCb.addActionListener(e -> {
            boolean selected = columnsSelectAllCb.isSelected();
            setAllColumnsSelected(selected);
        });
        // occupy first cell
        grid.add(columnsSelectAllCb);

        // fill remaining cells of the first row so the grid stays aligned
        grid.add(new JLabel());
        grid.add(new JLabel());
        grid.add(new JLabel());

        for (int modelIndex = 1; modelIndex < cols.length; modelIndex++) {
            String label = cols[modelIndex];
            JCheckBox cb = new JCheckBox(label, true);
            final int mi = modelIndex;
            cb.addActionListener(e -> {
                if (suppressColumnCheckboxEvents) return;
                setColumnVisible(mi, cb.isSelected());
                updateSelectAllCheckboxState();
            });
            columnCheckboxesByModelIndex.put(mi, cb);
            grid.add(cb);
        }

        JScrollPane sp = new JScrollPane(grid);
        sp.setBorder(BorderFactory.createTitledBorder("Columns"));
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        sp.setPreferredSize(new Dimension(0, 110));
        return sp;
    }

    // If non-null, this accession will be highlighted after the next refresh completes.
    private String pendingHighlightAccessionNo = null;

    /**
     * Selects a table and highlights a saved accession (accessionNo) once the data is loaded.
     */
    public void selectTableAndHighlight(String tableName, String accessionNo) {
        if (accessionNo != null) this.pendingHighlightAccessionNo = accessionNo.trim();
        selectTableByName(tableName);
    }

    private void setAllColumnsSelected(boolean selected) {
        suppressColumnCheckboxEvents = true;
        try {
            for (Map.Entry<Integer, JCheckBox> e : columnCheckboxesByModelIndex.entrySet()) {
                int mi = e.getKey();
                JCheckBox cb = e.getValue();
                if (mi == 0) continue;
                if (cb == null) continue;
                if (!cb.isEnabled()) continue; // respect College rules

                cb.setSelected(selected);
                setColumnVisible(mi, selected);
            }
        } finally {
            suppressColumnCheckboxEvents = false;
            updateSelectAllCheckboxState();
        }
    }

    private void updateSelectAllCheckboxState() {
        if (columnsSelectAllCb == null) return;

        boolean allSelected = true;
        for (Map.Entry<Integer, JCheckBox> e : columnCheckboxesByModelIndex.entrySet()) {
            int mi = e.getKey();
            JCheckBox cb = e.getValue();
            if (mi == 0) continue;
            if (cb == null) continue;
            if (!cb.isEnabled()) continue; // ignore forced-hidden columns
            if (!cb.isSelected()) {
                allSelected = false;
                break;
            }
        }

        suppressColumnCheckboxEvents = true;
        try {
            columnsSelectAllCb.setSelected(allSelected);
        } finally {
            suppressColumnCheckboxEvents = false;
        }
    }

    private void setColumnVisible(int modelIndex, boolean visible) {
        if (modelIndex == 0) return; // never show internal ID

        TableColumnModel cm = table.getColumnModel();
        boolean isVisible = isColumnVisible(modelIndex);
        if (visible == isVisible) return;

        if (!visible) {
            for (int i = 0; i < cm.getColumnCount(); i++) {
                TableColumn c = cm.getColumn(i);
                if (c.getModelIndex() == modelIndex) {
                    cm.removeColumn(c);
                    return;
                }
            }
            return;
        }

        TableColumn col = allColumnsByModelIndex.get(modelIndex);
        if (col == null) return;
        cm.addColumn(col);

        // Restore the user's preferred order (if any) after adding a column.
        applyPreferredColumnOrderToView();
    }

    private void capturePreferredColumnOrderFromCurrentView() {
        preferredViewOrderByModelIndex.clear();
        TableColumnModel cm = table.getColumnModel();
        for (int viewIndex = 0; viewIndex < cm.getColumnCount(); viewIndex++) {
            int modelIndex = cm.getColumn(viewIndex).getModelIndex();
            if (modelIndex == 0) continue; // hidden internal ID
            preferredViewOrderByModelIndex.add(modelIndex);
        }
    }

    private void applyPreferredColumnOrderToView() {
        TableColumnModel cm = table.getColumnModel();
        if (cm.getColumnCount() <= 1) return;
        if (preferredViewOrderByModelIndex.isEmpty()) return;

        suppressColumnOrderTracking = true;
        try {
            // Desired order = preferred order filtered to visible columns, plus any visible columns
            // not yet present (append at end).
            List<Integer> desired = new ArrayList<>();
            HashSet<Integer> visible = new HashSet<>();
            for (int viewIndex = 0; viewIndex < cm.getColumnCount(); viewIndex++) {
                int mi = cm.getColumn(viewIndex).getModelIndex();
                if (mi == 0) continue;
                visible.add(mi);
            }

            for (Integer mi : preferredViewOrderByModelIndex) {
                if (mi == null || mi == 0) continue;
                if (visible.contains(mi)) desired.add(mi);
            }

            for (int viewIndex = 0; viewIndex < cm.getColumnCount(); viewIndex++) {
                int mi = cm.getColumn(viewIndex).getModelIndex();
                if (mi == 0) continue;
                if (!desired.contains(mi)) desired.add(mi);
            }

            for (int targetIndex = 0; targetIndex < desired.size(); targetIndex++) {
                int mi = desired.get(targetIndex);
                int currentIndex = findViewIndexByModelIndex(mi);
                if (currentIndex >= 0 && currentIndex != targetIndex) {
                    cm.moveColumn(currentIndex, targetIndex);
                }
            }
        } finally {
            suppressColumnOrderTracking = false;
        }
    }

    private int findViewIndexByModelIndex(int modelIndex) {
        TableColumnModel cm = table.getColumnModel();
        for (int viewIndex = 0; viewIndex < cm.getColumnCount(); viewIndex++) {
            if (cm.getColumn(viewIndex).getModelIndex() == modelIndex) return viewIndex;
        }
        return -1;
    }

    private boolean isColumnVisible(int modelIndex) {
        TableColumnModel cm = table.getColumnModel();
        for (int i = 0; i < cm.getColumnCount(); i++) {
            if (cm.getColumn(i).getModelIndex() == modelIndex) return true;
        }
        return false;
    }

    private void hideIdColumnIfVisible() {
        TableColumnModel cm = table.getColumnModel();
        for (int i = 0; i < cm.getColumnCount(); i++) {
            TableColumn col = cm.getColumn(i);
            // modelIndex==0 corresponds to the hidden ID field
            if (col.getModelIndex() == 0) {
                cm.removeColumn(col);
                return;
            }
        }
    }

    private void refresh() {
        if (activeLoadWorker != null && !activeLoadWorker.isDone()) {
            activeLoadWorker.cancel(true);
        }

        model.setRowCount(0);
        cachedAccessions = List.of();

        isLoading = true;
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        updateReportDetailsVisibility();

        final String tableToLoad = currentTableName;
        activeLoadWorker = new SwingWorker<>() {
            @Override
            protected List<Accession> doInBackground() throws Exception {
                return dao.findAllFromTable(tableToLoad);
            }

            @Override
            protected void done() {
                try {
                    if (isCancelled()) return;

                    cachedAccessions = get();
                    // If requested, move the pending highlighted accession to the top of the list
                    try {
                        if (pendingHighlightAccessionNo != null && !pendingHighlightAccessionNo.isBlank() && cachedAccessions != null && !cachedAccessions.isEmpty()) {
                            java.util.List<Accession> reordered = new java.util.ArrayList<>();
                            java.util.Set<Integer> movedIds = new java.util.HashSet<>();
                            for (Accession a : cachedAccessions) {
                                if (a != null && a.accessionNo != null && pendingHighlightAccessionNo.equals(a.accessionNo)) {
                                    reordered.add(a);
                                    if (a.accessionId != null) movedIds.add(a.accessionId);
                                }
                            }
                            for (Accession a : cachedAccessions) {
                                if (a == null) continue;
                                if (a.accessionId != null && movedIds.contains(a.accessionId)) continue;
                                reordered.add(a);
                            }
                            cachedAccessions = reordered;
                        }
                    } catch (Exception ignore) {}
                    DateTimeFormatter df = DateTimeFormatter.ISO_LOCAL_DATE;
                    model.setRowCount(0);
                    for (Accession a : cachedAccessions) {
                        String date = a.dateReceived == null ? "" : a.dateReceived.format(df);
                        String price = a.price == null ? "" : a.price.toString();
                        String pages = a.pages == null ? "" : a.pages.toString();
                        String penalty = a.penalty == null ? "" : a.penalty.toString();
                        String pubYear = a.pubYear == null ? "" : a.pubYear.toString();
                        model.addRow(new Object[]{
                            a.accessionId,
                            a.accessionNo,
                            a.title,
                            a.author,
                            a.subject,
                            a.callNo,
                            a.edition,
                            a.vols,
                            pages,
                            a.sourceOfFund,
                            price,
                            a.publisher,
                            pubYear,
                            a.isbn,
                            a.location,
                            a.copies,
                            penalty,
                            a.strand,
                            a.grade,
                            a.quarter,
                            a.copyright,
                            a.remarks,
                            date,
                            a.educationLevel
                        });
                    }

                    hideIdColumnIfVisible();
                    // If we have a pending highlight (newly saved accession moved to top),
                    // skip the default sort which would reorder rows; otherwise apply default sort.
                    if (pendingHighlightAccessionNo == null || pendingHighlightAccessionNo.isBlank()) {
                        applyDefaultSort();
                    } else {
                        // disable any active sorting so the model's order (with the new accession moved to top)
                        // is preserved in the view.
                        try {
                            if (sorter != null) sorter.setSortKeys(null);
                        } catch (Exception ignore) {}
                    }

                    refreshInventoryFromCache();
                    applyInventoryFilters();
                    // If there is a pending accession to highlight, attempt to select it now.
                    try {
                        if (pendingHighlightAccessionNo != null && !pendingHighlightAccessionNo.isBlank()) {
                            int accCol = findModelColumnIndex("Accession No");
                            if (accCol >= 0) {
                                for (int modelRow = 0; modelRow < model.getRowCount(); modelRow++) {
                                    Object val = model.getValueAt(modelRow, accCol);
                                    if (val != null && pendingHighlightAccessionNo.equals(val.toString())) {
                                        int viewRow = table.convertRowIndexToView(modelRow);
                                        table.getSelectionModel().setSelectionInterval(viewRow, viewRow);
                                        table.scrollRectToVisible(table.getCellRect(viewRow, 0, true));
                                        break;
                                    }
                                }
                            }
                        }
                    } catch (Exception ignore) {}
                    pendingHighlightAccessionNo = null;
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(ReportsPanel.this, "Failed to load records: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                    ex.printStackTrace();
                } finally {
                    isLoading = false;
                    setCursor(Cursor.getDefaultCursor());
                    updateReportDetailsVisibility();
                }
            }
        };

        activeLoadWorker.execute();
    }

    private void exportCsv() {
        if (table.getRowCount() == 0) {
            JOptionPane.showMessageDialog(this, "No rows to export.", "Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        // Export only columns that are currently visible (i.e., checked/shown), in the current view order.
        TableColumnModel cm = table.getColumnModel();
        List<Integer> exportModelIndexes = new ArrayList<>();
        List<String> exportHeaders = new ArrayList<>();
        for (int viewCol = 0; viewCol < cm.getColumnCount(); viewCol++) {
            TableColumn col = cm.getColumn(viewCol);
            int mi = col.getModelIndex();
            if (mi == 0) continue; // never export internal ID
            exportModelIndexes.add(mi);
            Object hv = col.getHeaderValue();
            exportHeaders.add(hv == null ? model.getColumnName(mi) : hv.toString());
        }

        if (exportModelIndexes.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No visible columns to export.", "Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Export CSV");
        fc.setFileFilter(new FileNameExtensionFilter("CSV Files (*.csv)", "csv"));
        int r = fc.showSaveDialog(this);
        if (r != JFileChooser.APPROVE_OPTION) return;

        File outFile = fc.getSelectedFile();
        if (outFile != null && !outFile.getName().toLowerCase().endsWith(".csv")) {
            outFile = new File(outFile.getParentFile(), outFile.getName() + ".csv");
        }

        try (FileWriter fw = new FileWriter(outFile)) {
            // header
            boolean first = true;
            for (String h : exportHeaders) {
                if (!first) fw.append(',');
                    fw.append(ReportsHelpers.escapeCsv(h));
                first = false;
            }
            fw.append('\n');
            for (int viewRow = 0; viewRow < table.getRowCount(); viewRow++) {
                int row = table.convertRowIndexToModel(viewRow);
                first = true;
                for (int mi : exportModelIndexes) {
                    if (!first) fw.append(',');
                    Object v = model.getValueAt(row, mi);
                    fw.append(ReportsHelpers.escapeCsv(v == null ? "" : v.toString()));
                    first = false;
                }
                fw.append('\n');
            }
            JOptionPane.showMessageDialog(this, "Exported successfully.", "Export", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Export failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            ex.printStackTrace();
        }
    }

    

    private void openSelectedDetails() {
        int r = table.getSelectedRow();
        if (r == -1) {
            JOptionPane.showMessageDialog(this, "Select a row first.", "Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int modelRow = table.convertRowIndexToModel(r);
        Object idObj = model.getValueAt(modelRow, 0);
        if (idObj == null) return;
        int id = (int) idObj;
        // find the accession in the dao list (we have them in order)
        try {
            List<Accession> list = cachedAccessions;
            if (list == null) list = dao.findAll();
            for (Accession a : list) {
                if (a.accessionId != null && a.accessionId == id) {
                    ReportsHelpers.showDetailsDialog(a, dao, currentTableName, ReportsPanel.this);
                    return;
                }
            }
            JOptionPane.showMessageDialog(this, "Record not found.", "Info", JOptionPane.INFORMATION_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Failed to load record: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            ex.printStackTrace();
        }
    }

    

}
