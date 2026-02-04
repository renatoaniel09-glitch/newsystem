package com.library;

import java.time.OffsetDateTime;

public class AdminUser {
    private long adminId;
    private String username;
    private String firstName;
    private String lastName;
    private String displayName;
    private String passwordHash;
    private String role;
    private String address;
    private OffsetDateTime createdAt;
    private String permissions; // comma-separated permission keys, e.g. "circulation,catalog,report"

    public long getAdminId() { return adminId; }
    public void setAdminId(long adminId) { this.adminId = adminId; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }

    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }

    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }

    public String getPermissions() { return permissions; }
    public void setPermissions(String permissions) { this.permissions = permissions; }

    public java.util.Set<String> getPermissionsSet() {
        java.util.Set<String> out = new java.util.HashSet<>();
        if (permissions == null || permissions.trim().isEmpty()) return out;
        String[] parts = permissions.split(",");
        for (String p : parts) {
            if (p == null) continue;
            String t = p.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    public String getFullName() {
        if (displayName != null && !displayName.isEmpty()) return displayName;
        StringBuilder sb = new StringBuilder();
        if (firstName != null && !firstName.isEmpty()) sb.append(firstName.trim());
        if (lastName != null && !lastName.isEmpty()) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(lastName.trim());
        }
        return sb.length() > 0 ? sb.toString() : username;
    }
}
