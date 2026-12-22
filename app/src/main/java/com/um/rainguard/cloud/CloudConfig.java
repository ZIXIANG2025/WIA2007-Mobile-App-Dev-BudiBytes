package com.um.rainguard.cloud;

import android.content.Context;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Reads assets/cloud.properties. The file is git-ignored, so each developer adds their own copy
 * (see docs/cloud/README.md). Without it the app works exactly as before: on this phone only.
 */
final class CloudConfig {
    private static final String FILE = "cloud.properties";

    final String databaseUrl;
    final String apiKey;

    private CloudConfig(String databaseUrl, String apiKey) {
        this.databaseUrl = databaseUrl;
        this.apiKey = apiKey;
    }

    static CloudConfig load(Context context) {
        Properties values = new Properties();
        try (InputStream in = context.getAssets().open(FILE)) {
            values.load(in);
        } catch (IOException missing) {
            return new CloudConfig("", "");
        }
        return new CloudConfig(clean(values.getProperty("databaseUrl")), clean(values.getProperty("apiKey")));
    }

    boolean isEnabled() {
        return databaseUrl.startsWith("https://") && !databaseUrl.contains("YOUR-")
                && !apiKey.isEmpty() && !apiKey.contains("YOUR-");
    }

    private static String clean(String value) {
        if (value == null) return "";
        String trimmed = value.trim();
        while (trimmed.endsWith("/")) trimmed = trimmed.substring(0, trimmed.length() - 1);
        return trimmed;
    }
}
