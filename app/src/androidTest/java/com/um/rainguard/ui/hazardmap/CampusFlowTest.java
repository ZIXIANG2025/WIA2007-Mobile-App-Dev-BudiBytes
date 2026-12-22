package com.um.rainguard.ui.hazardmap;


import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.um.rainguard.R;
import com.um.rainguard.data.model.*;
import com.um.rainguard.data.repository.ReportRepository;
import com.um.rainguard.database.RainGuardDatabase;
import com.um.rainguard.ui.dashboard.DashboardActivity;
import com.um.rainguard.ui.report.ReportSubmissionActivity;
import com.um.rainguard.ui.myreports.MyReportsActivity;
import com.um.rainguard.ui.notifications.NotificationsActivity;
import com.um.rainguard.utils.Constants;
import org.junit.*;
import org.junit.runner.RunWith;
import java.io.FileOutputStream;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.containsString;
import static org.junit.Assert.*;

/** Uses seeded demo fixtures. Run only on a disposable emulator with a fresh app data directory. */
@RunWith(AndroidJUnit4.class)
public class CampusFlowTest {
    private final Instrumentation inst = InstrumentationRegistry.getInstrumentation();
    private final RainGuardDatabase db = RainGuardDatabase.getInstance(inst.getTargetContext());

    private Intent open(Class<?> activity) {
        inst.getTargetContext().getSharedPreferences(Constants.PREFERENCES, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("remember", true)
                .putString("role", "student")
                .putString("email", "student@um.edu.my")
                .commit();
        return new Intent(inst.getTargetContext(), activity).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(Constants.EXTRA_ROLE,"student").putExtra(Constants.EXTRA_EMAIL,"student@um.edu.my");
    }

    private static int count(Activity a, int id) {
        return ((LinearLayout)a.findViewById(id)).getChildCount();
    }

    private static <A extends Activity> void await(ActivityScenario<A> scene, Predicate<A> condition) {
        long until = SystemClock.elapsedRealtime() + 15000;
        AtomicBoolean ready = new AtomicBoolean();
        while (SystemClock.elapsedRealtime() < until) {
            scene.onActivity(a -> ready.set(condition.test(a)));
            if (ready.get()) return;
            SystemClock.sleep(60);
        }
        fail("Timed out waiting for seeded screen or Room update");
    }

    private void capture(String name) throws Exception {
        if (!"yes".equals(InstrumentationRegistry.getArguments().getString("evidence"))) return;
        inst.waitForIdleSync();
        SystemClock.sleep(500);
        Bitmap b = inst.getUiAutomation().takeScreenshot();
        assertNotNull(b);
        try (FileOutputStream f = inst.getTargetContext().openFileOutput(name + ".png", 0)) {
            assertTrue(b.compress(Bitmap.CompressFormat.PNG, 100, f));
        } finally { b.recycle(); }
    }

    @Test public void mapFilterRestoreAndClear() throws Exception {
        try (ActivityScenario<HazardMapActivity> scene = ActivityScenario.launch(open(HazardMapActivity.class))) {
            await(scene, a -> count(a,R.id.map_results_container) == 2);
            capture("map");
            scene.onActivity(a -> ((Spinner)a.findViewById(R.id.map_recency_spinner)).setSelection(2));
            scene.onActivity(a -> ((Spinner)a.findViewById(R.id.map_zone_spinner)).setSelection(8));
            await(scene,a -> count(a,R.id.map_results_container) == 1);
            scene.recreate();
            await(scene,a -> count(a,R.id.map_results_container) == 1);
            scene.onActivity(a -> {
                assertEquals("Last 7 days", ((Spinner)a.findViewById(R.id.map_recency_spinner)).getSelectedItem());
                assertEquals("KK8", ((Spinner)a.findViewById(R.id.map_zone_spinner)).getSelectedItem());
                assertTrue(((TextView)a.findViewById(R.id.report_place)).getText().toString().contains("KK8"));
                ((Spinner)a.findViewById(R.id.map_risk_spinner)).setSelection(3);
            });
            await(scene,a -> count(a,R.id.map_results_container) == 0
                    && a.findViewById(R.id.map_empty_text).getVisibility() == View.VISIBLE);
            capture("empty");
            scene.onActivity(a -> a.findViewById(R.id.pill_all).performClick());
            scene.onActivity(a -> assertEquals("All", ((Spinner)a.findViewById(R.id.map_recency_spinner)).getSelectedItem()));
            await(scene,a -> count(a,R.id.map_results_container) == 2);
        }
    }

    private void tap(View v, float x, float y) {
        long t = SystemClock.uptimeMillis();
        for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
            MotionEvent event = MotionEvent.obtain(t, SystemClock.uptimeMillis(), action, x, y, 0);
            v.dispatchTouchEvent(event);
            event.recycle();
        }
    }

    @Test public void tapKk8PinAndPrefillReport() throws Exception {
        try (ActivityScenario<HazardMapActivity> scene = ActivityScenario.launch(open(HazardMapActivity.class))) {
            await(scene,a -> a.hasWindowFocus() && count(a,R.id.map_results_container) == 2
                    && a.findViewById(R.id.map_sketch_view).getWidth()>0);
            scene.onActivity(a -> {
                View map = a.findViewById(R.id.map_sketch_view);
                tap(map,map.getWidth() * .21f,map.getHeight() * .27f);
            });
            onView(withText("KK8 walkway to bus stop")).inRoot(isDialog()).check(matches(isDisplayed()));
            onView(withText(containsString("High risk"))).inRoot(isDialog()).check(matches(isDisplayed()));
            capture("details");
            Instrumentation.ActivityMonitor monitor = inst.addMonitor(ReportSubmissionActivity.class.getName(),null,false);
            onView(withText("Report here")).inRoot(isDialog()).perform(click());
            Activity form = inst.waitForMonitorWithTimeout(monitor, 10000);
            inst.removeMonitor(monitor);
            assertNotNull(form);
            inst.waitForIdleSync();
            inst.runOnMainSync(() -> {
                assertEquals("KK8 walkway to bus stop", ((Spinner)form.findViewById(R.id.place_spinner)).getSelectedItem());
                assertEquals("KK8",form.getIntent().getStringExtra("zone"));
                assertEquals(18f,form.getIntent().getFloatExtra("pinX",-1f),0);
                assertEquals(3.1285, form.getIntent().getDoubleExtra("latitude", 0), 0);
                assertEquals(101.6497, form.getIntent().getDoubleExtra("longitude", 0), 0);
            });
            capture("prefill");
            inst.runOnMainSync(form::finish);
        }
    }

    @Test public void newVerificationAppearsThenResolutionRemovesIt() {
        try (ActivityScenario<HazardMapActivity> scene = ActivityScenario.launch(open(HazardMapActivity.class))) {
            await(scene,a -> count(a,R.id.map_results_container) == 2);
            Report r = new Report();
            r.reporterId = "qa-fixture";
            r.locationName = "QA marker";
            r.zone = "KK8";
            r.pinX = 65f;
            r.pinY = 42f;
            r.status = ReportStatus.PENDING_MODERATOR;
            db.reportDao().upsert(r);
            try {
                assertNull(db.reportDao().getPublicHazard(r.reportId));
                db.reportDao().updateStatus(r.reportId, ReportStatus.VERIFIED, System.currentTimeMillis());
                await(scene,a -> count(a,R.id.map_results_container) == 3);
                scene.onActivity(a -> assertEquals("QA marker",((TextView)a.findViewById(R.id.report_place)).getText().toString()));
                db.reportDao().updateStatus(r.reportId, ReportStatus.RESOLVED, System.currentTimeMillis());
                await(scene,a -> count(a,R.id.map_results_container) == 2);
            } finally {
                db.getOpenHelper().getWritableDatabase().delete("reports","reportId=?",new String[]{r.reportId});
            }
        }
    }

    @Test public void homeCountsMatchPublicFeed() {
        try (ActivityScenario<DashboardActivity> scene = ActivityScenario.launch(open(DashboardActivity.class))) {
            await(scene,a -> count(a,R.id.nearby_reports_container) == 2);
            scene.onActivity(a -> {
                for (int id : new int[]{R.id.stat_open_count,R.id.stat_progress_count,R.id.stat_resolved_count})
                    assertEquals("1", ((TextView)a.findViewById(id)).getText().toString());
                assertTrue(((TextView)a.findViewById(R.id.dash_rain_alert)).getText().toString().endsWith("2"));
            });
        }
    }

    @Test public void tooShortDescriptionIsBlocked() throws Exception {
        try (ActivityScenario<ReportSubmissionActivity> scene = ActivityScenario.launch(open(ReportSubmissionActivity.class))) {
            scene.onActivity(a -> {
                EditText description = a.findViewById(R.id.description_input);
                description.setText("123456789");
                a.findViewById(R.id.btn_submit_report).performClick();
                assertNotNull(description.getError());
                assertFalse(a.isFinishing());
            });
        }
    }

    @Test public void personalReportsExcludeOtherAccount() {
        try (ActivityScenario<MyReportsActivity> scene = ActivityScenario.launch(open(MyReportsActivity.class))) {
            await(scene,a -> count(a,R.id.reports_table_body) == 2);
            scene.onActivity(a -> {
                ((EditText)a.findViewById(R.id.reports_search_input)).setText("KK8");
                assertEquals(0,count(a,R.id.reports_table_body));
                ((EditText)a.findViewById(R.id.reports_search_input)).setText("Main Library");
                assertEquals(1,count(a,R.id.reports_table_body));
            });
        }
    }

    @Test public void notificationsBelongToSignedInUser() {
        try (ActivityScenario<NotificationsActivity> scene = ActivityScenario.launch(open(NotificationsActivity.class))) {
            await(scene,a -> count(a,R.id.notif_reports_container) == 2);
            scene.onActivity(a -> {
                LinearLayout list = a.findViewById(R.id.notif_reports_container);
                String first = ((TextView)list.getChildAt(0).findViewById(R.id.notif_item_message)).getText().toString();
                String second = ((TextView)list.getChildAt(1).findViewById(R.id.notif_item_message)).getText().toString();
                assertTrue(first.contains("Engineering"));
                assertTrue(second.contains("Main Library"));
            });
        }
    }

    @Test public void blankSpotSubmissionPersistsExactPinAndAwaitsReview() throws Exception {
        String marker = "Synthetic library case " + java.util.UUID.randomUUID();
        try (ActivityScenario<HazardMapActivity> scene = ActivityScenario.launch(open(HazardMapActivity.class))) {
            await(scene,a -> count(a,R.id.map_results_container) == 2);
            Instrumentation.ActivityMonitor forms = inst.addMonitor(ReportSubmissionActivity.class.getName(),null,false);
            scene.onActivity(a -> {
                View map = a.findViewById(R.id.map_sketch_view);
                tap(map,map.getWidth() * .48f,map.getHeight() * .40f);
            });
            onView(withText("Report here")).perform(click());
            Activity form = inst.waitForMonitorWithTimeout(forms,10000);
            inst.removeMonitor(forms);
            assertNotNull(form);
            inst.waitForIdleSync();
            float x = form.getIntent().getFloatExtra("pinX",-1);
            float y = form.getIntent().getFloatExtra("pinY",-1);
            assertTrue(x > 46 && x < 50 && y > 40 && y < 46);
            Instrumentation.ActivityMonitor list = inst.addMonitor(MyReportsActivity.class.getName(),null,false);
            inst.runOnMainSync(() -> {
                assertEquals("Main Library back entrance",((Spinner)form.findViewById(R.id.place_spinner)).getSelectedItem());
                assertEquals(View.GONE, form.findViewById(R.id.active_report_box).getVisibility());
                ((EditText)form.findViewById(R.id.description_input)).setText(marker);
                form.findViewById(R.id.btn_submit_report).performClick();
            });
            inst.waitForIdleSync();
            onView(withText("Continue")).inRoot(isDialog()).perform(click());
            Activity reports = inst.waitForMonitorWithTimeout(list,10000);
            inst.removeMonitor(list);
            assertNotNull(reports);
            try {
                ReportRepository repo = ReportRepository.getInstance(inst.getTargetContext());
                Report saved = null;
                for (int n = 0; n < 150 && saved == null; n++) {
                    for (Report r : repo.getReports()) if (marker.equals(r.description)) saved = r;
                    if (saved == null) SystemClock.sleep(60);
                }
                assertNotNull(saved);
                assertEquals(6, db.reportDao().count());
                assertEquals(ReportRepository.userIdForEmail("student@um.edu.my"),saved.reporterId);
                assertEquals(ReportStatus.PENDING_MODERATOR,saved.status);
                assertEquals("Central campus",saved.zone);
                assertEquals(x,saved.pinX,0.001f);
                assertEquals(y,saved.pinY,0.001f);
                assertNull(db.reportDao().getPublicHazard(saved.reportId));
                assertEquals(AiStatus.SUCCESS,db.aiTriageDao().getByReportId(saved.reportId).status);
            } finally {
                db.runInTransaction(() -> db.getOpenHelper().getWritableDatabase()
                        .delete("reports","description=?",new String[]{marker}));
                inst.runOnMainSync(reports::finish);
            }
        }
    }

    @Test public void duplicateWarningChangesWithCategory() {
        try (ActivityScenario<ReportSubmissionActivity> scene = ActivityScenario.launch(open(ReportSubmissionActivity.class))) {
            await(scene,a -> a.findViewById(R.id.active_report_box).getVisibility() == View.VISIBLE);
            scene.onActivity(a -> {
                assertTrue(((TextView)a.findViewById(R.id.active_report_subtitle)).getText().toString().contains("Engineering"));
                ((Spinner)a.findViewById(R.id.category_spinner)).setSelection(2);
            });
            await(scene,a -> a.findViewById(R.id.active_report_box).getVisibility() == View.GONE);
        }
    }

    @Test public void riskListUsesSameTwoPublicReports() {
        try (ActivityScenario<com.um.rainguard.ui.riskoverview.RiskOverviewActivity> scene =
                     ActivityScenario.launch(open(com.um.rainguard.ui.riskoverview.RiskOverviewActivity.class))) {
            await(scene,a -> count(a,R.id.risk_active_reports_container) == 2);
            scene.onActivity(a -> {
                LinearLayout container = a.findViewById(R.id.risk_active_reports_container);
                for (int i=0; i<2; i++) {
                    TextView tag = container.getChildAt(i).findViewById(R.id.risk_item_tag);
                    assertEquals("High risk",tag.getText().toString());
                }
            });
        }
    }

    @Test public void warmMapReadinessSample() {
        long[] times = new long[10];
        for (int i = -1; i < times.length; i++) {
            long t = SystemClock.elapsedRealtime();
            try (ActivityScenario<HazardMapActivity> scene = ActivityScenario.launch(open(HazardMapActivity.class))) {
                await(scene,a -> count(a,R.id.map_results_container) == 2 && a.findViewById(R.id.map_view_container).isShown());
                inst.waitForIdleSync();
                if (i >= 0) times[i] = SystemClock.elapsedRealtime() - t;
            }
        }
        android.util.Log.i("RainGuardQA","MAP_MS," + Arrays.toString(times));
        // Timing is reported separately; a slow device is not a functional assertion.
        for (long ms : times) assertTrue(ms > 0);
    }
}
