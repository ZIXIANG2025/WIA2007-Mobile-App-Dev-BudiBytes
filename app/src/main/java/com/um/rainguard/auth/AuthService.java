package com.um.rainguard.auth;

import android.content.Context;
import android.os.Looper;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.um.rainguard.BuildConfig;
import com.um.rainguard.cloud.CloudConfig;
import com.um.rainguard.data.model.Result;
import com.um.rainguard.data.model.User;
import com.um.rainguard.data.model.UserRole;
import com.um.rainguard.data.repository.ReportRepository;
import com.um.rainguard.database.RainGuardDatabase;
import com.um.rainguard.utils.AuthPolicy;

/**
 * Coordinates persistent registration, sign-in, Google Sign-In, session validation,
 * and Room {@code users} profile synchronization (without storing passwords/tokens in Room).
 */
public final class AuthService {
    public static final String ERROR_ADMIN_CODE_REQUIRED = "ADMIN_CODE_REQUIRED";
    public static final String DEFAULT_ADMIN_ACCESS_CODE = "UM-ADMIN-2026";
    public static final int MIN_PASSWORD_LENGTH = 8;

    public interface UserProfileSink {
        void syncUserProfile(AuthAccount account);
    }

    private static volatile AuthService instance;

    private final AccountStore accountStore;
    private final RemoteAuthGateway remoteGateway;
    private final String adminAccessCode;
    private final UserProfileSink profileSink;

    public AuthService(AccountStore accountStore,
                       RemoteAuthGateway remoteGateway,
                       String adminAccessCode,
                       UserProfileSink profileSink) {
        this.accountStore = accountStore;
        this.remoteGateway = remoteGateway;
        this.adminAccessCode = (adminAccessCode == null || adminAccessCode.trim().isEmpty())
                ? DEFAULT_ADMIN_ACCESS_CODE
                : adminAccessCode.trim();
        this.profileSink = profileSink;
    }

    public static AuthService getInstance(Context context) {
        if (instance == null) {
            synchronized (AuthService.class) {
                if (instance == null) {
                    Context appContext = context.getApplicationContext();
                    CloudConfig config = CloudConfig.load(appContext);
                    instance = new AuthService(
                            PrefsAccountStore.getInstance(appContext),
                            new FirebaseAuthClient(config),
                            BuildConfig.ADMIN_ACCESS_CODE,
                            account -> syncAccountToRoom(appContext, account)
                    );
                }
            }
        }
        return instance;
    }

    /** Seeds the three legacy demo accounts if absent so existing tests and flows continue working. */
    public static void seedDemoAccounts(AccountStore store) {
        long now = System.currentTimeMillis();
        seedOne(store, "student@um.edu.my", "Aina", UserRole.STUDENT, AuthPolicy.STUDENT_PASSWORD, now);
        seedOne(store, "community@um.edu.my", "Campus community", UserRole.STAFF, AuthPolicy.STUDENT_PASSWORD, now);
        seedOne(store, "admin@um.edu.my", "Operations admin", UserRole.ADMIN, AuthPolicy.ADMIN_PASSWORD, now);
    }

    private static void seedOne(AccountStore store, String email, String displayName,
                                UserRole role, String password, long now) {
        if (store.findByEmail(email) != null) return;
        String salt = PasswordHasher.generateSaltHex();
        String hash = PasswordHasher.hashHex(password, salt);
        store.save(new AuthAccount(email, displayName, role, null, salt, hash,
                AuthAccount.PROVIDER_DEMO, now));
    }

    public Result<AuthAccount> register(String portalRole,
                                        String displayName,
                                        String email,
                                        String password,
                                        String confirmPassword,
                                        UserRole campusSubRole,
                                        String matricNo,
                                        String enteredAdminCode) {
        if (!"student".equals(portalRole) && !"admin".equals(portalRole)) {
            return Result.failure("Choose a role first.");
        }
        String cleanName = displayName == null ? "" : displayName.trim();
        if (cleanName.length() < 2) {
            return Result.failure("Enter your full name (at least 2 characters).");
        }
        String normalisedEmail = AuthPolicy.normalise(email);
        if (!AuthPolicy.isValidEmail(normalisedEmail)) {
            return Result.failure("Enter a valid email address.");
        }
        if ("student".equals(portalRole) && AuthPolicy.isAdminEmail(normalisedEmail)) {
            return Result.failure("Use Admin sign-in for this account.");
        }
        if (accountStore.findByEmail(normalisedEmail) != null) {
            return Result.failure("An account with this email already exists. Tap Sign In.");
        }
        UserRole resolvedRole;
        if ("admin".equals(portalRole)) {
            String safeCode = enteredAdminCode == null ? "" : enteredAdminCode.trim();
            if (!adminAccessCode.equals(safeCode)) {
                return Result.failure("Invalid admin access code.");
            }
            resolvedRole = UserRole.ADMIN;
        } else {
            resolvedRole = (campusSubRole == UserRole.STAFF || campusSubRole == UserRole.LECTURER)
                    ? campusSubRole
                    : UserRole.STUDENT;
        }
        String safePassword = password == null ? "" : password;
        String safeConfirm = confirmPassword == null ? "" : confirmPassword;
        if (safePassword.length() < MIN_PASSWORD_LENGTH) {
            return Result.failure("Password must be at least " + MIN_PASSWORD_LENGTH + " characters.");
        }
        if (!safePassword.equals(safeConfirm)) {
            return Result.failure("Passwords do not match.");
        }

        String provider = AuthAccount.PROVIDER_LOCAL;
        if (remoteGateway != null && remoteGateway.isConfigured()) {
            RemoteAuthGateway.RemoteAuthResult remote =
                    remoteGateway.signUpWithEmail(normalisedEmail, safePassword, cleanName);
            if (remote.status == RemoteAuthGateway.RemoteAuthResult.Status.SUCCESS) {
                provider = AuthAccount.PROVIDER_FIREBASE;
            } else if (remote.status == RemoteAuthGateway.RemoteAuthResult.Status.EMAIL_EXISTS) {
                return Result.failure("An account with this email already exists. Tap Sign In.");
            } else if (remote.status == RemoteAuthGateway.RemoteAuthResult.Status.WEAK_PASSWORD) {
                return Result.failure("Password must be at least " + MIN_PASSWORD_LENGTH + " characters.");
            } else if (remote.status == RemoteAuthGateway.RemoteAuthResult.Status.ERROR) {
                return Result.failure(remote.message != null ? remote.message : "Could not create account.");
            }
        }

        String salt = PasswordHasher.generateSaltHex();
        String hash = PasswordHasher.hashHex(safePassword, salt);
        AuthAccount account = new AuthAccount(
                normalisedEmail, cleanName, resolvedRole, matricNo, salt, hash,
                provider, System.currentTimeMillis());
        accountStore.save(account);
        syncProfile(account);
        return Result.success(account);
    }

    public Result<AuthAccount> signIn(String portalRole, String email, String password) {
        if (!"student".equals(portalRole) && !"admin".equals(portalRole)) {
            return Result.failure("Choose a role first.");
        }
        String normalisedEmail = AuthPolicy.normalise(email);
        if (!AuthPolicy.isValidEmail(normalisedEmail)) {
            return Result.failure("Enter a valid email address.");
        }
        String safePassword = password == null ? "" : password;
        if (safePassword.isEmpty()) {
            return Result.failure("Enter your password.");
        }

        AuthAccount existing = accountStore.findByEmail(normalisedEmail);
        if (existing != null) {
            if ("admin".equals(portalRole) && !existing.isAdmin()) {
                return Result.failure("This email is not an admin account.");
            }
            if ("student".equals(portalRole) && existing.isAdmin()) {
                return Result.failure("Use Admin sign-in for this account.");
            }
            if (!existing.hasPassword()) {
                return Result.failure("This account uses Google Sign-In. Tap 'Continue with Google' below.");
            }
            if (PasswordHasher.verify(safePassword, existing.passwordSalt, existing.passwordHash)) {
                syncProfile(existing);
                return Result.success(existing);
            }
            if (AuthAccount.PROVIDER_FIREBASE.equals(existing.provider)
                    && remoteGateway != null && remoteGateway.isConfigured()) {
                RemoteAuthGateway.RemoteAuthResult remote =
                        remoteGateway.signInWithEmail(normalisedEmail, safePassword);
                if (remote.status == RemoteAuthGateway.RemoteAuthResult.Status.SUCCESS) {
                    String salt = PasswordHasher.generateSaltHex();
                    String hash = PasswordHasher.hashHex(safePassword, salt);
                    AuthAccount updated = existing.withPasswordAndProvider(salt, hash, AuthAccount.PROVIDER_FIREBASE);
                    accountStore.save(updated);
                    syncProfile(updated);
                    return Result.success(updated);
                }
            }
            return Result.failure("admin".equals(portalRole) ? "Incorrect admin password." : "Incorrect password.");
        }

        if ("student".equals(portalRole) && AuthPolicy.isAdminEmail(normalisedEmail)) {
            return Result.failure("Use Admin sign-in for this account.");
        }
        if ("student".equals(portalRole) && remoteGateway != null && remoteGateway.isConfigured()) {
            RemoteAuthGateway.RemoteAuthResult remote =
                    remoteGateway.signInWithEmail(normalisedEmail, safePassword);
            if (remote.status == RemoteAuthGateway.RemoteAuthResult.Status.SUCCESS) {
                String salt = PasswordHasher.generateSaltHex();
                String hash = PasswordHasher.hashHex(safePassword, salt);
                String name = !remote.displayName.isEmpty()
                        ? remote.displayName
                        : defaultDisplayName(normalisedEmail);
                AuthAccount cached = new AuthAccount(normalisedEmail, name, UserRole.STUDENT,
                        null, salt, hash, AuthAccount.PROVIDER_FIREBASE, System.currentTimeMillis());
                accountStore.save(cached);
                syncProfile(cached);
                return Result.success(cached);
            }
            if (remote.status == RemoteAuthGateway.RemoteAuthResult.Status.INVALID_CREDENTIALS) {
                return Result.failure("Incorrect email or password.");
            }
        }
        return Result.failure("No account found for this email. Tap 'Create Account' to register.");
    }

    public Result<AuthAccount> signInWithGoogle(String portalRole,
                                                String googleEmail,
                                                String googleDisplayName,
                                                String googleIdToken,
                                                UserRole preferredCampusRole,
                                                String enteredAdminCode) {
        if (!"student".equals(portalRole) && !"admin".equals(portalRole)) {
            return Result.failure("Choose a role first.");
        }
        String normalisedEmail = AuthPolicy.normalise(googleEmail);
        if (!AuthPolicy.isValidEmail(normalisedEmail)) {
            return Result.failure("Google did not return a valid email address.");
        }

        String remoteDisplayName = "";
        if (remoteGateway != null && remoteGateway.isConfigured()
                && googleIdToken != null && !googleIdToken.trim().isEmpty()) {
            RemoteAuthGateway.RemoteAuthResult remote =
                    remoteGateway.signInWithGoogleIdToken(googleIdToken);
            if (remote.status == RemoteAuthGateway.RemoteAuthResult.Status.SUCCESS) {
                remoteDisplayName = remote.displayName;
            }
        }

        String resolvedName = firstNonEmpty(googleDisplayName, remoteDisplayName, defaultDisplayName(normalisedEmail));
        AuthAccount existing = accountStore.findByEmail(normalisedEmail);

        if ("admin".equals(portalRole)) {
            if (existing != null && existing.isAdmin()) {
                AuthAccount updated = existing.withDisplayNameIfEmpty(resolvedName);
                if (updated != existing) {
                    accountStore.save(updated);
                }
                syncProfile(updated);
                return Result.success(updated);
            }
            if (AuthPolicy.isAdminEmail(normalisedEmail)) {
                AuthAccount admin = existing != null
                        ? existing.withRole(UserRole.ADMIN)
                        : new AuthAccount(normalisedEmail, resolvedName, UserRole.ADMIN,
                        null, "", "", AuthAccount.PROVIDER_GOOGLE, System.currentTimeMillis());
                accountStore.save(admin);
                syncProfile(admin);
                return Result.success(admin);
            }
            String safeCode = enteredAdminCode == null ? "" : enteredAdminCode.trim();
            if (safeCode.isEmpty()) {
                return Result.failure(ERROR_ADMIN_CODE_REQUIRED);
            }
            if (!adminAccessCode.equals(safeCode)) {
                return Result.failure("Invalid admin access code.");
            }
            AuthAccount promoted = existing != null
                    ? existing.withRole(UserRole.ADMIN).withDisplayNameIfEmpty(resolvedName)
                    : new AuthAccount(normalisedEmail, resolvedName, UserRole.ADMIN,
                    null, "", "", AuthAccount.PROVIDER_GOOGLE, System.currentTimeMillis());
            accountStore.save(promoted);
            syncProfile(promoted);
            return Result.success(promoted);
        }

        // Campus user portal
        if (existing != null) {
            if (existing.isAdmin()) {
                return Result.failure("Use Admin sign-in for this account.");
            }
            AuthAccount updated = existing.withDisplayNameIfEmpty(resolvedName);
            if (updated != existing) {
                accountStore.save(updated);
            }
            syncProfile(updated);
            return Result.success(updated);
        }
        UserRole role = (preferredCampusRole == UserRole.STAFF || preferredCampusRole == UserRole.LECTURER)
                ? preferredCampusRole
                : UserRole.STUDENT;
        AuthAccount created = new AuthAccount(normalisedEmail, resolvedName, role,
                null, "", "", AuthAccount.PROVIDER_GOOGLE, System.currentTimeMillis());
        accountStore.save(created);
        syncProfile(created);
        return Result.success(created);
    }

    public boolean isValidSession(String portalRole, String email) {
        String normalised = AuthPolicy.normalise(email);
        if (!AuthPolicy.isValidEmail(normalised)) return false;
        AuthAccount acct = accountStore.findByEmail(normalised);
        if ("admin".equals(portalRole)) {
            return (acct != null && acct.isAdmin()) || AuthPolicy.isAdminEmail(normalised);
        }
        if ("student".equals(portalRole)) {
            return acct != null ? !acct.isAdmin() : !AuthPolicy.isAdminEmail(normalised);
        }
        return false;
    }

    public static void signOutGoogleClient(Context context) {
        if (context == null) return;
        try {
            GoogleSignIn.getClient(context.getApplicationContext(),
                    GoogleSignInOptions.DEFAULT_SIGN_IN).signOut();
        } catch (Throwable ignored) {
            // Safe when Play Services is absent or user signed in with email/password.
        }
    }

    private void syncProfile(AuthAccount account) {
        if (profileSink != null) {
            profileSink.syncUserProfile(account);
        }
    }

    private static void syncAccountToRoom(Context appContext, AuthAccount account) {
        Runnable task = () -> {
            RainGuardDatabase db = RainGuardDatabase.getInstance(appContext);
            String userId = ReportRepository.userIdForEmail(account.email);
            User existing = db.userDao().getById(userId);
            if (existing == null) {
                User user = User.create(account.email,
                        account.displayName.isEmpty() ? defaultDisplayName(account.email) : account.displayName,
                        account.userRole);
                user.userId = userId;
                user.matricNo = account.matricNo;
                db.userDao().upsert(user);
            } else {
                existing.email = account.email;
                if (!account.displayName.isEmpty()) {
                    existing.displayName = account.displayName;
                }
                existing.role = account.userRole;
                if (account.matricNo != null && !account.matricNo.isEmpty()) {
                    existing.matricNo = account.matricNo;
                }
                db.userDao().upsert(existing);
            }
        };
        if (Looper.myLooper() == Looper.getMainLooper()) {
            RainGuardDatabase.databaseExecutor.execute(task);
        } else {
            task.run();
        }
    }

    private static String firstNonEmpty(String a, String b, String fallback) {
        if (a != null && !a.trim().isEmpty()) return a.trim();
        if (b != null && !b.trim().isEmpty()) return b.trim();
        return fallback;
    }

    public static String defaultDisplayName(String email) {
        int at = email.indexOf('@');
        String local = at > 0 ? email.substring(0, at) : email;
        if (local.isEmpty()) return "Campus user";
        return Character.toUpperCase(local.charAt(0)) + local.substring(1);
    }
}
