package com.um.rainguard.cloud;

import com.um.rainguard.data.model.AiTriage;
import com.um.rainguard.data.model.Alert;
import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.VerificationLog;
import com.um.rainguard.database.RainGuardDatabase;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** The phone's side of the sync, on top of the existing Room tables. */
final class RoomStore implements CloudSyncEngine.LocalStore {

    /**
     * The sample rows from DemoData. Every phone creates its own copy with its own times, so they
     * are not shared. Keep in step with DemoData.
     */
    static final Set<String> DEMO_IDS = demoIds("demo-1", "demo-2", "demo-3", "demo-4", "demo-5",
            "alert-heavy-rain", "alert-flash-flood", "alert-crew-dispatched");

    private final RainGuardDatabase db;

    RoomStore(RainGuardDatabase db) {
        this.db = db;
    }

    @Override
    public Map<String, Map<String, Object>> readAll(CloudTable table) {
        Map<String, Map<String, Object>> rows = new HashMap<>();
        switch (table) {
            case REPORTS:
                for (Report r : db.cloudDao().allReports()) {
                    if (isShared(r.reportId)) rows.put(r.reportId, CloudRows.from(r));
                }
                break;
            case AI_TRIAGE:
                for (AiTriage t : db.cloudDao().allTriage()) {
                    if (isShared(t.reportId)) rows.put(t.reportId, CloudRows.from(t));
                }
                break;
            case LOGS:
                for (VerificationLog l : db.cloudDao().allLogs()) {
                    if (isShared(l.reportId) && isShared(l.logId)) rows.put(l.logId, CloudRows.from(l));
                }
                break;
            case ALERTS:
                for (Alert a : db.cloudDao().allAlerts()) {
                    if (isShared(a.alertId) && !isAboutDemoReport(a)) rows.put(a.alertId, CloudRows.from(a));
                }
                break;
        }
        return rows;
    }

    @Override
    public boolean save(CloudTable table, String id, Map<String, Object> expected, Map<String, Object> row) {
        if (!isShared(id)) return false;
        boolean[] saved = {false};
        try {
            db.runInTransaction(() -> {
                saved[0] = saveNow(table, id, expected, row);
            });
        } catch (IllegalArgumentException unreadable) {
            return false; // for example a status from a newer app version: leave this phone as it is
        }
        return saved[0];
    }

    private boolean saveNow(CloudTable table, String id, Map<String, Object> expected,
                            Map<String, Object> row) {
        switch (table) {
            case REPORTS: {
                Report current = db.reportDao().getById(id);
                if (!Objects.equals(expected, current == null ? null : CloudRows.from(current))) return false;
                Report report = current == null ? new Report() : current;
                report.reportId = id;
                CloudRows.apply(row, report);
                db.reportDao().upsert(report);
                return true;
            }
            case AI_TRIAGE: {
                AiTriage current = db.aiTriageDao().getByReportId(id);
                if (!Objects.equals(expected, current == null ? null : CloudRows.from(current))) return false;
                if (db.reportDao().getById(id) == null) return false;
                AiTriage triage = current == null ? new AiTriage() : current;
                triage.reportId = id;
                CloudRows.apply(row, triage);
                db.aiTriageDao().upsert(triage);
                return true;
            }
            case LOGS: {
                if (db.cloudDao().logById(id) != null) return true; // history is never rewritten
                VerificationLog log = new VerificationLog();
                log.logId = id;
                CloudRows.apply(row, log);
                if (db.reportDao().getById(log.reportId) == null) return false;
                db.verificationLogDao().insert(log);
                return true;
            }
            case ALERTS: {
                Alert current = db.alertDao().getById(id);
                if (!Objects.equals(expected, current == null ? null : CloudRows.from(current))) return false;
                Alert alert = current == null ? new Alert() : current;
                alert.alertId = id;
                CloudRows.apply(row, alert);
                db.alertDao().upsert(alert);
                return true;
            }
            default:
                return false;
        }
    }

    /** Every phone has its own copy of a sample report, so its alert is only true on that phone. */
    static boolean isAboutDemoReport(Alert alert) {
        return alert.relatedReportId != null && DEMO_IDS.contains(alert.relatedReportId);
    }

    private static boolean isShared(String id) {
        return CloudJson.isSafeId(id) && !DEMO_IDS.contains(id);
    }

    private static Set<String> demoIds(String... seeds) {
        Set<String> ids = new HashSet<>();
        for (String seed : seeds) {
            ids.add(UUID.nameUUIDFromBytes(
                    ("rainguard:demo:" + seed).getBytes(StandardCharsets.UTF_8)).toString());
        }
        return Collections.unmodifiableSet(ids);
    }
}
