package com.um.rainguard.auth;

import com.um.rainguard.data.model.UserRole;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.HashMap;
import java.util.Map;

/**
 * Pure-Java encoder/decoder for {@link AuthAccount} using UTF-8 URL-encoded {@code key=value}
 * pairs joined by {@code &}. Works identically on Android API 24+ and plain JVM unit tests.
 */
public final class AccountCodec {
    private static final String UTF_8 = "UTF-8";

    private AccountCodec() {}

    public static String encode(AuthAccount account) {
        StringBuilder sb = new StringBuilder();
        append(sb, "email", account.email);
        append(sb, "displayName", account.displayName);
        append(sb, "userRole", account.userRole.name());
        append(sb, "matricNo", account.matricNo == null ? "" : account.matricNo);
        append(sb, "passwordSalt", account.passwordSalt);
        append(sb, "passwordHash", account.passwordHash);
        append(sb, "provider", account.provider);
        append(sb, "createdAt", Long.toString(account.createdAt));
        return sb.toString();
    }

    public static AuthAccount decode(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        Map<String, String> fields = new HashMap<>();
        String[] pairs = raw.split("&");
        for (String pair : pairs) {
            int eq = pair.indexOf('=');
            if (eq <= 0) continue;
            String key = urlDecode(pair.substring(0, eq));
            String value = urlDecode(pair.substring(eq + 1));
            fields.put(key, value);
        }
        String email = fields.get("email");
        if (email == null || email.trim().isEmpty()) {
            return null;
        }
        UserRole role;
        try {
            String roleName = fields.get("userRole");
            role = (roleName == null || roleName.isEmpty()) ? UserRole.STUDENT : UserRole.valueOf(roleName);
        } catch (IllegalArgumentException invalid) {
            role = UserRole.STUDENT;
        }
        long createdAt = 0L;
        String createdAtStr = fields.get("createdAt");
        if (createdAtStr != null && !createdAtStr.isEmpty()) {
            try {
                createdAt = Long.parseLong(createdAtStr);
            } catch (NumberFormatException ignored) {
                createdAt = 0L;
            }
        }
        return new AuthAccount(
                email,
                fields.get("displayName"),
                role,
                fields.get("matricNo"),
                fields.get("passwordSalt"),
                fields.get("passwordHash"),
                fields.get("provider"),
                createdAt
        );
    }

    private static void append(StringBuilder sb, String key, String value) {
        if (sb.length() > 0) sb.append('&');
        sb.append(urlEncode(key)).append('=').append(urlEncode(value == null ? "" : value));
    }

    private static String urlEncode(String value) {
        try {
            return URLEncoder.encode(value, UTF_8);
        } catch (UnsupportedEncodingException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static String urlDecode(String value) {
        try {
            return URLDecoder.decode(value, UTF_8);
        } catch (UnsupportedEncodingException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
