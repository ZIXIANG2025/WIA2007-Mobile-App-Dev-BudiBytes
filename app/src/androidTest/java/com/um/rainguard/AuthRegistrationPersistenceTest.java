package com.um.rainguard;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.um.rainguard.auth.AuthAccount;
import com.um.rainguard.auth.AuthService;
import com.um.rainguard.auth.PrefsAccountStore;
import com.um.rainguard.data.model.Result;
import com.um.rainguard.data.model.User;
import com.um.rainguard.data.model.UserRole;
import com.um.rainguard.data.repository.ReportRepository;
import com.um.rainguard.database.RainGuardDatabase;
import com.um.rainguard.utils.Constants;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** Verifies registered accounts survive sign-out and sync profile fields into Room. */
@RunWith(AndroidJUnit4.class)
public class AuthRegistrationPersistenceTest {
    private static final String TEST_PREFS = "rainguard-auth-accounts-test";
    private Context context;
    private SharedPreferences testPrefs;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        testPrefs = context.getSharedPreferences(TEST_PREFS, Context.MODE_PRIVATE);
        testPrefs.edit().clear().commit();
    }

    @After
    public void tearDown() {
        testPrefs.edit().clear().commit();
    }

    @Test
    public void registeredAccountsPersistAcrossReloadAndSignOut() {
        RainGuardDatabase db = RainGuardDatabase.getInstance(context);
        PrefsAccountStore store = new PrefsAccountStore(testPrefs);
        AuthService service = new AuthService(store, null, "UM-ADMIN-2026", account -> {
            User u = User.create(account.email, account.displayName, account.userRole);
            u.userId = ReportRepository.userIdForEmail(account.email);
            u.matricNo = account.matricNo;
            db.userDao().upsert(u);
        });

        String staffEmail = "staff.persist@example.com";
        String adminEmail = "admin.persist@example.com";

        Result<AuthAccount> staffReg = service.register(
                "student", "Staff Persist", staffEmail,
                "StaffPass123!", "StaffPass123!", UserRole.STAFF, "ST-101", "");
        assertTrue(staffReg.isSuccess());

        Result<AuthAccount> adminReg = service.register(
                "admin", "Admin Persist", adminEmail,
                "AdminPass123!", "AdminPass123!", UserRole.ADMIN, "", "UM-ADMIN-2026");
        assertTrue(adminReg.isSuccess());

        // Simulate sign-out clearing session prefs
        context.getSharedPreferences(Constants.PREFERENCES, Context.MODE_PRIVATE)
                .edit().clear().commit();

        // Reload store and verify both accounts still sign in
        PrefsAccountStore reloadedStore = new PrefsAccountStore(testPrefs);
        AuthService reloadedService = new AuthService(reloadedStore, null, "UM-ADMIN-2026", null);

        Result<AuthAccount> staffSignIn = reloadedService.signIn("student", staffEmail, "StaffPass123!");
        assertTrue(staffSignIn.isSuccess());
        assertEquals(UserRole.STAFF, staffSignIn.getData().userRole);

        Result<AuthAccount> adminSignIn = reloadedService.signIn("admin", adminEmail, "AdminPass123!");
        assertTrue(adminSignIn.isSuccess());
        assertEquals(UserRole.ADMIN, adminSignIn.getData().userRole);

        User staffRow = db.userDao().getById(ReportRepository.userIdForEmail(staffEmail));
        assertNotNull(staffRow);
        assertEquals("Staff Persist", staffRow.displayName);
        assertEquals(UserRole.STAFF, staffRow.role);

        User adminRow = db.userDao().getById(ReportRepository.userIdForEmail(adminEmail));
        assertNotNull(adminRow);
        assertEquals("Admin Persist", adminRow.displayName);
        assertEquals(UserRole.ADMIN, adminRow.role);
    }
}
