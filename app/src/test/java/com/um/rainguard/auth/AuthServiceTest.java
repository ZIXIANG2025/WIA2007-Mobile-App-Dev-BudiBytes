package com.um.rainguard.auth;

import com.um.rainguard.data.model.Result;
import com.um.rainguard.data.model.UserRole;
import com.um.rainguard.utils.AuthPolicy;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class AuthServiceTest {
    private InMemoryAccountStore store;
    private List<AuthAccount> syncedProfiles;
    private AuthService service;

    @Before
    public void setUp() {
        store = new InMemoryAccountStore(true);
        syncedProfiles = new ArrayList<>();
        service = new AuthService(store, null, "UM-ADMIN-2026", syncedProfiles::add);
    }

    @Test
    public void demoAccountsSignInWithLegacyPasswords() {
        Result<AuthAccount> student = service.signIn("student", "student@um.edu.my", AuthPolicy.STUDENT_PASSWORD);
        assertTrue(student.isSuccess());
        assertEquals(UserRole.STUDENT, student.getData().userRole);

        Result<AuthAccount> community = service.signIn("student", "community@um.edu.my", AuthPolicy.STUDENT_PASSWORD);
        assertTrue(community.isSuccess());
        assertEquals(UserRole.STAFF, community.getData().userRole);

        Result<AuthAccount> admin = service.signIn("admin", "admin@um.edu.my", AuthPolicy.ADMIN_PASSWORD);
        assertTrue(admin.isSuccess());
        assertEquals(UserRole.ADMIN, admin.getData().userRole);
    }

    @Test
    public void unregisteredUserCannotSignInUntilRegistered() {
        Result<AuthAccount> before = service.signIn("student", "newuser@gmail.com", "Password123!");
        assertFalse(before.isSuccess());
        assertTrue(before.getErrorMessage().contains("Create Account"));
    }

    @Test
    public void campusUserCanRegisterAndSignInRepeatedly() {
        Result<AuthAccount> reg = service.register(
                "student", "Farah Ali", "Farah@Gmail.com",
                "SafePass123!", "SafePass123!",
                UserRole.LECTURER, "ST-9021", "");
        assertTrue(reg.isSuccess());
        assertEquals("farah@gmail.com", reg.getData().email);
        assertEquals(UserRole.LECTURER, reg.getData().userRole);
        assertEquals("ST-9021", reg.getData().matricNo);
        assertEquals(1, syncedProfiles.size());

        // Duplicate registration blocked
        Result<AuthAccount> dup = service.register(
                "student", "Farah Two", "farah@gmail.com",
                "AnotherPass1!", "AnotherPass1!",
                UserRole.STUDENT, "", "");
        assertFalse(dup.isSuccess());

        // Wrong password rejected
        assertFalse(service.signIn("student", "farah@gmail.com", "WrongPass!").isSuccess());
        // Admin portal rejected for campus user
        assertFalse(service.signIn("admin", "farah@gmail.com", "SafePass123!").isSuccess());

        // Repeated sign-ins succeed
        assertTrue(service.signIn("student", "farah@gmail.com", "SafePass123!").isSuccess());
        assertTrue(service.signIn("student", "FARAH@gmail.com", "SafePass123!").isSuccess());
        assertTrue(service.isValidSession("student", "farah@gmail.com"));
        assertFalse(service.isValidSession("admin", "farah@gmail.com"));
    }

    @Test
    public void registrationEnforcesNameEmailAndPasswordRules() {
        assertFalse(service.register("student", "A", "a@b.com", "Password1!", "Password1!", UserRole.STUDENT, "", "").isSuccess());
        assertFalse(service.register("student", "Ali", "bad-email", "Password1!", "Password1!", UserRole.STUDENT, "", "").isSuccess());
        assertFalse(service.register("student", "Ali", "a@b.com", "short", "short", UserRole.STUDENT, "", "").isSuccess());
        assertFalse(service.register("student", "Ali", "a@b.com", "Password1!", "Password2!", UserRole.STUDENT, "", "").isSuccess());
        assertFalse(service.register("student", "Ali", "admin@um.edu.my", "Password1!", "Password1!", UserRole.STUDENT, "", "").isSuccess());
    }

    @Test
    public void adminRegistrationRequiresValidAccessCode() {
        Result<AuthAccount> badCode = service.register(
                "admin", "Ops Two", "ops2@gmail.com",
                "AdminPass123!", "AdminPass123!",
                UserRole.ADMIN, "", "WRONG-CODE");
        assertFalse(badCode.isSuccess());

        Result<AuthAccount> ok = service.register(
                "admin", "Ops Two", "ops2@gmail.com",
                "AdminPass123!", "AdminPass123!",
                UserRole.ADMIN, "", "UM-ADMIN-2026");
        assertTrue(ok.isSuccess());
        assertEquals(UserRole.ADMIN, ok.getData().userRole);
        assertTrue(service.isValidSession("admin", "ops2@gmail.com"));
        assertFalse(service.isValidSession("student", "ops2@gmail.com"));
        assertTrue(service.signIn("admin", "ops2@gmail.com", "AdminPass123!").isSuccess());
    }

    @Test
    public void googleSignInAutoRegistersCampusUserAndRequiresCodeOnceForAdmin() {
        Result<AuthAccount> campus = service.signInWithGoogle(
                "student", "guser@gmail.com", "Google User", null, UserRole.STUDENT, null);
        assertTrue(campus.isSuccess());
        assertEquals(AuthAccount.PROVIDER_GOOGLE, campus.getData().provider);
        assertEquals(UserRole.STUDENT, campus.getData().userRole);

        // Password login points Google user back to Google Sign-In
        Result<AuthAccount> pw = service.signIn("student", "guser@gmail.com", "Anything1!");
        assertFalse(pw.isSuccess());
        assertTrue(pw.getErrorMessage().contains("Google"));

        // Second Google sign-in succeeds directly
        assertTrue(service.signInWithGoogle(
                "student", "guser@gmail.com", "Google User", null, UserRole.STAFF, null).isSuccess());

        // New Admin via Google needs access code once
        Result<AuthAccount> needsCode = service.signInWithGoogle(
                "admin", "gadmin@gmail.com", "Google Admin", null, null, null);
        assertFalse(needsCode.isSuccess());
        assertEquals(AuthService.ERROR_ADMIN_CODE_REQUIRED, needsCode.getErrorMessage());

        Result<AuthAccount> wrongCode = service.signInWithGoogle(
                "admin", "gadmin@gmail.com", "Google Admin", null, null, "BAD");
        assertFalse(wrongCode.isSuccess());

        Result<AuthAccount> promoted = service.signInWithGoogle(
                "admin", "gadmin@gmail.com", "Google Admin", null, null, "UM-ADMIN-2026");
        assertTrue(promoted.isSuccess());
        assertEquals(UserRole.ADMIN, promoted.getData().userRole);

        // Subsequent Admin Google sign-in does not require code again
        Result<AuthAccount> repeat = service.signInWithGoogle(
                "admin", "gadmin@gmail.com", "Google Admin", null, null, null);
        assertTrue(repeat.isSuccess());
        assertTrue(service.isValidSession("admin", "gadmin@gmail.com"));
    }

    @Test
    public void hybridRemoteGatewayHandlesSuccessConflictAndOfflineFallback() {
        RemoteAuthGateway successGateway = new StubGateway(
                RemoteAuthGateway.RemoteAuthResult.success("Remote Alice"),
                RemoteAuthGateway.RemoteAuthResult.success("Remote Alice"));
        AuthService online = new AuthService(new InMemoryAccountStore(false), successGateway, "UM-ADMIN-2026", null);
        Result<AuthAccount> created = online.register(
                "student", "Remote Alice", "remote@gmail.com",
                "StrongPass1!", "StrongPass1!", UserRole.STUDENT, "", "");
        assertTrue(created.isSuccess());
        assertEquals(AuthAccount.PROVIDER_FIREBASE, created.getData().provider);

        RemoteAuthGateway conflictGateway = new StubGateway(
                RemoteAuthGateway.RemoteAuthResult.failure(
                        RemoteAuthGateway.RemoteAuthResult.Status.EMAIL_EXISTS, "Exists"),
                RemoteAuthGateway.RemoteAuthResult.fallback("Offline"));
        AuthService conflict = new AuthService(new InMemoryAccountStore(false), conflictGateway, "UM-ADMIN-2026", null);
        assertFalse(conflict.register(
                "student", "Dup User", "dup@gmail.com",
                "StrongPass1!", "StrongPass1!", UserRole.STUDENT, "", "").isSuccess());

        RemoteAuthGateway offlineGateway = new StubGateway(
                RemoteAuthGateway.RemoteAuthResult.fallback("Offline"),
                RemoteAuthGateway.RemoteAuthResult.fallback("Offline"));
        AuthService offline = new AuthService(new InMemoryAccountStore(false), offlineGateway, "UM-ADMIN-2026", null);
        Result<AuthAccount> local = offline.register(
                "student", "Local User", "local@gmail.com",
                "StrongPass1!", "StrongPass1!", UserRole.STUDENT, "", "");
        assertTrue(local.isSuccess());
        assertEquals(AuthAccount.PROVIDER_LOCAL, local.getData().provider);
        assertNotNull(local.getData().passwordHash);
    }

    private static final class StubGateway implements RemoteAuthGateway {
        private final RemoteAuthResult signUpResult;
        private final RemoteAuthResult signInResult;

        StubGateway(RemoteAuthResult signUpResult, RemoteAuthResult signInResult) {
            this.signUpResult = signUpResult;
            this.signInResult = signInResult;
        }

        @Override
        public boolean isConfigured() {
            return true;
        }

        @Override
        public RemoteAuthResult signUpWithEmail(String email, String password, String displayName) {
            return signUpResult;
        }

        @Override
        public RemoteAuthResult signInWithEmail(String email, String password) {
            return signInResult;
        }

        @Override
        public RemoteAuthResult signInWithGoogleIdToken(String googleIdToken) {
            return RemoteAuthResult.fallback("Unused");
        }
    }
}
