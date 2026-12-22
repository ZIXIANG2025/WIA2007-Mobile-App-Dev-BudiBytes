package com.um.rainguard.cloud;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * The four tables that are shared through the cloud, and the only columns that may leave the phone.
 *
 * <p>The users table is deliberately missing: e-mail addresses, names and matric numbers stay on
 * the phone. Photo columns are missing too, because they hold a file address that only works on the
 * phone that took the photo.
 */
enum CloudTable {
    REPORTS("reports", "updatedAt",
            "reporterId", "category", "severity", "description", "latitude", "longitude",
            "locationName", "zone", "pinX", "pinY", "status", "createdAt", "updatedAt",
            "stillThereCount", "clearedCount", "assignedTeam", "instructions", "taskStatus",
            "resolutionNotes", "resolvedAt"),
    /** One row per report, so the key is the reportId. */
    AI_TRIAGE("aiTriage", null,
            "triageId", "status", "errorMessage", "latencyMs", "modelName", "suggestedCategory",
            "suggestedSeverity", "confidence", "summary", "suggestedAction",
            "safetyAdviceGenerated", "possibleDuplicateIds", "overriddenBy", "overrideCategory", "overrideSeverity",
            "overrideReason", "overriddenAt", "createdAt"),
    LOGS("logs", null,
            "reportId", "actorId", "action", "fromStatus", "toStatus", "remarks", "team", "createdAt"),
    ALERTS("alerts", null,
            "title", "message", "level", "affectedAreas", "precautions", "source",
            "relatedReportId", "createdBy", "createdAt", "updatedAt", "expiresAt", "isActive");

    /** Votes from two phones are added together instead of one replacing the other. */
    static final Set<String> COUNTERS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("stillThereCount", "clearedCount")));

    final String path;
    /** Column that says which copy is newer when both phones changed the same field, or null. */
    final String versionField;
    final Set<String> fields;

    CloudTable(String path, String versionField, String... fields) {
        this.path = path;
        this.versionField = versionField;
        this.fields = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(fields)));
    }
}
