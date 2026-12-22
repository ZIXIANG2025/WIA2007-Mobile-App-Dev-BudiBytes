package com.um.rainguard.aitriage;

import com.um.rainguard.data.model.AiTriage;
import com.um.rainguard.data.model.AiStatus;
import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.Severity;

import org.junit.Test;

import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class AiTriageServiceTest {

    @Test
    public void unconfiguredProviderCreatesManualReviewTriage() {
        Report report = report();

        AiTriage triage =
                new AiTriageService(new UnconfiguredAiTriageClient()).triageReport(
                        report, Collections.emptyList());

        assertEquals(AiStatus.FAILED, triage.status);
        assertEquals("No AI provider is configured.", triage.errorMessage);
        assertEquals(report.reportId, triage.reportId);
        assertNull(triage.summary);
    }

    @Test
    public void successfulProviderResponseIsStoredAsStructuredSuggestion() {
        AiTriageClient client = input -> new AiTriageResult(
                ReportCategory.CLOGGED_DRAIN, Severity.HIGH, 0.9f,
                "Blocked drain reported to student@um.edu.my.",
                "Inspect it; call +60123456789.",
                "Avoid the flooded path; matric A12345678.", "test-model");

        AiTriage triage =
                new AiTriageService(client).triageReport(report(), Collections.emptyList());

        assertEquals(AiStatus.SUCCESS, triage.status);
        assertEquals(ReportCategory.CLOGGED_DRAIN, triage.suggestedCategory);
        assertEquals(Severity.HIGH, triage.suggestedSeverity);
        assertEquals(Float.valueOf(0.9f), triage.confidence);
        assertFalse(triage.summary.contains("student@um.edu.my"));
        assertFalse(triage.suggestedAction.contains("60123456789"));
        assertFalse(triage.safetyAdviceGenerated.contains("A12345678"));
        assertEquals("test-model", triage.modelName);
    }

    @Test
    public void malformedResponseIsRejectedAndPersonalDataIsRedacted() {
        Report report = report();
        report.description = "Call +60123456789 or email student@um.edu.my. Matric A12345678.";
        report.photoUri = "content://photos/student@um.edu.my/image.jpg";
        AiTriageClient client = input -> {
            assertFalse(input.description.contains("student@um.edu.my"));
            assertFalse(input.description.contains("60123456789"));
            assertFalse(input.description.contains("A12345678"));
            assertNull(input.photoUri);
            return new AiTriageResult(ReportCategory.CLOGGED_DRAIN, Severity.HIGH,
                    Float.NaN, "Contact student@um.edu.my", "Inspect it.", "Stay away.", null);
        };

        AiTriage triage =
                new AiTriageService(client).triageReport(report, Collections.emptyList());

        assertEquals(AiStatus.FAILED, triage.status);
        assertEquals("AI response was incomplete or malformed.", triage.errorMessage);
        assertNull(triage.summary);
    }

    @Test
    public void slowProviderTimesOutAndStillReturnsTriage() {
        AiTriageClient client = input -> {
            Thread.sleep(1000L);
            return null;
        };

        AiTriage triage =
                new AiTriageService(client, 20L).triageReport(report(), Collections.emptyList());

        assertEquals(AiStatus.TIMEOUT, triage.status);
        assertNotNull(triage.errorMessage);
        assertNotNull(triage.latencyMs);
    }

    @Test
    public void demoAiTriageClientGeneratesRuleBasedTriage() {
        Report report = report();
        report.description = "Urgent: Drain is clogged with leaves after heavy rain, danger of overflow.";

        AiTriage triage = new AiTriageService(new DemoAiTriageClient()).triageReport(
                report, Collections.singletonList("demo-duplicate-1"));

        assertEquals(AiStatus.SUCCESS, triage.status);
        assertEquals(ReportCategory.CLOGGED_DRAIN, triage.suggestedCategory);
        assertEquals(Severity.HIGH, triage.suggestedSeverity);
        assertNotNull(triage.confidence);
        assertTrue(triage.confidence >= 0.65f && triage.confidence <= 0.85f);
        assertNotNull(triage.summary);
        assertTrue(triage.summary.contains("rule-based demo summary"));
        assertNotNull(triage.suggestedAction);
        assertNotNull(triage.safetyAdviceGenerated);
        assertEquals(DemoAiTriageClient.MODEL_NAME, triage.modelName);
        assertEquals("demo-duplicate-1", triage.possibleDuplicateIds);
    }

    @Test
    public void demoAiTriageClientPicksTheMostSpecificCategory() {
        assertCategory(ReportCategory.FLOODED_ROAD, "Road completely flooded vehicles cannot pass");
        assertCategory(ReportCategory.FLOODED_ROAD, "Flooding blocks the road in both directions");
        assertCategory(ReportCategory.BLOCKED_ROAD, "A broken lorry is blocking the road");
        assertCategory(ReportCategory.FALLEN_TREE, "A fallen tree completely blocks the entrance of Main Library");
        assertCategory(ReportCategory.SEDIMENT, "Minor sediment deposit inside the drain with normal water flow");
        assertCategory(ReportCategory.OVERFLOW, "Water is overtopping the drain onto an occupied path");
        assertCategory(ReportCategory.STAGNANT_WATER, "Standing water covers the full pedestrian route");
        assertCategory(ReportCategory.CLOGGED_DRAIN, "Leaves block an inlet and the path remains passable");
        assertCategory(ReportCategory.OTHER, "Something looks wrong near the hall");
    }

    private void assertCategory(ReportCategory expected, String description) {
        Report report = report();
        report.category = ReportCategory.OTHER;
        report.description = description;
        AiTriage triage = new AiTriageService(new DemoAiTriageClient()).triageReport(
                report, Collections.emptyList());
        assertEquals(description, expected, triage.suggestedCategory);
    }

    @Test
    public void demoAiTriageClientHandlesOfflineMode() {
        Report report = report();
        DemoAiTriageClient.setForceOffline(true);
        try {
            AiTriage triage = new AiTriageService(new DemoAiTriageClient()).triageReport(
                    report, Collections.emptyList());

            assertEquals(AiStatus.FAILED, triage.status);
            assertNotNull(triage.errorMessage);
            assertTrue(triage.errorMessage.contains("offline"));
            assertNull(triage.summary);
        } finally {
            DemoAiTriageClient.setForceOffline(false);
        }
    }

    private AiTriage demo(String location, String description, Severity severity) {
        Report sample = report();
        sample.category = ReportCategory.OTHER;
        sample.locationName = location;
        sample.description = description;
        sample.severity = severity;
        return new AiTriageService(new DemoAiTriageClient()).triageReport(sample, Collections.emptyList());
    }

    @Test public void t09CompleteObstructionOverridesLow() {
        AiTriage result = demo("Main Library back entrance",
                "A fallen tree completely blocks the entrance", Severity.LOW);
        assertEquals(ReportCategory.FALLEN_TREE, result.suggestedCategory);
        assertEquals(Severity.HIGH, result.suggestedSeverity);
    }

    @Test public void partialBlockageDoesNotEscalate() {
        assertEquals(Severity.MEDIUM, demo("KK8", "A fallen tree partially blocks the walkway",
                Severity.MEDIUM).suggestedSeverity);
    }

    @Test public void negatedBlockageDoesNotEscalate() {
        assertEquals(Severity.LOW, demo("KK8", "The entrance is not completely blocked",
                Severity.LOW).suggestedSeverity);
    }

    @Test public void conflictingLocationReplacesDispatchAdvice() {
        AiTriage result = demo("KK8 walkway to bus stop",
                "A fallen tree completely blocks the entrance of Main Library", Severity.MEDIUM);
        assertEquals(Severity.HIGH, result.suggestedSeverity);
        assertTrue(result.summary.contains("KK8"));
        assertTrue(result.summary.contains("Main Library"));
        assertTrue(result.suggestedAction.startsWith("Confirm"));
        assertFalse(result.suggestedAction.contains("KK8"));
    }

    @Test public void matchingSiteKeepsRecommendation() {
        AiTriage result = demo("KK8 walkway", "Tree at KK-8", Severity.MEDIUM);
        assertFalse(result.summary.contains("Location mismatch"));
        assertTrue(result.suggestedAction.contains("KK8"));
    }

    @Test public void landmarkMatchingPreservesDigitsAndWordBoundaries() {
        AiTriage result = demo("Main Library", "Tree near KK80", Severity.MEDIUM);
        assertFalse(result.summary.contains("Location mismatch"));
    }

    private Report report() {
        Report report = new Report();
        report.reporterId = "private-user-id";
        report.category = ReportCategory.CLOGGED_DRAIN;
        report.description = "Drain is blocked after rain.";
        report.locationName = "KK8 walkway";
        report.zone = "KK8";
        return report;
    }
}
