package com.library;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.*;
import java.util.Base64;

public class UserDao {
    private final String url = DbConfig.getUrl();
    private final String user = DbConfig.getUser();
    private final String pass = DbConfig.getPassword();

    public UserDao() {
        try { Class.forName("org.postgresql.Driver"); } catch (ClassNotFoundException ignored) {}
    }

    public static String sha256Hex(byte[] data) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] h = md.digest(data);
        StringBuilder sb = new StringBuilder();
        for (byte b : h) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private static String randomSalt() {
        byte[] s = new byte[16];
        new SecureRandom().nextBytes(s);
        return Base64.getEncoder().encodeToString(s);
    }

    public boolean createUser(String username, String password) throws Exception {
        if (username == null || username.isBlank() || password == null) return false;
        String salt = randomSalt();
        String hash = sha256Hex((salt + password).getBytes("UTF-8"));

        String sql = "INSERT INTO users (username, password_hash, salt) VALUES (?, ?, ?)";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, hash);
            ps.setString(3, salt);
            ps.executeUpdate();
            return true;
        }
    }

    public boolean verifyCredentials(String username, String password) throws Exception {
        if (username == null || password == null) return false;
        String sql = "SELECT password_hash, salt FROM users WHERE username = ?";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return false;
                String dbHash = rs.getString(1);
                String salt = rs.getString(2);
                String calc = sha256Hex((salt + password).getBytes("UTF-8"));
                return dbHash != null && dbHash.equals(calc);
            }
        }
    }

    public boolean updatePassword(String username, String newPassword) throws Exception {
        if (username == null || username.isBlank() || newPassword == null) return false;
        String salt = randomSalt();
        String hash = sha256Hex((salt + newPassword).getBytes("UTF-8"));
        String sql = "UPDATE users SET password_hash = ?, salt = ? WHERE username = ?";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, hash);
            ps.setString(2, salt);
            ps.setString(3, username);
            int up = ps.executeUpdate();
            return up > 0;
        }
    }
}
