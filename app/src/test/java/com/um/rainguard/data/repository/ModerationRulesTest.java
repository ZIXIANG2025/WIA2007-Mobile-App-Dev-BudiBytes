package com.um.rainguard.data.repository;

import androidx.lifecycle.LiveData;

import com.um.rainguard.data.model.HazardPublic;
import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.ReportStatus;
import com.um.rainguard.data.model.Severity;
import com.um.rainguard.data.model.TaskStatus;
import com.um.rainguard.data.model.User;
import com.um.rainguard.data.model.UserRole;
import com.um.rainguard.data.model.VerificationLog;
import com.um.rainguard.database.ReportDao;
import com.um.rainguard.database.UserDao;
import com.um.rainguard.database.VerificationLogDao;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ModerationRulesTest {
    private FakeUserDao users;
    private FakeReportDao reports;
    private FakeLogDao logs;
    private User student;
    private User admin;
    private Report report;

    @Before
    public void setUp() {
        users = new FakeUserDao();
        reports = new FakeReportDao();
        logs = new FakeLogDao();

        student = User.create("student@um.edu.my", "Student", UserRole.STUDENT);
        student.userId = "student-1";
        users.upsert(student);

        admin = User.create("admin@um.edu.my", "Admin", UserRole.ADMIN);
        admin.userId = "admin-1";
        users.upsert(admin);

        report = new Report();
        report.reportId = "rep-1";
        report.status = ReportStatus.PENDING_MODERATOR;
        reports.upsert(report);
    }

    @Test
    public void studentCannotVerifyReport() {
        assertFalse(ModerationRules.applyVerify(users, reports, logs, report.reportId, student.userId, 100L));
        assertEquals(ReportStatus.PENDING_MODERATOR, reports.getById(report.reportId).status);
        assertEquals(0, reports.updateStatusCalls);
        assertTrue(logs.entries.isEmpty());
    }

    @Test
    public void adminCanVerifyReport() {
        assertTrue(ModerationRules.applyVerify(users, reports, logs, report.reportId, admin.userId, 200L));
        assertEquals(ReportStatus.VERIFIED, reports.getById(report.reportId).status);
        assertEquals(1, reports.updateStatusCalls);
        assertEquals(1, logs.entries.size());
    }

    @Test
    public void unknownActorRejected() {
        assertFalse(ModerationRules.applyVerify(users, reports, logs, report.reportId, "missing-user", 100L));
        assertFalse(ModerationRules.applyVerify(users, reports, logs, report.reportId, null, 100L));
        assertEquals(ReportStatus.PENDING_MODERATOR, reports.getById(report.reportId).status);
        assertTrue(logs.entries.isEmpty());
    }

    @Test
    public void studentCannotRejectReport() {
        assertFalse(ModerationRules.applyReject(users, reports, logs, report.reportId, student.userId, "spam", 100L));
        assertEquals(ReportStatus.PENDING_MODERATOR, reports.getById(report.reportId).status);
        assertTrue(logs.entries.isEmpty());
    }

    @Test
    public void studentCannotMarkDuplicate() {
        assertFalse(ModerationRules.applyMarkDuplicate(users, reports, logs, report.reportId, student.userId, "dup", 100L));
        assertEquals(ReportStatus.PENDING_MODERATOR, reports.getById(report.reportId).status);
        assertTrue(logs.entries.isEmpty());
    }

    @Test
    public void studentCannotAssignReport() {
        assertFalse(ModerationRules.applyAssign(users, reports, logs, report.reportId, student.userId, "Team A", "Fix", 100L));
        assertEquals(ReportStatus.PENDING_MODERATOR, reports.getById(report.reportId).status);
        assertEquals(0, reports.updateCalls);
        assertTrue(logs.entries.isEmpty());
    }

    @Test
    public void studentCannotUpdateProgress() {
        assertFalse(ModerationRules.applyUpdateProgress(users, reports, logs, report.reportId, student.userId,
                TaskStatus.REPAIR_IN_PROGRESS, "Repair in progress: working", 100L));
        assertEquals(0, reports.updateCalls);
        assertTrue(logs.entries.isEmpty());
    }

    @Test
    public void studentCannotResolveReport() {
        assertFalse(ModerationRules.applyResolve(users, reports, logs, report.reportId, student.userId, "Done", 100L));
        assertEquals(ReportStatus.PENDING_MODERATOR, reports.getById(report.reportId).status);
        assertEquals(0, reports.updateCalls);
        assertTrue(logs.entries.isEmpty());
    }

    @Test
    public void verifyRejectAndDuplicateOnlyWorkWhileUnderReview() {
        for (ReportStatus status : ReportStatus.values()) {
            if (status == ReportStatus.PENDING_MODERATOR) continue;
            report.status = status;
            assertFalse(status.name(), ModerationRules.applyVerify(users, reports, logs,
                    report.reportId, admin.userId, 100L));
            assertFalse(status.name(), ModerationRules.applyReject(users, reports, logs,
                    report.reportId, admin.userId, "spam", 100L));
            assertFalse(status.name(), ModerationRules.applyMarkDuplicate(users, reports, logs,
                    report.reportId, admin.userId, "dup", 100L));
            assertEquals(status, reports.getById(report.reportId).status);
        }
        assertEquals(0, reports.updateStatusCalls);
        assertTrue(logs.entries.isEmpty());
    }

    @Test
    public void progressAndResolveOnlyWorkWhileInProgress() {
        for (ReportStatus status : ReportStatus.values()) {
            if (status == ReportStatus.IN_PROGRESS) continue;
            report.status = status;
            assertFalse(status.name(), ModerationRules.applyUpdateProgress(users, reports, logs,
                    report.reportId, admin.userId, TaskStatus.REPAIR_IN_PROGRESS, "working", 100L));
            assertFalse(status.name(), ModerationRules.applyResolve(users, reports, logs,
                    report.reportId, admin.userId, "Done", 100L));
            assertEquals(status, reports.getById(report.reportId).status);
        }
        assertEquals(0, reports.updateCalls);
        assertTrue(logs.entries.isEmpty());
    }

    @Test
    public void assignOnlyWorksWhenVerified() {
        for (ReportStatus status : ReportStatus.values()) {
            if (status == ReportStatus.VERIFIED) continue;
            report.status = status;
            assertFalse(status.name(), ModerationRules.applyAssign(users, reports, logs,
                    report.reportId, admin.userId, "Team A", "Fix", 100L));
        }
        assertEquals(0, reports.updateCalls);
        assertTrue(logs.entries.isEmpty());
    }

    @Test
    public void adminCanRejectOrMarkDuplicateWhileUnderReview() {
        assertTrue(ModerationRules.applyReject(users, reports, logs, report.reportId, admin.userId, "spam", 100L));
        assertEquals(ReportStatus.REJECTED, reports.getById(report.reportId).status);

        report.status = ReportStatus.PENDING_MODERATOR;
        assertTrue(ModerationRules.applyMarkDuplicate(users, reports, logs, report.reportId, admin.userId, "dup", 200L));
        assertEquals(ReportStatus.DUPLICATE, reports.getById(report.reportId).status);
        assertEquals(2, logs.entries.size());
    }

    @Test
    public void normalWorkflowStillRunsFromStartToFinish() {
        assertTrue(ModerationRules.applyVerify(users, reports, logs, report.reportId, admin.userId, 100L));
        assertTrue(ModerationRules.applyAssign(users, reports, logs, report.reportId, admin.userId, "Team A", "Fix", 200L));
        assertTrue(ModerationRules.applyUpdateProgress(users, reports, logs, report.reportId, admin.userId,
                TaskStatus.REPAIR_IN_PROGRESS, "Repair in progress: working", 300L));
        assertTrue(ModerationRules.applyResolve(users, reports, logs, report.reportId, admin.userId, "Done", 400L));
        assertEquals(ReportStatus.RESOLVED, reports.getById(report.reportId).status);
        assertEquals(4, logs.entries.size());
    }

    private static final class FakeUserDao implements UserDao {
        final Map<String, User> store = new LinkedHashMap<>();

        @Override public void upsert(User user) { store.put(user.userId, user); }
        @Override public User getById(String userId) { return store.get(userId); }
        @Override public LiveData<User> observeById(String userId) { return null; }
        @Override public User getByEmail(String email) {
            for (User u : store.values()) {
                if (email != null && email.equals(u.email)) return u;
            }
            return null;
        }
        @Override public int count() { return store.size(); }
    }

    private static final class FakeReportDao implements ReportDao {
        final Map<String, Report> store = new LinkedHashMap<>();
        int updateStatusCalls;
        int updateCalls;

        @Override public void upsert(Report report) { store.put(report.reportId, report); }
        @Override public void update(Report report) { updateCalls++; store.put(report.reportId, report); }
        @Override public Report getById(String reportId) { return store.get(reportId); }
        @Override public LiveData<Report> observeById(String reportId) { return null; }
        @Override public List<Report> findPotentialDuplicates(String reportId, ReportCategory category,
                ReportStatus excludedStatus, String locationName, String zone) { return new ArrayList<>(); }
        @Override public int count() { return store.size(); }
        @Override public LiveData<List<Report>> observeByReporter(String userId) { return null; }
        @Override public LiveData<List<HazardPublic>> observePublicHazards() { return null; }
        @Override public LiveData<HazardPublic> observePublicHazard(String reportId) { return null; }
        @Override public HazardPublic getPublicHazard(String reportId) { return null; }
        @Override public LiveData<Integer> observeResolvedCount() { return null; }
        @Override public LiveData<List<Report>> observeReviewQueue() { return null; }
        @Override public LiveData<List<Report>> observeAll() { return null; }
        @Override public void updateStatus(String reportId, ReportStatus status, long now) {
            updateStatusCalls++;
            Report r = store.get(reportId);
            if (r != null) {
                r.status = status;
                r.updatedAt = now;
            }
        }
        @Override public void updateSeverity(String reportId, Severity severity, long now) {}
        @Override public List<Report> getWaitingForAi(long before) { return new ArrayList<>(); }
        @Override public void updateCategory(String reportId, ReportCategory category, long now) {
            Report r = store.get(reportId);
            if (r != null) {
                r.category = category;
                r.updatedAt = now;
            }
        }
        @Override public void touch(String reportId, long now) {}
        @Override public void addStillThere(String reportId) {}
        @Override public void addCleared(String reportId) {}
    }

    private static final class FakeLogDao implements VerificationLogDao {
        final List<VerificationLog> entries = new ArrayList<>();

        @Override public void insert(VerificationLog log) { entries.add(log); }
        @Override public void insertAll(List<VerificationLog> logs) { entries.addAll(logs); }
        @Override public List<VerificationLog> getForReport(String reportId) {
            List<VerificationLog> matching = new ArrayList<>();
            for (VerificationLog entry : entries) {
                if (reportId != null && reportId.equals(entry.reportId)) matching.add(entry);
            }
            return matching;
        }
        @Override public LiveData<List<VerificationLog>> observeForReport(String reportId) { return null; }
        @Override public LiveData<List<VerificationLog>> observeRecent(int limit) { return null; }
    }
}
