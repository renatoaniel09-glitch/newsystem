package com.library;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

public class UIUtils {
    public static JTextField ro(int cols) {
        JTextField tf = new JTextField(cols);
        tf.setEditable(false);
        tf.setFocusable(false);
        return tf;
    }

    public static LocalDate pickDateDialog(Component parent, String title, LocalDate initial) {
        final LocalDate[] result = new LocalDate[1];

        JDialog dlg = new JDialog(SwingUtilities.getWindowAncestor(parent), title, Dialog.ModalityType.APPLICATION_MODAL);
        dlg.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

        JPanel header = new JPanel(new BorderLayout());
        JButton prev = new JButton("<");
        JButton next = new JButton(">");
        JLabel monthLabel = new JLabel("", SwingConstants.CENTER);
        header.add(prev, BorderLayout.WEST);
        header.add(monthLabel, BorderLayout.CENTER);
        header.add(next, BorderLayout.EAST);

        JPanel daysGrid = new JPanel(new GridLayout(7, 7));
        String[] weekdays = new String[]{"Su","Mo","Tu","We","Th","Fr","Sa"};
        for (String wd : weekdays) daysGrid.add(new JLabel(wd, SwingConstants.CENTER));

        LocalDate today = LocalDate.now();
        final AtomicReference<LocalDate> selectedRef = new AtomicReference<>(initial == null ? today : initial);
        final AtomicReference<YearMonth> ymRef = new AtomicReference<>(YearMonth.from(selectedRef.get()));

        List<JToggleButton> dayBtns = new ArrayList<>();
        ButtonGroup grp = new ButtonGroup();

        Runnable rebuild = () -> {
            daysGrid.removeAll();
            for (String wd : weekdays) daysGrid.add(new JLabel(wd, SwingConstants.CENTER));
            dayBtns.clear();
            YearMonth ymv = ymRef.get();
            monthLabel.setText(ymv.getMonth().toString().substring(0,1).toUpperCase() + ymv.getMonth().toString().substring(1).toLowerCase() + " " + ymv.getYear());
            LocalDate first = ymv.atDay(1);
            int lead = first.getDayOfWeek().getValue() % 7; // Sunday=0
            int days = ymv.lengthOfMonth();
            int total = lead + days;
            int rows = ((total + 6) / 7) * 7; // fill weeks
            for (int i = 0; i < lead; i++) {
                daysGrid.add(new JLabel("", SwingConstants.CENTER));
            }
            for (int d = 1; d <= days; d++) {
                JToggleButton b = new JToggleButton(String.valueOf(d));
                LocalDate dt = ymv.atDay(d);
                LocalDate sel = selectedRef.get();
                if (dt.equals(sel)) b.setSelected(true);
                if (dt.equals(today)) b.setBorder(BorderFactory.createLineBorder(new Color(11,61,145)));
                grp.add(b);
                dayBtns.add(b);
                b.addActionListener(ae -> selectedRef.set(dt));
                daysGrid.add(b);
            }
            // fill remainder
            int filled = lead + days;
            for (int i = filled; i < rows; i++) daysGrid.add(new JLabel("", SwingConstants.CENTER));
            daysGrid.revalidate(); daysGrid.repaint();
        };

        prev.addActionListener(e -> {
            ymRef.set(ymRef.get().minusMonths(1));
            rebuild.run();
        });
        next.addActionListener(e -> {
            ymRef.set(ymRef.get().plusMonths(1));
            rebuild.run();
        });

        rebuild.run();

        JPanel host = new JPanel(new BorderLayout(6,6));
        host.add(header, BorderLayout.NORTH);
        host.add(daysGrid, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton ok = new JButton("OK");
        JButton cancel = new JButton("Cancel");
        footer.add(cancel); footer.add(ok);
        host.add(footer, BorderLayout.SOUTH);

        ok.addActionListener(ae -> {
            result[0] = selectedRef.get();
            dlg.dispose();
        });
        cancel.addActionListener(ae -> {
            result[0] = null;
            dlg.dispose();
        });

        dlg.setContentPane(host);
        dlg.pack();
        dlg.setLocationRelativeTo(parent);
        dlg.setVisible(true);

        return result[0];
    }

    public static String nvl(String s) {
        return s == null ? "" : s;
    }
}
