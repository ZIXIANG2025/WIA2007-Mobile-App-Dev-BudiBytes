package com.um.rainguard.aitriage;

import java.util.regex.Pattern;

public final class AiTriagePrivacy {
    private static final Pattern EMAIL = Pattern.compile(
            "(?i)\\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}\\b");
    private static final Pattern PHONE = Pattern.compile(
            "(?<!\\w)\\+?\\d[\\d().\\s-]{6,}\\d(?!\\w)");
    private static final Pattern MATRIC = Pattern.compile(
            "(?i)\\b[A-Z]{1,3}[- ]?\\d{5,12}\\b");

    private AiTriagePrivacy() {
    }

    public static String redact(String text) {
        if (text == null) return null;
        String redacted = EMAIL.matcher(text).replaceAll("[redacted]");
        redacted = PHONE.matcher(redacted).replaceAll("[redacted]");
        return MATRIC.matcher(redacted).replaceAll("[redacted]");
    }

    static String safePhotoUri(String photoUri) {
        return photoUri == null || photoUri.equals(redact(photoUri)) ? photoUri : null;
    }
}
