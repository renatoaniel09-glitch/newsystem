package com.library;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

public class AuditPanel extends JPanel {
    private final DefaultTableModel model = new DefaultTableModel(new String[]{"Time","Actor","Action","Object","Object ID","Details"}, 0) {
        public boolean isCellEditable(int row, int col) { return false; }
    };

    private final JTable table = new JTable(model);

    public AuditPanel() {
        setLayout(new BorderLayout());
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel top = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(e -> load());
        top.add(refresh);
        add(top, BorderLayout.NORTH);

        load();
    }

    public void load() {
        SwingUtilities.invokeLater(() -> {
            try {
                AuditDao dao = new AuditDao();
                List<AuditDao.AuditRecord> rows = dao.listLatest(500);
                model.setRowCount(0);
                for (AuditDao.AuditRecord r : rows) {
                    String time = r.eventTime == null ? "" : r.eventTime.toString();
                    model.addRow(new Object[]{time, r.actor, r.action, r.objectType, r.objectId, r.details});
                }
            } catch (Exception ex) {
                // show error and clear
                model.setRowCount(0);
                JOptionPane.showMessageDialog(this, "Failed to load audit logs: " + ex.getMessage(), "Audit Error", JOptionPane.ERROR_MESSAGE);
            }
        });
    }
}
