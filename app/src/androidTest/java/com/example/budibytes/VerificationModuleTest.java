package com.example.budibytes;

import android.content.Context;
import android.os.SystemClock;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.um.rainguard.data.model.MaintenanceTeams;
import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.ReportStatus;
import com.um.rainguard.data.model.Severity;
import com.um.rainguard.data.model.TaskStatus;
import com.um.rainguard.data.model.User;
import com.um.rainguard.data.model.UserRole;
import com.um.rainguard.data.repository.ReportRepository;
import com.um.rainguard.database.RainGuardDatabase;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class VerificationModuleTest {

    private RainGuardDatabase db;
    private ReportRepository repository;
    private final String adminId = "admin-uuid-123";
    private final String studentId = "student-uuid-999";
    private final String reportId = "report-uuid-456";

    @Before
    public void createDb() {
        Context context = ApplicationProvider.getApplicationContext();
        db = Room.inMemoryDatabaseBuilder(context, RainGuardDatabase.class)
                .allowMainThreadQueries()
                .build();

        // The repository starts observing LiveData, which Android allows on the main thread only.
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                repository = new ReportRepository(context, db));

        // Seed admin user
        User admin = User.create("admin@um.edu.my", "Admin User", UserRole.ADMIN);
        admin.userId = adminId;
        db.userDao().upsert(admin);

        // Seed student user
        User student = User.create("student@um.edu.my", "Student User", UserRole.STUDENT);
        student.userId = studentId;
        db.userDao().upsert(student);
    }

    private void seedPendingReport() {
        Report report = new Report();
        report.reportId = reportId;
        report.reporterId = studentId;
        report.category = ReportCategory.CLOGGED_DRAIN;
        report.severity = Severity.HIGH;
        report.description = "Blocked drain near Faculty of Engineering walkway.";
        report.locationName = "Engineering Walkway";
        report.zone = "Faculty buildings";
        report.status = ReportStatus.PENDING_MODERATOR;
        db.reportDao().upsert(report);
    }

    /** The repository saves in the background, so give it up to 5 seconds. */
    private void awaitStatus(ReportStatus expected) {
        long deadline = SystemClock.elapsedRealtime() + 5000L;
        while (db.reportDao().getById(reportId).status != expected) {
            if (SystemClock.elapsedRealtime() > deadline) {
                fail("Expected " + expected + " but was " + db.reportDao().getById(reportId).status);
            }
            SystemClock.sleep(50);
        }
    }

    /** Long enough for a wrongly accepted action to be saved, so the test would notice it. */
    private void waitForBlockedAction() {
        SystemClock.sleep(1000);
    }

    @After
    public void closeDb() {
        db.close();
    }

    @Test
    public void testVerifyReportWorkflow() {
        seedPendingReport();
        Report report = db.reportDao().getById(reportId);
        assertEquals(ReportStatus.PENDING_MODERATOR, report.status);

        long now = System.currentTimeMillis();
        db.reportDao().updateStatus(reportId, ReportStatus.VERIFIED, now);

        Report verifiedReport = db.reportDao().getById(reportId);
        assertEquals(ReportStatus.VERIFIED, verifiedReport.status);
    }

    @Test
    public void testRepositoryVerify() {
        seedPendingReport();
        repository.verify(reportId, adminId);
        awaitStatus(ReportStatus.VERIFIED);
        Report report = db.reportDao().getById(reportId);
        assertEquals(ReportStatus.VERIFIED, report.status);
    }

    @Test
    public void testRepositoryRejectWithRemarks() {
        seedPendingReport();
        repository.reject(reportId, adminId, "Invalid or duplicate report.");
        awaitStatus(ReportStatus.REJECTED);
        Report report = db.reportDao().getById(reportId);
        assertEquals(ReportStatus.REJECTED, report.status);
    }

    @Test
    public void testRepositoryRejectWithoutRemarksBlocked() {
        seedPendingReport();
        // Reject needs remarks; empty remarks must block rejection
        repository.reject(reportId, adminId, "");
        waitForBlockedAction();
        Report report = db.reportDao().getById(reportId);
        assertEquals(ReportStatus.PENDING_MODERATOR, report.status);
    }

    @Test
    public void testRepositoryAssignWhenVerified() {
        seedPendingReport();
        repository.verify(reportId, adminId);
        awaitStatus(ReportStatus.VERIFIED);
        String team = MaintenanceTeams.ALL.get(0);
        repository.assign(reportId, adminId, team, "Clear debris and inspect flow.");
        awaitStatus(ReportStatus.IN_PROGRESS);

        Report report = db.reportDao().getById(reportId);
        assertEquals(ReportStatus.IN_PROGRESS, report.status);
        assertEquals(TaskStatus.ASSIGNED, report.taskStatus);
        assertEquals(team, report.assignedTeam);
    }

    @Test
    public void testRepositoryAssignWhenUnverifiedBlocked() {
        seedPendingReport();
        // Assign requires report to be VERIFIED first; assigning PENDING_MODERATOR must be blocked
        String team = MaintenanceTeams.ALL.get(0);
        repository.assign(reportId, adminId, team, "Should not assign.");
        waitForBlockedAction();

        Report report = db.reportDao().getById(reportId);
        assertEquals(ReportStatus.PENDING_MODERATOR, report.status);
        assertNull(report.assignedTeam);
    }

    @Test
    public void testRepositoryResolve() {
        seedPendingReport();
        repository.verify(reportId, adminId);
        awaitStatus(ReportStatus.VERIFIED);
        String team = MaintenanceTeams.ALL.get(0);
        repository.assign(reportId, adminId, team, "Inspect.");
        awaitStatus(ReportStatus.IN_PROGRESS);
        repository.resolve(reportId, adminId, "Drain cleared successfully.");
        awaitStatus(ReportStatus.RESOLVED);

        Report report = db.reportDao().getById(reportId);
        assertEquals(ReportStatus.RESOLVED, report.status);
        assertEquals(TaskStatus.COMPLETED, report.taskStatus);
        assertEquals("Drain cleared successfully.", report.resolutionNotes);
        assertNotNull(report.resolvedAt);
    }
}
