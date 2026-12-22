package com.um.rainguard.cloud;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Talks to Firebase Realtime Database over HTTPS, so no extra library is needed. Each phone signs
 * in to Firebase anonymously; that is separate from the demo login on the first screen.
 */
final class CloudApi implements CloudSyncEngine.RemoteStore {

    interface TokenStore {
        String loadRefreshToken();

        void saveRefreshToken(String token);
    }

    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS = 15_000;

    private final String rootUrl;
    private final String apiKey;
    private final String signUpUrl;
    private final String refreshUrl;
    private final TokenStore tokens;

    private String idToken;
    private long idTokenExpiresAt;

    CloudApi(String databaseUrl, String apiKey, TokenStore tokens) {
        this(databaseUrl, apiKey, tokens,
                "https://identitytoolkit.googleapis.com/v1/accounts:signUp",
                "https://securetoken.googleapis.com/v1/token");
    }

    CloudApi(String databaseUrl, String apiKey, TokenStore tokens, String signUpUrl, String refreshUrl) {
        this.rootUrl = databaseUrl + "/rainguard.json";
        this.apiKey = apiKey;
        this.tokens = tokens;
        this.signUpUrl = signUpUrl;
        this.refreshUrl = refreshUrl;
    }

    @Override
    public Map<CloudTable, Map<String, Map<String, Object>>> fetch() throws IOException {
        try {
            return CloudJson.read(database(null));
        } catch (JSONException broken) {
            throw new IOException("Unreadable cloud answer", broken);
        }
    }

    @Override
    public void update(Map<String, Object> changes) throws IOException {
        try {
            database(CloudJson.changes(changes));
        } catch (JSONException broken) {
            throw new IOException("Could not write changes as JSON", broken);
        }
    }

    /** GET when body is null, otherwise a PATCH. Signs in again once if the token was refused. */
    private String database(String patchBody) throws IOException {
        for (int attempt = 0; ; attempt++) {
            String url = rootUrl + "?auth=" + encode(token());
            Response response = patchBody == null
                    ? call(url, null, null, false)
                    : call(url + "&print=silent", patchBody, "application/json; charset=utf-8", true);
            if (response.isOk()) return response.body;
            // Firebase uses 401 both for an old token and for a security rule that said no.
            if (response.code == 401 && attempt == 0) {
                idToken = null;
                continue;
            }
            String message = "Cloud database answered " + response.code + ": " + response.shortBody();
            if (patchBody != null && (response.code == 400 || response.code == 401)) {
                throw new CloudSyncEngine.RejectedException(message);
            }
            throw new IOException(message);
        }
    }

    private String token() throws IOException {
        if (idToken != null && System.currentTimeMillis() < idTokenExpiresAt) return idToken;
        try {
            String saved = tokens.loadRefreshToken();
            if (saved != null && !saved.isEmpty()) {
                Response response = call(refreshUrl + "?key=" + encode(apiKey),
                        "grant_type=refresh_token&refresh_token=" + encode(saved),
                        "application/x-www-form-urlencoded", false);
                if (response.isOk()) {
                    JSONObject json = new JSONObject(response.body);
                    return remember(json.getString("id_token"), json.getString("refresh_token"),
                            json.getString("expires_in"));
                }
                if (response.code != 400) {
                    throw new IOException("Cloud sign-in answered " + response.code + ": " + response.shortBody());
                }
                // 400: this phone's cloud account was deleted. Make a new one below.
            }
            Response response = call(signUpUrl + "?key=" + encode(apiKey),
                    "{\"returnSecureToken\":true}", "application/json; charset=utf-8", false);
            if (!response.isOk()) {
                throw new IOException("Cloud sign-in answered " + response.code + ": " + response.shortBody());
            }
            JSONObject json = new JSONObject(response.body);
            return remember(json.getString("idToken"), json.getString("refreshToken"),
                    json.getString("expiresIn"));
        } catch (JSONException broken) {
            throw new IOException("Unreadable sign-in answer", broken);
        }
    }

    private String remember(String token, String refreshToken, String seconds) {
        long lifetime;
        try {
            lifetime = Long.parseLong(seconds);
        } catch (NumberFormatException unexpected) {
            lifetime = 3600L;
        }
        idToken = token;
        idTokenExpiresAt = System.currentTimeMillis() + Math.max(0L, lifetime - 300L) * 1000L;
        tokens.saveRefreshToken(refreshToken);
        return token;
    }

    private static final class Response {
        final int code;
        final String body;

        Response(int code, String body) {
            this.code = code;
            this.body = body;
        }

        boolean isOk() {
            return code >= 200 && code < 300;
        }

        String shortBody() {
            String oneLine = body.replace('\n', ' ').trim();
            return oneLine.length() > 200 ? oneLine.substring(0, 200) : oneLine;
        }
    }

    private static Response call(String url, String body, String contentType, boolean patch)
            throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setUseCaches(false);
            if (body != null) {
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                connection.setRequestMethod("POST");
                if (patch) connection.setRequestProperty("X-HTTP-Method-Override", "PATCH");
                connection.setRequestProperty("Content-Type", contentType);
                connection.setDoOutput(true);
                connection.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream out = connection.getOutputStream()) {
                    out.write(bytes);
                }
            }
            int code = connection.getResponseCode();
            InputStream in = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            return new Response(code, readAll(in));
        } finally {
            connection.disconnect();
        }
    }

    private static String readAll(InputStream in) throws IOException {
        if (in == null) return "";
        try (InputStream source = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = source.read(buffer)) != -1) out.write(buffer, 0, read);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static String encode(String value) throws IOException {
        return URLEncoder.encode(value, "UTF-8");
    }
}
