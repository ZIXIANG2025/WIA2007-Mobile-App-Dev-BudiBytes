package com.um.rainguard;

import android.content.Context;
import android.os.SystemClock;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.ReportDetailsData;
import com.um.rainguard.data.model.ReportStatus;
import com.um.rainguard.data.model.Result;
import com.um.rainguard.data.model.Severity;
import com.um.rainguard.data.model.User;
import com.um.rainguard.data.model.UserRole;
import com.um.rainguard.data.repository.ReportRepository;
import com.um.rainguard.database.RainGuardDatabase;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.function.BooleanSupplier;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class HazardReportingModuleTest {

    private RainGuardDatabase db;
    private ReportRepository repository;
    private Context context;

    private final String student1Id = "student-111";
    private final String student2Id = "student-222";
    private final String adminId = "admin-999";

    @Before
    public void createDbAndRepository() {
        context = ApplicationProvider.getApplicationContext();
        context.getSharedPreferences("user_votes", Context.MODE_PRIVATE).edit().clear().commit();

        db = Room.inMemoryDatabaseBuilder(context, RainGuardDatabase.class)
                .setQueryExecutor(Runnable::run)
                .setTransactionExecutor(Runnable::run)
                .allowMainThreadQueries()
                .build();

        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                repository = new ReportRepository(context, db, Runnable::run));

        User student1 = User.create("student1@um.edu.my", "Student One", UserRole.STUDENT);
        student1.userId = student1Id;
        db.userDao().upsert(student1);

        User student2 = User.create("student2@um.edu.my", "Student Two", UserRole.STUDENT);
        student2.userId = student2Id;
        db.userDao().upsert(student2);

        User admin = User.create("admin@um.edu.my", "Admin User", UserRole.ADMIN);
        admin.userId = adminId;
        db.userDao().upsert(admin);
    }

    @After
    public void closeDb() {
        if (repository != null) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(repository::detachReportObserver);
        }
        if (db != null) db.close();
    }

    private static void awaitCondition(BooleanSupplier condition) {
        long deadline = SystemClock.elapsedRealtime() + 5000L;
        while (SystemClock.elapsedRealtime() < deadline) {
            if (condition.getAsBoolean()) return;
            SystemClock.sleep(50L);
        }
        assertTrue("Timed out waiting for Room/LiveData update", condition.getAsBoolean());
    }

    @Test
    public void testCreateReportValidationAndAutoTriage() {
        // Description < 10 chars fails
        Result<String> failResult = repository.createReport(student1Id, "KK8 walkway to bus stop", "KK8",
                3.1250, 101.6580, ReportCategory.CLOGGED_DRAIN, Severity.HIGH, "Short", null);
        assertFalse(failResult.isSuccess());
        assertEquals("Description must contain at least 10 characters.", failResult.getErrorMessage());

        // Valid submission succeeds and is triaged to PENDING_MODERATOR
        Result<String> successResult = repository.createReport(student1Id, "KK8 walkway to bus stop", "KK8",
                3.1250, 101.6580, ReportCategory.CLOGGED_DRAIN, Severity.HIGH,
                "Heavy leaves and mud blocking the main drain pipe.", null);
        assertTrue(successResult.isSuccess());
        String reportId = successResult.getData();
        assertNotNull(reportId);

        awaitCondition(() -> {
            Report current = db.reportDao().getById(reportId);
            return current != null && current.status == ReportStatus.PENDING_MODERATOR;
        });

        Report report = db.reportDao().getById(reportId);
        assertNotNull(report);
        assertEquals(student1Id, report.reporterId);
        assertEquals(ReportStatus.PENDING_MODERATOR, report.status);
        assertNotNull(db.aiTriageDao().getByReportId(reportId));
    }

    @Test
    public void testFindSimilarReportDetectsOpenReports() {
        Report openReport = new Report();
        openReport.reportId = "rep-open-1";
        openReport.reporterId = student1Id;
        openReport.locationName = "Rimba Ilmu car park";
        openReport.category = ReportCategory.STAGNANT_WATER;
        openReport.status = ReportStatus.PENDING_MODERATOR;
        db.reportDao().upsert(openReport);

        awaitCondition(() -> repository.findReport("rep-open-1") != null);

        Report similarReport = repository.findSimilarReport("Rimba Ilmu car park", ReportCategory.STAGNANT_WATER);
        assertNotNull(similarReport);
        assertEquals("rep-open-1", similarReport.reportId);
    }

    @Test
    public void testConfirmStillThereAndMarkClearedDoesNotChangeStatus() {
        Report report = new Report();
        report.reportId = "rep-counts-1";
        report.reporterId = student1Id;
        report.status = ReportStatus.PENDING_MODERATOR;
        report.stillThereCount = 0;
        report.clearedCount = 0;
        db.reportDao().upsert(report);

        // Like PublicHazards, read the optimistic vote count on the UI thread.
        // Room can then deliver the refreshed snapshot only after the click returns.
        int[] result = new int[1];
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                result[0] = repository.confirmStillThere(report.reportId, true, student2Id));
        assertEquals(1, result[0]);

        // Duplicate vote by same user is blocked
        assertEquals(-2, repository.confirmStillThere(report.reportId, true, student2Id));

        // Admin cannot cast community votes
        assertEquals(-1, repository.confirmStillThere(report.reportId, false, adminId));
        assertEquals(-1, repository.markCleared(report.reportId, true, adminId));

        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                result[0] = repository.markCleared(report.reportId, false, student2Id));
        assertEquals(1, result[0]);

        awaitCondition(() -> {
            Report current = db.reportDao().getById(report.reportId);
            return current != null && current.stillThereCount == 1 && current.clearedCount == 1;
        });

        Report updated = db.reportDao().getById(report.reportId);
        assertEquals(1, updated.stillThereCount);
        assertEquals(1, updated.clearedCount);
        assertEquals(ReportStatus.PENDING_MODERATOR, updated.status);
    }

    @Test
    public void testGetReportDetailsAccessControlOwnerOrAdminOnly() {
        Report unverified = new Report();
        unverified.reportId = "rep-access-1";
        unverified.reporterId = student1Id;
        unverified.status = ReportStatus.PENDING_MODERATOR;
        unverified.description = "Private details of student 1 report";
        db.reportDao().upsert(unverified);

        Report verified = new Report();
        verified.reportId = "rep-access-2";
        verified.reporterId = student1Id;
        verified.status = ReportStatus.VERIFIED;
        verified.description = "Verified report details of student 1";
        db.reportDao().upsert(verified);

        awaitCondition(() -> repository.findReport("rep-access-2") != null);

        // Owner can access details
        Result<ReportDetailsData> ownerAccess = repository.getReportDetails(unverified.reportId, student1Id, false);
        assertTrue(ownerAccess.isSuccess());

        // Admin can access details
        Result<ReportDetailsData> adminAccess = repository.getReportDetails(unverified.reportId, adminId, true);
        assertTrue(adminAccess.isSuccess());

        // Other student CANNOT access unverified report details
        Result<ReportDetailsData> strangerAccessUnverified = repository.getReportDetails(unverified.reportId, student2Id, false);
        assertFalse(strangerAccessUnverified.isSuccess());
        assertEquals("not allowed", strangerAccessUnverified.getErrorMessage());

        // Other student CANNOT access private report details of another user's verified report
        Result<ReportDetailsData> strangerAccessVerified = repository.getReportDetails(verified.reportId, student2Id, false);
        assertFalse(strangerAccessVerified.isSuccess());
        assertEquals("not allowed", strangerAccessVerified.getErrorMessage());
    }

    @Test
    public void testUploadPhotoValidation() {
        Result<android.net.Uri> nullResult = repository.uploadPhoto(context, null);
        assertFalse(nullResult.isSuccess());
        assertEquals("No image selected.", nullResult.getErrorMessage());
    }
}
