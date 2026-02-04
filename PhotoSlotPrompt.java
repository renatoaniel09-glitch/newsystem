package com.library;

import javax.swing.*;
import java.awt.*;

final class PhotoSlotPrompt {
    private PhotoSlotPrompt() {
    }

    /**
     * Prompts the user to choose which photo slot to use.
     *
     * @return 1 for Photo 1, 2 for Photo 2, 0 if cancelled/closed.
     */
    static int prompt(Component parent, String actionTitle) {
        Object[] options = new Object[]{"Photo 1", "Photo 2"};
        int r = JOptionPane.showOptionDialog(
                parent,
                "Choose which photo slot to use:",
                actionTitle,
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null,
                options,
                options[0]
        );
        if (r == 0) return 1;
        if (r == 1) return 2;
        return 0;
    }
}
