package com.library;

import java.sql.*;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

public class AuditDao {
    private final String url = DbConfig.getUrl();
    private final String user = DbConfig.getUser();
    private final String pass = DbConfig.getPassword();

    public AuditDao() {
        try { Class.forName("org.postgresql.Driver"); } catch (ClassNotFoundException ignore) {}
    }

    private void ensureSchema(Connection c) throws SQLException {
        try (Statement s = c.createStatement()) {
            s.executeUpdate("CREATE TABLE IF NOT EXISTS audit_log (" +
                    "audit_id BIGSERIAL PRIMARY KEY, " +
                    "event_time TIMESTAMPTZ NOT NULL DEFAULT NOW(), " +
                    "actor VARCHAR(200), " +
                    "action VARCHAR(100) NOT NULL, " +
                    "object_type VARCHAR(100), " +
                    "object_id VARCHAR(200), " +
                    "details TEXT)"
            );
            s.executeUpdate("CREATE INDEX IF NOT EXISTS idx_audit_log_event_time ON audit_log(event_time DESC)");
        }
    }

    public void insert(String actor, String action, String objectType, String objectId, String details) throws SQLException {
        String sql = "INSERT INTO audit_log (actor, action, object_type, object_id, details) VALUES (?,?,?,?,?)";
        // Default actor: if caller passed null/empty or used the placeholder "system",
        // substitute with the OS user name so logs show the actual user on this machine.
        String finalActor = null;
        // If the application has a current user, prefer their display name
        try {
            String ctxName = UserContext.getCurrentUserDisplayName();
            if (ctxName != null && !ctxName.trim().isEmpty()) {
                finalActor = ctxName.trim();
            }
        } catch (Exception ignore) {}
        if (finalActor == null) {
            if (actor != null) {
                String a = actor.trim();
                if (!a.isEmpty() && !"system".equalsIgnoreCase(a)) finalActor = a;
            }
        }
        if (finalActor == null) finalActor = System.getProperty("user.name", "system");

        try (Connection c = DriverManager.getConnection(url, user, pass)) {
            ensureSchema(c);
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, finalActor);
                ps.setString(2, action == null ? null : action.trim());
                ps.setString(3, objectType == null ? null : objectType.trim());
                ps.setString(4, objectId == null ? null : objectId.trim());
                ps.setString(5, details == null ? null : details.trim());
                ps.executeUpdate();
                // Notify UI listeners that a new audit entry exists (best-effort)
                try {
                    AppEvents.fireAuditChanged();
                } catch (Exception ignore) {}
            }
        }
    }

    public List<AuditRecord> listLatest(int limit) throws SQLException {
        int safe = (limit <= 0) ? 200 : Math.min(limit, 2000);
        String sql = "SELECT audit_id, event_time, actor, action, object_type, object_id, details FROM audit_log ORDER BY event_time DESC LIMIT ?";
        try (Connection c = DriverManager.getConnection(url, user, pass)) {
            ensureSchema(c);
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, safe);
                try (ResultSet rs = ps.executeQuery()) {
                    List<AuditRecord> out = new ArrayList<>();
                    while (rs.next()) {
                        AuditRecord r = new AuditRecord();
                        r.auditId = rs.getLong("audit_id");
                        Timestamp t = rs.getTimestamp("event_time");
                        r.eventTime = t == null ? null : t.toInstant().atOffset(OffsetDateTime.now().getOffset());
                        r.actor = rs.getString("actor");
                        r.action = rs.getString("action");
                        r.objectType = rs.getString("object_type");
                        r.objectId = rs.getString("object_id");
                        r.details = rs.getString("details");
                        out.add(r);
                    }
                    return out;
                }
            }
        }
    }

    public static class AuditRecord {
        public long auditId;
        public OffsetDateTime eventTime;
        public String actor;
        public String action;
        public String objectType;
        public String objectId;
        public String details;
    }
}
