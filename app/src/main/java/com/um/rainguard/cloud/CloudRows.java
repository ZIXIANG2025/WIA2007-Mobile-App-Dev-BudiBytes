package com.um.rainguard.cloud;

import com.um.rainguard.data.model.AiStatus;
import com.um.rainguard.data.model.AiTriage;
import com.um.rainguard.data.model.Alert;
import com.um.rainguard.data.model.AlertLevel;
import com.um.rainguard.data.model.AlertSource;
import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.ReportStatus;
import com.um.rainguard.data.model.ReviewAction;
import com.um.rainguard.data.model.Severity;
import com.um.rainguard.data.model.TaskStatus;
import com.um.rainguard.data.model.VerificationLog;

import java.util.HashMap;
import java.util.Map;

/**
 * Turns database rows into plain maps and back. Reading a map throws IllegalArgumentException if a
 * required value is missing or unknown, for example a status added by a newer version of the app.
 */
final class CloudRows {

    private CloudRows() {
    }

    // --- phone -> cloud ----------------------------------------------------

    static Map<String, Object> from(Report r) {
        Map<String, Object> m = new HashMap<>();
        put(m, "reporterId", r.reporterId);
        put(m, "category", r.category);
        put(m, "severity", r.severity);
        put(m, "description", r.description);
        put(m, "latitude", r.latitude);
        put(m, "longitude", r.longitude);
        put(m, "locationName", r.locationName);
        put(m, "zone", r.zone);
        put(m, "pinX", r.pinX);
        put(m, "pinY", r.pinY);
        put(m, "status", r.status);
        put(m, "createdAt", r.createdAt);
        put(m, "updatedAt", r.updatedAt);
        put(m, "stillThereCount", r.stillThereCount);
        put(m, "clearedCount", r.clearedCount);
        put(m, "assignedTeam", r.assignedTeam);
        put(m, "instructions", r.instructions);
        put(m, "taskStatus", r.taskStatus);
        put(m, "resolutionNotes", r.resolutionNotes);
        put(m, "resolvedAt", r.resolvedAt);
        return m;
    }

    static Map<String, Object> from(AiTriage t) {
        Map<String, Object> m = new HashMap<>();
        put(m, "triageId", t.triageId);
        put(m, "status", t.status);
        put(m, "errorMessage", t.errorMessage);
        put(m, "latencyMs", t.latencyMs);
        put(m, "modelName", t.modelName);
        put(m, "suggestedCategory", t.suggestedCategory);
        put(m, "suggestedSeverity", t.suggestedSeverity);
        put(m, "confidence", t.confidence);
        put(m, "summary", t.summary);
        put(m, "suggestedAction", t.suggestedAction);
        put(m, "safetyAdviceGenerated", t.safetyAdviceGenerated);
        put(m, "possibleDuplicateIds", t.possibleDuplicateIds);
        put(m, "overriddenBy", t.overriddenBy);
        put(m, "overrideCategory", t.overrideCategory);
        put(m, "overrideSeverity", t.overrideSeverity);
        put(m, "overrideReason", t.overrideReason);
        put(m, "overriddenAt", t.overriddenAt);
        put(m, "createdAt", t.createdAt);
        return m;
    }

    static Map<String, Object> from(VerificationLog l) {
        Map<String, Object> m = new HashMap<>();
        put(m, "reportId", l.reportId);
        put(m, "actorId", l.actorId);
        put(m, "action", l.action);
        put(m, "fromStatus", l.fromStatus);
        put(m, "toStatus", l.toStatus);
        put(m, "remarks", l.remarks);
        put(m, "team", l.team);
        put(m, "createdAt", l.createdAt);
        return m;
    }

    static Map<String, Object> from(Alert a) {
        Map<String, Object> m = new HashMap<>();
        put(m, "title", a.title);
        put(m, "message", a.message);
        put(m, "level", a.level);
        put(m, "affectedAreas", a.affectedAreas);
        put(m, "precautions", a.precautions);
        put(m, "source", a.source);
        put(m, "relatedReportId", a.relatedReportId);
        put(m, "createdBy", a.createdBy);
        put(m, "createdAt", a.createdAt);
        put(m, "updatedAt", a.updatedAt);
        put(m, "expiresAt", a.expiresAt);
        put(m, "isActive", a.isActive);
        return m;
    }

    // --- cloud -> phone ----------------------------------------------------
    // The target may be an existing row, so its photo address is kept.

    static void apply(Map<String, Object> m, Report r) {
        r.reporterId = text(m, "reporterId");
        r.category = required(m, "category", ReportCategory.class);
        r.severity = required(m, "severity", Severity.class);
        r.description = text(m, "description");
        r.latitude = decimal(m, "latitude", 0.0);
        r.longitude = decimal(m, "longitude", 0.0);
        r.locationName = text(m, "locationName");
        r.zone = text(m, "zone");
        r.pinX = floatOrNull(m, "pinX");
        r.pinY = floatOrNull(m, "pinY");
        r.status = required(m, "status", ReportStatus.class);
        r.createdAt = whole(m, "createdAt");
        r.updatedAt = whole(m, "updatedAt");
        r.stillThereCount = (int) whole(m, "stillThereCount");
        r.clearedCount = (int) whole(m, "clearedCount");
        r.assignedTeam = textOrNull(m, "assignedTeam");
        r.instructions = textOrNull(m, "instructions");
        r.taskStatus = optional(m, "taskStatus", TaskStatus.class);
        r.resolutionNotes = textOrNull(m, "resolutionNotes");
        r.resolvedAt = wholeOrNull(m, "resolvedAt");
    }

    static void apply(Map<String, Object> m, AiTriage t) {
        t.triageId = requiredText(m, "triageId");
        t.status = required(m, "status", AiStatus.class);
        t.errorMessage = textOrNull(m, "errorMessage");
        t.latencyMs = wholeOrNull(m, "latencyMs");
        t.modelName = textOrNull(m, "modelName");
        t.suggestedCategory = optional(m, "suggestedCategory", ReportCategory.class);
        t.suggestedSeverity = optional(m, "suggestedSeverity", Severity.class);
        t.confidence = floatOrNull(m, "confidence");
        t.summary = textOrNull(m, "summary");
        t.suggestedAction = textOrNull(m, "suggestedAction");
        t.safetyAdviceGenerated = textOrNull(m, "safetyAdviceGenerated");
        t.possibleDuplicateIds = text(m, "possibleDuplicateIds");
        t.overriddenBy = textOrNull(m, "overriddenBy");
        t.overrideCategory = optional(m, "overrideCategory", ReportCategory.class);
        t.overrideSeverity = optional(m, "overrideSeverity", Severity.class);
        t.overrideReason = textOrNull(m, "overrideReason");
        t.overriddenAt = wholeOrNull(m, "overriddenAt");
        t.createdAt = whole(m, "createdAt");
    }

    static void apply(Map<String, Object> m, VerificationLog l) {
        l.reportId = requiredText(m, "reportId");
        l.actorId = text(m, "actorId");
        l.action = required(m, "action", ReviewAction.class);
        l.fromStatus = optional(m, "fromStatus", ReportStatus.class);
        l.toStatus = optional(m, "toStatus", ReportStatus.class);
        l.remarks = text(m, "remarks");
        l.team = textOrNull(m, "team");
        l.createdAt = whole(m, "createdAt");
    }

    static void apply(Map<String, Object> m, Alert a) {
        a.title = text(m, "title");
        a.message = text(m, "message");
        a.level = required(m, "level", AlertLevel.class);
        a.affectedAreas = text(m, "affectedAreas");
        a.precautions = text(m, "precautions");
        a.source = required(m, "source", AlertSource.class);
        a.relatedReportId = textOrNull(m, "relatedReportId");
        a.createdBy = textOrNull(m, "createdBy");
        a.createdAt = whole(m, "createdAt");
        a.updatedAt = wholeOrNull(m, "updatedAt");
        a.expiresAt = wholeOrNull(m, "expiresAt");
        a.isActive = !Boolean.FALSE.equals(m.get("isActive"));
    }

    // --- values ------------------------------------------------------------

    /**
     * One form for each kind of value, so 3, 3L and 3.0 compare as equal after a trip through JSON.
     */
    static Object normalise(Object value) {
        if (value instanceof Enum) return ((Enum<?>) value).name();
        if (value instanceof Number) {
            double number = ((Number) value).doubleValue();
            if (Double.isNaN(number) || Double.isInfinite(number)) return null;
            if (number == Math.rint(number) && Math.abs(number) < 1e15) return (long) number;
            return number;
        }
        if (value instanceof String || value instanceof Boolean) return value;
        return null;
    }

    private static void put(Map<String, Object> m, String name, Object value) {
        Object clean = normalise(value);
        if (clean != null) m.put(name, clean);
    }

    private static String textOrNull(Map<String, Object> m, String name) {
        Object value = m.get(name);
        return value == null ? null : String.valueOf(value);
    }

    private static String text(Map<String, Object> m, String name) {
        String value = textOrNull(m, name);
        return value == null ? "" : value;
    }

    private static String requiredText(Map<String, Object> m, String name) {
        String value = text(m, name);
        if (value.isEmpty()) throw new IllegalArgumentException("Missing " + name);
        return value;
    }

    private static Long wholeOrNull(Map<String, Object> m, String name) {
        Object value = m.get(name);
        return value instanceof Number ? ((Number) value).longValue() : null;
    }

    private static long whole(Map<String, Object> m, String name) {
        Long value = wholeOrNull(m, name);
        return value == null ? 0L : value;
    }

    private static double decimal(Map<String, Object> m, String name, double fallback) {
        Object value = m.get(name);
        return value instanceof Number ? ((Number) value).doubleValue() : fallback;
    }

    private static Float floatOrNull(Map<String, Object> m, String name) {
        Object value = m.get(name);
        return value instanceof Number ? ((Number) value).floatValue() : null;
    }

    private static <T extends Enum<T>> T optional(Map<String, Object> m, String name, Class<T> type) {
        String value = textOrNull(m, name);
        return value == null ? null : Enum.valueOf(type, value);
    }

    private static <T extends Enum<T>> T required(Map<String, Object> m, String name, Class<T> type) {
        T value = optional(m, name, type);
        if (value == null) throw new IllegalArgumentException("Missing " + name);
        return value;
    }
}
