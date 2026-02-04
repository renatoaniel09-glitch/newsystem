package com.library;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.text.JTextComponent;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.function.Consumer;

public class AccessionPanel extends JPanel {
    private final JTextField accessionNo = new JTextField(20);
    private final JTextField locationField = new JTextField(20);
    private final JTextField subjectField = new JTextField(30) {{
        setPreferredSize(new java.awt.Dimension(900, getPreferredSize().height));
    }};
    private final JTextField callNo1 = new JTextField(8);
    private final JTextField callNo2 = new JTextField(8);
    private final JTextField callNo3 = new JTextField(8);
    private final JTextField callNo4 = new JTextField(8);
    private final JTextField callNo5 = new JTextField(8);
    private JPanel callNoPanel;
    private final JTextField authorField = new JTextField(30);
    private final JTextField titleField = new JTextField(40);
    private final JTextField dateField = new JTextField(10); // yyyy-MM-dd
    private final JTextArea bibliographyArea = new JTextArea(3, 40);
    private final JScrollPane bibliographyScroll = new JScrollPane(bibliographyArea);
    // Additional cataloging fields
    private final JTextField classNoField = new JTextField(20);
    private final JTextField editionField = new JTextField(10);
    private final JTextField volsField = new JTextField(8);
    private final JTextField pagesField = new JTextField(6);
    private final JTextField sourceOfFundField = new JTextField(30) {{
        setPreferredSize(new java.awt.Dimension(900, getPreferredSize().height));
    }};
    private final JTextField priceField = new JTextField(8);
    private final JTextField publisherField = new JTextField(20);
    private final JTextField yearField = new JTextField(6);
    private final JTextField isbnField = new JTextField(20);
    private final JTextField copyrightField = new JTextField(20);
    private final JTextArea remarksArea = new JTextArea(4, 40);
    private final JScrollPane remarksScroll = new JScrollPane(remarksArea);
    private final JTextField strandField = new JTextField(20);
    private final JTextField gradeField = new JTextField(6);
    private final JTextField quarterField = new JTextField(8);
    private final JLabel penaltyLabel = new JLabel("Penalty");
    private final JTextField penaltyField = new JTextField(12);
    private final JLabel strandLabel = new JLabel("Strand");
    private final JLabel gradeLabel = new JLabel("Grade");
    private final JLabel quarterLabel = new JLabel("Quarter");
    private final JLabel photoPreview = new JLabel();
    private final JLabel photoPreview2 = new JLabel();
    private File photoFile;
    private File photoFile2;
    private byte[] currentPhotoBytes;
    private byte[] currentPhotoBytes2;

    private final AccessionDao dao = new AccessionDao();
    private String currentMode = "COLLEGE";
    private String insertTableName;
        private final JLabel saveToLabel = new JLabel("Save to:");
        private final JComboBox<String> saveToCombo = new JComboBox<>(new String[]{
            "SHS - COMMONWEALTH",
            "subj.core",
            "shs-purchased",
            "TEACHING GUIDE",
            "INVENTORY",
            "fiction"
        });
        private Consumer<String> onInsertTableChanged;
    private JButton saveButton;

    private Integer editingAccessionId;
    private String editingTableName;

    private Runnable onSavedCallback;

    public void setOnSavedCallback(Runnable onSavedCallback) {
        this.onSavedCallback = onSavedCallback;
    }

    public void setInsertTableName(String tableName) {
        this.insertTableName = (tableName == null || tableName.isBlank()) ? null : tableName.trim();
    }

    public void setOnInsertTableChanged(Consumer<String> onInsertTableChanged) {
        this.onInsertTableChanged = onInsertTableChanged;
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

    public AccessionPanel() {
        setLayout(new BorderLayout(8,8));
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                installDefaultButton();
            }
        });

        // Install document filters: numeric-only accession + max lengths, title alphanumeric, and max length for other fields
        try {
            // helper DocumentFilter that enforces max length and optionally strips disallowed chars
            class LengthAndPatternFilter extends DocumentFilter {
                private final int max;
                private final String disallowedRegex; // regex matching disallowed chars to remove

                LengthAndPatternFilter(int max, String disallowedRegex) {
                    this.max = max;
                    this.disallowedRegex = disallowedRegex;
                }

                private String filterText(String input) {
                    if (input == null) return null;
                    String t = input;
                    if (disallowedRegex != null && !disallowedRegex.isEmpty()) {
                        t = t.replaceAll(disallowedRegex, "");
                    }
                    return t;
                }

                @Override
                public void insertString(FilterBypass fb, int offset, String string, AttributeSet attr) throws BadLocationException {
                    if (string == null) return;
                    String filtered = filterText(string);
                    int avail = max - fb.getDocument().getLength();
                    if (avail <= 0) return;
                    if (filtered.length() > avail) filtered = filtered.substring(0, avail);
                    if (!filtered.isEmpty()) super.insertString(fb, offset, filtered, attr);
                }

                @Override
                public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs) throws BadLocationException {
                    if (text == null) return;
                    String filtered = filterText(text);
                    int cur = fb.getDocument().getLength();
                    int avail = max - (cur - length);
                    if (avail <= 0) return;
                    if (filtered.length() > avail) filtered = filtered.substring(0, avail);
                    super.replace(fb, offset, length, filtered, attrs);
                }
            }

            // accession number: allow digits and punctuation (strip letters), limit to 25
            AbstractDocument accDoc = (AbstractDocument) accessionNo.getDocument();
            accDoc.setDocumentFilter(new LengthAndPatternFilter(25, "[A-Za-z]+"));

            // title: allow alphanumeric, spaces and - _ + =, max 50
            AbstractDocument titleDoc = (AbstractDocument) titleField.getDocument();
            titleDoc.setDocumentFilter(new LengthAndPatternFilter(50, "[^a-zA-Z0-9 _+=-]+"));

            // apply a plain length limit (50) to general text fields
            JTextField[] generalLimit50 = new JTextField[]{
                locationField, subjectField,
                authorField, classNoField, editionField, volsField, pagesField, sourceOfFundField,
                publisherField, yearField, strandField, gradeField, quarterField, penaltyField
            };
            for (JTextField tf : generalLimit50) {
                if (tf == null) continue;
                try {
                    AbstractDocument d = (AbstractDocument) tf.getDocument();
                    d.setDocumentFilter(new LengthAndPatternFilter(50, null));
                } catch (Exception ignored) {}
            }

            // Fields that should allow only numbers and special characters (strip letters)
            JTextField[] numericSpecial = new JTextField[]{
                isbnField, callNo1, callNo2, callNo3, callNo4, callNo5, priceField, copyrightField
            };
            for (JTextField tf : numericSpecial) {
                if (tf == null) continue;
                try {
                    AbstractDocument d = (AbstractDocument) tf.getDocument();
                    // remove letters, allow digits and punctuation; limit to 25 chars
                    d.setDocumentFilter(new LengthAndPatternFilter(25, "[A-Za-z]+"));
                } catch (Exception ignored) {}
            }

            // JTextArea fields (remarks, bibliography) - limit to 500 chars
            try {
                AbstractDocument bib = (AbstractDocument) bibliographyArea.getDocument();
                bib.setDocumentFilter(new LengthAndPatternFilter(500, null));
            } catch (Exception ignored) {}
            try {
                AbstractDocument rem = (AbstractDocument) remarksArea.getDocument();
                rem.setDocumentFilter(new LengthAndPatternFilter(500, null));
            } catch (Exception ignored) {}
        } catch (Exception ignore) {}
        JPanel form = new JPanel();
        form.setLayout(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        // Reduce gaps so labels and text fields appear closer together
        // Anchor labels to the right and reduce horizontal insets so they sit
        // closer to the adjacent text fields.
        c.insets = new Insets(2,2,2,2);
        c.anchor = GridBagConstraints.EAST;

        int row = 0;
        // Row 0: Author | Date
        c.fill = GridBagConstraints.NONE; c.weightx = 0;
        c.gridx = 0; c.gridy = row; form.add(new JLabel("Author:"), c);
        c.gridx = 1; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 1.0; form.add(authorField, c);
        c.gridx = 2; c.fill = GridBagConstraints.NONE; c.weightx = 0; form.add(new JLabel("Date (yyyy-MM-dd):"), c);
        c.gridx = 3; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 0.6; form.add(dateField, c);

        row++;
        // Row 1: Title (aligned with other single-column fields)
        c.gridx = 0; c.gridy = row; c.fill = GridBagConstraints.NONE; c.weightx = 0; form.add(new JLabel("Title:"), c);
        c.gridx = 1; c.gridwidth = 1; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 0.8; form.add(titleField, c);
       
        row++;
        // Row 2: Publisher (keep same width as other fields)
        c.gridx = 0; c.gridy = row; c.fill = GridBagConstraints.NONE; c.weightx = 0; form.add(new JLabel("Publisher:"), c);
        c.gridx = 1; c.gridwidth = 1; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 0.8; form.add(publisherField, c);

        row++;
        // Row 3: Pages | Volume (swapped)
        c.gridx = 0; c.gridy = row; form.add(new JLabel("Pages:"), c);
        c.gridx = 1; form.add(pagesField, c);
        c.gridx = 2; form.add(new JLabel("Volume:"), c);
        c.gridx = 3; form.add(volsField, c);

        row++;
        // Row 4: ISBN (spans three columns)
        c.gridx = 0; c.gridy = row; c.fill = GridBagConstraints.NONE; c.weightx = 0; form.add(new JLabel("ISBN:"), c);
        c.gridx = 1; c.gridwidth = 1; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 1.0; form.add(isbnField, c); c.gridwidth = 1;

        // Row 5: Call Number | Accession No (moved up)
        row++;
        c.gridx = 0; c.gridy = row; c.fill = GridBagConstraints.NONE; c.weightx = 0; form.add(new JLabel("Call Number:"), c);

        // Use GridLayout so all five boxes stay equal-sized and stretch with the row.
        callNoPanel = new JPanel(new GridLayout(1, 5, 6, 0));
        callNoPanel.add(callNo1);
        callNoPanel.add(callNo2);
        callNoPanel.add(callNo3);
        callNoPanel.add(callNo4);
        callNoPanel.add(callNo5);
        c.gridx = 1; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 0.8; form.add(callNoPanel, c);

        c.gridx = 2; c.fill = GridBagConstraints.NONE; c.weightx = 0; form.add(new JLabel("Class No.:"), c);
        c.gridx = 3; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 1.0; form.add(classNoField, c);

        // Additional cataloging rows
        row++;
        c.gridx = 0; c.gridy = row; form.add(new JLabel("Accession. No.:"), c);
        c.gridx = 1; form.add(accessionNo, c);
        c.gridx = 2; form.add(new JLabel("Edition"), c);
        c.gridx = 3; form.add(editionField, c);

        row++;
        // Subject (moved into the earlier bibliography slot)
        c.gridx = 0; c.gridy = row; c.fill = GridBagConstraints.NONE; c.weightx = 0; form.add(new JLabel("Subject:"), c);
        c.gridx = 1; c.gridwidth = 3; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 1.0; form.add(subjectField, c); c.gridwidth = 1;

        row++;
        c.gridx = 0; c.gridy = row; c.fill = GridBagConstraints.NONE; c.weightx = 0; form.add(new JLabel("Source of Fund"), c);
        c.gridx = 1; c.gridwidth = 3; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 1.0; form.add(sourceOfFundField, c); c.gridwidth = 1; c.weightx = 0;

        // Penalty on its own row so Source of Fund can span the same width as Subject
        row++;
        c.gridx = 0; c.gridy = row; form.add(penaltyLabel, c);
        c.gridx = 1; form.add(penaltyField, c);

        // Penalty (visible for both College and Senior High)
            row++;
            c.gridx = 0; c.gridy = row; form.add(new JLabel("Price:"), c);
            c.gridx = 1; form.add(priceField, c);

        // Swap: show Bibliography where Subject was, and Subject later
        row++;
        c.gridx = 0; c.gridy = row; form.add(new JLabel("Bibliography:"), c);
        c.gridx = 1; c.gridwidth = 1; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 0.8; form.add(bibliographyScroll, c); c.gridwidth = 1;

        // (Photo controls moved below Remarks to keep UI compact)

        row++;
        c.gridx = 0; c.gridy = row; form.add(new JLabel("Location:"), c);
        c.gridx = 1; form.add(locationField, c);
        c.gridx = 2; form.add(new JLabel("Year"), c);
        c.gridx = 3; form.add(yearField, c);

        row++;
        c.gridx = 0; c.gridy = row; form.add(new JLabel("Copyright Year:"), c);
        c.gridx = 1; form.add(copyrightField, c);

        
        row++;
        c.gridx = 0; c.gridy = row; form.add(strandLabel, c);
        c.gridx = 1; form.add(strandField, c);
        c.gridx = 2; form.add(gradeLabel, c);
        c.gridx = 3; form.add(gradeField, c);

        row++;
        c.gridx = 0; c.gridy = row; form.add(quarterLabel, c);
        c.gridx = 1; form.add(quarterField, c);

        // move Remarks below Grade
        row++;
        c.gridx = 0; c.gridy = row; form.add(new JLabel("Remarks:"), c);
        c.gridx = 1; c.gridwidth = 3; form.add(remarksScroll, c); c.gridwidth = 1;

        // Photo display and upload (placed below Remarks for better flow)
        row++;
        c.fill = GridBagConstraints.NONE;
        c.weightx = 0;
        c.anchor = GridBagConstraints.WEST;
        // Keep both previews the exact same size and close together.
        Dimension photoPreviewSize = new Dimension(100, 150);
        photoPreview.setPreferredSize(photoPreviewSize);
        photoPreview.setMinimumSize(photoPreviewSize);
        photoPreview.setMaximumSize(photoPreviewSize);
        photoPreview.setHorizontalAlignment(SwingConstants.CENTER);
        photoPreview.setBorder(BorderFactory.createLineBorder(Color.GRAY));

        photoPreview2.setPreferredSize(photoPreviewSize);
        photoPreview2.setMinimumSize(photoPreviewSize);
        photoPreview2.setMaximumSize(photoPreviewSize);
        photoPreview2.setHorizontalAlignment(SwingConstants.CENTER);
        photoPreview2.setBorder(BorderFactory.createLineBorder(Color.GRAY));

        JPanel photoPreviews = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        JPanel photo1Box = new JPanel(new BorderLayout());
        photo1Box.setBorder(BorderFactory.createTitledBorder("Photo 1"));
        photo1Box.add(photoPreview, BorderLayout.CENTER);
        JPanel photo2Box = new JPanel(new BorderLayout());
        photo2Box.setBorder(BorderFactory.createTitledBorder("Photo 2"));
        photo2Box.add(photoPreview2, BorderLayout.CENTER);
        photoPreviews.add(photo1Box);
        photoPreviews.add(photo2Box);

        JButton uploadPhotoBtn = new JButton("Upload Photo");
        JButton deletePhotoBtn = new JButton("Delete Photo");
        JButton takePhotoBtn = new JButton("Take Photo");

        // Make the three action buttons the same width.
        Dimension dTake = takePhotoBtn.getPreferredSize();
        Dimension dUpload = uploadPhotoBtn.getPreferredSize();
        Dimension dDelete = deletePhotoBtn.getPreferredSize();
        int btnW = Math.max(dTake.width, Math.max(dUpload.width, dDelete.width));
        int btnH = Math.max(dTake.height, Math.max(dUpload.height, dDelete.height));
        Dimension btnSize = new Dimension(btnW, btnH);
        for (JButton b : new JButton[]{takePhotoBtn, uploadPhotoBtn, deletePhotoBtn}) {
            b.setPreferredSize(btnSize);
            b.setMinimumSize(btnSize);
            b.setMaximumSize(btnSize);
            b.setAlignmentX(Component.LEFT_ALIGNMENT);
        }

        // Buttons aligned vertically beside the previews.
        // Order: Take Photo -> Upload -> Delete
        JPanel photoBtns = new JPanel();
        photoBtns.setLayout(new BoxLayout(photoBtns, BoxLayout.Y_AXIS));

        int photoBtnGap = 6;

        photoBtns.add(takePhotoBtn);
        photoBtns.add(Box.createVerticalStrut(photoBtnGap));
        photoBtns.add(uploadPhotoBtn);
        photoBtns.add(Box.createVerticalStrut(photoBtnGap));
        photoBtns.add(deletePhotoBtn);

        JPanel photoRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        photoRow.add(photoPreviews);
        photoRow.add(photoBtns);

        c.gridx = 1;
        c.gridy = row;
        c.gridwidth = 3;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1.0;
        form.add(photoRow, c);
        c.gridwidth = 1;

        // Wrap form inside a titled control box so all Book INFO fields are grouped
        JPanel controlBox = new JPanel(new BorderLayout());
        controlBox.setBorder(BorderFactory.createTitledBorder("Book INFO: Bibliography Details"));

        // Improve font sizing and let GridBagLayout handle widths
        Font fieldFont = new Font(Font.SANS_SERIF, Font.PLAIN, 14);
        for (Component comp : form.getComponents()) {
            if (comp instanceof JLabel) {
                JLabel lbl = (JLabel) comp;
                lbl.setFont(fieldFont);
                lbl.setHorizontalAlignment(SwingConstants.RIGHT);
            } else if (comp instanceof JTextField) ((JTextField) comp).setFont(fieldFont);
            else if (comp instanceof JTextArea) {
                JTextArea ta = (JTextArea) comp;
                ta.setFont(fieldFont);
                ta.setLineWrap(true);
                ta.setWrapStyleWord(true);
                ta.setBorder(BorderFactory.createLineBorder(Color.GRAY));
            }
        }

        // Call Number parts are inside a panel, so style them explicitly.
        for (JTextField tf : new JTextField[]{callNo1, callNo2, callNo3, callNo4, callNo5}) {
            if (tf != null) tf.setFont(fieldFont);
        }

        JScrollPane formScroll = new JScrollPane(form);
        formScroll.setBorder(BorderFactory.createEmptyBorder());
        controlBox.add(formScroll, BorderLayout.CENTER);
        add(controlBox, BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.LEFT));

        saveToLabel.setVisible(false);
        saveToCombo.setVisible(false);
        saveToCombo.setToolTipText("Choose which SHS table to save into");
        saveToCombo.addActionListener(ev -> {
            String selected = saveToCombo.getSelectedItem() == null ? null : saveToCombo.getSelectedItem().toString();
            String table = shsTableForSelection(selected);
            setInsertTableName(table);
            if (onInsertTableChanged != null) onInsertTableChanged.accept(table);
        });

        JButton save = new JButton("Save");
        JButton clear = new JButton("Clear");
        JButton stickerPreviewBtn = new JButton("Sticker Preview");
        stickerPreviewBtn.setToolTipText("Sticker Preview");
        saveButton = save;

        btns.add(saveToLabel);
        btns.add(saveToCombo);
        btns.add(save);
        btns.add(clear);
        btns.add(stickerPreviewBtn);
        add(btns, BorderLayout.SOUTH);

        save.addActionListener(this::onSave);
        clear.addActionListener(e -> clearForm());
        uploadPhotoBtn.addActionListener(e -> {
            int slot = PhotoSlotPrompt.prompt(this, "Upload Photo");
            if (slot <= 0) return;

            JFileChooser fc = new JFileChooser();
            fc.setFileSelectionMode(JFileChooser.FILES_ONLY);
            int r = fc.showOpenDialog(this);
            if (r != JFileChooser.APPROVE_OPTION) return;

            File f = fc.getSelectedFile();
            try {
                BufferedImage img = ImageIO.read(f);
                if (img == null) return;
                byte[] bytes = Files.readAllBytes(f.toPath());

                if (slot == 1) {
                    photoFile = f;
                    currentPhotoBytes = bytes;
                    PhotoPreviewUtils.setCoverPreview(photoPreview, img, 100, 150);
                } else {
                    photoFile2 = f;
                    currentPhotoBytes2 = bytes;
                    PhotoPreviewUtils.setCoverPreview(photoPreview2, img, 100, 150);
                }
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Failed to load image: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        deletePhotoBtn.addActionListener(e -> {
            int slot = PhotoSlotPrompt.prompt(this, "Delete Photo");
            if (slot <= 0) return;

            if (slot == 1) {
                currentPhotoBytes = null;
                photoFile = null;
                photoPreview.setIcon(null);
            } else {
                currentPhotoBytes2 = null;
                photoFile2 = null;
                photoPreview2.setIcon(null);
            }
        });
        takePhotoBtn.addActionListener(e -> {
            WebcamCaptureDialog.CapturedPhoto captured = WebcamCaptureDialog.capture(this, photoPreview);
            if (captured == null) return;
            applyLoadedPhoto(null, captured.image, captured.jpegBytes);
        });

        stickerPreviewBtn.addActionListener(e -> StickerPreviewDialog.show(
            this,
            trimOrEmpty(accessionNo.getText()),
            new String[]{
                trimOrEmpty(callNo1.getText()),
                trimOrEmpty(callNo2.getText()),
                trimOrEmpty(callNo3.getText()),
                trimOrEmpty(callNo4.getText()),
                trimOrEmpty(callNo5.getText())
            },
            trimOrEmpty(copyrightField.getText())
        ));
        // default mode: show college/full fields
        setMode("COLLEGE");

        // Default insert table for new records (can be overridden by the host panel).
        setInsertTableName(null);

        // Initialize date field to current Philippine date by default and make it non-editable
        dateField.setText(LocalDate.now(ZoneId.of("Asia/Manila")).toString());
        dateField.setEditable(false);
        dateField.setFocusable(false);
        dateField.setToolTipText("Automatically set to current Philippine date (Asia/Manila)");
    }
    @Override
    public void addNotify() {
        super.addNotify();
        installDefaultButton();
    }

    private void installDefaultButton() {
        if (saveButton == null) return;
        JRootPane rootPane = SwingUtilities.getRootPane(this);
        if (rootPane != null) {
            rootPane.setDefaultButton(saveButton);
        }
    }

    private void onSave(ActionEvent e) {
        Accession a = new Accession();
        a.accessionId = editingAccessionId;
        String accNoText = accessionNo.getText().trim();
        // Validate accession number: required and must contain only digits and punctuation (no letters)
        if (accNoText.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Accession No is required and must contain only digits and punctuation.", "Validation", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (!accNoText.matches("[0-9\\p{Punct}]+")) {
            JOptionPane.showMessageDialog(this, "Accession No must contain only digits and punctuation (no letters).", "Validation", JOptionPane.ERROR_MESSAGE);
            return;
        }
        a.accessionNo = accNoText;
        a.location = locationField.getText().trim();
        a.subject = subjectField.getText().trim();
        a.callNo = buildCallNoFromParts();
        a.author = authorField.getText().trim();
        a.title = titleField.getText().trim();
        a.bibliography = bibliographyArea.getText().trim();

        try {
            if (!dateField.getText().trim().isEmpty()) a.dateReceived = LocalDate.parse(dateField.getText().trim());
        } catch (DateTimeParseException ex) {
            JOptionPane.showMessageDialog(this, "Invalid date format. Use yyyy-MM-dd", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        a.isbn = isbnField.getText().trim();
        a.copyright = copyrightField.getText().trim();

        // cataloging fields
        a.classNo = classNoField.getText().trim();
        a.edition = editionField.getText().trim();
        a.vols = volsField.getText().trim();
        String pagesText = pagesField.getText().trim();
        if (!pagesText.isEmpty()) {
            try {
                a.pages = Integer.parseInt(pagesText);
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Invalid pages number.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
        }
        a.sourceOfFund = sourceOfFundField.getText().trim();
        String priceText = priceField.getText().trim();
        if (!priceText.isEmpty()) {
            try {
                a.price = new BigDecimal(priceText);
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Invalid price.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
        }
        a.publisher = publisherField.getText().trim();
        String y = yearField.getText().trim();
        if (!y.isEmpty()) {
            try {
                a.pubYear = Integer.parseInt(y);
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Invalid year.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
        }
        a.remarks = remarksArea.getText().trim();

        // education level and course/strand/grade/quarter/penalty
        a.educationLevel = currentMode;
        a.strand = strandField.getText().trim();
        a.grade = gradeField.getText().trim();
        a.quarter = quarterField.getText().trim();
        String p = penaltyField.getText().trim();
        if (!p.isEmpty()) {
            try {
                a.penalty = new BigDecimal(p);
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Invalid penalty amount.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
        }

        // copies removed from UI

        a.photo = currentPhotoBytes;
        a.photo2 = currentPhotoBytes2;

        try {
            if (editingAccessionId != null) {
                dao.updateInTable(editingTableName, a);
                JOptionPane.showMessageDialog(this, "Updated accession record.", "Updated", JOptionPane.INFORMATION_MESSAGE);
            } else {
                if (insertTableName == null || insertTableName.isBlank()) {
                    dao.insert(a);
                } else {
                    dao.insertInTable(insertTableName, a);
                }
                JOptionPane.showMessageDialog(this, "Saved accession record.", "Saved", JOptionPane.INFORMATION_MESSAGE);
            }
            // Only clear the form when adding a NEW record.
            // In Edit Bibliography, keep the fields so the user can continue editing.
            if (editingAccessionId == null) {
                clearForm();
                // create notifications for admins and the creating user
                try {
                    String creator = UserContext.getCurrentUsername();
                    String accNo = a.accessionNo;
                    String title = a.title == null ? "(no title)" : a.title;
                    String msg = "New book added: " + title + (accNo == null ? "" : " (" + accNo + ")");
                    new NotificationDao().insertForAdminsAndUser(creator, msg, accNo);
                } catch (Exception ignore) {}
            }
            // Notify other screens (e.g., Reports) to refresh.
            AppEvents.fireAccessionChanged();
            // Also navigate to Reports so the user sees the new record in reports view.
            try {
                String targetTable = insertTableName != null && !insertTableName.isBlank() ? insertTableName
                        : (editingTableName != null && !editingTableName.isBlank() ? editingTableName : "accession_records");
                String accNo = a.accessionNo == null ? "" : a.accessionNo.trim();
                if (!accNo.isEmpty()) AppEvents.fireNavigate("Reports:" + targetTable + ":" + accNo);
                else AppEvents.fireNavigate("Reports:" + targetTable);
            } catch (Exception ignore) {}
            if (onSavedCallback != null) onSavedCallback.run();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error saving accession: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            ex.printStackTrace();
        }
    }

    private boolean hasPhoto1() {
        return currentPhotoBytes != null && currentPhotoBytes.length > 0;
    }

    /**
     * For "Take Photo": if Photo 1 is already set, place the new image into Photo 2.
     * Returns the slot used (1 or 2).
     */
    private int applyLoadedPhoto(File sourceFile, BufferedImage img, byte[] bytes) {
        if (!hasPhoto1()) {
            photoFile = sourceFile;
            currentPhotoBytes = bytes;
            PhotoPreviewUtils.setCoverPreview(photoPreview, img, 100, 150);
            return 1;
        }

        photoFile2 = sourceFile;
        currentPhotoBytes2 = bytes;
        PhotoPreviewUtils.setCoverPreview(photoPreview2, img, 100, 150);
        return 2;
    }

    private void clearForm() {
        AccessionFormClearer.clear(
                () -> {
                    editingAccessionId = null;
                    editingTableName = null;
                },
                () -> setCallNoPartsFromString(null),
                new JTextComponent[]{
                        accessionNo,
                        dateField,
                        locationField,
                        subjectField,
                    authorField,
                    bibliographyArea,
                        titleField,
                        classNoField,
                        editionField,
                        volsField,
                        pagesField,
                        sourceOfFundField,
                        priceField,
                        publisherField,
                        yearField,
                        isbnField,
                        copyrightField,
                        penaltyField,
                        strandField,
                        gradeField,
                        quarterField,
                        remarksArea
                },
                new JLabel[]{photoPreview, photoPreview2},
                () -> {
                    photoFile = null;
                    photoFile2 = null;
                    currentPhotoBytes = null;
                    currentPhotoBytes2 = null;
                }
        );

        // After clearing, default the date field to the current Philippine date
        dateField.setText(LocalDate.now(ZoneId.of("Asia/Manila")).toString());
        dateField.setEditable(false);
        dateField.setFocusable(false);
    }

    public void loadAccessionForEdit(Accession a) {
        loadAccessionForEdit(null, a);
    }

    public void loadAccessionForEdit(String tableName, Accession a) {
        if (a == null) return;

        editingAccessionId = a.accessionId;
        editingTableName = tableName;

        accessionNo.setText(a.accessionNo == null ? "" : a.accessionNo);
        dateField.setText(a.dateReceived == null ? "" : a.dateReceived.toString());
        locationField.setText(a.location == null ? "" : a.location);
        subjectField.setText(a.subject == null ? "" : a.subject);
        setCallNoPartsFromString(a.callNo);
        authorField.setText(a.author == null ? "" : a.author);
        titleField.setText(a.title == null ? "" : a.title);
        bibliographyArea.setText(a.bibliography == null ? "" : a.bibliography);

        classNoField.setText(a.classNo == null ? "" : a.classNo);
        editionField.setText(a.edition == null ? "" : a.edition);
        volsField.setText(a.vols == null ? "" : a.vols);
        pagesField.setText(a.pages == null ? "" : String.valueOf(a.pages));
        sourceOfFundField.setText(a.sourceOfFund == null ? "" : a.sourceOfFund);
        priceField.setText(a.price == null ? "" : a.price.toPlainString());
        publisherField.setText(a.publisher == null ? "" : a.publisher);
        yearField.setText(a.pubYear == null ? "" : String.valueOf(a.pubYear));
        isbnField.setText(a.isbn == null ? "" : a.isbn);
        copyrightField.setText(a.copyright == null ? "" : a.copyright);
        remarksArea.setText(a.remarks == null ? "" : a.remarks);

        strandField.setText(a.strand == null ? "" : a.strand);
        gradeField.setText(a.grade == null ? "" : a.grade);
        quarterField.setText(a.quarter == null ? "" : a.quarter);
        penaltyField.setText(a.penalty == null ? "" : a.penalty.toPlainString());

        // set mode based on stored education level (defaults to COLLEGE)
        setMode(a.educationLevel == null ? "COLLEGE" : a.educationLevel);

        // Editing uses the original table; don't allow changing insert target.
        saveToLabel.setVisible(false);
        saveToCombo.setVisible(false);

        // Load photo lazily (do not load photo bytes in list queries)
        try {
            if (a.accessionId != null) {
                byte[][] photos = dao.findPhotosByIdFromTable(tableName, a.accessionId);
                currentPhotoBytes = photos == null ? null : photos[0];
                currentPhotoBytes2 = photos == null ? null : photos[1];
            } else {
                currentPhotoBytes = null;
                currentPhotoBytes2 = null;
            }

            if (currentPhotoBytes != null && currentPhotoBytes.length > 0) {
                BufferedImage img = ImageIO.read(new ByteArrayInputStream(currentPhotoBytes));
                if (img != null) {
                    PhotoPreviewUtils.setCoverPreview(photoPreview, img, 100, 150);
                } else {
                    photoPreview.setIcon(null);
                }
            } else {
                photoPreview.setIcon(null);
            }

            if (currentPhotoBytes2 != null && currentPhotoBytes2.length > 0) {
                BufferedImage img2 = ImageIO.read(new ByteArrayInputStream(currentPhotoBytes2));
                if (img2 != null) {
                    PhotoPreviewUtils.setCoverPreview(photoPreview2, img2, 100, 150);
                } else {
                    photoPreview2.setIcon(null);
                }
            } else {
                photoPreview2.setIcon(null);
            }
        } catch (Exception ex) {
            // If the DB isn't migrated yet, or photo data is invalid, keep UI usable.
            photoPreview.setIcon(null);
            currentPhotoBytes = null;
            photoPreview2.setIcon(null);
            currentPhotoBytes2 = null;
        }
    }

    /**
     * Set display mode. "COLLEGE" shows full book info and course fields.
     * "SENIOR_HIGH" hides detailed book info and shows strand/grade instead.
     */
    public void setMode(String mode) {
        this.currentMode = mode == null ? "COLLEGE" : mode.toUpperCase();
        boolean college = "COLLEGE".equalsIgnoreCase(mode);

        boolean seniorHigh = !college;
        // Only show the table selector for Senior High, and only when NOT editing.
        boolean showSaveTo = seniorHigh && editingAccessionId == null;
        saveToLabel.setVisible(showSaveTo);
        saveToCombo.setVisible(showSaveTo);
        if (showSaveTo) {
            // Ensure insertTableName matches current selection.
            String selected = saveToCombo.getSelectedItem() == null ? null : saveToCombo.getSelectedItem().toString();
            String table = shsTableForSelection(selected);
            setInsertTableName(table);
            if (onInsertTableChanged != null) onInsertTableChanged.accept(table);
        }

        // Book info visible only for college
        // Show call/author/title for both modes (Senior High also needs full book info)
        if (callNoPanel != null) callNoPanel.setVisible(true);
        authorField.setVisible(true);
        titleField.setVisible(true);

        // Cataloging extras visible for both, but course for college, strand/grade for SH
        classNoField.setVisible(true);
        editionField.setVisible(true);
        volsField.setVisible(true);
        pagesField.setVisible(true);
        sourceOfFundField.setVisible(true);
        priceField.setVisible(true);
        publisherField.setVisible(true);
        yearField.setVisible(true);
        // Penalty visible in both modes
        penaltyField.setVisible(true);
        penaltyLabel.setVisible(true);
        // remarks area always visible
        remarksScroll.setVisible(true);
        // Course field should be available for both College and Senior High
        // courseField.setVisible(true);
        strandField.setVisible(!college);
        gradeField.setVisible(!college);
        quarterField.setVisible(!college);

        // Also hide the corresponding labels when in COLLEGE mode
        strandLabel.setVisible(!college);
        gradeLabel.setVisible(!college);
        quarterLabel.setVisible(!college);

        revalidate();
        repaint();
    }

    private static String trimOrEmpty(String s) {
        return s == null ? "" : s.trim();
    }

    private String buildCallNoFromParts() {
        String[] parts = new String[]{
            trimOrEmpty(callNo1.getText()),
            trimOrEmpty(callNo2.getText()),
            trimOrEmpty(callNo3.getText()),
            trimOrEmpty(callNo4.getText()),
            trimOrEmpty(callNo5.getText())
        };

        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(p);
        }
        return sb.toString().trim();
    }

    private void setCallNoPartsFromString(String callNo) {
        String raw = callNo == null ? "" : callNo.trim();
        String[] tokens = raw.isEmpty() ? new String[0] : raw.split("\\s+");

        String p1 = tokens.length > 0 ? tokens[0] : "";
        String p2 = tokens.length > 1 ? tokens[1] : "";
        String p3 = tokens.length > 2 ? tokens[2] : "";
        String p4 = tokens.length > 3 ? tokens[3] : "";

        StringBuilder p5 = new StringBuilder();
        if (tokens.length > 4) {
            for (int i = 4; i < tokens.length; i++) {
                if (tokens[i] == null || tokens[i].isEmpty()) continue;
                if (p5.length() > 0) p5.append(' ');
                p5.append(tokens[i]);
            }
        }

        callNo1.setText(p1);
        callNo2.setText(p2);
        callNo3.setText(p3);
        callNo4.setText(p4);
        callNo5.setText(p5.toString());
    }
}
