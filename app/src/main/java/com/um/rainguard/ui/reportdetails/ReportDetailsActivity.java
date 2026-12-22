package com.um.rainguard.ui.reportdetails;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.RequiresApi;

import com.um.rainguard.R;
import com.um.rainguard.data.model.AiStatus;
import com.um.rainguard.data.model.AiTriage;
import com.um.rainguard.data.model.MaintenanceTeams;
import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.ReportStatus;
import com.um.rainguard.data.model.ReviewAction;
import com.um.rainguard.data.model.Severity;
import com.um.rainguard.data.model.TaskStatus;
import com.um.rainguard.data.model.UserRole;
import com.um.rainguard.data.model.VerificationLog;
import com.um.rainguard.data.repository.ReportRepository;
import com.um.rainguard.databinding.DialogAdminActionBinding;
import com.um.rainguard.databinding.ItemHistoryEntryBinding;
import com.um.rainguard.databinding.ScreenReportDetailsBinding;
import com.um.rainguard.ui.base.BaseActivity;
import com.um.rainguard.utils.Constants;
import com.um.rainguard.utils.UIUtils;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class ReportDetailsActivity extends BaseActivity {
    private static final int PHOTO_PIXELS = 1600;

    private ScreenReportDetailsBinding binding;
    private Report selectedReport;
    private AiTriage triage;
    private List<VerificationLog> timeline;

    @Override
    protected int getLayoutResourceId() {
        return R.layout.screen_report_details;
    }

    @Override
    protected String getInitialPage() {
        return "report-details";
    }

    @Override
    protected void initView() {
        View rootView = findViewById(R.id.main_root_container);
        if (rootView == null) return;

        binding = ScreenReportDetailsBinding.bind(rootView);

        if (selectedReportId == null || selectedReportId.isEmpty()) {
            showToast("No report selected.");
            goBack();
            return;
        }

        selectedReport = repository.findReport(selectedReportId);
        if (selectedReport != null && (isAdmin() || userId.equals(selectedReport.reporterId))) {
            setupReportDetailsUI();
        }

        observe(repository.observeReport(selectedReportId), report -> {
            if (report == null) {
                showToast("Report not found.");
                goBack();
                return;
            }
            if (!isAdmin() && !userId.equals(report.reporterId)) {
                showToast("Access denied: not allowed");
                goBack();
                return;
            }
            selectedReport = report;
            setupReportDetailsUI();
        });

        observe(repository.observeTimeline(selectedReportId), logs -> {
            if (!isAdmin() && (selectedReport == null || !userId.equals(selectedReport.reporterId))) return;
            timeline = logs;
            setupHistorySection();
        });

        observe(repository.getAiSuggestion(selectedReportId,
                isAdmin() ? UserRole.ADMIN : UserRole.STUDENT), suggestion -> {
            triage = suggestion;
            setupAiSection();
            setupSafetyAdvice();
            if (isAdmin()) setupDuplicateSuggestions();
        });
    }

    private void setupReportDetailsUI() {
        if (binding == null || selectedReport == null) return;

        String status = UIUtils.statusLabel(selectedReport.status);
        String risk = UIUtils.riskLabel(selectedReport.severity);

        binding.detailHeaderInfo.setText(UIUtils.reportCode(selectedReport.reportId) + " · "
                + UIUtils.formatStamp(selectedReport.createdAt) + " MYT");
        binding.detailPlaceTitle.setText(selectedReport.locationName);

        binding.detailRiskTag.setText(risk + " risk");
        binding.detailRiskTag.setTextColor(UIUtils.riskColor(risk));

        binding.detailStatusPill.setText(status);
        binding.detailStatusPill.setTextColor(UIUtils.statusColor(status));
        binding.detailStatusPill.setBackground(UIUtils.createButtonDrawable(this,
                UIUtils.statusBgColor(status), UIUtils.statusBgColor(status), 6));

        binding.detailOriginalCategory.setText("REPORT · "
                + UIUtils.categoryLabel(selectedReport.category).toUpperCase(Locale.ROOT));
        binding.detailDescription.setText(selectedReport.description);

        setupPhotos();
        setupMaintenanceSection();

        if (isAdmin()) {
            binding.detailCommunitySection.setVisibility(View.GONE);
            binding.detailAdminSection.setVisibility(View.VISIBLE);
            setupAiSection();
            setupDuplicateSuggestions();
            setupAdminActionButtons();
        } else {
            binding.detailAdminSection.setVisibility(View.GONE);
            if (selectedReport.status != ReportStatus.RESOLVED && selectedReport.status != ReportStatus.REJECTED
                    && selectedReport.status != ReportStatus.DUPLICATE) {
                binding.detailCommunitySection.setVisibility(View.VISIBLE);
                setupCommunitySection();
            } else {
                binding.detailCommunitySection.setVisibility(View.GONE);
            }
        }
        setupSafetyAdvice();
    }

    private void setupPhotos() {
        binding.detailPhotoContainer.removeAllViews();
        if (selectedReport.photoUri != null && !selectedReport.photoUri.isEmpty()) {
            binding.detailNoPhotoText.setVisibility(View.GONE);
            addPhotoToContainer(selectedReport.photoUri, "Report photo");
        } else {
            binding.detailNoPhotoText.setVisibility(View.VISIBLE);
        }

        if (selectedReport.completionPhotoUri != null && !selectedReport.completionPhotoUri.isEmpty()) {
            addPhotoToContainer(selectedReport.completionPhotoUri, "Completion photo");
        }
    }

    private void addPhotoToContainer(String uriText, String description) {
        try {
            ImageView image = new ImageView(this);
            image.setContentDescription(description);
            image.setAdjustViewBounds(true);
            image.setMaxHeight(UIUtils.dp(this, 280));
            image.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            image.setImageBitmap(loadPhoto(Uri.parse(uriText)));

            binding.detailPhotoContainer.addView(image);
        } catch (Exception exception) {
            TextView errorText = new TextView(this);
            errorText.setText("The saved photo is unavailable on this device.");
            errorText.setTextColor(Constants.MUTED);
            errorText.setTextSize(12);
            binding.detailPhotoContainer.addView(errorText);
        }
    }

    /** Reads a smaller copy, because a full-size camera photo can use up the phone's memory. */
    private Bitmap loadPhoto(Uri uri) throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) return loadPhotoTurned(uri);
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, options);
        }
        options.inSampleSize = Math.max(1, Math.max(options.outWidth, options.outHeight) / PHOTO_PIXELS);
        options.inJustDecodeBounds = false;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            Bitmap photo = BitmapFactory.decodeStream(in, null, options);
            if (photo == null) throw new IOException("Not a photo.");
            return photo;
        }
    }

    /** From Android 9 the phone also turns the photo the right way up. */
    @RequiresApi(Build.VERSION_CODES.P)
    private Bitmap loadPhotoTurned(Uri uri) throws IOException {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), uri),
                (decoder, info, source) -> decoder.setTargetSampleSize(Math.max(1,
                        Math.max(info.getSize().getWidth(), info.getSize().getHeight()) / PHOTO_PIXELS)));
    }

    private void setupMaintenanceSection() {
        if (selectedReport.assignedTeam != null || selectedReport.taskStatus != null) {
            binding.detailMaintenanceContainer.setVisibility(View.VISIBLE);
            binding.detailTeamText.setText("Responsible team: "
                    + (selectedReport.assignedTeam == null ? "JPPHB Drainage Team" : selectedReport.assignedTeam));
            binding.detailTaskStatusPill.setText(UIUtils.taskStatusLabel(selectedReport.taskStatus));
        } else {
            binding.detailMaintenanceContainer.setVisibility(View.GONE);
        }
    }

    /** The timeline is the report's own creation, followed by every verification_logs row. */
    private void setupHistorySection() {
        if (binding == null || selectedReport == null) return;

        binding.detailHistoryContainer.removeAllViews();

        ItemHistoryEntryBinding created = ItemHistoryEntryBinding.inflate(getLayoutInflater(), binding.detailHistoryContainer, false);
        created.historyText.setText("Report " + UIUtils.reportCode(selectedReport.reportId) + " received.");
        created.historyDate.setText(UIUtils.formatStamp(selectedReport.createdAt) + " MYT");
        binding.detailHistoryContainer.addView(created.getRoot());

        if (timeline == null) return;
        for (VerificationLog entry : timeline) {
            if (!isAdmin() && entry.action == ReviewAction.OVERRIDE_AI) continue;
            ItemHistoryEntryBinding historyBinding = ItemHistoryEntryBinding.inflate(getLayoutInflater(), binding.detailHistoryContainer, false);
            historyBinding.historyText.setText(entry.remarks);
            historyBinding.historyDate.setText(UIUtils.formatStamp(entry.createdAt) + " MYT");
            binding.detailHistoryContainer.addView(historyBinding.getRoot());
        }
    }

    private void setupCommunitySection() {
        binding.btnDetailStillThere.setText("Still There (" + selectedReport.stillThereCount + ")");
        binding.btnDetailCleared.setText("Cleared (" + selectedReport.clearedCount + ")");

        binding.btnDetailStillThere.setOnClickListener(v -> {
            int newCount = repository.confirmStillThere(selectedReport.reportId, !isAdmin(), userId);
            if (newCount == -2) {
                showToast("You have already recorded your vote for this hazard.");
            } else if (newCount == -1) {
                showToast("Campus users only.");
            } else {
                showToast("Still There observation recorded (Count: " + newCount + ").");
            }
        });

        binding.btnDetailCleared.setOnClickListener(v -> {
            int newCount = repository.markCleared(selectedReport.reportId, isAdmin(), userId);
            if (newCount == -2) {
                showToast("You have already recorded your vote for this hazard.");
            } else if (newCount == -1) {
                showToast("Campus users only.");
            } else {
                showToast("Cleared observation recorded (Count: " + newCount + ").");
            }
        });
    }

    /** Module 3 lives in ai_triage; the admin page only reads it. */
    private void setupAiSection() {
        if (binding == null || selectedReport == null || !isAdmin()) return;

        boolean available = triage != null && triage.status == AiStatus.SUCCESS;
        binding.detailAiStatusText.setText(available
                ? "AI suggestion · administrator makes the final decision"
                : "AI unavailable, manual review");
        binding.detailAiSummaryText.setText(available && hasText(triage.summary)
                ? triage.summary : "AI unavailable, manual review");
        binding.detailSuggestedRiskText.setText(available
                ? "Suggested category: " + UIUtils.categoryLabel(triage.suggestedCategory)
                    + " · severity: " + UIUtils.riskLabel(triage.suggestedSeverity)
                    + " · confidence: " + Math.round((triage.confidence == null ? 0f : triage.confidence) * 100f) + "%"
                : "No AI severity suggestion");
        binding.detailAiActionText.setText(available && hasText(triage.suggestedAction)
                ? "Suggested next action: " + triage.suggestedAction : "");

        binding.btnOverrideSeverity.setVisibility(available && triage.suggestedSeverity != null
                && !selectedReport.status.isClosed()
                ? View.VISIBLE : View.GONE);
        binding.btnOverrideSeverity.setOnClickListener(v -> showActionDialog("override_ai"));

        if (triage != null && (triage.overrideSeverity != null || triage.overrideCategory != null)) {
            binding.detailAiOverrideText.setVisibility(View.VISIBLE);
            String category = triage.overrideCategory == null
                    ? "Category unchanged" : UIUtils.categoryLabel(triage.overrideCategory);
            String severity = triage.overrideSeverity == null
                    ? "Severity unchanged" : UIUtils.riskLabel(triage.overrideSeverity);
            binding.detailAiOverrideText.setText("Moderator override: "
                    + category + " · " + severity + " · " + triage.overrideReason);
        } else {
            binding.detailAiOverrideText.setVisibility(View.GONE);
        }
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private void setupSafetyAdvice() {
        if (binding == null) return;
        binding.detailSafetyAdviceText.setText(
                triage != null
                        && triage.status == AiStatus.SUCCESS
                        && hasText(triage.safetyAdviceGenerated)
                        ? triage.safetyAdviceGenerated
                        : "AI unavailable, manual review");
    }

    private void setupDuplicateSuggestions() {
        if (binding == null || selectedReport == null) return;

        binding.detailDuplicatesContainer.removeAllViews();
        List<String> duplicateIds = triage == null ? java.util.Collections.emptyList() : triage.duplicates();
        int shown = 0;
        for (String duplicateId : duplicateIds) {
            Report other = repository.findReport(duplicateId);
            if (other == null) continue;
            TextView dupTv = new TextView(this);
            dupTv.setText(UIUtils.reportCode(other.reportId) + " · "
                    + UIUtils.categoryLabel(other.category) + " · " + UIUtils.statusLabel(other.status));
            dupTv.setTextColor(Constants.MUTED);
            dupTv.setTextSize(12);
            binding.detailDuplicatesContainer.addView(dupTv);
            shown++;
        }
        binding.detailDuplicateBox.setVisibility(shown == 0 ? View.GONE : View.VISIBLE);
    }

    private void setupAdminActionButtons() {
        if (binding == null || selectedReport == null) return;

        binding.btnAdminUnderReview.setVisibility(View.GONE);
        binding.btnAdminVerify.setVisibility(View.GONE);
        binding.btnAdminReject.setVisibility(View.GONE);
        binding.btnAdminDuplicate.setVisibility(View.GONE);
        binding.btnAdminAssign.setVisibility(View.GONE);
        binding.btnAdminUpdateProgress.setVisibility(View.GONE);
        binding.btnAdminComplete.setVisibility(View.GONE);
        binding.btnAdminAddPhoto.setVisibility(View.GONE);
        binding.detailClosedText.setVisibility(View.GONE);

        if (selectedReport.status == ReportStatus.PENDING_MODERATOR) {
            binding.btnAdminVerify.setVisibility(View.VISIBLE);
            binding.btnAdminVerify.setOnClickListener(v -> {
                repository.verify(selectedReport.reportId, userId);
                showToast("Report verified.");
            });

            binding.btnAdminReject.setVisibility(View.VISIBLE);
            binding.btnAdminReject.setOnClickListener(v -> showActionDialog("reject"));

            binding.btnAdminDuplicate.setVisibility(View.VISIBLE);
            binding.btnAdminDuplicate.setOnClickListener(v -> showActionDialog("duplicate"));
        } else if (selectedReport.status == ReportStatus.VERIFIED) {
            binding.btnAdminAssign.setVisibility(View.VISIBLE);
            binding.btnAdminAssign.setOnClickListener(v -> showActionDialog("assign"));
        } else if (selectedReport.assignedTeam != null && selectedReport.status != ReportStatus.RESOLVED) {
            binding.btnAdminUpdateProgress.setVisibility(View.VISIBLE);
            binding.btnAdminUpdateProgress.setOnClickListener(v -> showActionDialog("progress"));

            binding.btnAdminComplete.setVisibility(View.VISIBLE);
            binding.btnAdminComplete.setOnClickListener(v -> showActionDialog("resolve"));

            binding.btnAdminAddPhoto.setVisibility(View.VISIBLE);
            binding.btnAdminAddPhoto.setOnClickListener(v -> {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("image/*");
                startActivityForResult(intent, Constants.REQUEST_COMPLETION_PHOTO);
            });
        } else if (selectedReport.status.isClosed()) {
            binding.detailClosedText.setVisibility(View.VISIBLE);
        }
    }

    private void showActionDialog(String action) {
        DialogAdminActionBinding dialogBinding = DialogAdminActionBinding.inflate(getLayoutInflater());

        if ("assign".equals(action)) {
            dialogBinding.dialogTeamLabel.setVisibility(View.VISIBLE);
            dialogBinding.dialogTeamSpinner.setVisibility(View.VISIBLE);
            setupSpinner(dialogBinding.dialogTeamSpinner,
                    MaintenanceTeams.ALL.toArray(new String[0]));
        } else if ("progress".equals(action)) {
            dialogBinding.dialogStatusLabel.setVisibility(View.VISIBLE);
            dialogBinding.dialogStatusSpinner.setVisibility(View.VISIBLE);
            String[] progressOptions = new String[]{"Assigned", "Inspection in Progress", "Repair in Progress"};
            setupSpinner(dialogBinding.dialogStatusSpinner, progressOptions);
            if (selectedReport.taskStatus != null) {
                int index = Arrays.asList(progressOptions).indexOf(UIUtils.taskStatusLabel(selectedReport.taskStatus));
                if (index >= 0) dialogBinding.dialogStatusSpinner.setSelection(index);
            }
        } else if ("override_ai".equals(action)) {
            dialogBinding.dialogStatusLabel.setVisibility(View.VISIBLE);
            dialogBinding.dialogStatusLabel.setText("Override severity");
            dialogBinding.dialogStatusSpinner.setVisibility(View.VISIBLE);
            String[] severityOptions = Arrays.stream(Severity.values())
                    .map(UIUtils::riskLabel).toArray(String[]::new);
            setupSpinner(dialogBinding.dialogStatusSpinner, severityOptions);
            dialogBinding.dialogCategoryLabel.setVisibility(View.VISIBLE);
            dialogBinding.dialogCategorySpinner.setVisibility(View.VISIBLE);
            String[] categoryOptions = Arrays.stream(ReportCategory.values())
                    .map(UIUtils::categoryLabel).toArray(String[]::new);
            setupSpinner(dialogBinding.dialogCategorySpinner, categoryOptions);
            // Start from the report's own values, so changing one never changes the other by accident.
            dialogBinding.dialogCategorySpinner.setSelection(selectedReport.category.ordinal());
            dialogBinding.dialogStatusSpinner.setSelection(selectedReport.severity.ordinal());
        }

        String notesLabel = "override_ai".equals(action) ? "Override reason"
                : "reject".equals(action) ? "Rejection reason"
                : "duplicate".equals(action) ? "Duplicate reason"
                : "resolve".equals(action) ? "Resolution notes"
                : "assign".equals(action) ? "Maintenance instructions"
                : "Inspection / repair notes";

        dialogBinding.dialogNotesLabel.setText(notesLabel);
        dialogBinding.dialogNotesInput.setHint(notesLabel);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("override_ai".equals(action) ? "Override AI category and severity"
                        : "reject".equals(action) ? "Reject report"
                        : "duplicate".equals(action) ? "Mark report as duplicate"
                        : "assign".equals(action) ? "Assign maintenance"
                        : "resolve".equals(action) ? "Complete task & resolve report"
                        : "Update maintenance progress")
                .setMessage(UIUtils.reportCode(selectedReport.reportId) + " · " + selectedReport.locationName)
                .setView(dialogBinding.getRoot())
                .setNegativeButton("Cancel", null)
                .setPositiveButton("override_ai".equals(action) ? "Save override"
                        : "reject".equals(action) ? "Confirm rejection"
                        : "duplicate".equals(action) ? "Confirm duplicate"
                        : "assign".equals(action) ? "Confirm assignment"
                        : "resolve".equals(action) ? "Confirm completion" : "Save progress", null)
                .create();

        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String notes = dialogBinding.dialogNotesInput.getText().toString().trim();
            if (notes.isEmpty()) {
                dialogBinding.dialogNotesInput.setError("resolve".equals(action)
                        ? "Resolution notes are required."
                        : "duplicate".equals(action) ? "Duplicate reason is required."
                        : "reject".equals(action) ? "Rejection reason is required."
                        : "Please include a reason or work notes.");
                return;
            }
            String selectedTeam = dialogBinding.dialogTeamSpinner.getVisibility() == View.VISIBLE
                    ? dialogBinding.dialogTeamSpinner.getSelectedItem().toString() : null;
            String selectedTaskStatus = dialogBinding.dialogStatusSpinner.getVisibility() == View.VISIBLE
                    ? dialogBinding.dialogStatusSpinner.getSelectedItem().toString() : null;
            String selectedCategory = dialogBinding.dialogCategorySpinner.getVisibility() == View.VISIBLE
                    ? dialogBinding.dialogCategorySpinner.getSelectedItem().toString() : null;

            boolean saved = applyReportAction(action, notes, selectedTeam, selectedTaskStatus, selectedCategory);
            if (saved) dialog.dismiss();
        }));

        dialog.show();
    }

    private void setupSpinner(android.widget.Spinner spinner, String[] options) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
    }

    /**
     * Module 4: every branch is one transaction in the repository (status + verification_logs row
     * together), and the screen simply re-renders when Room reports the change.
     */
    private boolean applyReportAction(String action, String notes, String team,
                                      String taskStatusLabel, String categoryLabel) {
        if (!isAdmin()) {
            showToast("Administrators only.");
            return false;
        }

        String reportId = selectedReport.reportId;

        if ("reject".equals(action)) {
            repository.reject(reportId, userId, notes);
        } else if ("duplicate".equals(action)) {
            repository.markDuplicate(reportId, userId, notes);
        } else if ("assign".equals(action)) {
            repository.assign(reportId, userId, team, notes);
        } else if ("progress".equals(action)) {
            TaskStatus taskStatus = UIUtils.taskStatusFromLabel(taskStatusLabel);
            repository.updateProgress(reportId, userId, taskStatus, notes);
        } else if ("resolve".equals(action)) {
            repository.resolve(reportId, userId, notes);
        } else if ("override_ai".equals(action)) {
            Severity overrideSeverity = UIUtils.severityFromLabel(taskStatusLabel);
            ReportCategory overrideCategory = UIUtils.categoryFromLabel(categoryLabel);
            repository.recordModeratorOverride(reportId, userId, overrideCategory, overrideSeverity, notes,
                    new ReportRepository.ModeratorOverrideCallback() {
                        @Override
                        public void onSuccess() {
                            showToast("AI category and severity override recorded.");
                        }

                        @Override
                        public void onFailure(String message) {
                            showToast(message);
                        }
                    });
            return true;
        }

        showToast("reject".equals(action) ? "Report rejected."
                : "duplicate".equals(action) ? "Report marked as duplicate."
                : "Report update saved.");
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;

        Uri uri = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {
        }

        if (requestCode == Constants.REQUEST_COMPLETION_PHOTO && selectedReport != null) {
            repository.attachCompletionPhoto(selectedReport.reportId, userId, uri.toString());
            showToast("Maintenance photo attached.");
        }
    }
}
