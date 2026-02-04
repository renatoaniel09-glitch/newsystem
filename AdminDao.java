package com.library;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

public class AdminDao {

    public AdminUser findByUsername(Connection conn, String username) throws SQLException {
        String sql = "SELECT admin_id, username, first_name, last_name, display_name, role, address, password_hash, permissions, created_at FROM admin_users WHERE username = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return mapRow(rs);
                return null;
            }
        }
    }

    public AdminUser findById(Connection conn, long id) throws SQLException {
        String sql = "SELECT admin_id, username, first_name, last_name, display_name, role, address, password_hash, permissions, created_at FROM admin_users WHERE admin_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return mapRow(rs);
                return null;
            }
        }
    }

    public List<AdminUser> listAll(Connection conn) throws SQLException {
        String sql = "SELECT admin_id, username, first_name, last_name, display_name, role, address, password_hash, permissions, created_at FROM admin_users ORDER BY username";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            try (ResultSet rs = ps.executeQuery()) {
                List<AdminUser> out = new ArrayList<>();
                while (rs.next()) out.add(mapRow(rs));
                return out;
            }
        }
    }

    public long create(Connection conn, AdminUser user) throws SQLException {
        String sql = "INSERT INTO admin_users(username, first_name, last_name, display_name, role, address, password_hash, permissions) VALUES (?,?,?,?,?,?,?,?) RETURNING admin_id, created_at";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, user.getUsername());
            ps.setString(2, user.getFirstName());
            ps.setString(3, user.getLastName());
            ps.setString(4, user.getDisplayName());
            ps.setString(5, user.getRole());
            ps.setString(6, user.getAddress());
            ps.setString(7, user.getPasswordHash());
            ps.setString(8, user.getPermissions());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    long id = rs.getLong("admin_id");
                    user.setAdminId(id);
                    user.setCreatedAt(rs.getObject("created_at", OffsetDateTime.class));
                    return id;
                }
            }
        }
        return -1;
    }

    public boolean update(Connection conn, AdminUser user) throws SQLException {
        String sql = "UPDATE admin_users SET first_name = ?, last_name = ?, display_name = ?, role = ?, address = ?, password_hash = ?, permissions = ? WHERE admin_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, user.getFirstName());
            ps.setString(2, user.getLastName());
            ps.setString(3, user.getDisplayName());
            ps.setString(4, user.getRole());
            ps.setString(5, user.getAddress());
            ps.setString(6, user.getPasswordHash());
            ps.setString(7, user.getPermissions());
            ps.setLong(8, user.getAdminId());
            int updated = ps.executeUpdate();
            return updated > 0;
        }
    }

    private AdminUser mapRow(ResultSet rs) throws SQLException {
        AdminUser u = new AdminUser();
        u.setAdminId(rs.getLong("admin_id"));
        u.setUsername(rs.getString("username"));
        u.setFirstName(rs.getString("first_name"));
        u.setLastName(rs.getString("last_name"));
        u.setDisplayName(rs.getString("display_name"));
        u.setRole(rs.getString("role"));
        u.setAddress(rs.getString("address"));
        u.setPasswordHash(rs.getString("password_hash"));
        try { u.setPermissions(rs.getString("permissions")); } catch (Exception ignore) {}
        u.setCreatedAt(rs.getObject("created_at", OffsetDateTime.class));
        return u;
    }
}
