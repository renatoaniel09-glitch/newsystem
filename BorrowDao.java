package com.library;

import java.sql.*;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

public class BorrowDao {
    private final String url = DbConfig.getUrl();
    private final String user = DbConfig.getUser();
    private final String pass = DbConfig.getPassword();

    private static final int LOGIN_TIMEOUT_SECONDS = 5;

    public BorrowDao() {
        try {
            DriverManager.setLoginTimeout(LOGIN_TIMEOUT_SECONDS);
        } catch (Exception ignore) {
            // best-effort
        }
        try {
            Class.forName("org.postgresql.Driver");
        } catch (ClassNotFoundException e) {
            // driver missing
        }
    }

    public long createBorrowTransaction(
            String borrowerId,
            String borrowerName,
            String borrowerAddress,
            String borrowerContactNo,
            String borrowerEmail,
            String borrowerType,
            LocalDate borrowDate,
            LocalDate dueDate,
            int loanDays,
            List<BorrowItemInput> items
    ) throws SQLException {
        if (borrowerName == null || borrowerName.trim().isEmpty()) {
            throw new SQLException("Borrower name is required.");
        }
        if (borrowDate == null) {
            throw new SQLException("Borrow date is required.");
        }
        if (dueDate == null) {
            throw new SQLException("Due date is required.");
        }
        if (items == null || items.isEmpty()) {
            throw new SQLException("At least one borrowed item is required.");
        }
        if (loanDays <= 0) {
            throw new SQLException("Borrow duration (days) must be at least 1.");
        }

        try (Connection c = DriverManager.getConnection(url, user, pass)) {
            c.setAutoCommit(false);
            try {
                ensureSchema(c);
                long borrowId = insertTransaction(
                    c,
                    borrowerId,
                    borrowerName,
                    borrowerAddress,
                    borrowerContactNo,
                    borrowerEmail,
                    borrowerType,
                    borrowDate,
                    dueDate,
                    loanDays
                );
                insertItems(c, borrowId, items);
                c.commit();
                // best-effort audit record for create borrow transaction
                try {
                    String details = borrowerName == null ? null : borrowerName;
                    new AuditDao().insert("system", "create_borrow_transaction", "borrow_transaction", String.valueOf(borrowId), details);
                } catch (Exception ignore) {}
                return borrowId;
            } catch (SQLException ex) {
                try {
                    c.rollback();
                } catch (SQLException ignore) {
                    // ignore rollback failure
                }
                throw ex;
            } finally {
                try {
                    c.setAutoCommit(true);
                } catch (SQLException ignore) {
                    // ignore
                }
            }
        }
    }

    public List<BorrowTransactionSummary> listRecentTransactions(int limit) throws SQLException {
        int safeLimit = limit <= 0 ? 25 : Math.min(limit, 500);
        try (Connection c = DriverManager.getConnection(url, user, pass)) {
            ensureSchema(c);
            String sql = "SELECT bt.borrow_id, bt.borrower_id, bt.borrower_name, bt.borrower_type, bt.borrow_date, bt.due_date, bt.created_at, " +
                    "COUNT(bi.borrow_item_id) AS item_count, " +
                    "SUM(CASE WHEN bi.returned_at IS NOT NULL THEN 1 ELSE 0 END) AS returned_count, " +
                    "SUM(CASE WHEN bi.borrow_item_id IS NOT NULL AND bi.returned_at IS NULL THEN 1 ELSE 0 END) AS open_item_count, " +
                    "SUM(CASE WHEN bi.borrow_item_id IS NOT NULL AND bi.returned_at IS NULL AND bi.due_date < CURRENT_DATE THEN 1 ELSE 0 END) AS overdue_open_count, " +
                    "SUM(CASE WHEN bi.borrow_item_id IS NOT NULL AND bi.returned_at IS NULL AND bi.due_date >= CURRENT_DATE AND bi.due_date <= (CURRENT_DATE + INTERVAL '3 day') THEN 1 ELSE 0 END) AS due_soon_open_count, " +
                    "MIN(CASE WHEN bi.borrow_item_id IS NOT NULL AND bi.returned_at IS NULL THEN bi.due_date ELSE NULL END) AS min_open_due_date " +
                    "FROM borrow_transactions bt " +
                    "LEFT JOIN borrow_items bi ON bi.borrow_id = bt.borrow_id " +
                    "GROUP BY bt.borrow_id " +
                    "ORDER BY bt.borrow_id DESC " +
                    "LIMIT ?";

            List<BorrowTransactionSummary> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, safeLimit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        BorrowTransactionSummary s = new BorrowTransactionSummary();
                        s.borrowId = rs.getLong("borrow_id");
                        s.borrowerId = rs.getString("borrower_id");
                        s.borrowerName = rs.getString("borrower_name");
                        s.borrowerType = rs.getString("borrower_type");
                        Date bd = rs.getDate("borrow_date");
                        s.borrowDate = bd == null ? null : bd.toLocalDate();
                        Date dd = rs.getDate("due_date");
                        s.dueDate = dd == null ? null : dd.toLocalDate();
                        Timestamp created = rs.getTimestamp("created_at");
                        s.createdAt = created == null ? null : created.toInstant().atOffset(OffsetDateTime.now().getOffset());
                        s.itemCount = rs.getInt("item_count");
                        int rc = rs.getInt("returned_count");
                        s.returnedCount = rs.wasNull() ? 0 : rc;

                        int oc = rs.getInt("open_item_count");
                        s.openItemCount = rs.wasNull() ? 0 : oc;

                        int overdue = rs.getInt("overdue_open_count");
                        s.overdueOpenCount = rs.wasNull() ? 0 : overdue;

                        int dueSoon = rs.getInt("due_soon_open_count");
                        s.dueSoonOpenCount = rs.wasNull() ? 0 : dueSoon;

                        Date mod = rs.getDate("min_open_due_date");
                        s.minOpenDueDate = mod == null ? null : mod.toLocalDate();

                        out.add(s);
                    }
                }
            }
            return out;
        }
    }

    public BorrowTransactionDetails getBorrowDetails(long borrowId) throws SQLException {
        if (borrowId <= 0) throw new SQLException("Invalid borrow_id.");

        try (Connection c = DriverManager.getConnection(url, user, pass)) {
            ensureSchema(c);

            BorrowTransactionDetails details = new BorrowTransactionDetails();
            String txSql = "SELECT borrow_id, borrower_id, borrower_name, borrower_address, borrower_contact_no, borrower_email, borrower_type, borrow_date, due_date, loan_days, created_at " +
                    "FROM borrow_transactions WHERE borrow_id = ?";
            try (PreparedStatement ps = c.prepareStatement(txSql)) {
                ps.setLong(1, borrowId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new SQLException("Borrow transaction not found: " + borrowId);
                    }
                    details.borrowId = rs.getLong("borrow_id");
                    details.borrowerId = rs.getString("borrower_id");
                    details.borrowerName = rs.getString("borrower_name");
                    details.borrowerAddress = rs.getString("borrower_address");
                    details.borrowerContactNo = rs.getString("borrower_contact_no");
                    details.borrowerEmail = rs.getString("borrower_email");
                    details.borrowerType = rs.getString("borrower_type");
                    Date bd = rs.getDate("borrow_date");
                    details.borrowDate = bd == null ? null : bd.toLocalDate();
                    Date dd = rs.getDate("due_date");
                    details.dueDate = dd == null ? null : dd.toLocalDate();
                    int ld = rs.getInt("loan_days");
                    details.loanDays = rs.wasNull() ? null : ld;
                    Timestamp created = rs.getTimestamp("created_at");
                    details.createdAt = created == null ? null : created.toInstant().atOffset(OffsetDateTime.now().getOffset());
                }
            }

                    String itemsSql = "SELECT borrow_item_id, source_table, accession_id, accession_no, title, author, due_date, returned_at, return_notes " +
                        ", fee_amount, fee_paid_at, fee_paid_by, status, remarks " +
                        "FROM borrow_items WHERE borrow_id = ? ORDER BY borrow_item_id ASC";
            details.items = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(itemsSql)) {
                ps.setLong(1, borrowId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        BorrowItemRecord it = new BorrowItemRecord();
                        it.borrowItemId = rs.getLong("borrow_item_id");
                        it.sourceTable = rs.getString("source_table");

                        int accId = rs.getInt("accession_id");
                        it.accessionId = rs.wasNull() ? null : accId;

                        it.accessionNo = rs.getString("accession_no");
                        it.title = rs.getString("title");
                        it.author = rs.getString("author");

                        Date dd = rs.getDate("due_date");
                        it.dueDate = dd == null ? null : dd.toLocalDate();

                        Timestamp ra = rs.getTimestamp("returned_at");
                        it.returnedAt = ra == null ? null : ra.toInstant().atOffset(OffsetDateTime.now().getOffset());
                        it.returnNotes = rs.getString("return_notes");
                        java.math.BigDecimal fee = rs.getBigDecimal("fee_amount");
                        it.feeAmount = fee == null ? null : fee;
                        Timestamp fp = rs.getTimestamp("fee_paid_at");
                        it.feePaidAt = fp == null ? null : fp.toInstant().atOffset(OffsetDateTime.now().getOffset());
                        it.feePaidBy = rs.getString("fee_paid_by");
                        it.status = rs.getString("status");
                        it.remarks = rs.getString("remarks");

                        details.items.add(it);
                    }
                }
            }

            return details;
        }
    }

    /**
     * Marks a borrow item as returned (or records a status like Lost/Damaged) by setting returned_at and return_notes.
     * Returns number of rows updated.
     */
    public int updateReturnForBorrowItem(long borrowItemId, String status, String notes) throws SQLException {
        String sql = "UPDATE borrow_items SET returned_at = NOW(), status = ?, return_notes = ?, remarks = ? WHERE borrow_item_id = ?";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, status == null ? null : status.trim());
            ps.setString(2, notes == null ? null : notes.trim());
            ps.setString(3, notes == null ? null : notes.trim());
            ps.setLong(4, borrowItemId);
            return ps.executeUpdate();
        }
    }

    /**
     * Records a fee for the borrow item. If markPaid is true, also sets fee_paid_at = NOW().
     */
    public int recordFeeForBorrowItem(long borrowItemId, java.math.BigDecimal amount, boolean markPaid, String paidBy) throws SQLException {
        String sql = "UPDATE borrow_items SET fee_amount = ?, fee_paid_at = (CASE WHEN ? THEN NOW() ELSE fee_paid_at END), fee_paid_by = ? WHERE borrow_item_id = ?";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            if (amount == null) ps.setNull(1, java.sql.Types.NUMERIC); else ps.setBigDecimal(1, amount);
            ps.setBoolean(2, markPaid);
            ps.setString(3, paidBy == null ? null : paidBy.trim());
            ps.setLong(4, borrowItemId);
            return ps.executeUpdate();
        }
    }

    private void ensureSchema(Connection c) throws SQLException {
        // Creates tables/indexes if they don't exist yet (safe to run multiple times).
        try (Statement s = c.createStatement()) {
            s.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS borrow_transactions (" +
                            "borrow_id BIGSERIAL PRIMARY KEY," +
                            "borrower_id VARCHAR(100)," +
                            "borrower_name VARCHAR(300) NOT NULL," +
                    "borrower_address VARCHAR(500)," +
                    "borrower_contact_no VARCHAR(100)," +
                    "borrower_email VARCHAR(200)," +
                            "borrower_type VARCHAR(50)," +
                            "borrow_date DATE NOT NULL DEFAULT CURRENT_DATE," +
                            "due_date DATE NOT NULL," +
                    "loan_days INTEGER," +
                            "created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()" +
                            ")"
            );

            // Backfill columns for existing databases created before these fields existed.
            s.executeUpdate("ALTER TABLE borrow_transactions ADD COLUMN IF NOT EXISTS borrower_address VARCHAR(500)");
            s.executeUpdate("ALTER TABLE borrow_transactions ADD COLUMN IF NOT EXISTS borrower_contact_no VARCHAR(100)");
            s.executeUpdate("ALTER TABLE borrow_transactions ADD COLUMN IF NOT EXISTS borrower_email VARCHAR(200)");
            s.executeUpdate("ALTER TABLE borrow_transactions ADD COLUMN IF NOT EXISTS loan_days INTEGER");

            s.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS borrow_items (" +
                            "borrow_item_id BIGSERIAL PRIMARY KEY," +
                            "borrow_id BIGINT NOT NULL REFERENCES borrow_transactions(borrow_id) ON DELETE CASCADE," +
                            "source_table VARCHAR(120)," +
                            "accession_id INTEGER," +
                            "accession_no VARCHAR(100)," +
                            "title VARCHAR(1000)," +
                            "author VARCHAR(500)," +
                        "due_date DATE NOT NULL," +
                        "returned_at TIMESTAMPTZ," +
                        "return_notes TEXT," +
                        "fee_amount NUMERIC," +
                        "fee_paid_at TIMESTAMPTZ," +
                        "fee_paid_by VARCHAR(200)" +
                        ")"
            );

                // Backfill fee columns for older databases
                s.executeUpdate("ALTER TABLE borrow_items ADD COLUMN IF NOT EXISTS fee_amount NUMERIC");
                s.executeUpdate("ALTER TABLE borrow_items ADD COLUMN IF NOT EXISTS fee_paid_at TIMESTAMPTZ");
                s.executeUpdate("ALTER TABLE borrow_items ADD COLUMN IF NOT EXISTS fee_paid_by VARCHAR(200)");
                s.executeUpdate("ALTER TABLE borrow_items ADD COLUMN IF NOT EXISTS status VARCHAR(50) DEFAULT 'Borrowed'");
                s.executeUpdate("ALTER TABLE borrow_items ADD COLUMN IF NOT EXISTS remarks TEXT");

            s.executeUpdate("CREATE INDEX IF NOT EXISTS idx_borrow_transactions_borrower_name ON borrow_transactions(borrower_name)");
            s.executeUpdate("CREATE INDEX IF NOT EXISTS idx_borrow_items_borrow_id ON borrow_items(borrow_id)");

            // payments table for recording receipts/payments against a borrow item
            s.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS borrow_payments (" +
                            "payment_id BIGSERIAL PRIMARY KEY," +
                            "borrow_item_id BIGINT NOT NULL REFERENCES borrow_items(borrow_item_id) ON DELETE CASCADE," +
                            "amount NUMERIC NOT NULL," +
                            "paid_at TIMESTAMPTZ NOT NULL DEFAULT NOW()," +
                            "paid_by VARCHAR(200)" +
                            ")"
            );
            s.executeUpdate("CREATE INDEX IF NOT EXISTS idx_borrow_payments_item_id ON borrow_payments(borrow_item_id)");
        }
    }

    /**
     * Computes penalty for a borrow_item based on per-day fee. Does not persist.
     * Returns zero or positive BigDecimal.
     */
    public java.math.BigDecimal computePenaltyForBorrowItem(long borrowItemId, java.math.BigDecimal perDayFee) throws SQLException {
        if (perDayFee == null) perDayFee = java.math.BigDecimal.ZERO;
        String sql = "SELECT due_date, returned_at FROM borrow_items WHERE borrow_item_id = ?";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, borrowItemId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return java.math.BigDecimal.ZERO;
                Date due = rs.getDate("due_date");
                Timestamp ret = rs.getTimestamp("returned_at");
                java.time.LocalDate dueDate = due == null ? null : due.toLocalDate();
                java.time.LocalDate refDate = (ret == null) ? java.time.LocalDate.now() : ret.toLocalDateTime().toLocalDate();
                if (dueDate == null) return java.math.BigDecimal.ZERO;
                long days = java.time.temporal.ChronoUnit.DAYS.between(dueDate, refDate);
                if (days <= 0) return java.math.BigDecimal.ZERO;
                return perDayFee.multiply(new java.math.BigDecimal(days));
            }
        }
    }

    /**
     * Records a payment (receipt) for a borrow item and marks the fee as paid.
     */
    public int recordPaymentForBorrowItem(long borrowItemId, java.math.BigDecimal amount, String paidBy) throws SQLException {
        String insert = "INSERT INTO borrow_payments (borrow_item_id, amount, paid_by) VALUES (?,?,?)";
        try (Connection c = DriverManager.getConnection(url, user, pass)) {
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement(insert)) {
                ps.setLong(1, borrowItemId);
                ps.setBigDecimal(2, amount == null ? java.math.BigDecimal.ZERO : amount);
                ps.setString(3, paidBy == null ? null : paidBy.trim());
                ps.executeUpdate();
            }

            // Do NOT modify fee_amount when recording a payment. Keep fee_amount as the charged amount
            // and use borrow_payments to track settled amounts. Set fee_paid_at/fee_paid_by only when
            // total payments for the item cover the fee_amount.
            String sumPaySql = "SELECT COALESCE(SUM(amount),0) FROM borrow_payments WHERE borrow_item_id = ?";
            java.math.BigDecimal totalPaid = java.math.BigDecimal.ZERO;
            try (PreparedStatement ps = c.prepareStatement(sumPaySql)) {
                ps.setLong(1, borrowItemId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) totalPaid = rs.getBigDecimal(1) == null ? java.math.BigDecimal.ZERO : rs.getBigDecimal(1);
                }
            }

            String feeSql = "SELECT COALESCE(fee_amount,0) FROM borrow_items WHERE borrow_item_id = ?";
            java.math.BigDecimal feeAmount = java.math.BigDecimal.ZERO;
            try (PreparedStatement ps = c.prepareStatement(feeSql)) {
                ps.setLong(1, borrowItemId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) feeAmount = rs.getBigDecimal(1) == null ? java.math.BigDecimal.ZERO : rs.getBigDecimal(1);
                }
            }

            if (feeAmount.compareTo(java.math.BigDecimal.ZERO) > 0 && totalPaid.compareTo(feeAmount) >= 0) {
                String updPaid = "UPDATE borrow_items SET fee_paid_at = NOW(), fee_paid_by = ? WHERE borrow_item_id = ?";
                try (PreparedStatement ps2 = c.prepareStatement(updPaid)) {
                    ps2.setString(1, paidBy == null ? null : paidBy.trim());
                    ps2.setLong(2, borrowItemId);
                    ps2.executeUpdate();
                }
            }

            c.commit();
            return 1;
        }
    }

    /**
     * Payment record structure for borrow_payments.
     */
    public static class BorrowPaymentRecord {
        public long paymentId;
        public long borrowItemId;
        public java.math.BigDecimal amount;
        public OffsetDateTime paidAt;
        public String paidBy;
    }

    public static class OverdueBorrowerRecord {
        public String borrowerId;
        public String borrowerName;
        public int overdueCount;
        public java.math.BigDecimal outstanding;
    }

    public static class RecentPaymentRecord {
        public long paymentId;
        public long borrowItemId;
        public java.math.BigDecimal amount;
        public OffsetDateTime paidAt;
        public String paidBy;
        public String accessionNo;
        public String title;
    }

    /**
     * Returns payment history for a borrow item.
     */
    public java.util.List<BorrowPaymentRecord> getPaymentsForBorrowItem(long borrowItemId) throws SQLException {
        String sql = "SELECT payment_id, borrow_item_id, amount, paid_at, paid_by FROM borrow_payments WHERE borrow_item_id = ? ORDER BY paid_at DESC";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, borrowItemId);
            try (ResultSet rs = ps.executeQuery()) {
                java.util.List<BorrowPaymentRecord> out = new java.util.ArrayList<>();
                while (rs.next()) {
                    BorrowPaymentRecord r = new BorrowPaymentRecord();
                    r.paymentId = rs.getLong("payment_id");
                    r.borrowItemId = rs.getLong("borrow_item_id");
                    r.amount = rs.getBigDecimal("amount");
                    Timestamp t = rs.getTimestamp("paid_at");
                    r.paidAt = t == null ? null : t.toInstant().atOffset(OffsetDateTime.now().getOffset());
                    r.paidBy = rs.getString("paid_by");
                    out.add(r);
                }
                return out;
            }
        }
    }

    /**
     * Top overdue borrowers (by count of overdue open items).
     */
    public java.util.List<OverdueBorrowerRecord> getTopOverdueBorrowers(int limit) throws SQLException {
        int safe = limit <= 0 ? 5 : Math.min(limit, 100);
        String sql = "SELECT bt.borrower_id, bt.borrower_name, COUNT(*) AS overdue_count, COALESCE(SUM(bi.fee_amount),0) - COALESCE(SUM(bp.amount),0) AS outstanding " +
                "FROM borrow_transactions bt " +
                "JOIN borrow_items bi ON bi.borrow_id = bt.borrow_id " +
                "LEFT JOIN borrow_payments bp ON bp.borrow_item_id = bi.borrow_item_id " +
                "WHERE bi.returned_at IS NULL AND bi.due_date < CURRENT_DATE " +
                "GROUP BY bt.borrower_id, bt.borrower_name " +
                "ORDER BY overdue_count DESC " +
                "LIMIT ?";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, safe);
            try (ResultSet rs = ps.executeQuery()) {
                java.util.List<OverdueBorrowerRecord> out = new java.util.ArrayList<>();
                while (rs.next()) {
                    OverdueBorrowerRecord r = new OverdueBorrowerRecord();
                    r.borrowerId = rs.getString("borrower_id");
                    r.borrowerName = rs.getString("borrower_name");
                    r.overdueCount = rs.getInt("overdue_count");
                    r.outstanding = rs.getBigDecimal("outstanding");
                    if (r.outstanding == null) r.outstanding = java.math.BigDecimal.ZERO;
                    out.add(r);
                }
                return out;
            }
        }
    }

    /**
     * Recent payments with optional item info.
     */
    public java.util.List<RecentPaymentRecord> getRecentPayments(int limit) throws SQLException {
        int safe = limit <= 0 ? 10 : Math.min(limit, 500);
        String sql = "SELECT p.payment_id, p.borrow_item_id, p.amount, p.paid_at, p.paid_by, bi.accession_no, bi.title " +
                "FROM borrow_payments p LEFT JOIN borrow_items bi ON p.borrow_item_id = bi.borrow_item_id " +
                "ORDER BY p.paid_at DESC LIMIT ?";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, safe);
            try (ResultSet rs = ps.executeQuery()) {
                java.util.List<RecentPaymentRecord> out = new java.util.ArrayList<>();
                while (rs.next()) {
                    RecentPaymentRecord r = new RecentPaymentRecord();
                    r.paymentId = rs.getLong("payment_id");
                    r.borrowItemId = rs.getLong("borrow_item_id");
                    r.amount = rs.getBigDecimal("amount");
                    Timestamp t = rs.getTimestamp("paid_at");
                    r.paidAt = t == null ? null : t.toInstant().atOffset(OffsetDateTime.now().getOffset());
                    r.paidBy = rs.getString("paid_by");
                    r.accessionNo = rs.getString("accession_no");
                    r.title = rs.getString("title");
                    out.add(r);
                }
                return out;
            }
        }
    }

    /**
     * Returns the recorded fee_amount for a borrow item (may be null).
     */
    public java.math.BigDecimal getFeeAmountForBorrowItem(long borrowItemId) throws SQLException {
        String sql = "SELECT fee_amount FROM borrow_items WHERE borrow_item_id = ?";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, borrowItemId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return rs.getBigDecimal("fee_amount");
            }
        }
    }

    /**
     * Count borrow transactions that currently have at least one open (not returned) item.
     */
    public int countActiveTransactions() throws SQLException {
        String sql = "SELECT COUNT(DISTINCT bt.borrow_id) FROM borrow_transactions bt JOIN borrow_items bi ON bi.borrow_id = bt.borrow_id WHERE bi.returned_at IS NULL";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) return 0;
            return rs.getInt(1);
        }
    }

    /**
     * Count borrow items that are overdue (not returned and due_date < today).
     */
    public int countOverdueItems() throws SQLException {
        String sql = "SELECT COUNT(*) FROM borrow_items WHERE returned_at IS NULL AND due_date < CURRENT_DATE";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) return 0;
            return rs.getInt(1);
        }
    }

    /**
     * Sum outstanding fees across all borrow items. Computed as SUM(fee_amount) - SUM(payments).
     */
    public java.math.BigDecimal sumOutstandingFees() throws SQLException {
        String sqlFees = "SELECT COALESCE(SUM(fee_amount),0) FROM borrow_items";
        String sqlPays = "SELECT COALESCE(SUM(amount),0) FROM borrow_payments";
        try (Connection c = DriverManager.getConnection(url, user, pass)) {
            java.math.BigDecimal fees = java.math.BigDecimal.ZERO;
            java.math.BigDecimal pays = java.math.BigDecimal.ZERO;
            try (PreparedStatement pf = c.prepareStatement(sqlFees); ResultSet rsf = pf.executeQuery()) {
                if (rsf.next()) fees = rsf.getBigDecimal(1) == null ? java.math.BigDecimal.ZERO : rsf.getBigDecimal(1);
            }
            try (PreparedStatement pp = c.prepareStatement(sqlPays); ResultSet rsp = pp.executeQuery()) {
                if (rsp.next()) pays = rsp.getBigDecimal(1) == null ? java.math.BigDecimal.ZERO : rsp.getBigDecimal(1);
            }
            return fees.subtract(pays);
        }
    }

    /**
     * Sum of all payments recorded (settled amount).
     */
    public java.math.BigDecimal sumPaidFees() throws SQLException {
        String sql = "SELECT COALESCE(SUM(amount),0) FROM borrow_payments";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) return java.math.BigDecimal.ZERO;
            java.math.BigDecimal v = rs.getBigDecimal(1);
            return v == null ? java.math.BigDecimal.ZERO : v;
        }
    }

    /**
     * Deletes a payment and adjusts the borrow_items.fee_amount accordingly.
     * Returns 1 on success.
     */
    public int deletePayment(long paymentId) throws SQLException {
        String sel = "SELECT borrow_item_id, amount FROM borrow_payments WHERE payment_id = ?";
        try (Connection c = DriverManager.getConnection(url, user, pass)) {
            c.setAutoCommit(false);
            long itemId = -1;
            java.math.BigDecimal amt = null;
            try (PreparedStatement ps = c.prepareStatement(sel)) {
                ps.setLong(1, paymentId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new SQLException("Payment not found: " + paymentId);
                    itemId = rs.getLong("borrow_item_id");
                    amt = rs.getBigDecimal("amount");
                }
            }

            String del = "DELETE FROM borrow_payments WHERE payment_id = ?";
            try (PreparedStatement ps = c.prepareStatement(del)) {
                ps.setLong(1, paymentId);
                ps.executeUpdate();
            }

            // After removing the payment, recompute total paid for the item and clear fee_paid_* if payments
            // no longer cover the charged fee_amount.
            String sumPaySql = "SELECT COALESCE(SUM(amount),0) FROM borrow_payments WHERE borrow_item_id = ?";
            java.math.BigDecimal totalPaid = java.math.BigDecimal.ZERO;
            try (PreparedStatement ps = c.prepareStatement(sumPaySql)) {
                ps.setLong(1, itemId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) totalPaid = rs.getBigDecimal(1) == null ? java.math.BigDecimal.ZERO : rs.getBigDecimal(1);
                }
            }

            String feeSql = "SELECT COALESCE(fee_amount,0) FROM borrow_items WHERE borrow_item_id = ?";
            java.math.BigDecimal feeAmount = java.math.BigDecimal.ZERO;
            try (PreparedStatement ps = c.prepareStatement(feeSql)) {
                ps.setLong(1, itemId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) feeAmount = rs.getBigDecimal(1) == null ? java.math.BigDecimal.ZERO : rs.getBigDecimal(1);
                }
            }

            if (totalPaid.compareTo(feeAmount) < 0) {
                String clear = "UPDATE borrow_items SET fee_paid_at = NULL, fee_paid_by = NULL WHERE borrow_item_id = ?";
                try (PreparedStatement ps = c.prepareStatement(clear)) {
                    ps.setLong(1, itemId);
                    ps.executeUpdate();
                }
            }

            c.commit();
            return 1;
        }
    }

    private long insertTransaction(Connection c,
                                  String borrowerId,
                                  String borrowerName,
                                  String borrowerAddress,
                                  String borrowerContactNo,
                                  String borrowerEmail,
                                  String borrowerType,
                                  LocalDate borrowDate,
                                  LocalDate dueDate,
                                  int loanDays) throws SQLException {
        String sql = "INSERT INTO borrow_transactions (borrower_id, borrower_name, borrower_address, borrower_contact_no, borrower_email, borrower_type, borrow_date, due_date, loan_days) VALUES (?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, emptyToNull(borrowerId));
            ps.setString(2, borrowerName.trim());
            ps.setString(3, emptyToNull(borrowerAddress));
            ps.setString(4, emptyToNull(borrowerContactNo));
            ps.setString(5, emptyToNull(borrowerEmail));
            ps.setString(6, emptyToNull(borrowerType));
            ps.setDate(7, Date.valueOf(borrowDate));
            ps.setDate(8, Date.valueOf(dueDate));
            ps.setInt(9, loanDays);
            ps.executeUpdate();

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getLong(1);
                }
            }
        }
        throw new SQLException("Failed to create borrow transaction (no generated key).");
    }

    private void insertItems(Connection c, long borrowId, List<BorrowItemInput> items) throws SQLException {
        String sql = "INSERT INTO borrow_items (borrow_id, source_table, accession_id, accession_no, title, author, due_date) VALUES (?,?,?,?,?,?,?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (BorrowItemInput it : items) {
                ps.setLong(1, borrowId);
                ps.setString(2, emptyToNull(it.sourceTable));
                if (it.accessionId == null) ps.setNull(3, Types.INTEGER); else ps.setInt(3, it.accessionId);
                ps.setString(4, emptyToNull(it.accessionNo));
                ps.setString(5, emptyToNull(it.title));
                ps.setString(6, emptyToNull(it.author));
                ps.setDate(7, Date.valueOf(it.dueDate));
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /**
     * Add a single item to an existing borrow transaction. Returns the generated borrow_item_id.
     */
    public long addItemToBorrow(long borrowId, BorrowItemInput it) throws SQLException {
        if (borrowId <= 0) throw new SQLException("Invalid borrow_id.");
        if (it == null) throw new SQLException("Missing item input.");
        String sql = "INSERT INTO borrow_items (borrow_id, source_table, accession_id, accession_no, title, author, due_date) VALUES (?,?,?,?,?,?,?)";
        long newId = -1;
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, borrowId);
            ps.setString(2, emptyToNull(it.sourceTable));
            if (it.accessionId == null) ps.setNull(3, Types.INTEGER); else ps.setInt(3, it.accessionId);
            ps.setString(4, emptyToNull(it.accessionNo));
            ps.setString(5, emptyToNull(it.title));
            ps.setString(6, emptyToNull(it.author));
            ps.setDate(7, Date.valueOf(it.dueDate));
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) newId = rs.getLong(1);
            }
        }

        if (newId > 0) {
            // best-effort audit record
            try {
                String details = (it.title == null ? "" : it.title) + (it.accessionNo == null ? "" : " (" + it.accessionNo + ")");
                new AuditDao().insert("system", "add_borrow_item", "borrow_item", String.valueOf(newId), details);
            } catch (Exception ignore) {}
            return newId;
        }
        throw new SQLException("Failed to add borrow item.");
    }

    /**
     * Deletes a borrow item by id. Returns number of rows deleted.
     */
    public int deleteBorrowItem(long borrowItemId) throws SQLException {
        String sql = "DELETE FROM borrow_items WHERE borrow_item_id = ?";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, borrowItemId);
            return ps.executeUpdate();
        }
    }

    /**
     * Deletes a whole borrow transaction (and cascades to items/payments via FK ON DELETE CASCADE).
     */
    public int deleteBorrowTransaction(long borrowId) throws SQLException {
        if (borrowId <= 0) throw new SQLException("Invalid borrow_id.");
        String sql = "DELETE FROM borrow_transactions WHERE borrow_id = ?";
        try (Connection c = DriverManager.getConnection(url, user, pass)) {
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setLong(1, borrowId);
                int deleted = ps.executeUpdate();
                // best-effort audit
                try {
                    new AuditDao().insert("system", "delete_borrow_transaction", "borrow_transaction", String.valueOf(borrowId), null);
                } catch (Exception ignore) {}
                c.commit();
                return deleted;
            } catch (SQLException ex) {
                try { c.rollback(); } catch (SQLException ignore) {}
                throw ex;
            } finally {
                try { c.setAutoCommit(true); } catch (SQLException ignore) {}
            }
        }
    }

    /**
     * Update due date for a borrow item.
     */
    public int updateDueDateForBorrowItem(long borrowItemId, LocalDate dueDate) throws SQLException {
        String sql = "UPDATE borrow_items SET due_date = ? WHERE borrow_item_id = ?";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(dueDate));
            ps.setLong(2, borrowItemId);
            return ps.executeUpdate();
        }
    }

    /**
     * Update the transaction-level borrow_date for a borrow transaction.
     */
    public int updateBorrowTransactionDate(long borrowId, LocalDate borrowDate) throws SQLException {
        String sql = "UPDATE borrow_transactions SET borrow_date = ? WHERE borrow_id = ?";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(borrowDate));
            ps.setLong(2, borrowId);
            return ps.executeUpdate();
        }
    }

    /**
     * Update basic transaction-level borrower info.
     */
    public int updateBorrowTransactionInfo(long borrowId,
                                           String borrowerId,
                                           String borrowerName,
                                           String borrowerType,
                                           String borrowerContactNo,
                                           String borrowerEmail) throws SQLException {
        if (borrowId <= 0) throw new SQLException("Invalid borrow_id.");
        if (borrowerName == null || borrowerName.trim().isEmpty()) throw new SQLException("Borrower name is required.");
        String sql = "UPDATE borrow_transactions SET borrower_id = ?, borrower_name = ?, borrower_type = ?, borrower_contact_no = ?, borrower_email = ? WHERE borrow_id = ?";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, emptyToNull(borrowerId));
            ps.setString(2, borrowerName.trim());
            ps.setString(3, emptyToNull(borrowerType));
            ps.setString(4, emptyToNull(borrowerContactNo));
            ps.setString(5, emptyToNull(borrowerEmail));
            ps.setLong(6, borrowId);
            return ps.executeUpdate();
        }
    }

    private static String emptyToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    public static class BorrowItemInput {
        public String sourceTable;
        public Integer accessionId;
        public String accessionNo;
        public String title;
        public String author;
        public LocalDate dueDate;
    }

    public static class BorrowTransactionSummary {
        public long borrowId;
        public String borrowerId;
        public String borrowerName;
        public String borrowerType;
        public LocalDate borrowDate;
        public LocalDate dueDate;
        public OffsetDateTime createdAt;
        public int itemCount;
        public int returnedCount;

        // computed summary for open (not returned) items
        public int openItemCount;
        public int overdueOpenCount;
        public int dueSoonOpenCount;
        public LocalDate minOpenDueDate;
    }

    public static class BorrowItemRecord {
        public long borrowItemId;
        public String sourceTable;
        public Integer accessionId;
        public String accessionNo;
        public String title;
        public String author;
        public LocalDate dueDate;
        public OffsetDateTime returnedAt;
        public String returnNotes;
        public java.math.BigDecimal feeAmount;
        public OffsetDateTime feePaidAt;
        public String feePaidBy;
        public String status;
        public String remarks;
    }

    public static class BorrowTransactionDetails {
        public long borrowId;
        public String borrowerId;
        public String borrowerName;
        public String borrowerAddress;
        public String borrowerContactNo;
        public String borrowerEmail;
        public String borrowerType;
        public LocalDate borrowDate;
        public LocalDate dueDate;
        public Integer loanDays;
        public OffsetDateTime createdAt;
        public List<BorrowItemRecord> items;
    }
}
