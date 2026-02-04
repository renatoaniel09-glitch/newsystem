package com.library;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;

public class PrintDialogs {

    public static void showItemPrintDialog(Window owner, DefaultTableModel itemsModel, int modelRow, String perDayRateText, String titleText) {
        if (modelRow < 0 || modelRow >= itemsModel.getRowCount()) return;

        String content = BorrowPrintUtils.buildItemPrintString(itemsModel, modelRow, UIUtils.nvl(perDayRateText));
        JTextArea ta = new JTextArea(content);
        ta.setEditable(false);
        ta.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        ta.setBorder(new javax.swing.border.EmptyBorder(8, 8, 8, 8));
        ta.setLineWrap(true);
        ta.setWrapStyleWord(true);

        JScrollPane sp = new JScrollPane(ta);
        sp.setPreferredSize(new Dimension(640, 360));
        sp.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        JLabel hdr = new JLabel("Overdue Item Notice");
        hdr.setHorizontalAlignment(SwingConstants.CENTER);
        hdr.setFont(hdr.getFont().deriveFont(Font.BOLD, 14f));

        JLabel itemTitle = new JLabel(titleText == null ? "" : titleText);
        itemTitle.setHorizontalAlignment(SwingConstants.CENTER);
        itemTitle.setFont(itemTitle.getFont().deriveFont(Font.PLAIN, 12f));

        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.add(hdr, BorderLayout.NORTH);
        headerPanel.add(itemTitle, BorderLayout.SOUTH);

        JButton printBtn = new JButton("Print");
        JButton closeBtn = new JButton("Close");
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        btns.add(printBtn);
        btns.add(closeBtn);

        JPanel host = new JPanel(new BorderLayout(8, 8));
        host.setBorder(new javax.swing.border.EmptyBorder(8, 8, 8, 8));
        host.add(headerPanel, BorderLayout.NORTH);
        host.add(sp, BorderLayout.CENTER);
        host.add(btns, BorderLayout.SOUTH);

        JDialog dlg = new JDialog(owner, "Print Item - " + titleText, Dialog.ModalityType.APPLICATION_MODAL);
        dlg.setContentPane(host);
        dlg.pack();
        dlg.setLocationRelativeTo(owner);

        printBtn.addActionListener(e -> {
            try { ta.print(); } catch (Exception ex) { JOptionPane.showMessageDialog(dlg, "Print failed: " + ex.getMessage(), "Print", JOptionPane.ERROR_MESSAGE); }
        });
        closeBtn.addActionListener(e -> dlg.dispose());
        dlg.setVisible(true);
    }

    public static void showTotalsDialog(Window owner, DefaultTableModel itemsModel, String borrower, boolean overdueOnly) {
        BorrowPrintUtils.TotalsResult tr = BorrowPrintUtils.buildTotalsResult(itemsModel, borrower, overdueOnly);
        JTextArea ta = new JTextArea(tr.text);
        ta.setEditable(false);
        ta.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        ta.setBorder(new javax.swing.border.EmptyBorder(12, 12, 12, 12));
        ta.setLineWrap(true);
        ta.setWrapStyleWord(true);

        JScrollPane sp = new JScrollPane(ta);
        sp.setPreferredSize(new Dimension(520, 300));
        sp.setBorder(new javax.swing.border.EmptyBorder(8, 8, 8, 8));
        sp.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        JButton printBtn = new JButton("Print");
        JButton closeBtn = new JButton("Close");
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        btns.add(printBtn);
        btns.add(closeBtn);

        JPanel host = new JPanel(new BorderLayout(6,6));
        host.add(sp, BorderLayout.CENTER);

        java.math.BigDecimal grandTotal = java.math.BigDecimal.ZERO;
        try { grandTotal = tr.totalOverdue.add(tr.totalLoss); } catch (Exception ignore) {}

        JPanel grandPanel = new JPanel(new BorderLayout(6,6));
        JLabel grandLabel = new JLabel(BorrowPrintUtils.formatAmount(grandTotal));
        grandLabel.setFont(grandLabel.getFont().deriveFont(Font.BOLD, 14f));
        grandLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        grandLabel.setBorder(javax.swing.BorderFactory.createCompoundBorder(javax.swing.BorderFactory.createLineBorder(Color.BLACK, 1), new javax.swing.border.EmptyBorder(6,8,6,8)));

        JLabel grandTitle = new JLabel("Grand Total:");
        grandTitle.setFont(grandTitle.getFont().deriveFont(Font.BOLD, 12f));

        grandPanel.add(grandTitle, BorderLayout.WEST);
        grandPanel.add(grandLabel, BorderLayout.CENTER);

        JPanel southHost = new JPanel(new BorderLayout(6,6));
        JPanel grandWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        grandPanel.setPreferredSize(new Dimension(260, 40));
        grandWrap.add(grandPanel);
        southHost.add(grandWrap, BorderLayout.NORTH);
        southHost.add(btns, BorderLayout.SOUTH);
        host.add(southHost, BorderLayout.SOUTH);

        JDialog dlg = new JDialog(owner, "Print Totals", Dialog.ModalityType.APPLICATION_MODAL);
        dlg.setContentPane(host);
        dlg.pack();
        dlg.setLocationRelativeTo(owner);

        printBtn.addActionListener(e -> {
            try { ta.print(); } catch (Exception ex) { JOptionPane.showMessageDialog(dlg, "Print failed: " + ex.getMessage(), "Print", JOptionPane.ERROR_MESSAGE); }
        });
        closeBtn.addActionListener(e -> dlg.dispose());
        dlg.setVisible(true);
    }
}
