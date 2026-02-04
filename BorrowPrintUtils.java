package com.library;

import javax.swing.table.DefaultTableModel;
import java.text.DecimalFormat;

public class BorrowPrintUtils {
    private static final DecimalFormat CURRENCY_FMT = new DecimalFormat("#,##0.00");

    public static String formatAmount(java.math.BigDecimal v) {
        if (v == null) return "\u20B1 0.00";
        try {
            return "\u20B1 " + CURRENCY_FMT.format(v);
        } catch (Exception ex) {
            return "\u20B1 " + (v == null ? "0.00" : v.toPlainString());
        }
    }

    public static String buildItemPrintString(DefaultTableModel itemsModel, int modelRow, String perDayRateText) {
        if (modelRow < 0 || modelRow >= itemsModel.getRowCount()) return "";
        String accession = String.valueOf(itemsModel.getValueAt(modelRow, 0));
        String title = String.valueOf(itemsModel.getValueAt(modelRow, 1));
        String author = String.valueOf(itemsModel.getValueAt(modelRow, 2));
        String borrowDate = String.valueOf(itemsModel.getValueAt(modelRow, 3));
        String dueDate = String.valueOf(itemsModel.getValueAt(modelRow, 4));
        String daysLate = String.valueOf(itemsModel.getValueAt(modelRow, 5));
        String status = String.valueOf(itemsModel.getValueAt(modelRow, 6));
        String overdue = String.valueOf(itemsModel.getValueAt(modelRow, 7));
        String lossFee = String.valueOf(itemsModel.getValueAt(modelRow, 8));

        StringBuilder sb = new StringBuilder();
        sb.append("*** Overdue Item Notice: ").append(title).append(" ***").append('\n').append('\n');
        sb.append("Accession: ").append(accession).append('\n');
        sb.append("Title: ").append(title).append('\n');
        sb.append("Author: ").append(author).append('\n');
        sb.append("Borrow Date: ").append(borrowDate).append('\n');
        sb.append("Due Date: ").append(dueDate).append('\n');
        sb.append("Days Late: ").append(daysLate).append('\n');
        sb.append("Status: ").append(status).append('\n');

        try {
            java.math.BigDecimal rate = new java.math.BigDecimal((perDayRateText == null ? "" : perDayRateText).trim());
            int days = 0;
            try { days = Integer.parseInt(daysLate.trim()); } catch (Exception ignore) {}
            java.math.BigDecimal totalCalc = rate.multiply(new java.math.BigDecimal(days));
            sb.append("Per-day Penalty: ").append(formatAmount(rate)).append(" x ").append(days).append(" = ").append(formatAmount(totalCalc)).append('\n');
        } catch (Exception ignore) {
            try {
                if (overdue != null && !overdue.isBlank() && !"0".equals(overdue.trim())) {
                    java.math.BigDecimal ov = new java.math.BigDecimal(overdue.trim());
                    sb.append("Overdue Fee: ").append(formatAmount(ov)).append('\n');
                } else {
                    sb.append("Overdue Fee: ").append(formatAmount(java.math.BigDecimal.ZERO)).append('\n');
                }
            } catch (Exception ignore2) {
                sb.append("Overdue Fee: ").append(formatAmount(java.math.BigDecimal.ZERO)).append('\n');
            }
        }

        try {
            if (lossFee != null && !lossFee.isBlank() && !"0".equals(lossFee.trim())) {
                try {
                    java.math.BigDecimal lf = new java.math.BigDecimal(lossFee.trim());
                    sb.append("Loss/Damage Fee: ").append(formatAmount(lf)).append('\n');
                } catch (Exception ignore2) {
                    sb.append("Loss/Damage Fee: ").append(formatAmount(java.math.BigDecimal.ZERO)).append('\n');
                }
            }
        } catch (Exception ignore) {}

        return sb.toString();
    }

    public static TotalsResult buildTotalsResult(DefaultTableModel itemsModel, String borrower, boolean overdueOnly) {
        TotalsResult r = new TotalsResult();
        StringBuilder sb = new StringBuilder();
        sb.append("Overdue / Loss-Damage Items\n");
        if (borrower != null && !borrower.isBlank()) sb.append("Borrower: ").append(borrower).append('\n');
        sb.append('\n');

        java.math.BigDecimal totalOverdue = java.math.BigDecimal.ZERO;
        java.math.BigDecimal totalLoss = java.math.BigDecimal.ZERO;
        int itemCount = itemsModel.getRowCount();
        java.util.List<java.math.BigDecimal> rowTotals = new java.util.ArrayList<>();

        for (int i = 0; i < itemCount; i++) {
            String ov = String.valueOf(itemsModel.getValueAt(i, 7));
            String lf = String.valueOf(itemsModel.getValueAt(i, 8));
            boolean hasOv = ov != null && !ov.isBlank() && !"0".equals(ov.trim());
            boolean hasLf = lf != null && !lf.isBlank() && !"0".equals(lf.trim());

            if (overdueOnly && !(hasOv || hasLf)) continue;

            java.math.BigDecimal ovBd = java.math.BigDecimal.ZERO;
            java.math.BigDecimal lfBd = java.math.BigDecimal.ZERO;
            try { if (hasOv) ovBd = new java.math.BigDecimal(ov.trim()); } catch (Exception ignore) {}
            try { if (hasLf) lfBd = new java.math.BigDecimal(lf.trim()); } catch (Exception ignore) {}

            java.math.BigDecimal rowTotal = ovBd.add(lfBd);
            rowTotals.add(rowTotal);

            sb.append("Accession: ").append(itemsModel.getValueAt(i,0)).append('\n');
            sb.append("Title: ").append(itemsModel.getValueAt(i,1)).append('\n');
            sb.append("Overdue: ").append(formatAmount(ovBd)).append('\n');
            sb.append("Loss/Damage: ").append(formatAmount(lfBd)).append('\n');
            sb.append("Row Total: ").append(formatAmount(rowTotal)).append('\n');
            sb.append('\n');

            totalOverdue = totalOverdue.add(ovBd);
            totalLoss = totalLoss.add(lfBd);
        }

        sb.append('\n');
        sb.append("Totals:\n");
        sb.append("- Items Listed: ").append(overdueOnly ? "filtered" : String.valueOf(itemCount)).append('\n');
        sb.append("- Total Overdue: ").append(formatAmount(totalOverdue)).append('\n');
        sb.append("- Total Loss/Damage: ").append(formatAmount(totalLoss)).append('\n');
        sb.append("- Total of all Row Totals: ").append(formatAmount(totalOverdue.add(totalLoss))).append('\n');

        java.math.BigDecimal sumFirstTwo = java.math.BigDecimal.ZERO;
        if (rowTotals.size() >= 2) sumFirstTwo = rowTotals.get(0).add(rowTotals.get(1));
        else if (rowTotals.size() == 1) sumFirstTwo = rowTotals.get(0);
        sb.append("- Total of two books: ").append(formatAmount(sumFirstTwo)).append('\n');

        sb.append("- Grand Total (Overdue + Loss/Damage): ").append(formatAmount(totalOverdue.add(totalLoss))).append('\n');

        r.text = sb.toString();
        r.totalOverdue = totalOverdue;
        r.totalLoss = totalLoss;
        r.rowTotals = rowTotals;
        r.itemCount = itemCount;
        return r;
    }

    public static class TotalsResult {
        public String text;
        public java.math.BigDecimal totalOverdue;
        public java.math.BigDecimal totalLoss;
        public java.util.List<java.math.BigDecimal> rowTotals;
        public int itemCount;
    }
}
