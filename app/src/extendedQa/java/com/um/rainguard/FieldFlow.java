package com.um.rainguard;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;

import static org.junit.Assert.*;

import android.app.*;
import android.content.*;
import android.view.*;
import android.widget.*;

import androidx.test.runner.lifecycle.*;

import com.um.rainguard.data.model.*;
import com.um.rainguard.ui.admin.*;
import com.um.rainguard.ui.hazardmap.HazardMapActivity;
import com.um.rainguard.ui.myreports.MyReportsActivity;
import com.um.rainguard.ui.notifications.NotificationsActivity;
import com.um.rainguard.ui.report.ReportSubmissionActivity;
import com.um.rainguard.ui.reportdetails.ReportDetailsActivity;
import com.um.rainguard.utils.*;

import org.junit.Test;

import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.function.*;

public class FieldFlow extends FlowSupport {
    @Test
    public void journey() throws Exception {
        login(owner);
        go(ReportSubmissionActivity.class, owner);
        select(R.id.place_spinner, 2);
        select(R.id.category_spinner, 3);
        input(R.id.description_input, "123456789");
        hit(R.id.btn_submit_report);
        assertNotNull(((EditText) view(R.id.description_input)).getError());
        log("REP-002 nine characters blocked");
        input(R.id.description_input, marker);
        hit(R.id.btn_submit_report);
        confirmSubmission();
        screen(MyReportsActivity.class);
        waitUntil("one report", () -> count(R.id.reports_table_body) == 1);
        assertEquals(6, db.reportDao().count());
        String code = txt(R.id.row_report_id);
        log("REP-001 single " + code + " status=" + txt(R.id.row_report_status));
        hit(R.id.row_btn_view_details);
        screen(ReportDetailsActivity.class);
        status("Under Review");
        String id = a.getIntent().getStringExtra(Constants.EXTRA_REPORT_ID);
        assertEquals(marker, txt(R.id.detail_description));
        assertFalse(view(R.id.btn_admin_verify).isShown());
        assertNull(db.reportDao().getPublicHazard(id));
        log("REV-003 no verify action on campus screen");
        login(other);
        go(MyReportsActivity.class, other);
        waitUntil("empty peer", () -> view(R.id.reports_empty_text).isShown());
        assertEquals(0, count(R.id.reports_table_body));
        log("REV-001 second account sees zero");
        login(admin);
        go(AllReportsActivity.class, admin);
        waitUntil("seeded plus one", () -> count(R.id.reports_table_body) == 6);
        input(R.id.reports_search_input, code);
        waitUntil("ID filter", () -> count(R.id.reports_table_body) == 1);
        input(R.id.reports_search_input, "Main Library");
        select(R.id.reports_status_spinner, 2);
        select(R.id.reports_category_spinner, 4);
        select(R.id.reports_risk_spinner, 2);
        input(R.id.reports_date_input, UIUtils.formatDay(db.reportDao().getById(id).createdAt));
        waitUntil(
                "filters",
                () -> count(R.id.reports_table_body) == 1 && txt(R.id.row_report_id).equals(code));
        input(R.id.reports_date_input, "2001-01-01");
        waitUntil("mismatch", () -> count(R.id.reports_table_body) == 0);
        input(R.id.reports_date_input, "");
        input(R.id.reports_search_input, "");
        select(R.id.reports_status_spinner, 0);
        select(R.id.reports_category_spinner, 0);
        select(R.id.reports_risk_spinner, 0);
        waitUntil("reset", () -> count(R.id.reports_table_body) == 6);
        log("REV-004 ID place category severity status date and clear OK");
        input(R.id.reports_search_input, code);
        hit(R.id.row_btn_view_details);
        screen(ReportDetailsActivity.class);
        status("Under Review");
        history(1);
        waitUntil("summary", () -> !txt(R.id.detail_ai_summary_text).trim().isEmpty());
        log("AI preview " + txt(R.id.detail_ai_summary_text));
        assertFalse(view(R.id.btn_admin_assign).isShown());
        hit(R.id.btn_admin_reject);
        blankNotes();
        onView(withId(android.R.id.button2))
                .inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog())
                .perform(click());
        status("Under Review");
        log("REV rejection without reason blocked; unverified assignment unavailable");
        hit(R.id.btn_admin_verify);
        status("Verified");
        history(2);
        assertNotNull(db.reportDao().getPublicHazard(id));
        log("REV-002 verified once; public");
        androidx.test.espresso.Espresso.pressBack();
        screen(AllReportsActivity.class);
        input(R.id.reports_search_input, code);
        hit(R.id.row_btn_view_details);
        screen(ReportDetailsActivity.class);
        status("Verified");
        history(2);
        log("REV-005 reopened " + txt(R.id.detail_header_info));
        hit(R.id.btn_admin_assign);
        dialog("Inspect test walkway");
        status("In progress");
        history(3);
        Report r = db.reportDao().getById(id);
        assertNotNull(r.assignedTeam);
        assertEquals("Inspect test walkway", r.instructions);
        go(MaintenanceTasksActivity.class, admin);
        waitUntil(
                "task", () -> view(R.id.task_title) != null && txt(R.id.task_title).contains(code));
        assertEquals(r.assignedTeam, txt(R.id.task_team));
        assertEquals(r.instructions, txt(R.id.task_instructions));
        log("MAINT-001 assigned " + r.assignedTeam + "; on task list");
        findOwn();
        status("In progress");
        history(3);
        assertFalse(view(R.id.btn_admin_assign).isShown());
        assertFalse(view(R.id.btn_admin_complete).isShown());
        assertEquals(ReportStatus.IN_PROGRESS, db.reportDao().getById(id).status);
        log("MAINT-003 no student assign or complete controls");
        go(MaintenanceTasksActivity.class, admin);
        waitUntil(
                "task", () -> view(R.id.task_title) != null && txt(R.id.task_title).contains(code));
        ui(() -> ((ViewGroup) view(R.id.tasks_container)).getChildAt(0).performClick());
        screen(ReportDetailsActivity.class);
        status("In progress");
        hit(R.id.btn_admin_complete);
        blankNotes();
        log("MAINT empty resolution blocked");
        dialog("Test clearance confirmed");
        status("Resolved");
        history(4);
        assertNull(db.reportDao().getPublicHazard(id));
        assertEquals(TaskStatus.COMPLETED, db.reportDao().getById(id).taskStatus);
        log("MAINT-002 completed; removed from active projection");
        go(NotificationsActivity.class, owner);
        waitUntil(
                "notification",
                () ->
                        count(R.id.notif_reports_container) == 1
                                && txt(R.id.notif_item_title).contains(code)
                                && txt(R.id.notif_item_title).contains("Resolved"));
        hit(R.id.notif_btn_view_details);
        screen(ReportDetailsActivity.class);
        status("Resolved");
        history(4);
        assertEquals(marker, txt(R.id.detail_description));
        log("NOTIF-001 correct owner and destination");
    }

    @Test
    public void relaunch() throws Exception {
        findOwn();
        status("Resolved");
        history(4);
        String id = a.getIntent().getStringExtra(Constants.EXTRA_REPORT_ID);
        assertEquals("Test clearance confirmed", db.reportDao().getById(id).resolutionNotes);
        log("MAINT-002 confirmed after process restart");
        go(HazardMapActivity.class, owner);
        waitUntil("map", () -> count(R.id.map_results_container) >= 2);
        waitUntil("Only two public reports", () -> count(R.id.map_results_container) == 2);
    }
}
