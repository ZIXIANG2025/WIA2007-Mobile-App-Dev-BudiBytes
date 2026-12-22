package com.um.rainguard;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.SystemClock;

import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.um.rainguard.ui.hazardmap.HazardMapActivity;
import com.um.rainguard.utils.Constants;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

/** N6: signing out clears session and prevents reopening protected screens. */
@RunWith(AndroidJUnit4.class)
public class SignOutPrivacyTest {

    private static Intent seedStudentAndLaunchIntent(Context context) {
        context.getSharedPreferences(Constants.PREFERENCES, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("remember", true)
                .putString("role", "student")
                .putString("email", "student@um.edu.my")
                .commit();
        return new Intent(context, HazardMapActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(Constants.EXTRA_ROLE, "student")
                .putExtra(Constants.EXTRA_EMAIL, "student@um.edu.my");
    }

    private static void awaitDestroyed(ActivityScenario<?> scenario) {
        long deadline = SystemClock.elapsedRealtime() + 5000;
        while (scenario.getState() != Lifecycle.State.DESTROYED
                && SystemClock.elapsedRealtime() < deadline) {
            SystemClock.sleep(100);
        }
        assertEquals(Lifecycle.State.DESTROYED, scenario.getState());
    }

    @Test
    public void resumeAfterSessionClearedDestroysProtectedScreen() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SharedPreferences prefs = context.getSharedPreferences(Constants.PREFERENCES, Context.MODE_PRIVATE);
        try (ActivityScenario<HazardMapActivity> scenario =
                     ActivityScenario.launch(seedStudentAndLaunchIntent(context))) {
            prefs.edit().clear().commit();
            try {
                scenario.moveToState(Lifecycle.State.CREATED);
                scenario.moveToState(Lifecycle.State.RESUMED);
            } catch (IllegalStateException ignored) {
                // Expected when onResume calls finish() and destroys the activity.
            }
            awaitDestroyed(scenario);
        }
    }

    @Test
    public void signOutClearsPreferencesAndDestroysScreen() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SharedPreferences prefs = context.getSharedPreferences(Constants.PREFERENCES, Context.MODE_PRIVATE);
        try (ActivityScenario<HazardMapActivity> scenario =
                     ActivityScenario.launch(seedStudentAndLaunchIntent(context))) {
            scenario.onActivity(HazardMapActivity::signOut);
            assertFalse(prefs.getBoolean("remember", false));
            assertEquals(0, prefs.getAll().size());
            awaitDestroyed(scenario);
        }
    }
}
