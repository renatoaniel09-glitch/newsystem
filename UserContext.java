package com.library;

public class UserContext {
    private static volatile AdminUser currentUser;

    public static void setCurrentUser(AdminUser user) {
        currentUser = user;
    }

    public static AdminUser getCurrentUser() {
        return currentUser;
    }

    public static String getCurrentUserDisplayName() {
        AdminUser u = currentUser;
        return (u != null) ? u.getFullName() : null;
    }

    public static String getCurrentUsername() {
        AdminUser u = currentUser;
        return (u != null) ? u.getUsername() : null;
    }
}
