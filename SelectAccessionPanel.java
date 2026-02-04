package com.library;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.ByteArrayInputStream;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

public class SelectAccessionPanel extends JPanel {
    private final AccessionDao dao = new AccessionDao();

    private final JTextField searchField = new JTextField(26);
    private final JComboBox<String> tableCombo = new JComboBox<>();
    private final DefaultTableModel model;
    private final JTable table;
    private final TableRowSorter<DefaultTableModel> sorter;

    private final JLabel photoPreview1 = new JLabel("No photo", SwingConstants.CENTER);
    private final JLabel photoPreview2 = new JLabel("No photo", SwingConstants.CENTER);
    private SwingWorker<byte[][], Void> activePhotoLoad;

    private List<Accession> rows = new ArrayList<>();

    private JButton selectBtn;

    private BiConsumer<Accession, String> onSelected;
    private Runnable onCancel;

    public SelectAccessionPanel() {
        setLayout(new BorderLayout(8, 8));

        JPanel top = new JPanel(new BorderLayout(6, 6));
        JPanel searchRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));

        searchRow.add(new JLabel("Table:"));
        for (String t : dao.listAllowedTables()) {
            tableCombo.addItem(t);
        }
        tableCombo.setSelectedItem("accession_records");
        searchRow.add(tableCombo);

        searchRow.add(new JLabel("Search:"));
        searchRow.add(searchField);
        top.add(searchRow, BorderLayout.WEST);
        add(top, BorderLayout.NORTH);

        model = new DefaultTableModel(new String[]{"ID", "Accession No", "Title", "Author", "Level"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        table = new JTable(model);
        // Make table content more readable: allow horizontal scrolling and set column widths
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        // Increase font size and row height for readability
        try {
            Font g = FontUtils.getFont("fonts/Inter-Regular.ttf", 14f);
            if (g != null) {
                table.setFont(g);
                table.getTableHeader().setFont(g.deriveFont(Font.BOLD, 14f));
            } else {
                table.setFont(table.getFont().deriveFont(14f));
                table.getTableHeader().setFont(table.getTableHeader().getFont().deriveFont(Font.BOLD, 14f));
            }
            table.setRowHeight(Math.max(table.getRowHeight(), 26));
        } catch (Exception ignore) {}
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(0).setMinWidth(0);
        table.getColumnModel().getColumn(0).setMaxWidth(0);
        table.getColumnModel().getColumn(0).setPreferredWidth(0);

        // Preferred widths for visible columns
        try {
            table.getColumnModel().getColumn(1).setPreferredWidth(120); // Accession No
            table.getColumnModel().getColumn(2).setPreferredWidth(420); // Title
            table.getColumnModel().getColumn(3).setPreferredWidth(220); // Author
            table.getColumnModel().getColumn(4).setPreferredWidth(100); // Level
        } catch (Exception ignore) {}

        // Show full text on hover via tooltips and make Title column cells bold
        DefaultTableCellRenderer tooltipRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                if (value != null && c instanceof JComponent) {
                    ((JComponent)c).setToolTipText(value.toString());
                } else if (c instanceof JComponent) {
                    ((JComponent)c).setToolTipText(null);
                }
                return c;
            }
        };
        table.setDefaultRenderer(Object.class, tooltipRenderer);

        // Bold renderer specifically for the Title column (index 2)
        try {
            final java.awt.Font boldFont = table.getFont().deriveFont(Font.BOLD);
            table.getColumnModel().getColumn(2).setCellRenderer(new DefaultTableCellRenderer() {
                @Override
                public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                    Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                    c.setFont(boldFont);
                    if (value != null && c instanceof JComponent) ((JComponent)c).setToolTipText(value.toString());
                    return c;
                }
            });
        } catch (Exception ignore) {}

        sorter = new TableRowSorter<>(model);
        table.setRowSorter(sorter);

        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel photoPanel = new JPanel(new GridLayout(2, 1, 6, 6));
        photoPanel.setBorder(BorderFactory.createTitledBorder("Photos"));

        JPanel p1 = new JPanel(new BorderLayout(6, 6));
        p1.setBorder(BorderFactory.createTitledBorder("Photo 1"));
        Dimension previewSize = new Dimension(140, 180);
        photoPreview1.setPreferredSize(previewSize);
        photoPreview1.setMinimumSize(previewSize);
        photoPreview1.setMaximumSize(previewSize);
        photoPreview1.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        p1.add(photoPreview1, BorderLayout.CENTER);

        JPanel p2 = new JPanel(new BorderLayout(6, 6));
        p2.setBorder(BorderFactory.createTitledBorder("Photo 2"));
        photoPreview2.setPreferredSize(previewSize);
        photoPreview2.setMinimumSize(previewSize);
        photoPreview2.setMaximumSize(previewSize);
        photoPreview2.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        p2.add(photoPreview2, BorderLayout.CENTER);

        photoPanel.add(p1);
        photoPanel.add(p2);
        add(photoPanel, BorderLayout.EAST);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 6));
        JButton refreshBtn = new JButton("Refresh");
        selectBtn = new JButton("Select");
        JButton cancelBtn = new JButton("Cancel");
        bottom.add(refreshBtn);
        bottom.add(selectBtn);
        bottom.add(cancelBtn);
        add(bottom, BorderLayout.SOUTH);

        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                installDefaultButton();
            }
        });

        // JTable default Enter behavior attempts cell editing; this table is read-only,
        // so make Enter perform the primary action instead.
        table.getInputMap(JComponent.WHEN_FOCUSED)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "selectCurrentRow");
        table.getActionMap().put("selectCurrentRow", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                selectCurrentRow();
            }
        });

        refreshBtn.addActionListener(e -> reload());
        selectBtn.addActionListener(e -> selectCurrentRow());
        cancelBtn.addActionListener(e -> {
            if (onCancel != null) onCancel.run();
        });

        tableCombo.addActionListener(e -> reload());

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    selectCurrentRow();
                }
            }
        });

        table.getSelectionModel().addListSelectionListener(new ListSelectionListener() {
            @Override
            public void valueChanged(ListSelectionEvent e) {
                if (e.getValueIsAdjusting()) return;
                loadSelectedPhotoPreview();
            }
        });

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) { applyFilter(); }

            @Override
            public void removeUpdate(DocumentEvent e) { applyFilter(); }

            @Override
            public void changedUpdate(DocumentEvent e) { applyFilter(); }
        });

        reload();
    }

    public void setOnSelected(BiConsumer<Accession, String> onSelected) {
        this.onSelected = onSelected;
    }

    public void setOnCancel(Runnable onCancel) {
        this.onCancel = onCancel;
    }

    public void setPrimaryActionText(String text) {
        if (selectBtn == null) return;
        if (text == null || text.trim().isEmpty()) return;
        selectBtn.setText(text.trim());
        installDefaultButton();
    }

    public void requestInitialFocus() {
        SwingUtilities.invokeLater(() -> {
            searchField.requestFocusInWindow();
            installDefaultButton();
        });
    }

    /**
     * Reloads rows from the database using the currently selected table.
     * Useful after inserts/updates so the user doesn't need to click Refresh.
     */
    public void refreshData() {
        reload();
    }

    private void installDefaultButton() {
        if (selectBtn == null) return;
        JRootPane rootPane = SwingUtilities.getRootPane(this);
        if (rootPane != null) {
            rootPane.setDefaultButton(selectBtn);
        }
    }

    private void applyFilter() {
        String q = searchField.getText();
        if (q == null || q.trim().isEmpty()) {
            sorter.setRowFilter(null);
            return;
        }
        final String qq = q.trim().toLowerCase();
        sorter.setRowFilter(new RowFilter<>() {
            @Override
            public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> entry) {
                for (int i = 0; i < entry.getValueCount(); i++) {
                    Object v = entry.getValue(i);
                    if (v != null && String.valueOf(v).toLowerCase().contains(qq)) return true;
                }
                return false;
            }
        });
    }

    private void reload() {
        SwingUtilities.invokeLater(() -> {
            model.setRowCount(0);
            rows = new ArrayList<>();
            clearPhotoPreview();
            try {
                String tableName = (String) tableCombo.getSelectedItem();
                rows = dao.findAllFromTable(tableName);
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(this, "DB error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }

            for (Accession a : rows) {
                model.addRow(new Object[]{
                        a.accessionId,
                        a.accessionNo,
                        a.title,
                        a.author,
                        a.educationLevel
                });
            }
            applyFilter();
        });
    }

    private void clearPhotoPreview() {
        if (activePhotoLoad != null && !activePhotoLoad.isDone()) {
            activePhotoLoad.cancel(true);
        }
        photoPreview1.setIcon(null);
        photoPreview1.setText("No photo");
        photoPreview1.setToolTipText(null);
        photoPreview2.setIcon(null);
        photoPreview2.setText("No photo");
        photoPreview2.setToolTipText(null);
    }

    private void loadSelectedPhotoPreview() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            clearPhotoPreview();
            return;
        }
        int modelRow = table.convertRowIndexToModel(viewRow);
        Object idObj = model.getValueAt(modelRow, 0);
        if (!(idObj instanceof Integer)) {
            clearPhotoPreview();
            return;
        }

        Integer id = (Integer) idObj;
        String currentTable = (String) tableCombo.getSelectedItem();
        if (currentTable == null || id == null) {
            clearPhotoPreview();
            return;
        }

        if (activePhotoLoad != null && !activePhotoLoad.isDone()) {
            activePhotoLoad.cancel(true);
        }

        photoPreview1.setIcon(null);
        photoPreview1.setText("Loading...");
        photoPreview1.setToolTipText(null);
        photoPreview2.setIcon(null);
        photoPreview2.setText("Loading...");
        photoPreview2.setToolTipText(null);

        activePhotoLoad = new SwingWorker<>() {
            @Override
            protected byte[][] doInBackground() throws Exception {
                try {
                    byte[][] photos = dao.findPhotosByIdFromTable(currentTable, id);
                    return photos == null ? new byte[][]{null, null} : photos;
                } catch (SQLException ex) {
                    // Backward compatible if DB isn't migrated for photo2 yet.
                    return new byte[][]{dao.findPhotoByIdFromTable(currentTable, id), null};
                }
            }

            @Override
            protected void done() {
                if (isCancelled()) return;
                try {
                    byte[][] photos = get();
                    if (photos == null) photos = new byte[][]{null, null};

                    setPreviewBytes(photoPreview1, photos.length > 0 ? photos[0] : null);
                    setPreviewBytes(photoPreview2, photos.length > 1 ? photos[1] : null);
                } catch (Exception ex) {
                    clearPhotoPreview();
                    String msg = ex.getMessage();
                    if (msg != null && !msg.trim().isEmpty()) {
                        photoPreview1.setToolTipText(msg);
                        photoPreview2.setToolTipText(msg);
                    }
                }
            }
        };
        activePhotoLoad.execute();
    }

    private void setPreviewBytes(JLabel target, byte[] bytes) {
        if (target == null) return;

        if (bytes == null || bytes.length == 0) {
            target.setIcon(null);
            target.setText("No photo");
            return;
        }

        try {
            java.awt.image.BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
            if (img == null) {
                target.setIcon(null);
                target.setText("No photo");
                return;
            }

            Dimension targetSize = ImageUtils.resolveTargetSize(target, 140, 180);
            java.awt.image.BufferedImage scaled = ImageUtils.coverResize(img, targetSize.width, targetSize.height);
            if (scaled == null) {
                target.setIcon(null);
                target.setText("No photo");
                return;
            }
            target.setText(null);
            target.setIcon(new ImageIcon(scaled));
        } catch (Exception ex) {
            target.setIcon(null);
            target.setText("No photo");
        }
    }

    private void selectCurrentRow() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) return;
        int modelRow = table.convertRowIndexToModel(viewRow);
        Object idObj = model.getValueAt(modelRow, 0);
        if (!(idObj instanceof Integer)) return;
        Integer id = (Integer) idObj;
        String currentTable = (String) tableCombo.getSelectedItem();
        if (currentTable == null) return;

        for (Accession a : rows) {
            if (a != null && id.equals(a.accessionId)) {
                if (onSelected != null) {
                    onSelected.accept(a, currentTable);
                }
                return;
            }
        }
    }
}
