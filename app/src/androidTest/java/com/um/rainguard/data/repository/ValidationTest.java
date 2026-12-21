package com.um.rainguard.data.repository;

import androidx.room.Room;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.um.rainguard.data.model.*;
import com.um.rainguard.database.RainGuardDatabase;
import com.um.rainguard.utils.UIUtils;
import org.junit.*;
import org.junit.runner.RunWith;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeoutException;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ValidationTest {
    private RainGuardDatabase db;
    @Before public void setup() {
        db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().getTargetContext(),
                RainGuardDatabase.class).build();
    }
    @After public void close() { db.close(); }

    private Report submit(DemoTriage.Engine engine) {
        Report r = new Report();
        r.reporterId = "synthetic-owner";
        r.description = "Synthetic contact test@example.invalid 0123456789";
        db.runInTransaction(() -> ReportRepository.saveForReview(db, r, 100L, engine, ""));
        assertEquals(ReportStatus.PENDING_MODERATOR, db.reportDao().getById(r.reportId).status);
        assertNull(db.reportDao().getPublicHazard(r.reportId));
        return r;
    }

    @Test public void distinctReportsAndNoPrivateTextInLog() {
        Report a = submit(DemoTriage.Labels::new);
        Report b = submit(DemoTriage.Labels::new);
        assertNotEquals(a.reportId, b.reportId);
        assertEquals(2, db.reportDao().count());
        AiTriage t = db.aiTriageDao().getByReportId(a.reportId);
        assertEquals(AiStatus.SUCCESS, t.status);
        assertFalse(t.summary.matches("(?s).*(example.invalid|0123456789|synthetic-owner).*"));
        assertNull(t.confidence);
    }

    private void assertFallback(DemoTriage.Engine engine, AiStatus expected) {
        Report r = submit(engine);
        AiTriage t = db.aiTriageDao().getByReportId(r.reportId);
        assertEquals(expected, t.status);
        assertNull(t.summary);
        assertNull(t.suggestedCategory);
        assertNull(t.suggestedSeverity);
        assertTrue(t.errorMessage.contains("manually"));
        assertFalse(t.errorMessage.contains("secret"));
    }

    @Test public void timeoutStillReachesModerator() {
        assertFallback((c,s) -> { throw new TimeoutException("secret"); }, AiStatus.TIMEOUT);
    }
    @Test public void missingOutputStillReachesModerator() {
        assertFallback((c,s) -> null, AiStatus.FAILED);
    }
    @Test public void incompleteLabelsStillReachModerator() {
        assertFallback((c,s) -> new DemoTriage.Labels(c,null), AiStatus.FAILED);
    }
    @Test public void engineErrorStillReachesModerator() {
        assertFallback((c,s) -> { throw new IllegalStateException("secret"); }, AiStatus.FAILED);
    }
    @Test public void wrongProposalCannotVerifyOrRewriteOriginal() {
        Report r = submit((c,s) -> new DemoTriage.Labels(ReportCategory.FALLEN_TREE, Severity.HIGH));
        assertEquals(r.category, db.reportDao().getById(r.reportId).category);
        assertEquals(r.severity, db.reportDao().getById(r.reportId).severity);
        assertEquals(Severity.HIGH, db.aiTriageDao().getByReportId(r.reportId).suggestedSeverity);
    }

    @Test public void syntheticLabelBenchmark() throws Exception {
        int n=0, category=0, severity=0, both=0, useful=0;
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                InstrumentationRegistry.getInstrumentation().getContext().getAssets().open("triage.tsv"), "UTF-8"))) {
            in.readLine();
            String line;
            while ((line = in.readLine()) != null) {
                String[] f = line.split("\t");
                Report r = new Report();
                r.locationName = f[1];
                r.description = f[2];
                r.category = ReportCategory.valueOf(f[5]);
                r.severity = Severity.valueOf(f[6]);
                db.runInTransaction(() -> ReportRepository.saveForReview(db, r, 101L, DemoTriage.Labels::new, ""));
                AiTriage t = db.aiTriageDao().getByReportId(r.reportId);
                assertEquals(AiStatus.SUCCESS, t.status);
                boolean c=t.suggestedCategory.name().equals(f[3]), s=t.suggestedSeverity.name().equals(f[4]);
                boolean complete = t.summary.contains(UIUtils.categoryLabel(t.suggestedCategory))
                        && t.summary.contains(UIUtils.riskLabel(t.suggestedSeverity))
                        && t.summary.contains("review required") && !t.suggestedAction.trim().isEmpty();
                n++;
                if (c) category++;
                if (s) severity++;
                if (c && s) both++;
                if (complete) useful++;
                android.util.Log.i("RainGuardQA", "LABEL," + f[0] + "," + t.suggestedCategory
                        + "," + t.suggestedSeverity + "," + c + "," + s + "," + complete);
            }
        }
        android.util.Log.i("RainGuardQA","TOTAL," + n + "," + category + "," + severity + "," + both + "," + useful);
        assertEquals(12,n);
        assertEquals(n,useful);
        assertTrue("Aligned control cases must be retained", both >= 6);
    }

    @Test public void publicProjectionFollowsAllSixStatuses() {
        Report r = new Report();
        r.pinX = 41.5f;
        r.pinY = 68f;
        db.reportDao().upsert(r);
        assertNull(db.reportDao().getPublicHazard("unknown"));
        for (ReportStatus state : ReportStatus.values()) {
            db.reportDao().updateStatus(r.reportId,state,123L);
            HazardPublic result = db.reportDao().getPublicHazard(r.reportId);
            if (state == ReportStatus.VERIFIED || state == ReportStatus.IN_PROGRESS) {
                assertNotNull(result);
                assertEquals(r.pinX, result.pinX);
                assertEquals(r.pinY, result.pinY);
            } else assertNull(result);
        }
    }

    @Test public void emergencyAlertRoundTripAndDeactivation() {
        Alert a = new Alert();
        a.level = AlertLevel.EMERGENCY;
        a.affectedAreas = "KK8, Central campus";
        db.alertDao().upsert(a);
        Alert saved = db.alertDao().getById(a.alertId);
        assertEquals(Arrays.asList("KK8","Central campus"), saved.areas());
        assertEquals(AlertLevel.EMERGENCY, saved.level);
        assertTrue(saved.isActive);
        db.alertDao().deactivate(a.alertId);
        assertFalse(db.alertDao().getById(a.alertId).isActive);
    }
}
