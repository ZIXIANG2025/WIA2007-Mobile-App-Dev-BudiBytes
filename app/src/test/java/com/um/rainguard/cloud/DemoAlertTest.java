package com.um.rainguard.cloud;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.um.rainguard.data.model.Alert;

import org.junit.Test;

public class DemoAlertTest {
    @Test
    public void onlyAlertsAboutSampleReportsStayOnThePhone() {
        Alert alert = new Alert();
        assertFalse(RoomStore.isAboutDemoReport(alert));
        alert.relatedReportId = "a-real-report";
        assertFalse(RoomStore.isAboutDemoReport(alert));
        alert.relatedReportId = RoomStore.DEMO_IDS.iterator().next();
        assertTrue(RoomStore.isAboutDemoReport(alert));
    }
}
