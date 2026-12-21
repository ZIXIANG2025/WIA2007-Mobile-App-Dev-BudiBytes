package com.um.rainguard;

import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;

import static org.junit.Assert.*;

import android.app.*;
import android.content.*;
import android.net.*;
import android.os.*;
import android.service.notification.StatusBarNotification;
import android.view.*;
import android.widget.*;

import com.um.rainguard.aitriage.*;
import com.um.rainguard.alerts.AlertsRepository;
import com.um.rainguard.data.model.*;
import com.um.rainguard.data.repository.*;
import com.um.rainguard.ui.admin.AllReportsActivity;
import com.um.rainguard.ui.myreports.MyReportsActivity;
import com.um.rainguard.ui.report.ReportSubmissionActivity;
import com.um.rainguard.ui.reportdetails.ReportDetailsActivity;
import com.um.rainguard.utils.Constants;

import org.junit.*;

import java.util.*;

public class DeviceQA extends FlowSupport {
    ReportRepository repo;

    @Before
    public void init() {
        DemoData.seedIfEmpty(db);
        ui(() -> repo = ReportRepository.getInstance(c));
    }

    @Test
    public void net() {
        ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
        Network n = cm.getActiveNetwork();
        NetworkCapabilities cap = cm.getNetworkCapabilities(n);
        log(
                "NETWORK active="
                        + (n != null)
                        + " internet="
                        + (cap != null && cap.hasCapability(12))
                        + " validated="
                        + (cap != null && cap.hasCapability(16))
                        + " manifestInternet="
                        + c.checkSelfPermission(android.Manifest.permission.INTERNET));
        AiTriage t =
                new AiTriageService(new DemoAiTriageClient(c))
                        .triageReport(new Report(), Collections.emptyList());
        log("DEFAULT " + t.status + " " + t.errorMessage);
    }

    boolean posted(String title) {
        for (StatusBarNotification item :
                c.getSystemService(NotificationManager.class).getActiveNotifications())
            if (("EMERGENCY: " + title)
                    .equals(item.getNotification().extras.getString(Notification.EXTRA_TITLE)))
                return true;
        return false;
    }

    @Test
    public void notification() {
        String key = "alert-owner-test";
        User u = User.create("staff@example.org", "QA", UserRole.ADMIN);
        u.userId = key;
        db.userDao().upsert(u);
        AlertsRepository ar = AlertsRepository.getInstance(c);
        String title = "Synthetic QA alert";
        Result<String> out =
                ar.createAlert(
                        key,
                        title,
                        "Test on isolated emulator",
                        AlertLevel.EMERGENCY,
                        Collections.emptyList(),
                        Collections.emptyList(),
                        System.currentTimeMillis() + 120000);
        assertTrue(out.getErrorMessage(), out.isSuccess());
        SystemClock.sleep(1200);
        boolean active = posted(title);
        int count = c.getSystemService(NotificationManager.class).getActiveNotifications().length;
        int perm = c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS);
        log("SYSTEM permission=" + perm + " found=" + active + " activeCount=" + count);
        assertTrue(ar.deactivateAlert(key, out.getData()).isSuccess());
        SystemClock.sleep(800);
        log(
                "SYSTEM after revoke found="
                        + posted(title)
                        + " activeCount="
                        + c.getSystemService(NotificationManager.class)
                                .getActiveNotifications()
                                .length);
        assertFalse(posted(title));
        assertEquals(perm == 0, active);
    }

    @Test
    public void duplicate() {
        login(owner);
        go(ReportSubmissionActivity.class, owner);
        select(R.id.place_spinner, 2);
        select(R.id.category_spinner, 3);
        input(R.id.description_input, "   ");
        hit(R.id.btn_submit_report);
        assertNotNull(((EditText) view(R.id.description_input)).getError());
        input(R.id.description_input, "0123456789");
        hit(R.id.btn_submit_report);
        confirmSubmission();
        screen(MyReportsActivity.class);
        waitUntil("one report", () -> count(R.id.reports_table_body) == 1);
        String first = txt(R.id.row_report_id);
        assertEquals(6, db.reportDao().count());
        go(ReportSubmissionActivity.class, owner);
        select(R.id.place_spinner, 2);
        select(R.id.category_spinner, 3);
        input(R.id.description_input, "0123456789");
        hit(R.id.btn_submit_report);
        confirmSubmission();
        screen(MyReportsActivity.class);
        waitUntil("two submissions", () -> count(R.id.reports_table_body) == 2);
        assertEquals(7, db.reportDao().count());
        String second = txt(R.id.row_report_id);
        assertNotEquals(first, second);
        log("REP empty blocked, 10 accepted and repeated; distinct " + first + " " + second);
    }

    @Test
    public void suggestions() {
        login(owner);
        repo.setAiTriageClient(
                in ->
                        new AiTriageResult(
                                ReportCategory.OTHER,
                                Severity.LOW,
                                0.12f,
                                "Test suggestion",
                                "Inspect",
                                "Keep away",
                                "stub"));
        go(ReportSubmissionActivity.class, owner);
        input(R.id.description_input, marker);
        hit(R.id.btn_submit_report);
        confirmSubmission();
        screen(MyReportsActivity.class);
        waitUntil("one report", () -> count(R.id.reports_table_body) == 1);
        hit(R.id.row_btn_view_details);
        screen(ReportDetailsActivity.class);
        status("Under Review");
        String id = a.getIntent().getStringExtra(Constants.EXTRA_REPORT_ID);
        assertFalse(view(R.id.btn_override_severity).isShown());
        assertNull(db.reportDao().getPublicHazard(id));
        login(admin);
        go(AllReportsActivity.class, admin);
        waitUntil("six", () -> count(R.id.reports_table_body) == 6);
        hit(R.id.row_btn_view_details);
        screen(ReportDetailsActivity.class);
        status("Under Review");
        waitUntil("low confidence", () -> txt(R.id.detail_suggested_risk_text).contains("12%"));
        log("LOW " + txt(R.id.detail_ai_status_text) + " " + txt(R.id.detail_suggested_risk_text));
        assertTrue(txt(R.id.detail_ai_status_text).contains("final decision"));
        assertEquals(id, a.getIntent().getStringExtra(Constants.EXTRA_REPORT_ID));
        hit(R.id.btn_admin_reject);
        dialog("Test review reason");
        status("Rejected");
        assertNull(db.reportDao().getPublicHazard(id));
        log("REJECT saved, no public marker");
        login(other);
        Intent target =
                new Intent(c, ReportDetailsActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        .putExtra(Constants.EXTRA_ROLE, "student")
                        .putExtra(Constants.EXTRA_EMAIL, other)
                        .putExtra(Constants.EXTRA_REPORT_ID, id);
        final Activity[] seen = {null};
        ui(() -> c.startActivity(target));
        SystemClock.sleep(1600);
        ui(
                () -> {
                    for (Activity x :
                            androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
                                    .getInstance()
                                    .getActivitiesInStage(
                                            androidx.test.runner.lifecycle.Stage.RESUMED))
                        seen[0] = x;
                });
        assertNotNull(seen[0]);
        log("PEER request returned " + seen[0].getClass().getSimpleName());
        assertFalse(seen[0] instanceof ReportDetailsActivity);
    }

    @Test
    public void formTime() {
        login(owner);
        for (int j = -1; j < 10; j++) {
            long start = SystemClock.elapsedRealtime();
            go(ReportSubmissionActivity.class, owner);
            waitUntil(
                    "report screen",
                    () ->
                            view(R.id.btn_submit_report).isShown()
                                    && view(R.id.description_input).getWidth() > 0);
            i.waitForIdleSync();
            if (j >= 0) log("FORM_MS " + (SystemClock.elapsedRealtime() - start));
        }
    }
}
