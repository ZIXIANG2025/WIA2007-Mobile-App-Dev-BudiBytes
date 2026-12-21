package com.um.rainguard;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;

import static org.junit.Assert.*;

import android.os.SystemClock;
import android.view.*;
import android.widget.*;

import com.um.rainguard.data.repository.ReportRepository;
import com.um.rainguard.ui.hazardmap.HazardMapActivity;
import com.um.rainguard.ui.notifications.NotificationsActivity;
import com.um.rainguard.ui.riskoverview.RiskOverviewActivity;

import org.junit.Test;

public class ScreenQA extends FlowSupport {
    @Test
    public void extraScreens() {
        login(owner);
        go(RiskOverviewActivity.class, owner);
        waitUntil("hotspots", () -> count(R.id.risk_hotspots_container) > 0);
        log(
                "RISK cards="
                        + count(R.id.risk_hotspots_container)
                        + " outlook="
                        + txt(R.id.risk_outlook_title));
        go(HazardMapActivity.class, owner);
        waitUntil("map", () -> count(R.id.map_results_container) == 2);
        ScrollView scroll = (ScrollView) view(R.id.page_scroll);
        ui(() -> scroll.fullScroll(View.FOCUS_DOWN));
        SystemClock.sleep(700);
        log("SCROLL Y=" + scroll.getScrollY());
        assertTrue(scroll.getScrollY() > 0);
        ui(() -> scroll.fullScroll(View.FOCUS_UP));
        SystemClock.sleep(700);
        assertEquals(0, scroll.getScrollY());
        log("SCROLL return=0");
    }

    @Test
    public void pref() {
        login(owner);
        go(NotificationsActivity.class, owner);
        assertFalse(view(R.id.btn_create_alert).isShown());
        String key = ReportRepository.userIdForEmail(owner);
        SystemClock.sleep(600);
        boolean old = db.userDao().getById(key).notifyFlashFlood;
        hit(R.id.btn_notif_preferences);
        onView(withId(R.id.switch_flash_flood))
                .inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog())
                .perform(click());
        onView(withId(R.id.btn_save_preferences))
                .inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog())
                .perform(click());
        SystemClock.sleep(1300);
        assertNotEquals(old, db.userDao().getById(key).notifyFlashFlood);
        go(NotificationsActivity.class, owner);
        SystemClock.sleep(600);
        hit(R.id.btn_notif_preferences);
        onView(withId(R.id.switch_flash_flood))
                .inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog())
                .check((v, e) -> assertEquals(!old, ((CompoundButton) v).isChecked()));
        log("PREF flash flood changed and retained on reopen. Student create alert hidden");
    }
}
