package com.um.rainguard.data.repository;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.WorkerThread;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.annotation.VisibleForTesting;
import androidx.lifecycle.Transformations;

import com.um.rainguard.alerts.HazardAlerts;
import com.um.rainguard.aitriage.AiTriageClient;
import com.um.rainguard.aitriage.AiTriagePrivacy;
import com.um.rainguard.aitriage.AiTriageService;
import com.um.rainguard.aitriage.DemoAiTriageClient;
import com.um.rainguard.aitriage.GeminiAiTriageClient;
import com.um.rainguard.auth.AuthAccount;
import com.um.rainguard.auth.PrefsAccountStore;
import com.um.rainguard.BuildConfig;
import com.um.rainguard.data.model.AiStatus;
import com.um.rainguard.data.model.AiTriage;
import com.um.rainguard.data.model.Alert;
import com.um.rainguard.data.model.HazardPublic;
import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.ReportDetailsData;
import com.um.rainguard.data.model.ReportStatus;
import com.um.rainguard.data.model.Result;
import com.um.rainguard.data.model.ReviewAction;
import com.um.rainguard.data.model.Severity;
import com.um.rainguard.data.model.TaskStatus;
import com.um.rainguard.data.model.User;
import com.um.rainguard.data.model.UserRole;
import com.um.rainguard.data.model.VerificationLog;
import com.um.rainguard.database.RainGuardDatabase;
import com.um.rainguard.utils.AuthPolicy;
import com.um.rainguard.utils.UIUtils;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.Locale;
import java.util.UUID;

/**
 * The single data layer the screens talk to. It owns no data of its own: every field comes from
 * the Room tables in {@link RainGuardDatabase}, and every write goes through a DAO inside a
 * transaction.
 *
 * <p>Two ways to read:
 * <ul>
 *   <li>{@link #observeReports()} — a {@link LiveData} that re-emits whenever the reports table
 *       changes. Lists and dashboards observe it and re-render.</li>
 *   <li>{@link #getReports()} / {@link #findReport(String)} — a synchronous snapshot of the same
 *       data, kept up to date by the observer above. Safe to call on the UI thread because it never
 *       touches SQLite.</li>
 * </ul>
 *
 * <p>The observer is registered in the constructor, so the repository must be created on the main
 * thread — it always is, from {@code BaseActivity.onCreate}.
 */
public class ReportRepository {

    private static final long MAX_PHOTO_BYTES = 2L * 1024L * 1024L;

    private static volatile ReportRepository instance;

    private final RainGuardDatabase database;
    private final Executor writeExecutor;
    private final LiveData<List<Report>> reportSource;
    private final Observer<List<Report>> reportObserver;
    private final Context appContext;
    private volatile AiTriageService aiTriageService;
    private final MutableLiveData<List<Report>> reportsLive = new MutableLiveData<>(Collections.emptyList());
    private volatile List<Report> cachedReports = Collections.emptyList();

    private ReportRepository(Context context) {
        this(context, RainGuardDatabase.getInstance(context.getApplicationContext()));
        aiTriageService = new AiTriageService(
                BuildConfig.GEMINI_API_KEY != null && !BuildConfig.GEMINI_API_KEY.trim().isEmpty()
                        ? new GeminiAiTriageClient(appContext, BuildConfig.GEMINI_API_KEY)
                        : new DemoAiTriageClient(appContext));
        // First launch: five demo reports, three demo users, their audit trail and AI rows.
        writeExecutor.execute(() -> {
            DemoData.seedIfEmpty(database);
            finishInterruptedReports();
        });
    }

    public ReportRepository(Context context, RainGuardDatabase db) {
        this(context, db, RainGuardDatabase.databaseExecutor);
    }

    @VisibleForTesting
    public ReportRepository(Context context, RainGuardDatabase db, Executor writeExecutor) {
        this.writeExecutor = writeExecutor;
        this.appContext = context.getApplicationContext();
        this.database = db;
        this.aiTriageService = new AiTriageService(new DemoAiTriageClient(this.appContext));

        // Keeps the synchronous snapshot warm and fans every table change out to the screens.
        reportSource = database.reportDao().observeAll();
        reportObserver = list -> {
            cachedReports = list == null ? Collections.emptyList() : new ArrayList<>(list);
            reportsLive.setValue(cachedReports);
        };
        reportSource.observeForever(reportObserver);
    }

    /** Call on the main thread before closing a test-owned database. */
    @VisibleForTesting
    public void detachReportObserver() {
        reportSource.removeObserver(reportObserver);
    }

    public static ReportRepository getInstance(Context context) {
        if (instance == null) {
            synchronized (ReportRepository.class) {
                if (instance == null) {
                    instance = new ReportRepository(context);
                }
            }
        }
        return instance;
    }

    public void setAiTriageClient(AiTriageClient client) {
        if (client != null) {
            this.aiTriageService = new AiTriageService(client);
        }
    }

    // --- identity ----------------------------------------------------------

    /**
     * Stable id for an account, used as {@code users.userId} and {@code reports.reporterId}.
     *
     * <p>The demo sign-in only collects an e-mail, so the id is derived from it. When real login
     * lands this becomes the authentication provider's uid and nothing else has to change.
     */
    public static String userIdForEmail(String email) {
        String normalised = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        return UUID.nameUUIDFromBytes(("rainguard:" + normalised).getBytes(StandardCharsets.UTF_8)).toString();
    }

    /** Insert the signed-in account if absent, or sync profile fields from the auth store. */
    public void ensureUser(String email, String role) {
        if (email == null) return;
        String normalised = AuthPolicy.normalise(email);
        String userId = userIdForEmail(normalised);
        UserRole fallbackRole = AuthPolicy.roleForNewUser(role, normalised);

        writeExecutor.execute(() -> {
            AuthAccount account = PrefsAccountStore.getInstance(appContext).findByEmail(normalised);
            User existing = database.userDao().getById(userId);
            if (existing == null) {
                UserRole userRole = account != null ? account.userRole : fallbackRole;
                String displayName = (account != null && !account.displayName.isEmpty())
                        ? account.displayName
                        : displayNameFor(normalised);
                User user = User.create(normalised, displayName, userRole);
                user.userId = userId;
                if (account != null && account.matricNo != null) {
                    user.matricNo = account.matricNo;
                }
                database.userDao().upsert(user);
            } else if (account != null) {
                boolean changed = false;
                if (!account.displayName.isEmpty() && !account.displayName.equals(existing.displayName)) {
                    existing.displayName = account.displayName;
                    changed = true;
                }
                if (existing.role != account.userRole) {
                    existing.role = account.userRole;
                    changed = true;
                }
                if (account.matricNo != null && !account.matricNo.equals(existing.matricNo)) {
                    existing.matricNo = account.matricNo;
                    changed = true;
                }
                if (changed) {
                    database.userDao().upsert(existing);
                }
            }
        });
    }

    private static String displayNameFor(String email) {
        int at = email.indexOf('@');
        String local = at > 0 ? email.substring(0, at) : email;
        if (local.isEmpty()) return "Campus user";
        return Character.toUpperCase(local.charAt(0)) + local.substring(1);
    }

    // --- reading -----------------------------------------------------------

    /** Module 1: getMyReports (newest first, scoped to current userId). */
    public LiveData<List<Report>> getMyReports(String userId) {
        return database.reportDao().observeByReporter(userId);
    }

    public LiveData<List<HazardPublic>> getMapHazards() {
        return database.reportDao().observePublicHazards();
    }

    public LiveData<HazardPublic> getHazardDetails(String id) {
        return database.reportDao().observePublicHazard(id);
    }

    public LiveData<Integer> observeResolvedCount() {
        return database.reportDao().observeResolvedCount();
    }

    public LiveData<List<Report>> observeReports() {
        return reportsLive;
    }

    public LiveData<Report> observeReport(String reportId) {
        return database.reportDao().observeById(reportId);
    }

    public LiveData<List<VerificationLog>> observeTimeline(String reportId) {
        return database.verificationLogDao().observeForReport(reportId);
    }

    public LiveData<List<VerificationLog>> observeActivity(int limit) {
        return database.verificationLogDao().observeRecent(limit);
    }

    /**
     * Module 3 retrieval. Non-admin callers receive a copy containing only status and safety
     * advice, so other AI fields cannot accidentally reach a campus-user screen.
     */
    public LiveData<AiTriage> getAiSuggestion(String reportId, UserRole viewerRole) {
        return Transformations.map(database.aiTriageDao().observeByReportId(reportId),
                triage -> sanitizeAiTriage(triage, viewerRole == UserRole.ADMIN));
    }

    private static AiTriage sanitizeAiTriage(AiTriage triage, boolean isAdmin) {
        if (triage == null || isAdmin) return triage;
        AiTriage campusSuggestion = new AiTriage();
        campusSuggestion.reportId = triage.reportId;
        campusSuggestion.status = triage.status;
        campusSuggestion.safetyAdviceGenerated = triage.safetyAdviceGenerated;
        return campusSuggestion;
    }

    public LiveData<User> observeUser(String userId) {
        return database.userDao().observeById(userId);
    }

    /** Newest first, as the DAO returns it. Never null. */
    public List<Report> getReports() {
        return cachedReports;
    }

    public Report findReport(String reportId) {
        if (reportId == null) return null;
        for (Report report : cachedReports) {
            if (reportId.equals(report.reportId)) return report;
        }
        return null;
    }

    /** Same place and category, still open (not RESOLVED, REJECTED or DUPLICATE). */
    public Report findSimilar(String locationName, ReportCategory category) {
        if (locationName == null || category == null) return null;
        for (Report report : cachedReports) {
            if (report.status == ReportStatus.RESOLVED || report.status == ReportStatus.REJECTED
                    || report.status == ReportStatus.DUPLICATE) continue;
            if (report.locationName.equalsIgnoreCase(locationName) && report.category == category) {
                return report;
            }
        }
        return null;
    }

    /** Module 1: findSimilarReport */
    public Report findSimilarReport(String locationName, ReportCategory category) {
        return findSimilar(locationName, category);
    }

    /**
     * Module 1: getReportDetails with strict owner-or-admin access check.
     * Non-admin owners receive sanitized AI triage (safety advice only) and non-override timeline logs.
     */
    @WorkerThread
    public Result<ReportDetailsData> getReportDetails(String reportId, String currentUserId, boolean isAdmin) {
        if (reportId == null || reportId.trim().isEmpty()) {
            return Result.failure("Report not found.");
        }
        Report report = findReport(reportId);
        if (report == null) {
            try {
                report = database.reportDao().getById(reportId);
            } catch (Exception ignored) {
            }
        }
        if (report == null) {
            return Result.failure("Report not found.");
        }

        boolean isOwner = currentUserId != null && currentUserId.equals(report.reporterId);
        if (!isAdmin && !isOwner) {
            return Result.failure("not allowed");
        }

        List<VerificationLog> rawTimeline = database.verificationLogDao().getForReport(reportId);
        List<VerificationLog> visibleTimeline = new ArrayList<>();
        if (rawTimeline != null) {
            for (VerificationLog entry : rawTimeline) {
                if (!isAdmin && entry.action == ReviewAction.OVERRIDE_AI) continue;
                visibleTimeline.add(entry);
            }
        }
        AiTriage triage = sanitizeAiTriage(database.aiTriageDao().getByReportId(reportId), isAdmin);
        return Result.success(new ReportDetailsData(report, visibleTimeline, triage));
    }

    /** Module 1: uploadPhoto validation (image MIME + <= 2 MB stream check + decoded bounds check). */
    public Result<Uri> uploadPhoto(Context context, Uri uri) {
        if (uri == null) {
            return Result.failure("No image selected.");
        }
        ContentResolver resolver = context.getContentResolver();
        String mimeType = resolver.getType(uri);
        if (mimeType == null || !mimeType.startsWith("image/")) {
            return Result.failure("Selected file is not a valid image.");
        }

        long totalBytes = 0;
        try (InputStream inputStream = resolver.openInputStream(uri)) {
            if (inputStream == null) {
                return Result.failure("Failed to read image file.");
            }
            byte[] buffer = new byte[8192];
            int read;
            while ((read = inputStream.read(buffer)) != -1) {
                totalBytes += read;
                if (totalBytes > MAX_PHOTO_BYTES) {
                    return Result.failure("Image size exceeds 2 MB limit.");
                }
            }
        } catch (Exception e) {
            return Result.failure("Failed to read image file.");
        }

        try (InputStream is = resolver.openInputStream(uri)) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(is, null, options);
            if (options.outWidth <= 0 || options.outHeight <= 0) {
                return Result.failure("Selected file is not a valid image.");
            }
        } catch (Exception e) {
            return Result.failure("Failed to read image file.");
        }

        try {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {
        }

        return Result.success(uri);
    }

    // --- filtering and counting -------------------------------------------

    public List<Report> visibleReports(List<Report> sourceList, boolean management, String userId, String query,
                                       String status, String category, String risk, String day) {
        List<Report> result = new ArrayList<>();
        String term = query == null ? "" : query.toLowerCase(Locale.ROOT).trim();
        List<Report> reportsToFilter = (sourceList != null) ? sourceList : cachedReports;

        for (Report report : reportsToFilter) {
            if (!management && (userId == null || !userId.equals(report.reporterId))) continue;
            if (status != null && !"All".equals(status) && !UIUtils.statusLabel(report.status).equals(status)) continue;
            if (category != null && !"All".equals(category) && !UIUtils.categoryLabel(report.category).equals(category)) continue;
            if (risk != null && !"All".equals(risk) && !UIUtils.riskLabel(report.severity).equals(risk)) continue;
            if (day != null && !day.isEmpty()) {
                String searchDay = day.trim();
                if (searchDay.matches("\\d{2}/\\d{2}/\\d{4}")) {
                    String[] parts = searchDay.split("/");
                    if (parts.length == 3) {
                        searchDay = parts[2] + "-" + parts[1] + "-" + parts[0];
                    }
                }
                if (!UIUtils.formatDay(report.createdAt).startsWith(searchDay)) continue;
            }

            String content = (UIUtils.reportCode(report.reportId) + " " + report.locationName + " "
                    + report.description).toLowerCase(Locale.ROOT);
            if (content.contains(term)) result.add(report);
        }
        return result;
    }

    public List<Report> visibleReports(boolean management, String userId, String query,
                                       String status, String category, String risk, String day) {
        return visibleReports(null, management, userId, query, status, category, risk, day);
    }

    public int countAll() {
        return cachedReports.size();
    }

    public int openCount() {
        int total = 0;
        for (Report report : cachedReports) {
            if (report.status == ReportStatus.PENDING_AI
                    || report.status == ReportStatus.PENDING_MODERATOR
                    || report.status == ReportStatus.VERIFIED) {
                total++;
            }
        }
        return total;
    }

    public int countStatus(String statusLabel) {
        int total = 0;
        for (Report report : cachedReports) {
            if (UIUtils.statusLabel(report.status).equals(statusLabel)) total++;
        }
        return total;
    }

    public int countHighRisk() {
        int total = 0;
        for (Report report : cachedReports) {
            if (report.severity == Severity.HIGH
                    && report.status != ReportStatus.RESOLVED
                    && report.status != ReportStatus.REJECTED
                    && report.status != ReportStatus.DUPLICATE) {
                total++;
            }
        }
        return total;
    }

    public int countTasksCompleted() {
        int total = 0;
        for (Report report : cachedReports) {
            if (report.taskStatus == TaskStatus.COMPLETED) total++;
        }
        return total;
    }

    public int countTasksAssigned() {
        int total = 0;
        for (Report report : cachedReports) {
            if (report.taskStatus != null) total++;
        }
        return total;
    }

    // --- writes ------------------------------------------------------------

    public void addStillThere(String reportId) {
        long now = System.currentTimeMillis();
        write(() -> {
            database.reportDao().addStillThere(reportId);
            database.reportDao().touch(reportId, now);
        });
    }

    public void addCleared(String reportId) {
        long now = System.currentTimeMillis();
        write(() -> {
            database.reportDao().addCleared(reportId);
            database.reportDao().touch(reportId, now);
        });
    }

    /** Module 1: confirmStillThere (campus users only, duplicate vote prevented, never changes status). */
    public int confirmStillThere(String reportId, boolean isCampusUser, String userId) {
        if (!isCampusUser) {
            return -1;
        }
        if (appContext != null && userId != null && reportId != null) {
            SharedPreferences prefs = appContext.getSharedPreferences("user_votes", Context.MODE_PRIVATE);
            String key = "still_there_" + userId + "_" + reportId;
            if (prefs.getBoolean(key, false)) {
                return -2;
            }
            prefs.edit().putBoolean(key, true).apply();
        }
        addStillThere(reportId);
        Report report = findReport(reportId);
        if (report != null) {
            report.stillThereCount++;
            return report.stillThereCount;
        }
        return 1;
    }

    public int confirmStillThere(String reportId, boolean isCampusUser) {
        return confirmStillThere(reportId, isCampusUser, null);
    }

    /** Module 1: markCleared (campus users only, duplicate vote prevented, never resolves report). */
    public int markCleared(String reportId, boolean isAdmin, String userId) {
        if (isAdmin) {
            return -1;
        }
        if (appContext != null && userId != null && reportId != null) {
            SharedPreferences prefs = appContext.getSharedPreferences("user_votes", Context.MODE_PRIVATE);
            String key = "cleared_" + userId + "_" + reportId;
            if (prefs.getBoolean(key, false)) {
                return -2;
            }
            prefs.edit().putBoolean(key, true).apply();
        }
        addCleared(reportId);
        Report report = findReport(reportId);
        if (report != null) {
            report.clearedCount++;
            return report.clearedCount;
        }
        return 1;
    }

    public int markCleared(String reportId, boolean isAdmin) {
        return markCleared(reportId, isAdmin, null);
    }

    /** Module 1 creates the report; Module 3 then triages it away from the UI thread. */
    public Result<String> createReport(String reporterId, String locationName, String zone,
                                       ReportCategory category, Severity severity,
                                       String description, String photoUri) {
        return createReport(reporterId, locationName, zone, category, severity, description, photoUri,
                null, null, 0.0, 0.0);
    }

    public Result<String> createReport(String reporterId, String locationName, String zone,
                                       double latitude, double longitude,
                                       ReportCategory category, Severity severity,
                                       String description, String photoUri) {
        return createReport(reporterId, locationName, zone, category, severity, description, photoUri,
                null, null, latitude, longitude);
    }

    public Result<String> createReport(String reporterId, String locationName, String zone,
                                       ReportCategory category, Severity severity, String description,
                                       String photoUri, Float x, Float y, double latitude, double longitude) {
        if (reporterId == null || reporterId.trim().isEmpty()) {
            return Result.failure("Invalid user session.");
        }
        if (description == null || description.trim().length() < 10) {
            return Result.failure("Description must contain at least 10 characters.");
        }

        long now = System.currentTimeMillis();

        Report report = new Report();
        report.reporterId = reporterId.trim();
        report.locationName = locationName != null ? locationName : "";
        report.zone = (zone != null && !zone.isEmpty()) ? zone : UIUtils.zoneForPlace(report.locationName);
        report.pinX = x;
        report.pinY = y;
        report.latitude = latitude;
        report.longitude = longitude;
        report.category = category != null ? category : ReportCategory.OTHER;
        report.severity = severity != null ? severity : Severity.MEDIUM;
        report.description = description.trim();
        report.photoUri = photoUri;
        report.status = ReportStatus.PENDING_AI;
        report.createdAt = now;
        report.updatedAt = now;

        writeExecutor.execute(() -> {
            database.runInTransaction(() -> database.reportDao().upsert(report));
            triageAndQueue(report);
        });
        return Result.success(report.reportId);
    }

    private void triageAndQueue(Report report) {
        AiTriage triage = aiTriageService.triageReport(report, findDuplicateIds(report));
        long triagedAt = System.currentTimeMillis();
        database.runInTransaction(() -> {
            database.aiTriageDao().upsert(triage);
            database.reportDao().updateStatus(
                    report.reportId, ReportStatus.PENDING_MODERATOR, triagedAt);
        });
    }

    /** If the app was closed in the middle of the analysis, the report would never reach an admin. */
    private void finishInterruptedReports() {
        long oneMinuteAgo = System.currentTimeMillis() - 60_000L;
        for (Report report : database.reportDao().getWaitingForAi(oneMinuteAgo)) triageAndQueue(report);
    }

    public interface ModeratorOverrideCallback {
        void onSuccess();
        void onFailure(String message);
    }

    /** Module 3 override. Role, effective category/severity and audit writes are handled in one transaction. */
    public void recordModeratorOverride(String reportId, String adminId,
                                        ReportCategory overrideCategory, Severity overrideSeverity,
                                        String reason, ModeratorOverrideCallback callback) {
        if (callback == null) throw new IllegalArgumentException("A callback is required.");
        if (overrideCategory == null) throw new IllegalArgumentException("A category is required.");
        if (overrideSeverity == null) throw new IllegalArgumentException("A severity is required.");
        if (reason == null || reason.trim().isEmpty()) {
            throw new IllegalArgumentException("An override reason is required.");
        }
        String safeReason = AiTriagePrivacy.redact(reason).trim();
        if (safeReason.replace("[redacted]", "").replaceAll("[\\p{Punct}\\s]", "").isEmpty()) {
            new Handler(Looper.getMainLooper()).post(
                    () -> callback.onFailure("Provide a reason without personal contact details."));
            return;
        }

        writeExecutor.execute(() -> {
            String[] failure = {null};
            long now = System.currentTimeMillis();
            database.runInTransaction(() -> {
                if (!ModerationRules.isAdmin(database.userDao(), adminId)) {
                    failure[0] = "Administrators only.";
                    return;
                }

                AiTriage triage = database.aiTriageDao().getByReportId(reportId);
                Report report = database.reportDao().getById(reportId);
                if (triage == null || report == null) {
                    failure[0] = "AI triage is not available for this report.";
                    return;
                }
                if (report.status.isClosed()) {
                    failure[0] = "This report is closed.";
                    return;
                }
                if (triage.status != AiStatus.SUCCESS || triage.suggestedCategory == null
                        || triage.suggestedSeverity == null) {
                    failure[0] = "There is no successful AI suggestion to override.";
                    return;
                }

                triage.overrideCategory = overrideCategory;
                triage.overrideSeverity = overrideSeverity;
                triage.overriddenBy = adminId;
                triage.overrideReason = safeReason;
                triage.overriddenAt = now;
                database.aiTriageDao().upsert(triage);
                database.reportDao().updateCategory(reportId, overrideCategory, now);
                database.reportDao().updateSeverity(reportId, overrideSeverity, now);
                database.verificationLogDao().insert(log(
                        reportId, adminId, ReviewAction.OVERRIDE_AI, report.status, report.status,
                        "Category: " + UIUtils.categoryLabel(report.category)
                                + " → " + UIUtils.categoryLabel(overrideCategory)
                                + ". Severity: " + UIUtils.riskLabel(report.severity)
                                + " → " + UIUtils.riskLabel(overrideSeverity)
                                + ". Reason: " + safeReason,
                        null, now));
                refreshAlert(report, database.reportDao().getById(reportId), now);
            });

            new Handler(Looper.getMainLooper()).post(() -> {
                if (failure[0] == null) {
                    callback.onSuccess();
                } else {
                    callback.onFailure(failure[0]);
                }
            });
        });
    }

    /** The public alert must describe the corrected hazard, unless an administrator reworded it. */
    private void refreshAlert(Report before, Report after, long now) {
        Alert alert = database.alertDao().getById(HazardAlerts.idFor(before.reportId));
        if (alert == null || !alert.isActive || !alert.title.equals(HazardAlerts.titleFor(before))) return;
        HazardAlerts.describe(alert, after);
        alert.updatedAt = now;
        database.alertDao().upsert(alert);
    }

    // Called inside the submission transaction. Triage failure cannot strand a report.
    static void saveForReview(RainGuardDatabase db, Report report, long now,
                              DemoTriage.Engine engine, String duplicates) {
        db.reportDao().upsert(report);
        AiTriage row = DemoTriage.evaluate(report, now, engine);
        row.possibleDuplicateIds = duplicates;
        db.aiTriageDao().upsert(row);
        db.reportDao().updateStatus(report.reportId, ReportStatus.PENDING_MODERATOR, now);
    }

    public void verify(String reportId, String actorId) {
        long now = System.currentTimeMillis();
        write(() -> {
            if (!ModerationRules.applyVerify(database.userDao(), database.reportDao(),
                    database.verificationLogDao(), reportId, actorId, now)) {
                Log.w("ReportRepository", "Moderation rejected: verify by " + actorId);
                return;
            }
            // Same transaction, so a hazard is never verified without its alert.
            database.alertDao().upsert(HazardAlerts.forVerified(
                    database.reportDao().getById(reportId), actorId, now));
        });
    }

    public void reject(String reportId, String actorId, String remarks) {
        if (remarks == null || remarks.trim().isEmpty()) return;
        long now = System.currentTimeMillis();
        write(() -> {
            if (!ModerationRules.applyReject(database.userDao(), database.reportDao(),
                    database.verificationLogDao(), reportId, actorId, remarks, now)) {
                Log.w("ReportRepository", "Moderation rejected: reject by " + actorId);
            }
        });
    }

    public void markDuplicate(String reportId, String actorId, String remarks) {
        if (remarks == null || remarks.trim().isEmpty()) return;
        long now = System.currentTimeMillis();
        write(() -> {
            if (!ModerationRules.applyMarkDuplicate(database.userDao(), database.reportDao(),
                    database.verificationLogDao(), reportId, actorId, remarks, now)) {
                Log.w("ReportRepository", "Moderation rejected: markDuplicate by " + actorId);
            }
        });
    }

    public void assign(String reportId, String actorId, String team, String instructions) {
        long now = System.currentTimeMillis();
        write(() -> {
            if (!ModerationRules.applyAssign(database.userDao(), database.reportDao(),
                    database.verificationLogDao(), reportId, actorId, team, instructions, now)) {
                Log.w("ReportRepository", "Moderation rejected: assign by " + actorId);
            }
        });
    }

    public void updateProgress(String reportId, String actorId, TaskStatus taskStatus, String notes) {
        long now = System.currentTimeMillis();
        String progressText = UIUtils.taskStatusLabel(taskStatus) + ": " + notes;
        write(() -> {
            if (!ModerationRules.applyUpdateProgress(database.userDao(), database.reportDao(),
                    database.verificationLogDao(), reportId, actorId, taskStatus, progressText, now)) {
                Log.w("ReportRepository", "Moderation rejected: updateProgress by " + actorId);
            }
        });
    }

    public void resolve(String reportId, String actorId, String notes) {
        if (notes == null || notes.trim().isEmpty()) return;
        long now = System.currentTimeMillis();
        write(() -> {
            if (!ModerationRules.applyResolve(database.userDao(), database.reportDao(),
                    database.verificationLogDao(), reportId, actorId, notes, now)) {
                Log.w("ReportRepository", "Moderation rejected: resolve by " + actorId);
                return;
            }
            database.alertDao().deactivate(HazardAlerts.idFor(reportId));
        });
    }

    public void attachCompletionPhoto(String reportId, String actorId, String photoUri) {
        long now = System.currentTimeMillis();
        write(() -> {
            if (!ModerationRules.isAdmin(database.userDao(), actorId)) {
                Log.w("ReportRepository", "Moderation rejected: attachCompletionPhoto by " + actorId);
                return;
            }
            Report report = database.reportDao().getById(reportId);
            if (report == null) return;
            report.completionPhotoUri = photoUri;
            report.updatedAt = now;
            database.reportDao().update(report);
            database.verificationLogDao().insert(log(reportId, actorId, ReviewAction.UPDATE_PROGRESS,
                    report.status, report.status,
                    "Inspection / completion photo attached.", report.assignedTeam, now));
        });
    }

    public void savePreferences(String userId, boolean notifyHeavyRain, boolean notifyFlashFlood,
                                boolean weeklySummary, List<String> zones) {
        write(() -> {
            User user = database.userDao().getById(userId);
            if (user == null) return;
            user.notifyHeavyRain = notifyHeavyRain;
            user.notifyFlashFlood = notifyFlashFlood;
            user.weeklySummary = weeklySummary;
            user.subscribedZones = String.join(",", zones);
            database.userDao().upsert(user);
        });
    }

    // --- plumbing ----------------------------------------------------------

    /** Every write runs off the UI thread, and every multi-table write runs in one transaction. */
    private void write(Runnable body) {
        writeExecutor.execute(() -> database.runInTransaction(body));
    }

    private VerificationLog log(String reportId, String actorId, ReviewAction action,
                                ReportStatus fromStatus, ReportStatus toStatus,
                                String remarks, String team, long now) {
        return ModerationRules.log(reportId, actorId, action, fromStatus, toStatus, remarks, team, now);
    }

    private List<String> findDuplicateIds(Report report) {
        List<String> ids = new ArrayList<>();
        List<Report> matches = database.reportDao().findPotentialDuplicates(
                report.reportId, report.category, ReportStatus.REJECTED,
                report.locationName, report.zone);
        for (Report other : matches) {
            if (other.status != ReportStatus.RESOLVED && other.status != ReportStatus.DUPLICATE) {
                ids.add(other.reportId);
            }
        }
        return ids;
    }
}
