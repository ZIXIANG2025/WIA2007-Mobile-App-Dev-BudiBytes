package com.um.rainguard.cloud;

import android.content.Context;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Reads assets/cloud.properties. The file is git-ignored, so each developer adds their own copy
 * (see docs/cloud/README.md). Without it the app works exactly as before: on this phone only.
 */
public final class CloudConfig {
    private static final String FILE = "cloud.properties";

    public final String databaseUrl;
    public final String apiKey;
    public final String googleWebClientId;

    private CloudConfig(String databaseUrl, String apiKey, String googleWebClientId) {
        this.databaseUrl = databaseUrl;
        this.apiKey = apiKey;
        this.googleWebClientId = googleWebClientId;
    }

    public static CloudConfig load(Context context) {
        Properties values = new Properties();
        try (InputStream in = context.getAssets().open(FILE)) {
            values.load(in);
        } catch (IOException missing) {
            return new CloudConfig("", "", "");
        }
        return new CloudConfig(
                clean(values.getProperty("databaseUrl")),
                clean(values.getProperty("apiKey")),
                clean(values.getProperty("googleWebClientId")));
    }

    public boolean isEnabled() {
        return databaseUrl.startsWith("https://") && !databaseUrl.contains("YOUR-")
                && hasApiKey();
    }

    public boolean hasApiKey() {
        return !apiKey.isEmpty() && !apiKey.contains("YOUR-");
    }

    public boolean hasGoogleWebClientId() {
        return !googleWebClientId.isEmpty() && !googleWebClientId.contains("YOUR-");
    }

    private static String clean(String value) {
        if (value == null) return "";
        String trimmed = value.trim();
        while (trimmed.endsWith("/")) trimmed = trimmed.substring(0, trimmed.length() - 1);
        return trimmed;
    }
}
