package com.um.rainguard.auth;

import com.um.rainguard.data.model.UserRole;
import com.um.rainguard.utils.AuthPolicy;

/**
 * Immutable credential/profile record kept in {@link AccountStore}.
 * Passwords are stored strictly as PBKDF2-HMAC-SHA256 salted hashes, never plaintext,
 * and never written into the Room {@code users} table.
 */
public final class AuthAccount {
    public static final String PROVIDER_LOCAL = "local";
    public static final String PROVIDER_FIREBASE = "firebase";
    public static final String PROVIDER_GOOGLE = "google";
    public static final String PROVIDER_DEMO = "demo";

    public final String email;
    public final String displayName;
    public final UserRole userRole;
    public final String matricNo;
    public final String passwordSalt;
    public final String passwordHash;
    public final String provider;
    public final long createdAt;

    public AuthAccount(String email,
                       String displayName,
                       UserRole userRole,
                       String matricNo,
                       String passwordSalt,
                       String passwordHash,
                       String provider,
                       long createdAt) {
        this.email = AuthPolicy.normalise(email);
        this.displayName = displayName == null ? "" : displayName.trim();
        this.userRole = userRole == null ? UserRole.STUDENT : userRole;
        String trimmedMatric = matricNo == null ? "" : matricNo.trim();
        this.matricNo = trimmedMatric.isEmpty() ? null : trimmedMatric;
        this.passwordSalt = passwordSalt == null ? "" : passwordSalt;
        this.passwordHash = passwordHash == null ? "" : passwordHash;
        this.provider = (provider == null || provider.trim().isEmpty()) ? PROVIDER_LOCAL : provider.trim();
        this.createdAt = createdAt;
    }

    public boolean isAdmin() {
        return userRole == UserRole.ADMIN;
    }

    public String portalRole() {
        return isAdmin() ? "admin" : "student";
    }

    public boolean hasPassword() {
        return passwordHash != null && !passwordHash.isEmpty();
    }

    public AuthAccount withRole(UserRole newRole) {
        return new AuthAccount(email, displayName, newRole, matricNo,
                passwordSalt, passwordHash, provider, createdAt);
    }

    public AuthAccount withPasswordAndProvider(String newSalt, String newHash, String newProvider) {
        return new AuthAccount(email, displayName, userRole, matricNo,
                newSalt, newHash, newProvider, createdAt);
    }

    public AuthAccount withDisplayNameIfEmpty(String candidateName) {
        if (!displayName.isEmpty() || candidateName == null || candidateName.trim().isEmpty()) {
            return this;
        }
        return new AuthAccount(email, candidateName.trim(), userRole, matricNo,
                passwordSalt, passwordHash, provider, createdAt);
    }
}
