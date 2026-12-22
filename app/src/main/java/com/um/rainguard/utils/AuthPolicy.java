package com.um.rainguard.utils;

import com.um.rainguard.data.model.UserRole;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Pure Java demo authentication and role policy rules. */
public final class AuthPolicy {
    public static final String STUDENT_PASSWORD = "RainGuard123!";
    public static final String ADMIN_PASSWORD = "RainGuardAdmin123!";

    public static final Set<String> ADMIN_EMAILS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("admin@um.edu.my")));

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private AuthPolicy() {}

    public static String normalise(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean isValidEmail(String email) {
        String normalised = normalise(email);
        return !normalised.isEmpty() && EMAIL_PATTERN.matcher(normalised).matches();
    }

    public static boolean isAdminEmail(String email) {
        return ADMIN_EMAILS.contains(normalise(email));
    }

    /** Returns an error message when login is rejected, or null when allowed. */
    public static String validateLogin(String role, String email, String password) {
        String normalised = normalise(email);
        String safePassword = password == null ? "" : password;
        if ("admin".equals(role)) {
            if (!isAdminEmail(normalised)) {
                return "This email is not an admin account.";
            }
            if (!ADMIN_PASSWORD.equals(safePassword)) {
                return "Incorrect admin password.";
            }
            return null;
        }
        if ("student".equals(role)) {
            if (isAdminEmail(normalised)) {
                return "Use Admin sign-in for this account.";
            }
            if (!STUDENT_PASSWORD.equals(safePassword)) {
                return "Incorrect password.";
            }
            return null;
        }
        return "Choose a role first.";
    }

    public static boolean isValidSession(String role, String email) {
        String normalised = normalise(email);
        if (normalised.isEmpty()) return false;
        if ("admin".equals(role)) return isAdminEmail(normalised);
        if ("student".equals(role)) return !isAdminEmail(normalised);
        return false;
    }

    public static UserRole roleForNewUser(String requestedRole, String email) {
        if ("admin".equals(requestedRole) && isAdminEmail(email)) {
            return UserRole.ADMIN;
        }
        return UserRole.STUDENT;
    }
}
