package com.um.rainguard.auth;

import com.um.rainguard.cloud.CloudConfig;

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

/**
 * Firebase Identity Toolkit REST client using {@link HttpURLConnection} so no extra Firebase
 * Auth SDK is required. Falls back cleanly to local authentication when unconfigured, offline,
 * or when Email/Password or Google providers are disabled in Firebase Console.
 */
public final class FirebaseAuthClient implements RemoteAuthGateway {
    private static final String BASE_URL = "https://identitytoolkit.googleapis.com/v1/accounts:";
    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS = 15_000;

    private final String apiKey;

    public FirebaseAuthClient(CloudConfig config) {
        this.apiKey = (config != null && config.hasApiKey()) ? config.apiKey : "";
    }

    @Override
    public boolean isConfigured() {
        return !apiKey.isEmpty();
    }

    @Override
    public RemoteAuthResult signUpWithEmail(String email, String password, String displayName) {
        if (!isConfigured()) {
            return RemoteAuthResult.fallback("Firebase Auth is not configured.");
        }
        try {
            JSONObject payload = new JSONObject()
                    .put("email", email)
                    .put("password", password)
                    .put("returnSecureToken", true);
            Response response = post("signUp", payload);
            if (!response.isOk()) {
                return mapError(response);
            }
            JSONObject body = new JSONObject(response.body);
            String idToken = body.optString("idToken", "");
            if (!idToken.isEmpty() && displayName != null && !displayName.trim().isEmpty()) {
                try {
                    JSONObject update = new JSONObject()
                            .put("idToken", idToken)
                            .put("displayName", displayName.trim())
                            .put("returnSecureToken", false);
                    post("update", update);
                } catch (IOException | JSONException ignored) {
                    // Profile display name is already persisted locally and in Room.
                }
            }
            return RemoteAuthResult.success(displayName);
        } catch (IOException offline) {
            return RemoteAuthResult.fallback("Network unavailable; using local account store.");
        } catch (JSONException badJson) {
            return RemoteAuthResult.fallback("Unexpected authentication server response.");
        }
    }

    @Override
    public RemoteAuthResult signInWithEmail(String email, String password) {
        if (!isConfigured()) {
            return RemoteAuthResult.fallback("Firebase Auth is not configured.");
        }
        try {
            JSONObject payload = new JSONObject()
                    .put("email", email)
                    .put("password", password)
                    .put("returnSecureToken", true);
            Response response = post("signInWithPassword", payload);
            if (!response.isOk()) {
                return mapError(response);
            }
            JSONObject body = new JSONObject(response.body);
            return RemoteAuthResult.success(body.optString("displayName", ""));
        } catch (IOException offline) {
            return RemoteAuthResult.fallback("Network unavailable; using local account store.");
        } catch (JSONException badJson) {
            return RemoteAuthResult.fallback("Unexpected authentication server response.");
        }
    }

    @Override
    public RemoteAuthResult signInWithGoogleIdToken(String googleIdToken) {
        if (!isConfigured() || googleIdToken == null || googleIdToken.trim().isEmpty()) {
            return RemoteAuthResult.fallback("Google token or Firebase API key unavailable.");
        }
        try {
            String postBody = "id_token=" + URLEncoder.encode(googleIdToken, "UTF-8")
                    + "&providerId=google.com";
            JSONObject payload = new JSONObject()
                    .put("postBody", postBody)
                    .put("requestUri", "http://localhost")
                    .put("returnIdpCredential", true)
                    .put("returnSecureToken", true);
            Response response = post("signInWithIdp", payload);
            if (!response.isOk()) {
                return mapError(response);
            }
            JSONObject body = new JSONObject(response.body);
            return RemoteAuthResult.success(body.optString("displayName", ""));
        } catch (IOException offline) {
            return RemoteAuthResult.fallback("Network unavailable; using local Google profile.");
        } catch (JSONException badJson) {
            return RemoteAuthResult.fallback("Unexpected authentication server response.");
        }
    }

    private RemoteAuthResult mapError(Response response) {
        String code = parseErrorCode(response.body);
        if ("EMAIL_EXISTS".equals(code)) {
            return RemoteAuthResult.failure(RemoteAuthResult.Status.EMAIL_EXISTS,
                    "An account with this email already exists.");
        }
        if ("INVALID_LOGIN_CREDENTIALS".equals(code)
                || "INVALID_PASSWORD".equals(code)
                || "EMAIL_NOT_FOUND".equals(code)
                || "USER_DISABLED".equals(code)) {
            return RemoteAuthResult.failure(RemoteAuthResult.Status.INVALID_CREDENTIALS,
                    "Incorrect email or password.");
        }
        if (code.startsWith("WEAK_PASSWORD")) {
            return RemoteAuthResult.failure(RemoteAuthResult.Status.WEAK_PASSWORD,
                    "Password must be at least 8 characters.");
        }
        if ("OPERATION_NOT_ALLOWED".equals(code)
                || "CONFIGURATION_NOT_FOUND".equals(code)
                || "ADMIN_ONLY_OPERATION".equals(code)
                || code.isEmpty()) {
            return RemoteAuthResult.fallback("Firebase provider not enabled; using local account store.");
        }
        return RemoteAuthResult.failure(RemoteAuthResult.Status.ERROR,
                "Authentication error (" + code + ").");
    }

    private static String parseErrorCode(String body) {
        if (body == null || body.trim().isEmpty()) return "";
        try {
            JSONObject root = new JSONObject(body);
            JSONObject error = root.optJSONObject("error");
            if (error == null) return "";
            String message = error.optString("message", "").trim();
            int space = message.indexOf(' ');
            return space > 0 ? message.substring(0, space) : message;
        } catch (JSONException ignored) {
            return "";
        }
    }

    private Response post(String action, JSONObject payload) throws IOException {
        String url = BASE_URL + action + "?key=" + URLEncoder.encode(apiKey, "UTF-8");
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setUseCaches(false);
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            byte[] bytes = payload.toString().getBytes(StandardCharsets.UTF_8);
            connection.setDoOutput(true);
            connection.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(bytes);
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
            byte[] buffer = new byte[4096];
            int read;
            while ((read = source.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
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
    }
}
