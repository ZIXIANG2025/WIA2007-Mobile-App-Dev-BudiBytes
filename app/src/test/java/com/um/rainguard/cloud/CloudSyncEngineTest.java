package com.um.rainguard.cloud;

import com.um.rainguard.data.model.AiTriage;
import com.um.rainguard.data.model.Alert;
import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.ReportStatus;
import com.um.rainguard.data.model.ReviewAction;
import com.um.rainguard.data.model.Severity;
import com.um.rainguard.data.model.TaskStatus;
import com.um.rainguard.data.model.VerificationLog;

import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** Two phones (student and admin) and one cloud, all in memory. */
public class CloudSyncEngineTest {

    private Cloud cloud;
    private Phone student;
    private Phone admin;

    @Before
    public void setUp() {
        cloud = new Cloud();
        student = new Phone(cloud);
        admin = new Phone(cloud);
    }

    @Test
    public void newReportReachesTheOtherPhone() throws IOException {
        Report report = report("r1");
        student.put(CloudTable.REPORTS, "r1", CloudRows.from(report));
        student.sync();
        admin.sync();
        assertEquals(CloudRows.from(report), admin.get(CloudTable.REPORTS, "r1"));
    }

    @Test
    public void adminDecisionAndHistoryComeBackToTheStudent() throws IOException {
        shareReport("r1");
        admin.set("r1", "status", "VERIFIED", 2000L);
        admin.put(CloudTable.LOGS, "l1", CloudRows.from(log("r1")));
        admin.sync();
        student.sync();
        assertEquals("VERIFIED", student.get(CloudTable.REPORTS, "r1").get("status"));
        assertEquals("VERIFY", student.get(CloudTable.LOGS, "l1").get("action"));
    }

    @Test
    public void alertReachesTheOtherPhoneAndCanBeSwitchedOff() throws IOException {
        Alert alert = new Alert();
        alert.title = "Flood";
        admin.put(CloudTable.ALERTS, "a1", CloudRows.from(alert));
        admin.sync();
        student.sync();
        assertEquals(true, student.get(CloudTable.ALERTS, "a1").get("isActive"));

        admin.get(CloudTable.ALERTS, "a1").put("isActive", false);
        admin.sync();
        student.sync();
        assertEquals(false, student.get(CloudTable.ALERTS, "a1").get("isActive"));
    }

    @Test
    public void offlineChangesAreSentLater() throws IOException {
        cloud.offline = true;
        student.put(CloudTable.REPORTS, "r1", CloudRows.from(report("r1")));
        try {
            student.sync();
            fail("Expected no connection");
        } catch (IOException expected) {
            assertTrue(cloud.rows.get(CloudTable.REPORTS).isEmpty());
        }
        cloud.offline = false;
        student.sync();
        admin.sync();
        assertEquals("PENDING_MODERATOR", admin.get(CloudTable.REPORTS, "r1").get("status"));
    }

    @Test
    public void votesFromTwoPhonesAreAddedTogether() throws IOException {
        shareReport("r1");
        student.set("r1", "stillThereCount", 1L, 2000L);
        admin.set("r1", "stillThereCount", 2L, 2001L);
        student.sync();
        admin.sync();
        student.sync();
        assertEquals(3L, cloud.rows.get(CloudTable.REPORTS).get("r1").get("stillThereCount"));
        assertEquals(3L, student.get(CloudTable.REPORTS, "r1").get("stillThereCount"));
        assertEquals(3L, admin.get(CloudTable.REPORTS, "r1").get("stillThereCount"));
    }

    @Test
    public void lateVoteDoesNotUndoTheAdminDecision() throws IOException {
        shareReport("r1");
        admin.set("r1", "status", "VERIFIED", 2000L);
        admin.sync();
        student.set("r1", "stillThereCount", 1L, 3000L); // this phone has not seen the decision yet
        student.sync();
        admin.sync();
        assertEquals("VERIFIED", student.get(CloudTable.REPORTS, "r1").get("status"));
        assertEquals("VERIFIED", admin.get(CloudTable.REPORTS, "r1").get("status"));
        assertEquals(1L, admin.get(CloudTable.REPORTS, "r1").get("stillThereCount"));
    }

    @Test
    public void newerChangeWinsWhenBothPhonesChangeTheSameField() throws IOException {
        shareReport("r1");
        student.set("r1", "status", "REJECTED", 5000L);
        admin.set("r1", "status", "VERIFIED", 4000L);
        student.sync();
        admin.sync(); // older change arrives last and must lose
        student.sync();
        assertEquals("REJECTED", admin.get(CloudTable.REPORTS, "r1").get("status"));
        assertEquals("REJECTED", student.get(CloudTable.REPORTS, "r1").get("status"));
    }

    @Test
    public void voteIsNotCountedTwiceWhenThePhoneCouldNotSaveTheAnswer() throws IOException {
        shareReport("r1");
        student.set("r1", "stillThereCount", 1L, 2000L);
        cloud.rows.get(CloudTable.REPORTS).get("r1").put("status", "VERIFIED");
        student.busy = true;
        student.sync();
        student.busy = false;
        student.sync();
        assertEquals(1L, cloud.rows.get(CloudTable.REPORTS).get("r1").get("stillThereCount"));
        assertEquals("VERIFIED", student.get(CloudTable.REPORTS, "r1").get("status"));
    }

    @Test
    public void oneRefusedRowDoesNotBlockTheOthers() throws IOException {
        cloud.refusedId = "bad";
        student.put(CloudTable.REPORTS, "bad", CloudRows.from(report("bad")));
        student.put(CloudTable.REPORTS, "good", CloudRows.from(report("good")));
        CloudSyncEngine.Summary result = student.sync();
        assertEquals(1, result.sent);
        assertEquals(1, result.rejected);
        assertTrue(cloud.rows.get(CloudTable.REPORTS).containsKey("good"));
        assertFalse(cloud.rows.get(CloudTable.REPORTS).containsKey("bad"));
    }

    @Test
    public void rowDeletedInTheConsoleIsNotUploadedAgain() throws IOException {
        shareReport("r1");
        cloud.rows.get(CloudTable.REPORTS).clear();
        student.sync();
        assertTrue(cloud.rows.get(CloudTable.REPORTS).isEmpty());
    }

    @Test
    public void nothingIsSentWhenNothingChanged() throws IOException {
        shareReport("r1");
        int before = cloud.updates;
        student.sync();
        admin.sync();
        assertEquals(before, cloud.updates);
    }

    @Test
    public void photoAndUserDetailsNeverLeaveThePhone() {
        Report report = report("r1");
        report.photoUri = "content://photos/1";
        report.completionPhotoUri = "content://photos/2";
        Map<String, Object> row = CloudRows.from(report);
        assertNull(row.get("photoUri"));
        assertNull(row.get("completionPhotoUri"));
        assertFalse(row.toString().contains("content://"));
        assertTrue(CloudTable.REPORTS.fields.containsAll(row.keySet()));
    }

    @Test
    public void rowsSurviveTheTripThroughTheCloud() {
        Report report = report("r1");
        report.pinX = 33.3f;
        report.assignedTeam = "JPPHB Drainage Team";
        report.taskStatus = TaskStatus.ASSIGNED;
        report.resolvedAt = 99L;
        Report copy = new Report();
        copy.photoUri = "content://mine";
        CloudRows.apply(CloudRows.from(report), copy);
        assertEquals(CloudRows.from(report), CloudRows.from(copy));
        assertEquals("content://mine", copy.photoUri);

        AiTriage triage = new AiTriage();
        triage.confidence = 0.72f;
        triage.suggestedCategory = ReportCategory.FALLEN_TREE;
        AiTriage triageCopy = new AiTriage();
        CloudRows.apply(CloudRows.from(triage), triageCopy);
        assertEquals(CloudRows.from(triage), CloudRows.from(triageCopy));
        assertTrue(CloudTable.AI_TRIAGE.fields.containsAll(CloudRows.from(triage).keySet()));

        VerificationLog logCopy = new VerificationLog();
        CloudRows.apply(CloudRows.from(log("r1")), logCopy);
        assertEquals(CloudRows.from(log("r1")), CloudRows.from(logCopy));

        Alert alert = new Alert();
        alert.isActive = false;
        Alert alertCopy = new Alert();
        CloudRows.apply(CloudRows.from(alert), alertCopy);
        assertEquals(CloudRows.from(alert), CloudRows.from(alertCopy));
    }

    @Test
    public void unknownStatusIsRefusedInsteadOfGuessed() {
        Map<String, Object> row = CloudRows.from(report("r1"));
        row.put("status", "FROM_THE_FUTURE");
        try {
            CloudRows.apply(row, new Report());
            fail("Expected the row to be refused");
        } catch (IllegalArgumentException expected) {
            // The sync skips this row and leaves the phone's copy alone.
        }
    }

    // --- helpers -----------------------------------------------------------

    private void shareReport(String id) throws IOException {
        student.put(CloudTable.REPORTS, id, CloudRows.from(report(id)));
        student.sync();
        admin.sync();
    }

    private static Report report(String id) {
        Report report = new Report();
        report.reportId = id;
        report.reporterId = "student";
        report.category = ReportCategory.CLOGGED_DRAIN;
        report.severity = Severity.HIGH;
        report.status = ReportStatus.PENDING_MODERATOR;
        report.description = "Drain is blocked near KK8";
        report.locationName = "KK8 walkway to bus stop";
        report.zone = "KK8";
        report.latitude = 3.1209;
        report.createdAt = 1000L;
        report.updatedAt = 1000L;
        return report;
    }

    private static VerificationLog log(String reportId) {
        VerificationLog log = new VerificationLog();
        log.reportId = reportId;
        log.actorId = "admin";
        log.action = ReviewAction.VERIFY;
        log.fromStatus = ReportStatus.PENDING_MODERATOR;
        log.toStatus = ReportStatus.VERIFIED;
        log.createdAt = 2000L;
        return log;
    }

    private static Map<CloudTable, Map<String, Map<String, Object>>> emptyTables() {
        Map<CloudTable, Map<String, Map<String, Object>>> all = new HashMap<>();
        for (CloudTable table : CloudTable.values()) all.put(table, new HashMap<>());
        return all;
    }

    private static Map<CloudTable, Map<String, Map<String, Object>>> copy(
            Map<CloudTable, Map<String, Map<String, Object>>> from) {
        Map<CloudTable, Map<String, Map<String, Object>>> out = emptyTables();
        for (CloudTable table : CloudTable.values()) {
            for (Map.Entry<String, Map<String, Object>> row : from.get(table).entrySet()) {
                out.get(table).put(row.getKey(), new HashMap<>(row.getValue()));
            }
        }
        return out;
    }

    private static final class Cloud implements CloudSyncEngine.RemoteStore {
        final Map<CloudTable, Map<String, Map<String, Object>>> rows = emptyTables();
        boolean offline;
        String refusedId;
        int updates;

        @Override
        public Map<CloudTable, Map<String, Map<String, Object>>> fetch() throws IOException {
            if (offline) throw new IOException("offline");
            return copy(rows);
        }

        @Override
        public void update(Map<String, Object> changes) throws IOException {
            if (offline) throw new IOException("offline");
            for (String path : changes.keySet()) {
                if (path.split("/")[1].equals(refusedId)) {
                    throw new CloudSyncEngine.RejectedException("rule said no");
                }
            }
            updates++;
            for (Map.Entry<String, Object> change : changes.entrySet()) {
                String[] path = change.getKey().split("/");
                Map<String, Map<String, Object>> table = null;
                for (CloudTable t : CloudTable.values()) {
                    if (t.path.equals(path[0])) table = rows.get(t);
                }
                Object value = change.getValue();
                if (path.length == 2) { // a whole new row
                    Map<String, Object> fields = new HashMap<>();
                    for (Map.Entry<?, ?> field : ((Map<?, ?>) value).entrySet()) {
                        fields.put((String) field.getKey(), field.getValue());
                    }
                    table.put(path[1], fields);
                    continue;
                }
                Map<String, Object> row = table.get(path[1]);
                if (value == null) {
                    row.remove(path[2]);
                } else if (value instanceof CloudMerge.Increment) {
                    Object old = row.get(path[2]);
                    row.put(path[2], (old == null ? 0L : (Long) old) + ((CloudMerge.Increment) value).amount);
                } else {
                    row.put(path[2], value);
                }
            }
        }
    }

    private static final class Phone implements CloudSyncEngine.LocalStore, CloudSyncEngine.BaseStore {
        private final Map<CloudTable, Map<String, Map<String, Object>>> rows = emptyTables();
        private Map<CloudTable, Map<String, Map<String, Object>>> base = emptyTables();
        private final CloudSyncEngine engine;
        boolean busy;

        Phone(Cloud cloud) {
            engine = new CloudSyncEngine(this, cloud, this);
        }

        CloudSyncEngine.Summary sync() throws IOException {
            return engine.sync();
        }

        void put(CloudTable table, String id, Map<String, Object> row) {
            rows.get(table).put(id, new HashMap<>(row));
        }

        Map<String, Object> get(CloudTable table, String id) {
            return rows.get(table).get(id);
        }

        void set(String reportId, String field, Object value, long updatedAt) {
            Map<String, Object> row = get(CloudTable.REPORTS, reportId);
            row.put(field, value);
            row.put("updatedAt", updatedAt);
        }

        @Override
        public Map<String, Map<String, Object>> readAll(CloudTable table) {
            return copy(rows).get(table);
        }

        @Override
        public boolean save(CloudTable table, String id, Map<String, Object> expected,
                            Map<String, Object> row) {
            if (busy || !Objects.equals(expected, get(table, id))) return false;
            put(table, id, row);
            return true;
        }

        @Override
        public Map<CloudTable, Map<String, Map<String, Object>>> load() {
            return copy(base);
        }

        @Override
        public void save(Map<CloudTable, Map<String, Map<String, Object>>> newBase) {
            base = copy(newBase);
        }
    }
}
