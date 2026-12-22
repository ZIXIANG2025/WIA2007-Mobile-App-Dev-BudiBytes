package com.um.rainguard;

import static org.junit.Assert.*;

import android.app.UiAutomation;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;

import com.um.rainguard.data.model.*;
import com.um.rainguard.data.repository.ReportRepository;
import com.um.rainguard.ui.hazardmap.HazardMapActivity;
import com.um.rainguard.ui.myreports.MyReportsActivity;
import com.um.rainguard.ui.report.ReportSubmissionActivity;
import com.um.rainguard.utils.Constants;

import org.junit.Test;

public class MoreQA extends FlowSupport {
    @Test
    public void cancelAndSubmit() {
        login(owner);
        go(ReportSubmissionActivity.class, owner);
        select(R.id.place_spinner, 2);
        select(R.id.category_spinner, 3);
        input(R.id.description_input, marker);
        hit(R.id.btn_choose_photo);
        UiAutomation u = i.getUiAutomation();
        boolean picker = false;
        for (int k = 0; k < 45; k++) {
            AccessibilityNodeInfo root = u.getRootInActiveWindow();
            if (root != null && String.valueOf(root.getPackageName()).contains("documentsui")) {
                picker = true;
                break;
            }
            SystemClock.sleep(200);
        }
        assertTrue(picker);
        SystemClock.sleep(500);
        i.sendKeyDownUpSync(4);
        screen(ReportSubmissionActivity.class);
        hit(R.id.btn_submit_report);
        confirmSubmission();
        screen(MyReportsActivity.class);
        waitUntil("one", () -> count(R.id.reports_table_body) == 1);
        hit(R.id.row_btn_view_details);
        screen(com.um.rainguard.ui.reportdetails.ReportDetailsActivity.class);
        status("Under Review");
        String id = a.getIntent().getStringExtra(Constants.EXTRA_REPORT_ID);
        assertNull(db.reportDao().getById(id).photoUri);
        assertEquals(-1, c.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION));
        assertEquals(-1, c.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION));
        log(
                "REP cancelled picker. No photo attached, no device location permissions, status="
                        + db.reportDao().getById(id).status
                        + " triage="
                        + db.aiTriageDao().getByReportId(id).status);
    }

    @Test
    public void confirmExisting() {
        login(other);
        go(ReportSubmissionActivity.class, other);
        waitUntil("duplicate prompt", () -> view(R.id.active_report_box).isShown());
        ReportRepository repo = ReportRepository.getInstance(c);
        Report r = null;
        for (Report x : repo.getReports())
            if (x.locationName.contains("Engineering")
                    && ReportStatus.PUBLIC_STATUSES.contains(x.status)) r = x;
        assertNotNull(r);
        int before = r.stillThereCount;
        String id = r.reportId;
        hit(R.id.btn_confirm_existing);
        screen(HazardMapActivity.class);
        SystemClock.sleep(800);
        assertEquals(before + 1, db.reportDao().getById(id).stillThereCount);
        assertEquals(r.status, db.reportDao().getById(id).status);
        log("DUP existing confirmation +1, status preserved");
    }
}
