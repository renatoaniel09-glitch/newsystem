package com.library;

import java.sql.*;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

public class NotificationDao {
    private final String url = DbConfig.getUrl();
    private final String user = DbConfig.getUser();
    private final String pass = DbConfig.getPassword();

    public NotificationDao() {
        try { Class.forName("org.postgresql.Driver"); } catch (Exception ignore) {}
    }

    public void insertNotification(String userTo, String userFrom, String message, String accessionNo) throws SQLException {
        // Avoid inserting duplicate unread notifications for the same recipient/message/accession.
        String check = "SELECT 1 FROM notifications WHERE user_to = ? AND accession_no = ? AND message = ? AND is_read = false LIMIT 1";
        String sql = "INSERT INTO notifications (user_to, user_from, message, accession_no, created_at, is_read) VALUES (?,?,?,?,now(),false)";
        try (Connection c = DriverManager.getConnection(url, user, pass)) {
            try (PreparedStatement chk = c.prepareStatement(check)) {
                chk.setString(1, userTo);
                chk.setString(2, accessionNo);
                chk.setString(3, message);
                try (ResultSet rs = chk.executeQuery()) {
                    if (rs.next()) {
                        // duplicate exists, skip insert
                        return;
                    }
                }
            }
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, userTo);
                ps.setString(2, userFrom);
                ps.setString(3, message);
                ps.setString(4, accessionNo);
                ps.executeUpdate();
            }
        }
    }

    public void insertForAdminsAndUser(String userFrom, String message, String accessionNo) throws SQLException {
        // Insert for each admin user, and also for the originating user
        try (Connection c = DriverManager.getConnection(url, user, pass)) {
            // admins
            String sel = "SELECT username FROM admin_users WHERE role = 'admin'";
            java.util.Set<String> inserted = new java.util.HashSet<>();
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sel)) {
                while (rs.next()) {
                    String admin = rs.getString(1);
                    if (admin == null) continue;
                    if (inserted.add(admin)) {
                        insertNotification(admin, userFrom, message, accessionNo);
                    }
                }
            }
            // for creator (avoid duplicate if creator is also in admin list)
            if (userFrom != null && !userFrom.isBlank()) {
                if (inserted.add(userFrom)) {
                    insertNotification(userFrom, userFrom, message, accessionNo);
                }
            }
        }
    }

    public List<Notification> fetchUnreadForUser(String username) throws SQLException {
        List<Notification> list = new ArrayList<>();
        String sql = "SELECT id, user_from, message, accession_no, created_at FROM notifications WHERE user_to = ? AND is_read = false ORDER BY created_at DESC";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Notification n = new Notification();
                    n.id = rs.getInt(1);
                    n.userFrom = rs.getString(2);
                    n.message = rs.getString(3);
                    n.accessionNo = rs.getString(4);
                    Timestamp t = rs.getTimestamp(5);
                    if (t != null) n.createdAt = t.toInstant().atOffset(java.time.ZoneOffset.UTC);
                    n.isRead = false;
                    list.add(n);
                }
            }
        }
        return list;
    }

    public void markAllReadForUser(String username) throws SQLException {
        String sql = "UPDATE notifications SET is_read = true WHERE user_to = ?";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.executeUpdate();
        }
    }
}
