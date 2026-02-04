package com.library;

import javax.swing.*;
import java.awt.*;

final class StickerPreviewDialog {
    private StickerPreviewDialog() {
    }

    static void show(Component parent, String accessionNo, String[] callParts, String copyright) {
        // Approximate 1x1 sticker preview size (best-effort in Swing px units).
        JPanel sticker = new JPanel();
        sticker.setLayout(new BoxLayout(sticker, BoxLayout.Y_AXIS));
        sticker.setBorder(BorderFactory.createLineBorder(Color.BLACK, 2));
        sticker.setPreferredSize(new Dimension(200, 200));
        sticker.setBackground(Color.WHITE);
        sticker.setOpaque(true);

        Font base = UIManager.getFont("Label.font");
        Font stickerFont = new Font(base != null ? base.getName() : Font.SANS_SERIF, Font.PLAIN, 12);

        JLabel accLbl = new JLabel(accessionNo == null ? "" : accessionNo);
        accLbl.setHorizontalAlignment(SwingConstants.CENTER);
        accLbl.setAlignmentX(Component.CENTER_ALIGNMENT);
        accLbl.setFont(stickerFont);

        JPanel callBlock = new JPanel();
        callBlock.setLayout(new BoxLayout(callBlock, BoxLayout.Y_AXIS));
        callBlock.setAlignmentX(Component.CENTER_ALIGNMENT);
        callBlock.setOpaque(false);

        boolean anyCall = false;
        if (callParts != null) {
            for (String p : callParts) {
                if (p == null) continue;
                String s = p.trim();
                if (s.isEmpty()) continue;
                anyCall = true;
                JLabel l = new JLabel(s);
                l.setHorizontalAlignment(SwingConstants.CENTER);
                l.setAlignmentX(Component.CENTER_ALIGNMENT);
                l.setFont(stickerFont);
                callBlock.add(l);
            }
        }
        if (!anyCall) {
            JLabel l = new JLabel("");
            l.setHorizontalAlignment(SwingConstants.CENTER);
            l.setAlignmentX(Component.CENTER_ALIGNMENT);
            l.setFont(stickerFont);
            callBlock.add(l);
        }

        JLabel copyLbl = new JLabel(copyright == null ? "" : copyright);
        copyLbl.setHorizontalAlignment(SwingConstants.CENTER);
        copyLbl.setAlignmentX(Component.CENTER_ALIGNMENT);
        copyLbl.setFont(stickerFont);

        // Padding inside sticker
        sticker.add(Box.createVerticalStrut(6));
        JPanel pad = new JPanel();
        pad.setLayout(new BoxLayout(pad, BoxLayout.Y_AXIS));
        pad.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
        pad.setAlignmentX(Component.CENTER_ALIGNMENT);
        pad.setOpaque(false);

        // Make labels span available width so the centered layout stays consistent.
        accLbl.setMaximumSize(new Dimension(Integer.MAX_VALUE, accLbl.getPreferredSize().height));
        copyLbl.setMaximumSize(new Dimension(Integer.MAX_VALUE, copyLbl.getPreferredSize().height));
        callBlock.setMaximumSize(new Dimension(Integer.MAX_VALUE, callBlock.getPreferredSize().height));

        pad.add(accLbl);
        pad.add(Box.createVerticalStrut(6));
        pad.add(callBlock);
        pad.add(Box.createVerticalStrut(6));
        pad.add(copyLbl);
        sticker.add(pad);

        Window owner = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        JDialog dialog = new JDialog(owner, "Sticker Preview", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setLayout(new BorderLayout(10, 10));

        JPanel centerWrap = new JPanel(new GridBagLayout());
        centerWrap.add(sticker);
        dialog.add(centerWrap, BorderLayout.CENTER);

        JButton printBtn = new JButton("Print");
        JButton okBtn = new JButton("OK");

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 8));
        buttons.add(printBtn);
        buttons.add(okBtn);
        dialog.add(buttons, BorderLayout.SOUTH);

        okBtn.addActionListener(e -> dialog.dispose());
        printBtn.addActionListener(e -> StickerPrinter.printSticker(parent, sticker));

        dialog.pack();
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }
}
