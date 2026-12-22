package com.um.rainguard.alerts;

import androidx.annotation.NonNull;

import com.um.rainguard.data.model.Alert;
import com.um.rainguard.data.model.AlertLevel;
import com.um.rainguard.data.model.AlertSource;
import com.um.rainguard.data.model.CampusZones;
import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.Severity;
import com.um.rainguard.utils.UIUtils;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Builds the public alert for a hazard that an administrator has verified (FR3.1). */
public final class HazardAlerts {
    private static final long LIFETIME_MILLIS = 24L * 60L * 60L * 1000L;

    private HazardAlerts() {
    }

    /** One report always gives the same alert id, so a hazard can never be announced twice. */
    @NonNull
    public static String idFor(@NonNull String reportId) {
        return UUID.nameUUIDFromBytes(("rainguard:verified:" + reportId)
                .getBytes(StandardCharsets.UTF_8)).toString();
    }

    @NonNull
    public static Alert forVerified(@NonNull Report report, @NonNull String adminId, long now) {
        Alert alert = new Alert();
        alert.alertId = idFor(report.reportId);
        alert.source = AlertSource.SYSTEM;
        alert.relatedReportId = report.reportId;
        alert.createdBy = adminId;
        alert.createdAt = now;
        alert.expiresAt = now + LIFETIME_MILLIS;
        alert.isActive = true;
        describe(alert, report);
        return alert;
    }

    @NonNull
    public static String titleFor(@NonNull Report report) {
        return UIUtils.categoryLabel(report.category) + " at " + report.locationName;
    }

    /**
     * Fills in the wording. It never copies the reporter's own text or identity, because every user
     * can read an alert.
     */
    public static void describe(@NonNull Alert alert, @NonNull Report report) {
        alert.title = titleFor(report);
        alert.message = "An administrator has verified this hazard. Please avoid the area until it is resolved.";
        alert.level = report.severity == Severity.HIGH ? AlertLevel.SEVERE
                : report.severity == Severity.LOW ? AlertLevel.INFO : AlertLevel.ADVISORY;
        alert.affectedAreas = CampusZones.ALL.contains(report.zone) ? report.zone : "";
        alert.precautions = precautions(report.category);
    }

    private static String precautions(ReportCategory category) {
        switch (category) {
            case FALLEN_TREE:
                return "Keep away from the tree and loose branches\nUse another path";
            case BLOCKED_ROAD:
                return "Use another road\nFollow any signs or staff directions";
            case OVERFLOW:
            case FLOODED_ROAD:
                return "Do not walk or drive through moving water\nUse another route";
            default:
                return "Watch for slippery ground\nUse another path if you can";
        }
    }
}
