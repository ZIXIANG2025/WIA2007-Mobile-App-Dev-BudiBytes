package com.um.rainguard.aitriage;

import com.um.rainguard.data.model.AiStatus;
import com.um.rainguard.data.model.AiTriage;
import com.um.rainguard.data.model.Report;

import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Runs bounded AI analysis and turns all provider failures into a manual-review triage row. */
public final class AiTriageService {
    private static final long TIMEOUT_MILLIS = 10_000L;
    private static final String FAILED_MESSAGE = "AI analysis failed; manual review required.";
    private static final String MALFORMED_MESSAGE = "AI response was incomplete or malformed.";

    private final AiTriageClient client;
    private final long timeoutMillis;

    public AiTriageService(AiTriageClient client) {
        this(client, TIMEOUT_MILLIS);
    }

    AiTriageService(AiTriageClient client, long timeoutMillis) {
        if (timeoutMillis <= 0L) throw new IllegalArgumentException("Timeout must be positive.");
        this.client = client;
        this.timeoutMillis = timeoutMillis;
    }

    public AiTriage triageReport(Report report, List<String> duplicateIds) {
        AiTriage triage = new AiTriage();
        triage.reportId = report.reportId;
        triage.possibleDuplicateIds = String.join(",", duplicateIds);

        long startNanos = System.nanoTime();
        ExecutorService executor = Executors.newSingleThreadExecutor();
        Future<AiTriageResult> resultFuture = executor.submit(
                () -> client.analyze(new TriageInput(report)));
        try {
            AiTriageResult result = resultFuture.get(timeoutMillis, TimeUnit.MILLISECONDS);
            if (!isComplete(result)) {
                fail(triage, MALFORMED_MESSAGE);
            } else {
                triage.status = AiStatus.SUCCESS;
                triage.suggestedCategory = result.category;
                triage.suggestedSeverity = result.severity;
                triage.confidence = result.confidence;
                triage.summary = AiTriagePrivacy.redact(result.summary);
                triage.suggestedAction = AiTriagePrivacy.redact(result.nextAction);
                triage.safetyAdviceGenerated = AiTriagePrivacy.redact(result.safetyAdvice);
                triage.modelName = AiTriagePrivacy.redact(result.modelName);
            }
        } catch (TimeoutException exception) {
            resultFuture.cancel(true);
            triage.status = AiStatus.TIMEOUT;
            triage.errorMessage = "AI analysis timed out; manual review required.";
        } catch (InterruptedException exception) {
            resultFuture.cancel(true);
            Thread.currentThread().interrupt();
            triage.status = AiStatus.TIMEOUT;
            triage.errorMessage = "AI analysis was interrupted; manual review required.";
        } catch (ExecutionException exception) {
            Throwable cause = exception.getCause();
            String message;
            if (cause instanceof AiTriageUnavailableException) {
                message = cause.getMessage() != null && !cause.getMessage().trim().isEmpty()
                        ? cause.getMessage()
                        : "No AI provider is configured.";
            } else if (cause != null && cause.getMessage() != null && !cause.getMessage().trim().isEmpty()) {
                message = cause.getMessage();
            } else {
                message = FAILED_MESSAGE;
            }
            fail(triage, message);
        } finally {
            executor.shutdownNow();
            triage.latencyMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
            triage.createdAt = System.currentTimeMillis();
        }
        return triage;
    }

    private boolean isComplete(AiTriageResult result) {
        return result != null
                && result.category != null
                && result.severity != null
                && Float.isFinite(result.confidence)
                && result.confidence >= 0f
                && result.confidence <= 1f
                && hasText(result.summary)
                && hasText(result.nextAction)
                && hasText(result.safetyAdvice);
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private void fail(AiTriage triage, String message) {
        triage.status = AiStatus.FAILED;
        triage.errorMessage = AiTriagePrivacy.redact(message);
        triage.suggestedCategory = null;
        triage.suggestedSeverity = null;
        triage.confidence = null;
        triage.summary = null;
        triage.suggestedAction = null;
        triage.safetyAdviceGenerated = null;
        triage.modelName = null;
    }
}
