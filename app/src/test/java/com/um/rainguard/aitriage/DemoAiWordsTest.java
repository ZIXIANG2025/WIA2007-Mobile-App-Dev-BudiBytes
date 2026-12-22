package com.um.rainguard.aitriage;

import static org.junit.Assert.assertEquals;

import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.Severity;

import org.junit.Test;

public class DemoAiWordsTest {
    private static AiTriageResult analyse(String description) throws Exception {
        Report report = new Report();
        report.description = description;
        report.locationName = "Main Library";
        report.category = ReportCategory.OTHER;
        report.severity = Severity.HIGH;
        return new DemoAiTriageClient().analyze(new TriageInput(report));
    }

    @Test
    public void overflowIsNotReadAsLow() throws Exception {
        AiTriageResult result = analyse("Drain overflow beside the library");
        assertEquals(ReportCategory.OVERFLOW, result.category);
        assertEquals(Severity.HIGH, result.severity);
    }

    @Test
    public void streetIsNotReadAsTree() throws Exception {
        assertEquals(ReportCategory.STAGNANT_WATER, analyse("There is a puddle under the street light").category);
    }

    @Test
    public void leavesDoNotLowerWhatTheReporterSaw() throws Exception {
        AiTriageResult result = analyse("Broad drain is full of leaves");
        assertEquals(ReportCategory.CLOGGED_DRAIN, result.category);
        assertEquals(Severity.HIGH, result.severity);
    }

    @Test
    public void aLowWaterLevelIsStillLow() throws Exception {
        assertEquals(Severity.LOW, analyse("Water level is low today.").severity);
    }
}
