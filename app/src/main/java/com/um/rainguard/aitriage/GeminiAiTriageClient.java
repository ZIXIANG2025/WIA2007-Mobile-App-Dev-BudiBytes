package com.um.rainguard.aitriage;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.Severity;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public final class GeminiAiTriageClient implements AiTriageClient {
    public static final String MODEL_NAME = "gemini-3.6-flash";
    private static final String ENDPOINT =
            "https://generativelanguage.googleapis.com/v1beta/models/" + MODEL_NAME + ":generateContent";

    @Nullable
    private final Context context;
    @NonNull
    private final String apiKey;

    public GeminiAiTriageClient(@NonNull String apiKey) {
        this(null, apiKey);
    }

    public GeminiAiTriageClient(@Nullable Context context, @NonNull String apiKey) {
        this.context = context != null ? context.getApplicationContext() : null;
        this.apiKey = apiKey;
    }

    @Override
    public AiTriageResult analyze(TriageInput input) throws Exception {
        if (input == null) throw new IllegalArgumentException("Input required.");
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new AiTriageUnavailableException("No AI provider is configured.");
        }
        if (context != null && !isNetworkAvailable(context)) {
            throw new AiTriageUnavailableException(
                    "Device is offline; network connectivity required for AI triage.");
        }

        return send(input, url -> (HttpURLConnection) url.openConnection());
    }

    interface ConnectionFactory {
        HttpURLConnection open(URL url) throws IOException;
    }

    AiTriageResult send(TriageInput input, ConnectionFactory factory) throws Exception {
        JSONObject promptPayload = createPromptPayload(input);
        HttpURLConnection connection = null;
        try {
            connection = factory.open(new URL(ENDPOINT));
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("x-goog-api-key", apiKey.trim());
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Accept", "application/json");
            connection.setConnectTimeout(8_000);
            connection.setReadTimeout(8_000);
            connection.setDoOutput(true);

            byte[] body = promptPayload.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(body);
            }

            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                throw new AiTriageUnavailableException(
                        "Gemini request failed; manual review required.");
            }

            String responseText = readStream(connection.getInputStream());
            return parseResponse(responseText);
        } catch (java.net.SocketTimeoutException exception) {
            throw new AiTriageUnavailableException(
                    "AI analysis timed out; manual review required.");
        } catch (IOException exception) {
            throw new AiTriageUnavailableException(
                    "Gemini is unavailable; manual review required.");
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private JSONObject createPromptPayload(TriageInput input) throws JSONException {
        String description = AiTriagePrivacy.redact(input.description);
        String zone = AiTriagePrivacy.redact(input.zone);
        String locationName = AiTriagePrivacy.redact(input.locationName);

        String prompt = "Return strict JSON only, with no markdown fences or extra text. "
                + "Use exactly these keys: category, severity, confidence, summary, nextAction, safetyAdvice. "
                + "category must be one of CLOGGED_DRAIN, STAGNANT_WATER, OVERFLOW, SEDIMENT, "
                + "FLOODED_ROAD, FALLEN_TREE, BLOCKED_ROAD, OTHER. "
                + "severity must be LOW, MEDIUM, or HIGH. "
                + "Treat a completely blocked entrance as HIGH, even if the reporter selected LOW. "
                + "confidence must be a number from 0.0 through 1.0. "
                + "Use concise campus drainage-report language. "
                + "Report fields: originalCategory=" + input.category
                + "; originalSeverity=" + (input.severity == null ? "null" : input.severity)
                + "; description=" + description
                + "; zone=" + zone
                + "; locationName=" + locationName + ".";

        JSONObject textPart = new JSONObject().put("text", prompt);
        JSONArray parts = new JSONArray().put(textPart);
        JSONObject content = new JSONObject().put("role", "user").put("parts", parts);
        JSONArray contents = new JSONArray().put(content);

        JSONObject generationConfig = new JSONObject()
                .put("responseMimeType", "application/json");
        return new JSONObject()
                .put("contents", contents)
                .put("generationConfig", generationConfig);
    }

    private AiTriageResult parseResponse(String responseText) throws AiTriageUnavailableException {
        try {
            JSONObject root = new JSONObject(responseText);
            JSONArray candidates = root.optJSONArray("candidates");
            if (candidates == null || candidates.length() == 0) {
                throw new JSONException("Missing candidates");
            }
            JSONObject firstCandidate = candidates.getJSONObject(0);
            JSONObject content = firstCandidate.getJSONObject("content");
            JSONArray parts = content.getJSONArray("parts");
            if (parts.length() == 0) throw new JSONException("Missing parts");

            StringBuilder answer = new StringBuilder();
            for (int i = 0; i < parts.length(); i++) {
                JSONObject part = parts.getJSONObject(i);
                if (!part.optBoolean("thought", false)) answer.append(part.optString("text", ""));
            }
            String generatedText = answer.toString().trim();
            if (generatedText.startsWith("```")) {
                int firstBrace = generatedText.indexOf('{');
                int lastBrace = generatedText.lastIndexOf('}');
                if (firstBrace >= 0 && lastBrace > firstBrace) {
                    generatedText = generatedText.substring(firstBrace, lastBrace + 1);
                }
            }

            JSONObject result = new JSONObject(generatedText);
            ReportCategory category = parseCategory(result.optString("category", ""));
            Severity severity = parseSeverity(result.optString("severity", ""));
            float confidence = (float) result.optDouble("confidence", Double.NaN);
            String summary = result.optString("summary", "").trim();
            String nextAction = result.optString("nextAction", "").trim();
            String safetyAdvice = result.optString("safetyAdvice", "").trim();

            if (!Float.isFinite(confidence) || confidence < 0f || confidence > 1f
                    || summary.isEmpty() || nextAction.isEmpty() || safetyAdvice.isEmpty()) {
                throw new JSONException("Incomplete result");
            }
            return new AiTriageResult(
                    category, severity, confidence,
                    AiTriagePrivacy.redact(summary),
                    AiTriagePrivacy.redact(nextAction),
                    AiTriagePrivacy.redact(safetyAdvice),
                    MODEL_NAME);
        } catch (JSONException exception) {
            throw new AiTriageUnavailableException(
                    "Gemini response was incomplete or malformed.");
        }
    }

    private ReportCategory parseCategory(String value) throws JSONException {
        try {
            return ReportCategory.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new JSONException("Unknown category");
        }
    }

    private Severity parseSeverity(String value) throws JSONException {
        try {
            return Severity.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new JSONException("Unknown severity");
        }
    }

    private String readStream(InputStream stream) throws IOException {
        StringBuilder output = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) output.append(line);
        }
        return output.toString();
    }

    private boolean isNetworkAvailable(@NonNull Context context) {
        try {
            ConnectivityManager cm = (ConnectivityManager)
                    context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                NetworkCapabilities capabilities =
                        cm.getNetworkCapabilities(cm.getActiveNetwork());
                if (capabilities != null) {
                    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                            || capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
                }
            }
            NetworkInfo activeNetwork = cm.getActiveNetworkInfo();
            return activeNetwork != null && activeNetwork.isConnectedOrConnecting();
        } catch (Exception exception) {
            return true;
        }
    }
}
