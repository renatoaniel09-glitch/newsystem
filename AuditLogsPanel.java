package com.library;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.List;

public class AuditLogsPanel extends JPanel {
    private final DefaultTableModel tableModel;
    private final JTable table;
    private final JTextArea detailsArea;
    private final JTextField keywordField;
    private final JComboBox<String> typeFilter;
    // cache recent audit details (key: objectType|objectId -> details/title)
    private java.util.Map<String, String> recentAuditDetails = new java.util.HashMap<>();

    public AuditLogsPanel() {
        setLayout(new BorderLayout(8,8));

        // Top filter bar
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        top.add(new JLabel("Keyword:"));
        keywordField = new JTextField(18);
        top.add(keywordField);
        top.add(new JLabel("Type:"));
        typeFilter = new JComboBox<>(new String[]{"All","Activity","Delete"});
        top.add(typeFilter);
        JButton filterBtn = new JButton("Filter / Search");
        top.add(filterBtn);
        add(top, BorderLayout.NORTH);

        // Center split: table left, details right
        // Keep Object/Object ID in model for lookups but hide them from view; visible columns: Timestamp, Event Type, Admin, Action, Details
        String[] cols = new String[]{"Timestamp","Event Type","User","Action","Object","Object ID","Details"};
        tableModel = new DefaultTableModel(cols, 0) { public boolean isCellEditable(int r,int c){return false;} };
        table = new JTable(tableModel);
        table.setAutoCreateRowSorter(true);
        detailsArea = new JTextArea() {
            @Override
            public void setText(String t) {
                super.setText(t);
                try { setCaretPosition(0); } catch (Exception ignore) {}
            }
        };
        detailsArea.setEditable(false);
        detailsArea.setLineWrap(true);
        detailsArea.setWrapStyleWord(true);
        try {
            Font g = FontUtils.getFont("fonts/Inter-Regular.ttf", 13f);
            if (g != null) {
                detailsArea.setFont(g);
            } else {
                detailsArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
            }
            detailsArea.setBorder(BorderFactory.createEmptyBorder(8,8,8,8));
        } catch (Exception ignore) {}

        // Hide Object and Object ID columns visually (keep in model at indexes 4 and 5)
        try {
            for (int i = 0; i < table.getColumnModel().getColumnCount(); i++) {
                String h = table.getColumnModel().getColumn(i).getHeaderValue().toString();
                if ("Object".equalsIgnoreCase(h) || "Object ID".equalsIgnoreCase(h)) {
                    table.getColumnModel().removeColumn(table.getColumnModel().getColumn(i));
                    i--; // adjust index since columns shifted
                }
            }
        } catch (Exception ignore) {}

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, new JScrollPane(table), new JScrollPane(detailsArea));
        split.setResizeWeight(0.75);
        add(split, BorderLayout.CENTER);

        // Bottom buttons
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton saveBtn = new JButton("Save Logs");
        JButton closeBtn = new JButton("Close");
        bottom.add(saveBtn);
        bottom.add(closeBtn);
        add(bottom, BorderLayout.SOUTH);

        // Listeners
        filterBtn.addActionListener(e -> reload());
        saveBtn.addActionListener(e -> exportCsv());
        closeBtn.addActionListener(e -> {
            // attempt to close by finding top-level parent ReportsPanel and switching view back
            Container p = getParent();
            while (p != null && !(p instanceof ReportsPanel)) p = p.getParent();
            if (p instanceof ReportsPanel) {
                ((ReportsPanel)p).showTableCard();
            } else {
                Window w = SwingUtilities.getWindowAncestor(this);
                if (w != null) w.dispose();
            }
        });

        // Style header and set preferred column widths for clearer view
        try {
            table.getTableHeader().setFont(table.getTableHeader().getFont().deriveFont(Font.BOLD));
            table.setRowHeight(Math.max(20, table.getRowHeight()));
            int[] pref = new int[]{160,140,120,120,120,100,300};
            for (int i = 0; i < pref.length && i < table.getColumnModel().getColumnCount(); i++) {
                table.getColumnModel().getColumn(i).setPreferredWidth(pref[i]);
            }
        } catch (Exception ignore) {}

        table.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                int r = table.getSelectedRow();
                if (r >= 0) {
                    int m = table.convertRowIndexToModel(r);
                    // model columns: 0=time,1=eventType,2=actor,3=action,4=object,5=objectId,6=details
                    Object objType = tableModel.getValueAt(m, 4);
                    Object objId = tableModel.getValueAt(m, 5);
                    Object rawDetails = tableModel.getValueAt(m, 6);
                    String detailsText = rawDetails == null ? "" : String.valueOf(rawDetails);
                    String actor = tableModel.getValueAt(m, 2) == null ? "" : tableModel.getValueAt(m, 2).toString();
                    String eventType = tableModel.getValueAt(m, 1) == null ? "" : tableModel.getValueAt(m, 1).toString();

                    StringBuilder sb = new StringBuilder();
                    try {
                        String ot = objType == null ? "" : objType.toString();
                        String oid = objId == null ? "" : objId.toString();

                        // If this is an accession/book reference, show detailed book info
                        if (ot.toLowerCase().contains("accession") || ot.toLowerCase().contains("book") || ot.toLowerCase().contains("accession_records")) {
                            AccessionDao ad = new AccessionDao();
                            Accession a = null;
                            // Try table name as provided, then fallback to default
                            try { a = ad.findByIdOrAccessionNo(ot, oid); } catch (Exception ignore) {}
                            if (a == null) {
                                try { a = ad.findByIdOrAccessionNo(null, oid); } catch (Exception ignore) {}
                            }
                            if (a != null) {
                                // For both delete and non-delete accession events, show full accession metadata
                                boolean isDelete = eventType != null && eventType.toLowerCase().contains("delete");
                                if (isDelete && !detailsText.isBlank()) {
                                    sb.append("Reason: ").append(detailsText).append('\n').append('\n');
                                }
                                sb.append("Accession ID: ").append(a.accessionId == null ? "" : a.accessionId).append('\n');
                                sb.append("Accession No: ").append(a.accessionNo == null ? "" : a.accessionNo).append('\n');
                                sb.append("Date Received: ").append(a.dateReceived == null ? "" : a.dateReceived.toString()).append('\n');
                                sb.append("Location: ").append(a.location == null ? "" : a.location).append('\n');
                                sb.append("Copies: ").append(a.copies == null ? "" : a.copies).append('\n');
                                sb.append("Subject: ").append(a.subject == null ? "" : a.subject).append('\n');
                                sb.append("Call No: ").append(a.callNo == null ? "" : a.callNo).append('\n');
                                sb.append("Author: ").append(a.author == null ? "" : a.author).append('\n');
                                sb.append("Title: ").append(a.title == null ? "" : a.title).append('\n');
                                sb.append("Class No: ").append(a.classNo == null ? "" : a.classNo).append('\n');
                                sb.append("ISBN: ").append(a.isbn == null ? "" : a.isbn).append('\n');
                                sb.append("Copyright: ").append(a.copyright == null ? "" : a.copyright).append('\n');
                                sb.append("Edition: ").append(a.edition == null ? "" : a.edition).append('\n');
                                sb.append("Vols: ").append(a.vols == null ? "" : a.vols).append('\n');
                                sb.append("Pages: ").append(a.pages == null ? "" : a.pages).append('\n');
                                sb.append("Source Of Fund: ").append(a.sourceOfFund == null ? "" : a.sourceOfFund).append('\n');
                                sb.append("Price: ").append(a.price == null ? "" : a.price.toString()).append('\n');
                                sb.append("Publisher: ").append(a.publisher == null ? "" : a.publisher).append('\n');
                                sb.append("Pub Year: ").append(a.pubYear == null ? "" : a.pubYear).append('\n');
                                sb.append("Remarks: ").append(a.remarks == null ? "" : a.remarks).append('\n');
                                sb.append("Course: ").append(a.course == null ? "" : a.course).append('\n');
                                sb.append("Strand: ").append(a.strand == null ? "" : a.strand).append('\n');
                                sb.append("Grade: ").append(a.grade == null ? "" : a.grade).append('\n');
                                sb.append("Quarter: ").append(a.quarter == null ? "" : a.quarter).append('\n');
                                sb.append("Penalty: ").append(a.penalty == null ? "" : a.penalty.toString()).append('\n');
                                sb.append("Education Level: ").append(a.educationLevel == null ? "" : a.educationLevel).append('\n');
                                sb.append('\n').append("Event: ").append(eventType).append('\n');
                                sb.append("Admin: ").append(actor).append('\n');
                                detailsArea.setText(sb.toString());
                                return;
                            }
                                // If the DB lookup failed (record already deleted), try recent audit cache for title
                                try {
                                    boolean isDelete = eventType != null && eventType.toLowerCase().contains("delete");
                                    if (isDelete) {
                                        String key = ot + "|" + oid;
                                        String titleFromAudit = recentAuditDetails.get(key);
                                        if (titleFromAudit != null && !titleFromAudit.isBlank()) {
                                            if (!detailsText.isBlank()) sb.append("Reason: ").append(detailsText).append('\n').append('\n');
                                            sb.append("Title: ").append(titleFromAudit).append('\n');
                                            sb.append("Accession #: ").append(oid == null ? "" : oid).append('\n');
                                            sb.append('\n').append("Event: ").append(eventType).append('\n');
                                            sb.append("Admin: ").append(actor).append('\n');
                                            detailsArea.setText(sb.toString());
                                            return;
                                        }
                                    }
                                } catch (Exception ignore) {}
                        }

                        // If this is a borrow/transaction reference, show borrower and items
                        if (ot.toLowerCase().contains("borrow") || ot.toLowerCase().contains("transaction")) {
                            try {
                                long bid = Long.parseLong(oid);
                                BorrowDao bd = new BorrowDao();
                                BorrowDao.BorrowTransactionDetails tx = bd.getBorrowDetails(bid);
                                if (tx != null) {
                                    sb.append("Borrow ID: ").append(tx.borrowId).append('\n');
                                    sb.append("Borrower: ").append(tx.borrowerName == null ? "" : tx.borrowerName).append('\n');
                                    sb.append("Type: ").append(tx.borrowerType == null ? "" : tx.borrowerType).append('\n');
                                    sb.append("Borrow Date: ").append(tx.borrowDate == null ? "" : tx.borrowDate.toString()).append('\n');
                                    sb.append("Due Date: ").append(tx.dueDate == null ? "" : tx.dueDate.toString()).append('\n');
                                    sb.append('\n').append("Items:").append('\n');
                                    if (tx.items != null) {
                                        for (BorrowDao.BorrowItemRecord it : tx.items) {
                                            sb.append(" - ").append(it.title == null ? (it.accessionNo == null ? "" : it.accessionNo) : it.title).append(" (" ).append(it.accessionNo == null ? "" : it.accessionNo).append(")").append('\n');
                                        }
                                    }
                                    if (!detailsText.isBlank()) sb.append('\n').append(detailsText).append('\n');
                                    sb.append('\n').append("Event: ").append(eventType).append('\n');
                                    sb.append("Admin: ").append(actor).append('\n');
                                    detailsArea.setText(sb.toString());
                                    return;
                                }
                            } catch (Exception ignore) {}
                        }

                        // For delete events, include labeled reason and who deleted
                        if (eventType != null && (eventType.toLowerCase().contains("delete") || eventType.toLowerCase().contains("deleted"))) {
                            // Show Reason first (if available), then accession metadata
                            if (!detailsText.isBlank()) {
                                sb.append("Reason: ").append(detailsText).append('\n');
                            }
                            // Always show accession number / object id if present
                            if (objId != null && !objId.toString().isBlank()) {
                                sb.append("Accession #: ").append(objId.toString()).append('\n');
                            } else {
                                sb.append("Object: ").append(objType == null ? "" : objType.toString()).append('\n');
                            }
                            // Attempt to enrich with accession metadata if possible
                            try {
                                String ot2 = objType == null ? null : objType.toString();
                                String oid2 = objId == null ? null : objId.toString();
                                if (oid2 != null && !oid2.isBlank()) {
                                    AccessionDao ad2 = new AccessionDao();
                                    Accession a2 = null;
                                    try { a2 = ad2.findByIdOrAccessionNo(ot2, oid2); } catch (Exception ignore) {}
                                    if (a2 == null) {
                                        try { a2 = ad2.findByIdOrAccessionNo(null, oid2); } catch (Exception ignore) {}
                                    }
                                    if (a2 != null) {
                                        sb.append("Title: ").append(a2.title == null ? "" : a2.title).append('\n');
                                        sb.append("Author: ").append(a2.author == null ? "" : a2.author).append('\n');
                                        if (a2.isbn != null && !a2.isbn.isBlank()) sb.append("ISBN: ").append(a2.isbn).append('\n');
                                        if (a2.pubYear != null) sb.append("Year: ").append(a2.pubYear).append('\n');
                                        if (a2.callNo != null && !a2.callNo.isBlank()) sb.append("Call No: ").append(a2.callNo).append('\n');
                                        if (a2.subject != null && !a2.subject.isBlank()) sb.append("Subject: ").append(a2.subject).append('\n');
                                    }
                                        else {
                                            // DB record not found (deleted) - try recent audit cache for title
                                            try {
                                                String key2 = (ot2 == null ? "" : ot2) + "|" + (oid2 == null ? "" : oid2);
                                                String titleFromAudit2 = recentAuditDetails.get(key2);
                                                if (titleFromAudit2 != null && !titleFromAudit2.isBlank()) {
                                                    sb.append("Title: ").append(titleFromAudit2).append('\n');
                                                }
                                            } catch (Exception ignore) {}
                                        }
                                }
                            } catch (Exception ignore) {}
                            // Include deleted timestamp from the table's Timestamp column (model col 0)
                            try {
                                Object ts = tableModel.getValueAt(m, 0);
                                if (ts != null) sb.append('\n').append("Deleted at: ").append(ts.toString()).append('\n');
                            } catch (Exception ignore) {}
                            sb.append('\n').append("Deleted by: ").append(actor).append('\n');
                            detailsArea.setText(sb.toString());
                            return;
                        }

                    } catch (Exception ignore) {}

                    // Fallback: show raw details plus actor/event
                    sb.append("Details: ").append(detailsText).append('\n');
                    sb.append('\n').append("Event: ").append(eventType).append('\n');
                    sb.append("Admin: ").append(actor).append('\n');
                    detailsArea.setText(sb.toString());
                }
            }
        });

        // Initial load
        reload();
        // Auto-reload when audits are added elsewhere in the app
        AppEvents.addAuditChangedListener(this::reload);
    }

    public void reload() {
        SwingUtilities.invokeLater(() -> {
            tableModel.setRowCount(0);
            String kw = keywordField.getText() == null ? "" : keywordField.getText().trim().toLowerCase();
            String type = typeFilter.getSelectedItem() == null ? "All" : typeFilter.getSelectedItem().toString();

            // Build a small cache of recent audit details to aid showing metadata for deleted rows
            recentAuditDetails.clear();
            try {
                AuditDao adtmp = new AuditDao();
                java.util.List<AuditDao.AuditRecord> recent = adtmp.listLatest(2000);
                for (AuditDao.AuditRecord ar : recent) {
                    if (ar == null) continue;
                    if (ar.objectType == null || ar.objectId == null) continue;
                    String a = ar.action == null ? "" : ar.action.toLowerCase();
                    if (a.contains("delete") || a.contains("deleted") || a.contains("delete_accession")) {
                        String key = ar.objectType + "|" + ar.objectId;
                        if (!recentAuditDetails.containsKey(key)) {
                            recentAuditDetails.put(key, ar.details == null ? "" : ar.details);
                        }
                    }
                }
            } catch (Exception ignore) {}

            // Load delete logs
            try {
                List<DeleteAudit> dels = new DeleteAuditDao().fetchAll();
                for (DeleteAudit d : dels) {
                    String time = d.getDeletedAt() == null ? "" : d.getDeletedAt().toString();
                    String actor = normalizeActorName(d.getDeletedBy());
                    String obj = d.getTableName();
                    String id = d.getAccessionNo() == null ? String.valueOf(d.getAccessionId()) : d.getAccessionNo();
                    String details = d.getReason();
                    if ((type.equals("All") || type.equals("Delete")) && (kw.isEmpty() || matchesKeyword(d, kw))) {
                        String eventType = mapDeleteEventType(obj, details);
                        tableModel.addRow(new Object[]{time, eventType, actor, "delete", obj, id, details});
                    }
                }
            } catch (Exception ignore) {}

            // Load activity logs
            try {
                AuditDao ad = new AuditDao();
                List<AuditDao.AuditRecord> al = ad.listLatest(1000);
                for (AuditDao.AuditRecord a : al) {
                    String time = a.eventTime == null ? "" : a.eventTime.toString();
                    String actor = normalizeActorName(a.actor);
                    String action = a.action;
                    String obj = a.objectType;
                    String id = a.objectId;
                    String details = a.details;
                    if ((type.equals("All") || type.equals("Activity")) && (kw.isEmpty() || matchesKeyword(a, kw))) {
                        String eventType = mapActivityEventType(action, obj, details);
                        tableModel.addRow(new Object[]{time, eventType, actor, action, obj, id, details});
                    }
                }
            } catch (Exception ignore) {}

            // Ensure table is sorted by Timestamp (model col 0) descending by default
            try {
                javax.swing.RowSorter<? extends javax.swing.table.TableModel> rs = table.getRowSorter();
                if (rs instanceof javax.swing.table.TableRowSorter) {
                    javax.swing.table.TableRowSorter<?> trs = (javax.swing.table.TableRowSorter<?>) rs;
                    java.util.List<javax.swing.RowSorter.SortKey> keys = new java.util.ArrayList<>();
                    keys.add(new javax.swing.RowSorter.SortKey(0, javax.swing.SortOrder.DESCENDING));
                    trs.setSortKeys(keys);
                    trs.sort();
                }
            } catch (Exception ignore) {}
        });
    }

    private boolean matchesKeyword(DeleteAudit d, String kw) {
        if (kw.isEmpty()) return true;
        try {
            return (d.getAccessionNo() != null && d.getAccessionNo().toLowerCase().contains(kw)) ||
                    (d.getReason() != null && d.getReason().toLowerCase().contains(kw)) ||
                    (d.getDeletedBy() != null && d.getDeletedBy().toLowerCase().contains(kw));
        } catch (Exception ex) { return false; }
    }

    private boolean matchesKeyword(AuditDao.AuditRecord a, String kw) {
        if (kw.isEmpty()) return true;
        try {
            return (a.actor != null && a.actor.toLowerCase().contains(kw)) ||
                    (a.action != null && a.action.toLowerCase().contains(kw)) ||
                    (a.details != null && a.details.toLowerCase().contains(kw));
        } catch (Exception ex) { return false; }
    }

    private String mapActivityEventType(String action, String objectType, String details) {
        if (action == null) action = "";
        String a = action.toLowerCase();
        String obj = objectType == null ? "" : objectType.toLowerCase();

        if (a.contains("create") && obj.contains("accession")) return "Book added";
        if (a.contains("update") || a.contains("edit") || a.contains("modify")) {
            if (obj.contains("borrow") || a.contains("borrow")) return "Borrow details edited";
            if (obj.contains("accession") || obj.contains("book")) return "Book edited";
            return "Edited";
        }
        if (a.contains("delete") && obj.contains("accession")) return "Book deleted";
        if (a.contains("add_borrow_item") || a.contains("addborrow") || a.contains("add_borrow")) return "Added to borrower";
        if (a.contains("create_borrow") || a.contains("borrow") || a.contains("create_borrow_transaction") || a.contains("transaction")) return "Book borrowed";
        if (a.contains("login")) return "Login";
        if (a.contains("logout")) return "Logout";
        if (a.contains("payment")) return "Payment";
        if (a.contains("complete") || a.contains("completed")) return "Transaction completed";

        // Fallback: use the raw action as a readable label
        return prettifyActionLabel(action);
    }

    private String mapDeleteEventType(String tableName, String details) {
        if (tableName == null) tableName = "";
        String t = tableName.toLowerCase();
        if (t.contains("accession")) return "Book deleted";
        return "Delete";
    }

    private String prettifyActionLabel(String action) {
        if (action == null) return "";
        String s = action.replace('_', ' ');
        // Capitalize first letter
        if (s.length() > 0) return s.substring(0,1).toUpperCase() + s.substring(1);
        return s;
    }

    private String normalizeActorName(String actor) {
        if (actor == null) return "";
        String a = actor.trim();
        if (a.isEmpty()) return "";
        if (a.equalsIgnoreCase("system")) return "System";
        // Replace common separators with spaces and collapse multiple spaces
        String replaced = a.replaceAll("[._-]+", " ").replaceAll("\\s+", " ").trim();
        String[] parts = replaced.split(" ");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i];
            if (p.isEmpty()) continue;
            if (p.length() == 1) sb.append(p.toUpperCase());
            else sb.append(p.substring(0,1).toUpperCase()).append(p.substring(1));
            if (i < parts.length - 1) sb.append(' ');
        }
        return sb.toString();
    }

    private void exportCsv() {
        try {
            JFileChooser fc = new JFileChooser();
            if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
            java.io.File f = fc.getSelectedFile();
            try (FileWriter fw = new FileWriter(f)) {
                for (int c = 0; c < tableModel.getColumnCount(); c++) {
                    if (c > 0) fw.append(',');
                    fw.append(tableModel.getColumnName(c));
                }
                fw.append('\n');
                for (int r = 0; r < tableModel.getRowCount(); r++) {
                    for (int c = 0; c < tableModel.getColumnCount(); c++) {
                        if (c > 0) fw.append(',');
                        Object v = tableModel.getValueAt(r,c);
                        fw.append(v == null ? "" : v.toString().replaceAll("\n"," "));
                    }
                    fw.append('\n');
                }
            }
            JOptionPane.showMessageDialog(this, "Saved logs to " + f.getAbsolutePath());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Failed to save logs: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
