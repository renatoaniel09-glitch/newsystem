package com.library;

public class TermsAndConditions {
    public static String getHtml() {
        return "<html><body style='font-family: Sans-Serif; font-size:12pt; text-align:center;'>" +
            "<h2>Library System - Terms of Use</h2>" +
                "<div style='display:inline-block; text-align:left; max-width:560px; padding: 0 12px;'>" +
                "<p><b>For Librarian/Staff:</b> Please read and explain these terms before proceeding.</p>" +
                "<ol>" +
                "<li>This system is for authorized academic use only.</li>" +
                "<li>Verify that the correct user/account is logged in before processing any transaction.</li>" +
                "<li>For borrowing transactions, ensure the borrower presents a valid ID according to library policy.</li>" +
                "<li>Borrowed items must be returned by the due date to avoid fines.</li>" +
                "<li>Fines and penalties may apply for late, lost, or damaged items based on current policy.</li>" +
                "<li>Personal data is used only for library operations and handled according to applicable privacy rules/policy.</li>" +
                "<li>Do not bypass security or administrative functions.</li>" +
                "<li>The library/system administrators may update these terms at any time.</li>" +
                "</ol>" +
                "<p style='text-align:center; margin-top:12px;'>By clicking <b>Accept</b>, you confirm you have read (and explained when applicable) these terms and agree to follow them.</p>" +
                "</div></body></html>";
    }

    public static String getPlainText() {
        return "Library System - Terms of Use\n\n" +
                "For Librarian/Staff: Please read and explain these terms before proceeding.\n\n" +
                "1. This system is for authorized academic use only.\n" +
                "2. Verify that the correct user/account is logged in before processing any transaction.\n" +
                "3. For borrowing transactions, ensure the borrower presents a valid ID according to library policy.\n" +
                "4. Borrowed items must be returned by the due date to avoid fines.\n" +
                "5. Fines and penalties may apply for late, lost, or damaged items based on current policy.\n" +
                "6. Personal data is used only for library operations and handled according to applicable privacy rules/policy.\n" +
                "7. Do not bypass security or administrative functions.\n" +
                "8. The library/system administrators may update these terms at any time.\n\n" +
                "By clicking 'Accept', you confirm you have read (and explained when applicable) these terms and agree to follow them.";
    }
}
