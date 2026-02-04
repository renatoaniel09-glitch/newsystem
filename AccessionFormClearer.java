package com.library;

import javax.swing.*;
import javax.swing.text.JTextComponent;

final class AccessionFormClearer {
    private AccessionFormClearer() {
    }

    static void clear(
            Runnable resetEditingState,
            Runnable resetCallNoParts,
            JTextComponent[] textComponentsToClear,
            JLabel[] iconLabelsToClear,
            Runnable resetPhotoState
    ) {
        if (resetEditingState != null) {
            resetEditingState.run();
        }

        if (textComponentsToClear != null) {
            for (JTextComponent tc : textComponentsToClear) {
                if (tc == null) continue;
                tc.setText("");
            }
        }

        if (resetCallNoParts != null) {
            resetCallNoParts.run();
        }

        if (iconLabelsToClear != null) {
            for (JLabel lbl : iconLabelsToClear) {
                if (lbl == null) continue;
                lbl.setIcon(null);
            }
        }

        if (resetPhotoState != null) {
            resetPhotoState.run();
        }
    }
}
