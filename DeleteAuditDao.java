package com.library;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

public class DeleteAuditDao {
    private final String url = DbConfig.getUrl();
    private final String user = DbConfig.getUser();
    private final String pass = DbConfig.getPassword();

    public DeleteAuditDao() {
        try { Class.forName("org.postgresql.Driver"); } catch (ClassNotFoundException ignored) {}
    }

    public void insertAudit(Integer accessionId, String accessionNo, String tableName, String deletedBy, String reason) throws Exception {
        String sql = "INSERT INTO delete_audit (accession_id, accession_no, table_name, deleted_by, reason) VALUES (?, ?, ?, ?, ?)";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            if (accessionId == null) ps.setNull(1, java.sql.Types.INTEGER); else ps.setInt(1, accessionId);
            ps.setString(2, accessionNo);
            ps.setString(3, tableName);
            ps.setString(4, deletedBy);
            ps.setString(5, reason);
            ps.executeUpdate();
        }
    }

    public List<DeleteAudit> fetchAll() throws Exception {
        String sql = "SELECT id, accession_id, accession_no, table_name, deleted_by, reason, deleted_at FROM delete_audit ORDER BY deleted_at DESC";
        List<DeleteAudit> out = new ArrayList<>();
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                DeleteAudit da = new DeleteAudit();
                da.setId(rs.getInt(1));
                int aid = rs.getInt(2);
                if (rs.wasNull()) da.setAccessionId(null); else da.setAccessionId(aid);
                da.setAccessionNo(rs.getString(3));
                da.setTableName(rs.getString(4));
                da.setDeletedBy(rs.getString(5));
                da.setReason(rs.getString(6));
                da.setDeletedAt(rs.getTimestamp(7));
                out.add(da);
            }
        }
        return out;
    }
}
