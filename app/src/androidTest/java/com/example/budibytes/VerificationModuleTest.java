package com.example.budibytes;

import android.content.Context;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.um.rainguard.data.model.MaintenanceTeams;
import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.ReportStatus;
import com.um.rainguard.data.model.ReviewAction;
import com.um.rainguard.data.model.Severity;
import com.um.rainguard.data.model.TaskStatus;
import com.um.rainguard.data.model.User;
import com.um.rainguard.data.model.UserRole;
import com.um.rainguard.data.model.VerificationLog;
import com.um.rainguard.database.RainGuardDatabase;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class VerificationModuleTest {

    private RainGuardDatabase db;
    private final String adminId = "admin-uuid-123";
    private final String reportId = "report-uuid-456";

    @Before
    public void createDb() {
        Context context = ApplicationProvider.getApplicationContext();
        db = Room.inMemoryDatabaseBuilder(context, RainGuardDatabase.class)
                .allowMainThreadQueries()
                .build();

        // Seed admin user
        User admin = User.create("admin@um.edu.my", "Admin User", UserRole.ADMIN);
        admin.userId = adminId;
        db.userDao().upsert(admin);

        // Seed pending report
        Report report = new Report();
        report.reportId = reportId;
        report.reporterId = "student-uuid-999";
        report.category = ReportCategory.CLOGGED_DRAIN; // Fixed from CLOGGED
        report.severity = Severity.HIGH;
        report.description = "Blocked drain near Faculty of Engineering walkway.";
        report.locationName = "Engineering Walkway";
        report.zone = "Faculty buildings";
        report.status = ReportStatus.PENDING_MODERATOR;
        db.reportDao().upsert(report);
    }

    @After
    public void closeDb() {
        db.close();
    }

    @Test
    public void testVerifyReportWorkflow() {
        Report report = db.reportDao().getById(reportId);
        assertEquals(ReportStatus.PENDING_MODERATOR, report.status);

        long now = System.currentTimeMillis();
        db.reportDao().updateStatus(reportId, ReportStatus.VERIFIED, now);

        VerificationLog log = new VerificationLog();
        log.reportId = reportId;
        log.actorId = adminId;
        log.action = ReviewAction.VERIFY;
        log.fromStatus = ReportStatus.PENDING_MODERATOR;
        log.toStatus = ReportStatus.VERIFIED;
        log.remarks = "Report verified by maintenance administrator.";
        db.verificationLogDao().insert(log);

        Report verifiedReport = db.reportDao().getById(reportId);
        assertEquals(ReportStatus.VERIFIED, verifiedReport.status);
    }

    @Test
    public void testAssignMaintenanceWorkflow() {
        db.reportDao().updateStatus(reportId, ReportStatus.VERIFIED, System.currentTimeMillis());

        Report report = db.reportDao().getById(reportId);
        String team = MaintenanceTeams.ALL.get(0);
        report.assignedTeam = team;
        report.instructions = "Clear debris and inspect flow.";
        report.taskStatus = TaskStatus.ASSIGNED;
        report.status = ReportStatus.IN_PROGRESS;
        db.reportDao().update(report);

        VerificationLog log = new VerificationLog();
        log.reportId = reportId;
        log.actorId = adminId;
        log.action = ReviewAction.ASSIGN;
        log.fromStatus = ReportStatus.VERIFIED;
        log.toStatus = ReportStatus.IN_PROGRESS;
        log.remarks = "Assigned to " + team;
        log.team = team;
        db.verificationLogDao().insert(log);

        Report assignedReport = db.reportDao().getById(reportId);
        assertEquals(ReportStatus.IN_PROGRESS, assignedReport.status);
        assertEquals(TaskStatus.ASSIGNED, assignedReport.taskStatus);
        assertEquals(team, assignedReport.assignedTeam);
    }

    @Test
    public void testResolveReportWorkflow() {
        Report report = db.reportDao().getById(reportId);
        report.status = ReportStatus.IN_PROGRESS;
        report.assignedTeam = MaintenanceTeams.ALL.get(0);
        report.taskStatus = TaskStatus.REPAIR_IN_PROGRESS;
        db.reportDao().update(report);

        long now = System.currentTimeMillis();
        report.status = ReportStatus.RESOLVED;
        report.taskStatus = TaskStatus.COMPLETED;
        report.resolutionNotes = "Drain cleared successfully.";
        report.resolvedAt = now;
        db.reportDao().update(report);

        VerificationLog log = new VerificationLog();
        log.reportId = reportId;
        log.actorId = adminId;
        log.action = ReviewAction.RESOLVE;
        log.fromStatus = ReportStatus.IN_PROGRESS;
        log.toStatus = ReportStatus.RESOLVED;
        log.remarks = "Task completed; report resolved. Drain cleared successfully.";
        db.verificationLogDao().insert(log);

        Report resolvedReport = db.reportDao().getById(reportId);
        assertEquals(ReportStatus.RESOLVED, resolvedReport.status);
        assertEquals(TaskStatus.COMPLETED, resolvedReport.taskStatus);
        assertEquals("Drain cleared successfully.", resolvedReport.resolutionNotes);
        assertNotNull(resolvedReport.resolvedAt);
    }
}
