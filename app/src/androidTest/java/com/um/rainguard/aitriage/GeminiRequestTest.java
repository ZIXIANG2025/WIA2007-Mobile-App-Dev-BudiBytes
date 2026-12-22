package com.um.rainguard.aitriage;

import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.Severity;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.*;

/** Exercise Android's JSON implementation without sending reports to Google. */
public class GeminiRequestTest {
    private final GeminiAiTriageClient client = new GeminiAiTriageClient("test-only");

    private static class Stub extends HttpURLConnection {
        final ByteArrayOutputStream body = new ByteArrayOutputStream();
        String response = "{}";
        int status = 200;

        Stub(URL url) { super(url); }
        @Override public void connect() {}
        @Override public void disconnect() {}
        @Override public boolean usingProxy() { return false; }
        @Override public int getResponseCode() { return status; }
        @Override public ByteArrayOutputStream getOutputStream() { return body; }
        @Override public ByteArrayInputStream getInputStream() {
            return new ByteArrayInputStream(response.getBytes(StandardCharsets.UTF_8));
        }
    }

    @Test public void flashRequestAndMultipartAnswer() throws Exception {
        Report report = new Report();
        report.description = "A fallen tree completely blocks the entrance";
        report.severity = Severity.LOW;
        report.category = ReportCategory.OTHER;
        Stub stub = new Stub(new URL("https://example.invalid"));
        String answer = new JSONObject().put("category", "FALLEN_TREE").put("severity", "HIGH")
                .put("confidence", 0.9).put("summary", "Tree").put("nextAction", "Inspect")
                .put("safetyAdvice", "Avoid").toString();
        JSONArray parts = new JSONArray()
                .put(new JSONObject().put("thought", true).put("text", "ignore"))
                .put(new JSONObject().put("text", answer.substring(0, 10)))
                .put(new JSONObject().put("text", answer.substring(10)));
        JSONObject candidate = new JSONObject().put("content", new JSONObject().put("parts", parts));
        stub.response = new JSONObject().put("candidates", new JSONArray().put(candidate)).toString();
        AiTriageResult result = client.send(new TriageInput(report), url -> {
            assertEquals("https://generativelanguage.googleapis.com/v1beta/models/"
                    + "gemini-3.6-flash:generateContent", url.toString());
            return stub;
        });
        assertEquals("POST", stub.getRequestMethod());
        assertEquals("test-only", stub.getRequestProperty("x-goog-api-key"));
        assertFalse(stub.getInstanceFollowRedirects());
        JSONObject request = new JSONObject(stub.body.toString("UTF-8"));
        assertEquals("application/json", request.getJSONObject("generationConfig")
                .getString("responseMimeType"));
        assertTrue(request.getJSONArray("contents").toString().contains(report.description));
        assertEquals("gemini-3.6-flash", result.modelName);
        assertEquals(ReportCategory.FALLEN_TREE, result.category);
        assertEquals(Severity.HIGH, result.severity);
    }

    @Test(expected = AiTriageUnavailableException.class)
    public void unavailableModelNeedsManualReview() throws Exception {
        client.send(new TriageInput(new Report()), url -> {
            Stub stub = new Stub(url);
            stub.status = 404;
            return stub;
        });
    }

    @Test(expected = AiTriageUnavailableException.class)
    public void missingCandidatesNeedsManualReview() throws Exception {
        client.send(new TriageInput(new Report()), Stub::new);
    }

    @Test(expected = AiTriageUnavailableException.class)
    public void blankKeyFailsBeforeNetworkAccess() throws Exception {
        new GeminiAiTriageClient(" ").analyze(new TriageInput(new Report()));
    }
}
