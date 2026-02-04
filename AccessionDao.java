package com.library;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class AccessionDao {
    private final String url = DbConfig.getUrl();
    private final String user = DbConfig.getUser();
    private final String pass = DbConfig.getPassword();

    private static final int LOGIN_TIMEOUT_SECONDS = 5;
    private static final int PHOTO_QUERY_TIMEOUT_SECONDS = 5;

    private static final String TABLE_ACCESSION_RECORDS = "accession_records";
    private static final String TABLE_BOOK_CLASSIFICATION = "book_classification_records";
    private static final String TABLE_BOOK_CLASSIFICATION_SHEET_1 = "book_classification_college_sheet1";
    private static final String TABLE_BOOK_CLASSIFICATION_SHEET_2 = "book_classification_college_sheet2";
    private static final String TABLE_BOOK_CLASSIFICATION_UPDATED_INVENTORY_2024 = "book_classification_college_updated_inventory_2024";
    private static final String TABLE_ACCESSION_RECORDS_SHS_COMMONWEALTH = "accession_records_shs_commonwealth";
        private static final String TABLE_ACCESSION_RECORDS_SHS_SUBJ_CORE = "accession_records_shs_subj_core";
        private static final String TABLE_ACCESSION_RECORDS_SHS_PURCHASED = "accession_records_shs_purchased";
        private static final String TABLE_ACCESSION_RECORDS_SHS_TEACHING_GUIDE = "accession_records_shs_teaching_guide";
        private static final String TABLE_ACCESSION_RECORDS_SHS_INVENTORY = "accession_records_shs_inventory";
        private static final String TABLE_ACCESSION_RECORDS_SHS_FICTION = "accession_records_shs_fiction";
        private static final Set<String> ALLOWED_TABLES = Set.of(
            TABLE_ACCESSION_RECORDS,
            TABLE_BOOK_CLASSIFICATION,
            TABLE_BOOK_CLASSIFICATION_SHEET_1,
            TABLE_BOOK_CLASSIFICATION_SHEET_2,
            TABLE_BOOK_CLASSIFICATION_UPDATED_INVENTORY_2024,
            TABLE_ACCESSION_RECORDS_SHS_COMMONWEALTH,
            TABLE_ACCESSION_RECORDS_SHS_SUBJ_CORE,
            TABLE_ACCESSION_RECORDS_SHS_PURCHASED,
            TABLE_ACCESSION_RECORDS_SHS_TEACHING_GUIDE,
            TABLE_ACCESSION_RECORDS_SHS_INVENTORY,
            TABLE_ACCESSION_RECORDS_SHS_FICTION
        );

    public AccessionDao() {
        try {
            DriverManager.setLoginTimeout(LOGIN_TIMEOUT_SECONDS);
        } catch (Exception ignore) {
            // best-effort
        }
        try { Class.forName("org.postgresql.Driver"); } catch (ClassNotFoundException e) { /* driver missing */ }
    }

    public List<Accession> findAll() throws SQLException {
        return findAllFromTable(TABLE_ACCESSION_RECORDS);
    }

    public List<String> listAllowedTables() {
        List<String> tables = new ArrayList<>(ALLOWED_TABLES);
        Collections.sort(tables);
        return tables;
    }

    public List<Accession> findAllFromTable(String tableName) throws SQLException {
        String t = (tableName == null || tableName.isBlank()) ? TABLE_ACCESSION_RECORDS : tableName.trim();
        if (!ALLOWED_TABLES.contains(t)) {
            throw new SQLException("Invalid table name: " + t);
        }

        // Note: do not load photo bytes here to keep list views fast.
        String sql = "SELECT accession_id, accession_no, date_received, location, copies, subject, call_no, class_no, author, title, isbn, copyright, edition, vols, pages, source_of_fund, price, publisher, pub_year, remarks, course, strand, grade, quarter, penalty, education_level FROM " + t + " ORDER BY accession_id DESC";
        List<Accession> results = new ArrayList<>();
        try (Connection c = DriverManager.getConnection(url, user, pass);
             Statement s = c.createStatement();
             ResultSet rs = s.executeQuery(sql)) {
            while (rs.next()) {
                Accession a = new Accession();
                a.accessionId = rs.getInt("accession_id");
                a.accessionNo = rs.getString("accession_no");
                Date d = rs.getDate("date_received");
                a.dateReceived = d == null ? null : d.toLocalDate();
                a.location = rs.getString("location");
                int copies = rs.getInt("copies"); if (rs.wasNull()) a.copies = null; else a.copies = copies;
                a.subject = rs.getString("subject");
                a.callNo = rs.getString("call_no");
                a.classNo = rs.getString("class_no");
                a.author = rs.getString("author");
                a.title = rs.getString("title");
                a.isbn = rs.getString("isbn");
                a.copyright = rs.getString("copyright");
                a.edition = rs.getString("edition");
                a.vols = rs.getString("vols");
                int pages = rs.getInt("pages"); if (rs.wasNull()) a.pages = null; else a.pages = pages;
                a.sourceOfFund = rs.getString("source_of_fund");
                a.price = rs.getBigDecimal("price");
                a.publisher = rs.getString("publisher");
                int py = rs.getInt("pub_year"); if (rs.wasNull()) a.pubYear = null; else a.pubYear = py;
                a.remarks = rs.getString("remarks");
                a.course = rs.getString("course");
                a.strand = rs.getString("strand");
                a.grade = rs.getString("grade");
                a.quarter = rs.getString("quarter");
                a.penalty = rs.getBigDecimal("penalty");
                a.educationLevel = rs.getString("education_level");
                results.add(a);
            }
        }
        return results;
    }

    public byte[] findPhotoByIdFromTable(String tableName, int accessionId) throws SQLException {
        String t = (tableName == null || tableName.isBlank()) ? TABLE_ACCESSION_RECORDS : tableName.trim();
        if (!ALLOWED_TABLES.contains(t)) {
            throw new SQLException("Invalid table name: " + t);
        }

        String sql = "SELECT photo FROM " + t + " WHERE accession_id = ?";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setQueryTimeout(PHOTO_QUERY_TIMEOUT_SECONDS);
            ps.setInt(1, accessionId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getBytes(1);
                }
                return null;
            }
        }
    }

    public byte[][] findPhotosByIdFromTable(String tableName, int accessionId) throws SQLException {
        String t = (tableName == null || tableName.isBlank()) ? TABLE_ACCESSION_RECORDS : tableName.trim();
        if (!ALLOWED_TABLES.contains(t)) {
            throw new SQLException("Invalid table name: " + t);
        }

        String sql = "SELECT photo, photo2 FROM " + t + " WHERE accession_id = ?";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setQueryTimeout(PHOTO_QUERY_TIMEOUT_SECONDS);
            ps.setInt(1, accessionId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new byte[][]{rs.getBytes(1), rs.getBytes(2)};
                }
                return new byte[][]{null, null};
            }
        }
    }

    public Accession findByIdOrAccessionNo(String tableName, String idOrNo) throws SQLException {
        if (idOrNo == null || idOrNo.isBlank()) return null;
        String t = (tableName == null || tableName.isBlank()) ? TABLE_ACCESSION_RECORDS : tableName.trim();
        if (!ALLOWED_TABLES.contains(t)) return null;

        // Try numeric id first
        String sqlById = "SELECT accession_id, accession_no, title, author, publisher, pub_year, isbn FROM " + t + " WHERE accession_id = ? LIMIT 1";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sqlById)) {
            try {
                int id = Integer.parseInt(idOrNo);
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        Accession a = new Accession();
                        a.accessionId = rs.getInt("accession_id");
                        a.accessionNo = rs.getString("accession_no");
                        a.title = rs.getString("title");
                        a.author = rs.getString("author");
                        a.publisher = rs.getString("publisher");
                        int py = rs.getInt("pub_year"); if (rs.wasNull()) a.pubYear = null; else a.pubYear = py;
                        a.isbn = rs.getString("isbn");
                        return a;
                    }
                }
            } catch (NumberFormatException ignore) {
                // not numeric -> fall through
            }
        }

        // Try accession_no
        String sqlByNo = "SELECT accession_id, accession_no, title, author, publisher, pub_year, isbn FROM " + t + " WHERE accession_no = ? LIMIT 1";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sqlByNo)) {
            ps.setString(1, idOrNo.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Accession a = new Accession();
                    a.accessionId = rs.getInt("accession_id");
                    a.accessionNo = rs.getString("accession_no");
                    a.title = rs.getString("title");
                    a.author = rs.getString("author");
                    a.publisher = rs.getString("publisher");
                    int py = rs.getInt("pub_year"); if (rs.wasNull()) a.pubYear = null; else a.pubYear = py;
                    a.isbn = rs.getString("isbn");
                    return a;
                }
            }
        }

        return null;
    }

    public java.math.BigDecimal findPriceByIdFromTable(String tableName, int accessionId) throws SQLException {
        String t = (tableName == null || tableName.isBlank()) ? TABLE_ACCESSION_RECORDS : tableName.trim();
        if (!ALLOWED_TABLES.contains(t)) {
            throw new SQLException("Invalid table name: " + t);
        }

        String sql = "SELECT price FROM " + t + " WHERE accession_id = ?";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, accessionId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getBigDecimal(1);
                }
                return null;
            }
        }
    }

    public void insert(Accession a) throws SQLException {
        insertInTable(TABLE_ACCESSION_RECORDS, a);
    }

    public void insertInTable(String tableName, Accession a) throws SQLException {
        String t = (tableName == null || tableName.isBlank()) ? TABLE_ACCESSION_RECORDS : tableName.trim();
        if (!ALLOWED_TABLES.contains(t)) {
            throw new SQLException("Invalid table name: " + t);
        }

        String sql = "INSERT INTO " + t + " (accession_no, date_received, location, copies, subject, call_no, class_no, author, title, isbn, copyright, edition, vols, pages, source_of_fund, price, publisher, pub_year, remarks, course, strand, grade, quarter, penalty, education_level, photo, photo2) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
           try (Connection c = DriverManager.getConnection(url, user, pass);
               PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, a.accessionNo);
            if (a.dateReceived == null) ps.setNull(2, Types.DATE); else ps.setDate(2, Date.valueOf(a.dateReceived));
            ps.setString(3, a.location);
            if (a.copies == null) ps.setNull(4, Types.INTEGER); else ps.setInt(4, a.copies);
            ps.setString(5, a.subject);
            ps.setString(6, a.callNo);
            ps.setString(7, a.classNo);
            ps.setString(8, a.author);
            ps.setString(9, a.title);
            ps.setString(10, a.isbn);
            ps.setString(11, a.copyright);
            ps.setString(12, a.edition);
            ps.setString(13, a.vols);
            if (a.pages == null) ps.setNull(14, Types.INTEGER); else ps.setInt(14, a.pages);
            ps.setString(15, a.sourceOfFund);
            if (a.price == null) ps.setNull(16, Types.NUMERIC); else ps.setBigDecimal(16, a.price);
            ps.setString(17, a.publisher);
            if (a.pubYear == null) ps.setNull(18, Types.INTEGER); else ps.setInt(18, a.pubYear);
            ps.setString(19, a.remarks);
            ps.setString(20, a.course);
            ps.setString(21, a.strand);
            ps.setString(22, a.grade);
            ps.setString(23, a.quarter);
            if (a.penalty == null) ps.setNull(24, Types.NUMERIC); else ps.setBigDecimal(24, a.penalty);
            ps.setString(25, a.educationLevel);
            if (a.photo == null) ps.setNull(26, Types.BINARY); else ps.setBytes(26, a.photo);
            if (a.photo2 == null) ps.setNull(27, Types.BINARY); else ps.setBytes(27, a.photo2);
            ps.executeUpdate();
            // Record an audit entry for the new accession (best-effort; do not fail the insert on audit errors)
            try {
                String objId = a.accessionNo == null ? null : a.accessionNo;
                String details = a.title == null ? null : a.title;
                new AuditDao().insert("system", "create_accession", "accession", objId, details);
            } catch (Exception ignore) {}
        }
    }

    public void update(Accession a) throws SQLException {
        updateInTable(TABLE_ACCESSION_RECORDS, a);
    }

    public void updateInTable(String tableName, Accession a) throws SQLException {
        if (a == null || a.accessionId == null) {
            throw new SQLException("Missing accession_id for update.");
        }

        String t = (tableName == null || tableName.isBlank()) ? TABLE_ACCESSION_RECORDS : tableName.trim();
        if (!ALLOWED_TABLES.contains(t)) {
            throw new SQLException("Invalid table name: " + t);
        }

        String sql = "UPDATE " + t + " SET accession_no=?, date_received=?, location=?, copies=?, subject=?, call_no=?, class_no=?, author=?, title=?, isbn=?, copyright=?, edition=?, vols=?, pages=?, source_of_fund=?, price=?, publisher=?, pub_year=?, remarks=?, course=?, strand=?, grade=?, quarter=?, penalty=?, education_level=?, photo=?, photo2=? WHERE accession_id=?";

        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, a.accessionNo);
            if (a.dateReceived == null) ps.setNull(2, Types.DATE); else ps.setDate(2, Date.valueOf(a.dateReceived));
            ps.setString(3, a.location);
            if (a.copies == null) ps.setNull(4, Types.INTEGER); else ps.setInt(4, a.copies);
            ps.setString(5, a.subject);
            ps.setString(6, a.callNo);
            ps.setString(7, a.classNo);
            ps.setString(8, a.author);
            ps.setString(9, a.title);
            ps.setString(10, a.isbn);
            ps.setString(11, a.copyright);
            ps.setString(12, a.edition);
            ps.setString(13, a.vols);
            if (a.pages == null) ps.setNull(14, Types.INTEGER); else ps.setInt(14, a.pages);
            ps.setString(15, a.sourceOfFund);
            if (a.price == null) ps.setNull(16, Types.NUMERIC); else ps.setBigDecimal(16, a.price);
            ps.setString(17, a.publisher);
            if (a.pubYear == null) ps.setNull(18, Types.INTEGER); else ps.setInt(18, a.pubYear);
            ps.setString(19, a.remarks);
            ps.setString(20, a.course);
            ps.setString(21, a.strand);
            ps.setString(22, a.grade);
            ps.setString(23, a.quarter);
            if (a.penalty == null) ps.setNull(24, Types.NUMERIC); else ps.setBigDecimal(24, a.penalty);
            ps.setString(25, a.educationLevel);
            if (a.photo == null) ps.setNull(26, Types.BINARY); else ps.setBytes(26, a.photo);
            if (a.photo2 == null) ps.setNull(27, Types.BINARY); else ps.setBytes(27, a.photo2);
            ps.setInt(28, a.accessionId);

            ps.executeUpdate();
        }
    }

    /**
     * Returns the most recently inserted accession number (based on accession_id).
     * Returns null if there are no records.
     */
    public String findLatestAccessionNo() throws SQLException {
        return findLatestAccessionNoFromTable(TABLE_ACCESSION_RECORDS);
    }

    public String findLatestAccessionNoFromTable(String tableName) throws SQLException {
        String t = (tableName == null || tableName.isBlank()) ? TABLE_ACCESSION_RECORDS : tableName.trim();
        if (!ALLOWED_TABLES.contains(t)) {
            throw new SQLException("Invalid table name: " + t);
        }

        // Use accession_id for a reliable "latest" definition (avoids casting accession_no).
        String sql = "SELECT accession_no FROM " + t + " ORDER BY accession_id DESC LIMIT 1";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             Statement s = c.createStatement();
             ResultSet rs = s.executeQuery(sql)) {
            if (rs.next()) return rs.getString(1);
            return null;
        }
    }

    /**
     * Delete accession records matching the given location and education level.
     * Returns the number of rows deleted.
     */
    public int deleteByLocationAndEducationLevel(String location, String educationLevel) throws SQLException {
        String sql = "DELETE FROM accession_records WHERE location = ? AND education_level = ?";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, location);
            ps.setString(2, educationLevel);
            return ps.executeUpdate();
        }
    }

    /**
     * Deletes a single accession record by accession_id from the given allowed table.
     * Returns number of rows deleted (0 if not found).
     */
    public int deleteByIdFromTable(String tableName, int accessionId) throws SQLException {
        String t = (tableName == null || tableName.isBlank()) ? TABLE_ACCESSION_RECORDS : tableName.trim();
        if (!ALLOWED_TABLES.contains(t)) {
            throw new SQLException("Invalid table name: " + t);
        }

        // Read a couple of identifying fields first for audit details (best-effort).
        String foundAccessionNo = null;
        String foundTitle = null;
        String sel = "SELECT accession_no, title FROM " + t + " WHERE accession_id = ?";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sel)) {
            ps.setInt(1, accessionId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    foundAccessionNo = rs.getString(1);
                    foundTitle = rs.getString(2);
                }
            }
        } catch (Exception ignore) {
            // ignore read errors for audit
        }

        String sql = "DELETE FROM " + t + " WHERE accession_id = ?";
        int deleted = 0;
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, accessionId);
            deleted = ps.executeUpdate();
        }

        if (deleted > 0) {
            try {
                String objId = foundAccessionNo == null ? String.valueOf(accessionId) : foundAccessionNo;
                String details = foundTitle == null ? null : foundTitle;
                new AuditDao().insert("system", "delete_accession", "accession", objId, details);
            } catch (Exception ignore) {}
        }

        return deleted;
    }
}
