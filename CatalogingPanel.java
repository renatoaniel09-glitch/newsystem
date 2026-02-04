package com.library;

import javax.swing.*;
import java.awt.*;
import java.util.concurrent.ExecutionException;


public class CatalogingPanel extends JPanel {
    private final CardLayout cards = new CardLayout();
    private final JPanel cardArea = new JPanel(cards);

    private String currentCard = "NONE";
    private String previousCardBeforeEdit = null;

    private String previousCardBeforePick = null;

    private boolean returnToPickAfterEdit = false;

    private boolean modePanelVisibleBeforePickEdit = false;

    private String currentShsInsertTable = shsTableForSelection(null);

    private void refreshLatestAccessionLabel(JLabel label, String tableName) {
        label.setText("Last Accession No: loading...");
        label.setToolTipText(null);

        SwingWorker<String, Void> worker = new SwingWorker<>() {
            @Override
            protected String doInBackground() throws Exception {
                if (tableName == null || tableName.isBlank()) {
                    return new AccessionDao().findLatestAccessionNo();
                }
                return new AccessionDao().findLatestAccessionNoFromTable(tableName);
            }

            @Override
            protected void done() {
                try {
                    String latest = get();
                    if (latest == null || latest.trim().isEmpty()) {
                        label.setText("Last Accession No: -");
                    } else {
                        label.setText("Last Accession No: " + latest);
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    label.setText("Last Accession No: -");
                } catch (ExecutionException ex) {
                    label.setText("Last Accession No: (db error)");
                    Throwable cause = ex.getCause();
                    if (cause != null) label.setToolTipText(String.valueOf(cause.getMessage()));
                }
            }
        };
        worker.execute();
    }

    private static String shsTableForSelection(String selected) {
        if (selected == null) return "accession_records_shs_commonwealth";
        String s = selected.trim().toLowerCase();
        if (s.contains("subj")) return "accession_records_shs_subj_core";
        if (s.contains("purchased")) return "accession_records_shs_purchased";
        if (s.contains("teaching")) return "accession_records_shs_teaching_guide";
        if (s.contains("inventory")) return "accession_records_shs_inventory";
        if (s.contains("fiction")) return "accession_records_shs_fiction";
        return "accession_records_shs_commonwealth";
    }

    public CatalogingPanel() {
        setLayout(new BorderLayout(6,6));

        // Header: title above horizontal buttons
        JPanel header = new JPanel(new BorderLayout());
        header.setBorder(BorderFactory.createEmptyBorder(8,8,8,8));
        JLabel title = new JLabel("CATALOGING", SwingConstants.LEFT);
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
        title.setBorder(BorderFactory.createEmptyBorder(4,4,8,4));
        header.add(title, BorderLayout.NORTH);

        JPanel topButtons = new JPanel();
        topButtons.setLayout(new BoxLayout(topButtons, BoxLayout.X_AXIS));
        JButton addBibBtn = new JButton("Add Bibliography");
        JButton editBibBtn = new JButton("Edit Bibliography");
        JButton delBibBtn = new JButton("Delete Bibliography");

        // Hide delete button if current user lacks `delete_catalog` permission
        try {
            AdminUser cur = UserContext.getCurrentUser();
            boolean allowed = false;
            if (cur != null) {
                if ("admin".equalsIgnoreCase(cur.getRole()) || "admin".equalsIgnoreCase(cur.getUsername())) allowed = true;
                if (!allowed) {
                    java.util.Set<String> perms = cur.getPermissionsSet();
                    if (perms != null && perms.contains("delete_catalog")) allowed = true;
                }
            }
            if (!allowed) {
                delBibBtn.setVisible(false);
            }
        } catch (Exception ignore) {}

        // Note: Senior High / College mode buttons moved into the Add Bibliography panel
        topButtons.add(Box.createRigidArea(new Dimension(16,0)));
        topButtons.add(addBibBtn);
        topButtons.add(Box.createRigidArea(new Dimension(8,0)));
        topButtons.add(editBibBtn);
        topButtons.add(Box.createRigidArea(new Dimension(8,0)));
        topButtons.add(delBibBtn);

        // Control box: title field on left, bibliography buttons on right
        JPanel controlBox = new JPanel(new BorderLayout());
        controlBox.setBorder(BorderFactory.createTitledBorder("Bibliography"));

        JPanel buttonsBox = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonsBox.setBorder(BorderFactory.createEmptyBorder(0, 36, 0, 0));
        buttonsBox.add(addBibBtn);
        buttonsBox.add(editBibBtn);
        buttonsBox.add(delBibBtn);

        controlBox.add(buttonsBox, BorderLayout.WEST);
        header.add(controlBox, BorderLayout.CENTER);

        // Education level selection row (hidden until Add Bibliography is clicked)
        JPanel modePanel = new JPanel(new BorderLayout());

        JPanel modeLeft = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton shModeBtn = new JButton("Senior High");
        JButton colModeBtn = new JButton("College");
        modeLeft.add(new JLabel("Education Level:"));
        modeLeft.add(shModeBtn);
        modeLeft.add(colModeBtn);

        // SHS sheet selector hidden in header; selection is inside the SH AccessionPanel.

        JPanel modeRight = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JLabel latestAccessionLabel = new JLabel("Last Accession No: -");
        modeRight.add(latestAccessionLabel);

        modePanel.add(modeLeft, BorderLayout.WEST);
        modePanel.add(modeRight, BorderLayout.EAST);
        modePanel.setVisible(false);
        header.add(modePanel, BorderLayout.SOUTH);

        // Add AccessionPanel instances (one per category) to card area
        AccessionPanel shAcc = new AccessionPanel();
        AccessionPanel colAcc = new AccessionPanel();

        // Edit panel (non-modal) shown inside the same view
        AccessionPanel editAcc = new AccessionPanel();

        // Pick record panel (non-modal) shown inside the same view
        SelectAccessionPanel pickAcc = new SelectAccessionPanel();
        JPanel pickCard = new JPanel(new BorderLayout(8, 8));
        JPanel pickTop = new JPanel(new BorderLayout());
        pickTop.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));
        JLabel pickTitle = new JLabel("Select Record", SwingConstants.LEFT);
        pickTitle.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
        pickTop.add(pickTitle, BorderLayout.WEST);
        pickCard.add(pickTop, BorderLayout.NORTH);
        pickCard.add(pickAcc, BorderLayout.CENTER);

        JPanel editCard = new JPanel(new BorderLayout(8, 8));
        JPanel editTop = new JPanel(new BorderLayout());
        editTop.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));
        JLabel editTitle = new JLabel("Edit Bibliography", SwingConstants.LEFT);
        editTitle.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
        JButton editCloseBtn = new JButton("Close Edit");
        JPanel editTopRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        editTopRight.add(editCloseBtn);
        editTop.add(editTitle, BorderLayout.WEST);
        editTop.add(editTopRight, BorderLayout.EAST);
        editCard.add(editTop, BorderLayout.NORTH);
        editCard.add(editAcc, BorderLayout.CENTER);

        // Delete panel (non-modal) shown inside the same view
        DeleteBibliographyPanel deletePanel = new DeleteBibliographyPanel();
        JPanel deleteCard = new JPanel(new BorderLayout(8, 8));
        JPanel deleteTop = new JPanel(new BorderLayout());
        deleteTop.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));
        JLabel deleteTitle = new JLabel("Delete Bibliography", SwingConstants.LEFT);
        deleteTitle.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
        JButton deleteCloseBtn = new JButton("Close");
        JPanel deleteTopRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        deleteTopRight.add(deleteCloseBtn);
        deleteTop.add(deleteTitle, BorderLayout.WEST);
        deleteTop.add(deleteTopRight, BorderLayout.EAST);
        deleteCard.add(deleteTop, BorderLayout.NORTH);
        deleteCard.add(deletePanel, BorderLayout.CENTER);

        // After saving a new accession record, refresh the 'last accession' display.
        Runnable refreshLatest = () -> {
            String tableForLabel = "SENIOR_HIGH".equalsIgnoreCase(currentCard) ? currentShsInsertTable : "accession_records";
            refreshLatestAccessionLabel(latestAccessionLabel, tableForLabel);
        };

        Runnable closeDeleteCard = () -> {
            String back = previousCardBeforePick == null ? "NONE" : previousCardBeforePick;
            previousCardBeforePick = null;
            cards.show(cardArea, back);
            currentCard = back;

            // Restore education-level selector visibility after leaving delete screen.
            modePanel.setVisible(modePanelVisibleBeforePickEdit);
            modePanelVisibleBeforePickEdit = false;
            refreshLatest.run();
            revalidate();
            repaint();
        };

        deletePanel.setOnClose(closeDeleteCard);
        deletePanel.setOnDeleted(() -> {
            // Keep other pickers in sync too.
            refreshLatest.run();
            pickAcc.refreshData();
        });

        deleteCloseBtn.addActionListener(e -> closeDeleteCard.run());
        shAcc.setOnSavedCallback(refreshLatest);
        colAcc.setOnSavedCallback(refreshLatest);
        editAcc.setOnSavedCallback(() -> {
            refreshLatest.run();
            // Ensure the picker shows the latest data without requiring manual Refresh.
            pickAcc.refreshData();
        });
        // configure modes
        shAcc.setMode("SENIOR_HIGH");
        colAcc.setMode("COLLEGE");

        shAcc.setOnInsertTableChanged(t -> {
            if (t != null && !t.isBlank()) {
                currentShsInsertTable = t;
                if ("SENIOR_HIGH".equalsIgnoreCase(currentCard)) {
                    refreshLatestAccessionLabel(latestAccessionLabel, currentShsInsertTable);
                }
            }
        });

        cardArea.add(shAcc, "SENIOR_HIGH");
        cardArea.add(colAcc, "COLLEGE");
        cardArea.add(pickCard, "PICK");
        cardArea.add(editCard, "EDIT");
        cardArea.add(deleteCard, "DELETE");

        // placeholder shown until user selects a mode so Book INFO remains hidden
        JPanel placeholder = new JPanel(new BorderLayout());
        JLabel placeholderLabel = new JLabel("Click 'Add Bibliography' to begin.", SwingConstants.CENTER);
        placeholder.add(placeholderLabel, BorderLayout.CENTER);
        cardArea.add(placeholder, "NONE");

        add(header, BorderLayout.NORTH);
        add(cardArea, BorderLayout.CENTER);

        // Bibliography button actions: toggle mode buttons only (no form)
        addBibBtn.addActionListener(e -> {
            boolean now = !modePanel.isVisible();
            modePanel.setVisible(now);
            if (now) {
                placeholderLabel.setText("Select an education level (Senior High or College) to show the form.");
                cards.show(cardArea, "NONE");
                currentCard = "NONE";
                refreshLatestAccessionLabel(latestAccessionLabel, "accession_records");
            } else {
                placeholderLabel.setText("Click 'Add Bibliography' to begin.");
                cards.show(cardArea, "NONE");
                currentCard = "NONE";
            }
            revalidate();
            repaint();
        });

        shModeBtn.addActionListener(e -> {
            cards.show(cardArea, "SENIOR_HIGH");
            currentCard = "SENIOR_HIGH";
            refreshLatestAccessionLabel(latestAccessionLabel, currentShsInsertTable);
        });
        colModeBtn.addActionListener(e -> {
            cards.show(cardArea, "COLLEGE");
            currentCard = "COLLEGE";
            colAcc.setInsertTableName("accession_records");
            refreshLatestAccessionLabel(latestAccessionLabel, "accession_records");
        });

        editCloseBtn.addActionListener(e -> {
            if (returnToPickAfterEdit) {
                returnToPickAfterEdit = false;
                previousCardBeforeEdit = null;
                cards.show(cardArea, "PICK");
                currentCard = "PICK";
                pickAcc.requestInitialFocus();
            } else {
                String back = previousCardBeforeEdit == null ? "NONE" : previousCardBeforeEdit;
                previousCardBeforeEdit = null;
                cards.show(cardArea, back);
                currentCard = back;

                // Restore the Add Bibliography education-level selector if it was visible
                // before entering the Edit Bibliography flow.
                modePanel.setVisible(modePanelVisibleBeforePickEdit);
                modePanelVisibleBeforePickEdit = false;
            }
            // When leaving edit, show the latest based on the current Add Bibliography mode.
            refreshLatest.run();
            revalidate();
            repaint();
        });

        pickAcc.setOnCancel(() -> {
            String back = previousCardBeforePick == null ? "NONE" : previousCardBeforePick;
            previousCardBeforePick = null;
            cards.show(cardArea, back);
            currentCard = back;

            // Restore education-level selector visibility after leaving pick screen.
            modePanel.setVisible(modePanelVisibleBeforePickEdit);
            modePanelVisibleBeforePickEdit = false;
            refreshLatest.run();
            revalidate();
            repaint();
        });


        pickAcc.setOnSelected((selected, selectedTable) -> {
            if (selected == null || selectedTable == null) return;

            // Move into edit panel after selection
            previousCardBeforeEdit = previousCardBeforePick == null ? currentCard : previousCardBeforePick;
            returnToPickAfterEdit = true;
            editAcc.loadAccessionForEdit(selectedTable, selected);
            cards.show(cardArea, "EDIT");
            currentCard = "EDIT";
        });

        editBibBtn.addActionListener(e -> {
            pickTitle.setText("Select Record");
            pickAcc.setPrimaryActionText("Select");
            // Edit flow should not show the Add Bibliography education-level selector.
            modePanelVisibleBeforePickEdit = modePanel.isVisible();
            modePanel.setVisible(false);
            previousCardBeforePick = currentCard;
            // Always reload the picker when entering it so data is up-to-date.
            pickAcc.refreshData();
            cards.show(cardArea, "PICK");
            currentCard = "PICK";
            pickAcc.requestInitialFocus();
            revalidate();
            repaint();
        });

        delBibBtn.addActionListener(e -> {
            modePanelVisibleBeforePickEdit = modePanel.isVisible();
            modePanel.setVisible(false);
            previousCardBeforePick = currentCard;
            deletePanel.refreshData();
            cards.show(cardArea, "DELETE");
            currentCard = "DELETE";
            deletePanel.requestInitialFocus();
            revalidate();
            repaint();
        });

        // show placeholder by default so Book INFO is hidden until user clicks
        cards.show(cardArea, "NONE");
        currentCard = "NONE";

        // Default targets
        colAcc.setInsertTableName("accession_records");
        shAcc.setInsertTableName(currentShsInsertTable);
    }
}
