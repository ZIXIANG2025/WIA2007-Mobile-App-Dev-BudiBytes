package com.um.rainguard;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;

import static org.junit.Assert.*;

import android.app.*;
import android.content.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.*;

import com.um.rainguard.BuildConfig;
import com.um.rainguard.auth.PrefsAccountStore;
import com.um.rainguard.data.model.*;
import com.um.rainguard.database.RainGuardDatabase;
import com.um.rainguard.ui.admin.*;
import com.um.rainguard.ui.auth.MainActivity;
import com.um.rainguard.ui.dashboard.DashboardActivity;
import com.um.rainguard.ui.myreports.MyReportsActivity;
import com.um.rainguard.ui.reportdetails.ReportDetailsActivity;
import com.um.rainguard.utils.*;

import org.junit.runner.RunWith;

import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.function.*;

@RunWith(AndroidJUnit4.class)
public abstract class FlowSupport {
    final Instrumentation i = InstrumentationRegistry.getInstrumentation();
    final Context c = i.getTargetContext();
    final RainGuardDatabase db = RainGuardDatabase.getInstance(c);
    final String admin = "admin@um.edu.my",
            owner = "author@example.org",
            other = "peer@example.org",
            marker = "QA sample library walkway";
    Activity a;

    void log(String s) {
        android.util.Log.i("FieldQA", s);
        android.os.Bundle b = new android.os.Bundle();
        b.putString("stream", "\nFIELD " + s + "\n");
        i.sendStatus(2, b);
    }

    void ui(Runnable r) {
        i.runOnMainSync(r);
    }

    View view(int id) {
        return a.findViewById(id);
    }

    String txt(int id) {
        return ((TextView) view(id)).getText().toString();
    }

    void waitUntil(String msg, BooleanSupplier fn) {
        long end = SystemClock.elapsedRealtime() + 12000;
        while (SystemClock.elapsedRealtime() < end) {
            AtomicBoolean ok = new AtomicBoolean();
            ui(() -> ok.set(fn.getAsBoolean()));
            if (ok.get()) return;
            SystemClock.sleep(85);
        }
        fail(msg + " on " + a);
    }

    void screen(Class<?> type) {
        waitUntil(
                "Missing " + type,
                () -> {
                    for (Activity x :
                            ActivityLifecycleMonitorRegistry.getInstance()
                                    .getActivitiesInStage(Stage.RESUMED))
                        if (type.isInstance(x)) {
                            a = x;
                            return true;
                        }
                    return false;
                });
        i.waitForIdleSync();
    }

    void go(Class<?> type, String account) {
        SharedPreferences prefs = c.getSharedPreferences(Constants.PREFERENCES, Context.MODE_PRIVATE);
        if (type == MainActivity.class) {
            prefs.edit().clear().commit();
        } else {
            prefs.edit()
                    .putBoolean("remember", true)
                    .putString("role", admin.equals(account) ? "admin" : "student")
                    .putString("email", account)
                    .commit();
        }
        Intent t =
                new Intent(c, type)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        .putExtra(Constants.EXTRA_EMAIL, account)
                        .putExtra(
                                Constants.EXTRA_ROLE, admin.equals(account) ? "admin" : "student");
        a = i.startActivitySync(t);
        screen(type);
    }

    void hit(int id) {
        waitUntil(
                "Unavailable " + id,
                () ->
                        view(id) != null
                                && view(id).isShown()
                                && view(id).isEnabled()
                                && view(id).hasOnClickListeners());
        SystemClock.sleep(200);
        ui(() -> view(id).performClick());
        i.waitForIdleSync();
    }

    void input(int id, String s) {
        ui(() -> ((EditText) view(id)).setText(s));
        i.waitForIdleSync();
    }

    void select(int id, int n) {
        ui(() -> ((Spinner) view(id)).setSelection(n));
        i.waitForIdleSync();
    }

    int count(int id) {
        return ((ViewGroup) view(id)).getChildCount();
    }

    void login(String account) {
        go(MainActivity.class, account);
        boolean isAdmin = admin.equals(account);
        String password = isAdmin ? AuthPolicy.ADMIN_PASSWORD : AuthPolicy.STUDENT_PASSWORD;
        hit(isAdmin ? R.id.choose_admin : R.id.choose_student);
        if (PrefsAccountStore.getInstance(c).findByEmail(account) == null) {
            hit(R.id.tab_register);
            input(R.id.register_name_input, "QA User");
            if (isAdmin) {
                input(R.id.register_admin_code_input, BuildConfig.ADMIN_ACCESS_CODE);
            }
            input(R.id.email_input, account);
            input(R.id.password_input, password);
            input(R.id.register_confirm_password_input, password);
            hit(R.id.sign_in);
        } else {
            input(R.id.email_input, account);
            input(R.id.password_input, password);
            hit(R.id.sign_in);
        }
        screen(DashboardActivity.class);
    }

    void confirmSubmission() {
        onView(withText("Continue"))
                .inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog())
                .perform(click());
    }

    void blankNotes() {
        onView(withId(android.R.id.button1))
                .inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog())
                .perform(click());
        onView(withId(R.id.dialog_notes_input))
                .inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog())
                .check((v, e) -> assertNotNull(((EditText) v).getError()));
    }

    void dialog(String notes) {
        onView(withId(R.id.dialog_notes_input))
                .inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog())
                .perform(replaceText(notes), closeSoftKeyboard());
        onView(withId(android.R.id.button1))
                .inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog())
                .perform(click());
    }

    void history(int n) {
        waitUntil(
                "Expected " + n + " history rows", () -> count(R.id.detail_history_container) == n);
    }

    void status(String st) {
        waitUntil(st, () -> txt(R.id.detail_status_pill).equals(st));
    }

    void findOwn() {
        go(MyReportsActivity.class, owner);
        waitUntil("one own report", () -> count(R.id.reports_table_body) == 1);
        hit(R.id.row_btn_view_details);
        screen(ReportDetailsActivity.class);
    }
}
