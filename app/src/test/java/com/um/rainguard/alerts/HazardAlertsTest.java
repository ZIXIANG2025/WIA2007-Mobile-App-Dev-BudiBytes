package com.um.rainguard.alerts;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import com.um.rainguard.data.model.Alert;
import com.um.rainguard.data.model.AlertLevel;
import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.Severity;

import org.junit.Test;

public class HazardAlertsTest {
    private static Report report() {
        Report report = new Report();
        report.reportId = "r1";
        report.reporterId = "secret-reporter";
        report.description = "Call me at my room";
        report.category = ReportCategory.FALLEN_TREE;
        report.severity = Severity.HIGH;
        report.locationName = "KK8 walkway to bus stop";
        report.zone = "KK8";
        return report;
    }

    @Test
    public void describesTheHazardForItsZoneFor24Hours() {
        Alert alert = HazardAlerts.forVerified(report(), "admin-1", 1000L);
        assertEquals("Fallen tree at KK8 walkway to bus stop", alert.title);
        assertEquals(AlertLevel.SEVERE, alert.level);
        assertEquals("KK8", alert.affectedAreas);
        assertEquals("r1", alert.relatedReportId);
        assertEquals(Long.valueOf(1000L + 24L * 60L * 60L * 1000L), alert.expiresAt);
        assertFalse(alert.precautionList().isEmpty());
        assertTrue(alert.isActive);
    }

    @Test
    public void neverRevealsTheReporterOrTheirText() {
        Alert alert = HazardAlerts.forVerified(report(), "admin-1", 1000L);
        String shown = alert.title + alert.message + alert.precautions;
        assertFalse(shown.contains("secret-reporter"));
        assertFalse(shown.contains("Call me"));
    }

    @Test
    public void sameReportAlwaysGivesTheSameAlert() {
        assertEquals(HazardAlerts.idFor("r1"), HazardAlerts.idFor("r1"));
        assertNotEquals(HazardAlerts.idFor("r1"), HazardAlerts.idFor("r2"));
    }

    @Test
    public void unknownZoneBecomesWholeCampus() {
        Report report = report();
        report.zone = "Somewhere else";
        assertEquals("", HazardAlerts.forVerified(report, "admin-1", 1000L).affectedAreas);
    }
}
