package com.um.rainguard.data.repository;

import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.ReportStatus;
import com.um.rainguard.data.model.ReviewAction;
import com.um.rainguard.data.model.TaskStatus;
import com.um.rainguard.data.model.User;
import com.um.rainguard.data.model.UserRole;
import com.um.rainguard.data.model.VerificationLog;
import com.um.rainguard.database.ReportDao;
import com.um.rainguard.database.UserDao;
import com.um.rainguard.database.VerificationLogDao;

/** Pure Java moderation authorization and transition rules. */
final class ModerationRules {
    private ModerationRules() {}

    static boolean isAdmin(UserDao users, String actorId) {
        if (actorId == null) return false;
        User actor = users.getById(actorId);
        return actor != null && actor.role == UserRole.ADMIN;
    }

    /** Each action is allowed from one status only, so a closed report cannot be changed again. */
    private static boolean hasStatus(Report report, ReportStatus required) {
        return report != null && report.status == required;
    }

    static boolean applyVerify(UserDao users, ReportDao reports, VerificationLogDao logs,
                               String reportId, String actorId, long now) {
        if (!isAdmin(users, actorId)) return false;
        if (!hasStatus(reports.getById(reportId), ReportStatus.PENDING_MODERATOR)) return false;
        reports.updateStatus(reportId, ReportStatus.VERIFIED, now);
        logs.insert(log(reportId, actorId, ReviewAction.VERIFY,
                ReportStatus.PENDING_MODERATOR, ReportStatus.VERIFIED,
                "Report verified by maintenance administrator.", null, now));
        return true;
    }

    static boolean applyReject(UserDao users, ReportDao reports, VerificationLogDao logs,
                               String reportId, String actorId, String remarks, long now) {
        if (!isAdmin(users, actorId)) return false;
        if (!hasStatus(reports.getById(reportId), ReportStatus.PENDING_MODERATOR)) return false;
        reports.updateStatus(reportId, ReportStatus.REJECTED, now);
        logs.insert(log(reportId, actorId, ReviewAction.REJECT,
                ReportStatus.PENDING_MODERATOR, ReportStatus.REJECTED, remarks, null, now));
        return true;
    }

    static boolean applyMarkDuplicate(UserDao users, ReportDao reports, VerificationLogDao logs,
                                      String reportId, String actorId, String remarks, long now) {
        if (!isAdmin(users, actorId)) return false;
        if (!hasStatus(reports.getById(reportId), ReportStatus.PENDING_MODERATOR)) return false;
        reports.updateStatus(reportId, ReportStatus.DUPLICATE, now);
        logs.insert(log(reportId, actorId, ReviewAction.MARK_DUPLICATE,
                ReportStatus.PENDING_MODERATOR, ReportStatus.DUPLICATE, remarks, null, now));
        return true;
    }

    static boolean applyAssign(UserDao users, ReportDao reports, VerificationLogDao logs,
                               String reportId, String actorId, String team, String instructions, long now) {
        if (!isAdmin(users, actorId)) return false;
        Report report = reports.getById(reportId);
        if (!hasStatus(report, ReportStatus.VERIFIED)) return false;
        report.assignedTeam = team;
        report.instructions = instructions;
        report.taskStatus = TaskStatus.ASSIGNED;
        report.status = ReportStatus.IN_PROGRESS;
        report.updatedAt = now;
        reports.update(report);
        logs.insert(log(reportId, actorId, ReviewAction.ASSIGN,
                ReportStatus.VERIFIED, ReportStatus.IN_PROGRESS,
                "Maintenance assigned to " + team + ". Instructions: " + instructions, team, now));
        return true;
    }

    static boolean applyUpdateProgress(UserDao users, ReportDao reports, VerificationLogDao logs,
                                       String reportId, String actorId, TaskStatus taskStatus,
                                       String progressText, long now) {
        if (!isAdmin(users, actorId)) return false;
        Report report = reports.getById(reportId);
        if (!hasStatus(report, ReportStatus.IN_PROGRESS)) return false;
        report.taskStatus = taskStatus;
        report.updatedAt = now;
        reports.update(report);
        logs.insert(log(reportId, actorId, ReviewAction.UPDATE_PROGRESS,
                report.status, report.status,
                progressText, report.assignedTeam, now));
        return true;
    }

    static boolean applyResolve(UserDao users, ReportDao reports, VerificationLogDao logs,
                                String reportId, String actorId, String notes, long now) {
        if (!isAdmin(users, actorId)) return false;
        Report report = reports.getById(reportId);
        if (!hasStatus(report, ReportStatus.IN_PROGRESS)) return false;
        report.status = ReportStatus.RESOLVED;
        report.taskStatus = TaskStatus.COMPLETED;
        report.resolutionNotes = notes;
        report.resolvedAt = now;
        report.updatedAt = now;
        reports.update(report);
        logs.insert(log(reportId, actorId, ReviewAction.RESOLVE,
                ReportStatus.IN_PROGRESS, ReportStatus.RESOLVED,
                "Task completed; report resolved. " + notes, report.assignedTeam, now));
        return true;
    }

    static VerificationLog log(String reportId, String actorId, ReviewAction action,
                               ReportStatus fromStatus, ReportStatus toStatus,
                               String remarks, String team, long now) {
        VerificationLog entry = new VerificationLog();
        entry.reportId = reportId;
        entry.actorId = actorId == null ? "" : actorId;
        entry.action = action;
        entry.fromStatus = fromStatus;
        entry.toStatus = toStatus;
        entry.remarks = remarks == null ? "" : remarks;
        entry.team = team;
        entry.createdAt = now;
        return entry;
    }
}
