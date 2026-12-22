package com.um.rainguard;

import static org.junit.Assert.*;

import android.app.Instrumentation;
import android.content.Context;
import android.os.*;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.um.rainguard.aitriage.*;
import com.um.rainguard.alerts.AlertsRepository;
import com.um.rainguard.data.model.*;
import com.um.rainguard.data.repository.*;
import com.um.rainguard.database.*;

import org.junit.*;
import org.junit.runner.RunWith;

import java.io.*;
import java.util.*;
import java.util.concurrent.*;

@RunWith(AndroidJUnit4.class)
public class ExtraQA {
    final Instrumentation i = InstrumentationRegistry.getInstrumentation();
    final Context c = i.getTargetContext();
    final RainGuardDatabase db = RainGuardDatabase.getInstance(c);
    ReportRepository repo;
    String student = "fixture-user", admin = "fixture-admin";

    void log(String s) {
        Bundle b = new Bundle();
        b.putString("stream", "\nQA5 " + s + "\n");
        i.sendStatus(2, b);
    }

    @Before
    public void setup() {
        DemoData.seedIfEmpty(db);
        i.runOnMainSync(() -> repo = ReportRepository.getInstance(c));
        for (String key : new String[] {student, admin}) {
            User u =
                    User.create(
                            key + "@example.org",
                            key,
                            key.equals(admin) ? UserRole.ADMIN : UserRole.STUDENT);
            u.userId = key;
            db.userDao().upsert(u);
        }
    }

    @After
    public void reset() {
        DemoAiTriageClient.setForceOffline(false);
        repo.setAiTriageClient(new DemoAiTriageClient(c));
    }

    String submit(String desc) {
        Result<String> result =
                repo.createReport(
                        student,
                        "Main Library",
                        "Central campus",
                        ReportCategory.OTHER,
                        Severity.LOW,
                        desc,
                        null);
        assertTrue(result.getErrorMessage(), result.isSuccess());
        String id = result.getData();
        assertNotNull("Successful submission must include a report ID", id);
        for (int j = 0; j < 320; j++) {
            Report r = db.reportDao().getById(id);
            if (r != null && r.status == ReportStatus.PENDING_MODERATOR) return id;
            SystemClock.sleep(50);
        }
        throw new AssertionError("Review queue did not receive submission");
    }

    int entries(String id) {
        try (android.database.Cursor rows =
                db.query(
                        "SELECT COUNT(*) FROM verification_logs WHERE reportId=?",
                        new Object[] {id})) {
            rows.moveToFirst();
            return rows.getInt(0);
        }
    }

    @Test
    public void defaultSubmission() {
        String id = submit("A fallen tree completely blocks the entrance");
        AiTriage t = db.aiTriageDao().getByReportId(id);
        log(
                "DEFAULT "
                        + t.status
                        + " error="
                        + t.errorMessage
                        + " model="
                        + t.modelName
                        + " category="
                        + t.suggestedCategory
                        + " severity="
                        + t.suggestedSeverity
                        + " queue="
                        + db.reportDao().getById(id).status);
        assertEquals(AiStatus.SUCCESS, t.status);
    }

    @Test
    public void benchmark() throws Exception {
        AiTriageService svc = new AiTriageService(new DemoAiTriageClient());
        int n = 0;
        try (BufferedReader reader =
                new BufferedReader(
                        new InputStreamReader(
                                i.getContext().getAssets().open("triage.tsv"), "UTF-8"))) {
            reader.readLine();
            String l;
            while ((l = reader.readLine()) != null) {
                String[] f = l.split("\t");
                Report r = new Report();
                r.description = f[2];
                r.locationName = f[1];
                r.category = ReportCategory.valueOf(f[5]);
                r.severity = Severity.valueOf(f[6]);
                AiTriage a = svc.triageReport(r, Collections.emptyList());
                log(
                        "BENCH|"
                                + f[0]
                                + "|"
                                + a.status
                                + "|"
                                + a.suggestedCategory
                                + "|"
                                + a.suggestedSeverity
                                + "|"
                                + a.confidence
                                + "|"
                                + a.summary
                                + "|"
                                + a.suggestedAction
                                + "|"
                                + a.safetyAdviceGenerated);
                assertEquals(AiStatus.SUCCESS, a.status);
                n++;
            }
        }
        assertEquals(12, n);
    }

    @Test
    public void errorModes() {
        DemoAiTriageClient.setForceOffline(true);
        String id = submit("Water at walkway, manual review");
        AiTriage t = db.aiTriageDao().getByReportId(id);
        assertEquals(AiStatus.FAILED, t.status);
        assertNull(t.suggestedSeverity);
        assertNull(db.reportDao().getPublicHazard(id));
        log(
                "OFFLINE saved for moderator, no public marker or proposed severity. "
                        + t.errorMessage);
        DemoAiTriageClient.setForceOffline(false);
        repo.setAiTriageClient(in -> null);
        t = db.aiTriageDao().getByReportId(submit("Missing response test"));
        assertEquals(AiStatus.FAILED, t.status);
        assertNull(t.suggestedCategory);
        log("NULL manual review");
        repo.setAiTriageClient(
                in -> {
                    Thread.sleep(12000);
                    return null;
                });
        t = db.aiTriageDao().getByReportId(submit("Delayed response test"));
        assertEquals(AiStatus.TIMEOUT, t.status);
        assertNull(t.suggestedSeverity);
        log("TIMEOUT manual review latencyMs=" + t.latencyMs);
    }

    String override(String id, String actor) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        String[] res = {""};
        repo.recordModeratorOverride(
                id,
                actor,
                ReportCategory.CLOGGED_DRAIN,
                Severity.HIGH,
                "Inspection at the entrance",
                new ReportRepository.ModeratorOverrideCallback() {
                    public void onSuccess() {
                        res[0] = "saved";
                        latch.countDown();
                    }

                    public void onFailure(String msg) {
                        res[0] = msg;
                        latch.countDown();
                    }
                });
        assertTrue(latch.await(6, TimeUnit.SECONDS));
        return res[0];
    }

    @Test
    public void manualReview() throws Exception {
        repo.setAiTriageClient(new DemoAiTriageClient());
        String id = submit("Minor puddle near walkway qa@example.org AB123456 +60123456789");
        AiTriage t = db.aiTriageDao().getByReportId(id);
        assertEquals(AiStatus.SUCCESS, t.status);
        assertFalse(
                t.summary.contains("qa@example.org")
                        || t.summary.contains("AB123456")
                        || t.summary.contains("60123456789"));
        int before = entries(id);
        assertNotEquals("saved", override(id, student));
        assertEquals(before, entries(id));
        assertEquals("saved", override(id, admin));
        assertEquals(before + 1, entries(id));
        t = db.aiTriageDao().getByReportId(id);
        assertEquals(admin, t.overriddenBy);
        assertEquals("Inspection at the entrance", t.overrideReason);
        assertEquals(Severity.HIGH, db.reportDao().getById(id).severity);
        assertNull(db.reportDao().getPublicHazard(id));
        log(
                "OVERRIDE redaction passed; admin only, severity HIGH, reason stored, one log,"
                    + " still private");
    }

    @Test
    public void alertLifecycle() {
        AlertsRepository ar = AlertsRepository.getInstance(c);
        assertFalse(
                ar.createAlert(student, "Test", "Message", AlertLevel.INFO, null, null, null)
                        .isSuccess());
        Result<String> out =
                ar.createAlert(
                        admin,
                        "QA test advisory",
                        "Synthetic message",
                        AlertLevel.INFO,
                        Collections.emptyList(),
                        Collections.emptyList(),
                        System.currentTimeMillis() + 300000);
        assertTrue(out.getErrorMessage(), out.isSuccess());
        String key = out.getData();
        assertTrue(ar.getAlertDetails(key).isSuccess());
        assertFalse(ar.deactivateAlert(student, key).isSuccess());
        assertTrue(db.alertDao().getById(key).isActive);
        assertTrue(ar.deactivateAlert(admin, key).isSuccess());
        assertFalse(db.alertDao().getById(key).isActive);
        log("ALERT role and publish, read, revoke passed");
    }

    @Test
    public void maintenanceRules() {
        repo.setAiTriageClient(new DemoAiTriageClient());
        String denied = submit("Campus actor should have no moderation action");
        String rejected = submit("No rejection reason entered");
        String unverified = submit("Assignment before validation");
        String close = submit("Missing resolution note");
        repo.verify(denied, student);
        repo.reject(rejected, admin, "");
        repo.assign(unverified, admin, "QA", "Check walkway");
        repo.verify(close, admin);
        for (int j = 0;
                j < 80 && db.reportDao().getById(close).status != ReportStatus.VERIFIED;
                j++) SystemClock.sleep(50);
        repo.assign(close, admin, "QA", "Inspect");
        for (int j = 0;
                j < 80 && db.reportDao().getById(close).status != ReportStatus.IN_PROGRESS;
                j++) SystemClock.sleep(50);
        repo.resolve(close, admin, "");
        SystemClock.sleep(1600);
        String[] ids = {denied, rejected, unverified, close};
        String[] labels = {"role", "blankReject", "earlyAssign", "blankClose"};
        int wrong = 0;
        for (int j = 0; j < ids.length; j++) {
            ReportStatus expected =
                    j == 3 ? ReportStatus.IN_PROGRESS : ReportStatus.PENDING_MODERATOR;
            ReportStatus actual = db.reportDao().getById(ids[j]).status;
            log("RULE " + labels[j] + " expected=" + expected + " actual=" + actual);
            if (actual != expected) wrong++;
        }
        assertEquals("Invalid state changes accepted by local persistence layer", 0, wrong);
    }

    void reached(String id, ReportStatus want) {
        for (int n = 0; n < 100; n++) {
            if (db.reportDao().getById(id).status == want) return;
            SystemClock.sleep(50);
        }
        throw new AssertionError("Expected " + want);
    }

    @Test
    public void taskRole() {
        String assigned = submit("Student cannot assign a team");
        String completed = submit("Student cannot complete work");
        repo.verify(assigned, admin);
        repo.verify(completed, admin);
        reached(assigned, ReportStatus.VERIFIED);
        reached(completed, ReportStatus.VERIFIED);
        repo.assign(completed, admin, "QA", "Inspect");
        reached(completed, ReportStatus.IN_PROGRESS);
        repo.assign(assigned, student, "QA", "Student test");
        repo.resolve(completed, student, "Student test");
        SystemClock.sleep(1600);
        ReportStatus a = db.reportDao().getById(assigned).status,
                b = db.reportDao().getById(completed).status;
        log(
                "TASK student assign expected=VERIFIED actual="
                        + a
                        + " complete expected=IN_PROGRESS actual="
                        + b);
        assertTrue(a == ReportStatus.VERIFIED && b == ReportStatus.IN_PROGRESS);
    }

    @Test
    public void progress() {
        String id = submit("Synthetic drainage test");
        int start = entries(id);
        repo.verify(id, admin);
        reached(id, ReportStatus.VERIFIED);
        repo.assign(id, admin, "QA", "Inspect");
        reached(id, ReportStatus.IN_PROGRESS);
        for (TaskStatus s :
                new TaskStatus[] {
                    TaskStatus.INSPECTION_IN_PROGRESS, TaskStatus.REPAIR_IN_PROGRESS
                }) {
            repo.updateProgress(id, admin, s, "Work update");
            for (int j = 0; j < 100 && db.reportDao().getById(id).taskStatus != s; j++)
                SystemClock.sleep(50);
            assertEquals(s, db.reportDao().getById(id).taskStatus);
        }
        repo.resolve(id, admin, "Work finished");
        reached(id, ReportStatus.RESOLVED);
        log(
                "PROGRESS verified, assigned, inspection, repair, closure; new events="
                        + (entries(id) - start));
        assertEquals(start + 5, entries(id));
    }
}
