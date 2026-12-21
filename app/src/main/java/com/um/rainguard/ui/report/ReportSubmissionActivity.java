package com.um.rainguard.ui.report;

import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;

import com.um.rainguard.R;
import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.Severity;
import com.um.rainguard.databinding.ScreenReportSubmissionBinding;
import com.um.rainguard.ui.base.BaseActivity;
import com.um.rainguard.utils.Constants;
import com.um.rainguard.utils.NavigationHelper;
import com.um.rainguard.utils.Result;
import com.um.rainguard.utils.UIUtils;

public class ReportSubmissionActivity extends BaseActivity {
    private ScreenReportSubmissionBinding binding;
    private Uri selectedPhoto;
    private Report activeSimilarReport;

    private double inputLatitude = 0.0;
    private double inputLongitude = 0.0;
    private String prefilledZone = null;

    @Override
    protected int getLayoutResourceId() {
        return R.layout.screen_report_submission;
    }

    @Override
    protected String getInitialPage() {
        return "report";
    }

    @Override
    protected void initView() {
        View rootView = findViewById(R.id.main_root_container);
        if (rootView == null) return;

        binding = ScreenReportSubmissionBinding.bind(rootView);
        readIntentExtras();
        setupReportFormUI();
        observe(repository.observeReports(), r -> checkSimilarReport());
    }

    private void readIntentExtras() {
        Intent intent = getIntent();
        if (intent != null) {
            inputLatitude = intent.getDoubleExtra("extra_latitude", 0.0);
            inputLongitude = intent.getDoubleExtra("extra_longitude", 0.0);
            prefilledZone = intent.getStringExtra("extra_zone");
        }
    }

    @Override
    protected void onSaveInstanceState(android.os.Bundle outState) {
        super.onSaveInstanceState(outState);
        if (selectedPhoto != null) {
            outState.putString("key_selected_photo", selectedPhoto.toString());
        }
    }

    @Override
    protected void onRestoreInstanceState(android.os.Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        if (savedInstanceState != null) {
            String photoStr = savedInstanceState.getString("key_selected_photo");
            if (photoStr != null && !photoStr.isEmpty()) {
                selectedPhoto = Uri.parse(photoStr);
                if (binding != null) {
                    binding.btnChoosePhoto.setText("Photo selected · " + (selectedPhoto.getLastPathSegment() != null ? selectedPhoto.getLastPathSegment() : "image"));
                    binding.btnRemovePhoto.setVisibility(View.VISIBLE);
                }
            }
        }
    }

    private void setupReportFormUI() {
        if (binding == null) return;

        setupSpinner(binding.placeSpinner, new String[]{
                "Faculty of Engineering, Block A", "KK8 walkway to bus stop",
                "Main Library back entrance", "Rimba Ilmu car park",
                "Dewan Tunku Canselor side drain"
        });

        setupSpinner(binding.categorySpinner, new String[]{
                "Clogged", "Stagnant water", "Overflow", "Sediment", "Flooded road", "Fallen tree", "Other"
        });
        setupSpinner(binding.riskSpinner, new String[]{"Medium", "Low", "High"});

        AdapterView.OnItemSelectedListener listener = new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                checkSimilarReport();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        };

        binding.placeSpinner.setOnItemSelectedListener(listener);
        binding.categorySpinner.setOnItemSelectedListener(listener);

        binding.btnConfirmExisting.setOnClickListener(v -> {
            if (activeSimilarReport != null) {
                int count = repository.confirmStillThere(activeSimilarReport.reportId, !isAdmin(), userId);
                if (count == -2) {
                    showToast("You have already recorded your vote for this hazard.");
                } else {
                    showToast("Existing report confirmed (Count: " + count + "). View updates in My Reports.");
                }
            } else {
                showToast("No similar open report.");
            }
            NavigationHelper.navigateTo(this, role, userEmail, "reports", null, "report");
            finish();
        });

        binding.btnContinueNew.setOnClickListener(v -> {
            binding.activeReportBox.setVisibility(View.GONE);
        });

        binding.btnChoosePhoto.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            startActivityForResult(intent, Constants.REQUEST_REPORT_PHOTO);
        });

        binding.btnRemovePhoto.setOnClickListener(v -> {
            selectedPhoto = null;
            binding.btnChoosePhoto.setText("Choose File  No file chosen");
            binding.btnRemovePhoto.setVisibility(View.GONE);
        });

        binding.btnSubmitReport.setOnClickListener(v -> submitReportForm());

        checkSimilarReport();
    }

    private void checkSimilarReport() {
        if (binding == null || binding.placeSpinner.getSelectedItem() == null || binding.categorySpinner.getSelectedItem() == null) {
            return;
        }

        String place = binding.placeSpinner.getSelectedItem().toString();
        ReportCategory category = UIUtils.categoryFromLabel(binding.categorySpinner.getSelectedItem().toString());

        activeSimilarReport = repository.findSimilarReport(place, category);
        if (activeSimilarReport != null) {
            binding.activeReportBox.setVisibility(View.VISIBLE);
            binding.activeReportTitle.setText("Similar active report: " + UIUtils.reportCode(activeSimilarReport.reportId));
            boolean isOwnReport = userId != null && userId.equals(activeSimilarReport.reporterId);
            binding.activeReportSubtitle.setText(activeSimilarReport.locationName + " · "
                    + UIUtils.categoryLabel(activeSimilarReport.category) + " · "
                    + (isOwnReport ? "You filed this report" : UIUtils.statusLabel(activeSimilarReport.status)));
            binding.btnConfirmExisting.setVisibility(View.VISIBLE);
            binding.btnConfirmExisting.setText("Confirm existing report");
        } else {
            binding.activeReportBox.setVisibility(View.GONE);
        }
    }

    private void setupSpinner(Spinner spinner, String[] options) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
    }

    private void submitReportForm() {
        if (isAdmin()) {
            showToast("Campus users only.");
            return;
        }

        String details = binding.descriptionInput.getText().toString().trim();
        if (details.length() < 10) {
            binding.descriptionInput.setError("Describe the issue using at least 10 characters.");
            return;
        }

        binding.btnSubmitReport.setEnabled(false);
        binding.btnSubmitReport.setText("Submitting report...");

        String place = binding.placeSpinner.getSelectedItem().toString();
        String categoryLabel = binding.categorySpinner.getSelectedItem().toString();
        String riskLabel = binding.riskSpinner.getSelectedItem().toString();

        ReportCategory category = UIUtils.categoryFromLabel(categoryLabel);
        Severity severity = UIUtils.severityFromLabel(riskLabel);
        String zone = prefilledZone != null ? prefilledZone : UIUtils.zoneForPlace(place);
        String photoUri = selectedPhoto == null ? null : selectedPhoto.toString();

        double latitude = (inputLatitude != 0.0) ? inputLatitude : UIUtils.latForPlace(place);
        double longitude = (inputLongitude != 0.0) ? inputLongitude : UIUtils.lngForPlace(place);

        repository.createReport(
                userId, place, zone, latitude, longitude, category, severity, details, photoUri,
                result -> {
                    if (result.isSuccess()) {
                        selectedPhoto = null;
                        showToast("Report submitted successfully. Awaiting administrator review.");
                        NavigationHelper.navigateTo(this, role, userEmail, "reports", null, "report");
                        finish();
                    } else {
                        binding.btnSubmitReport.setEnabled(true);
                        binding.btnSubmitReport.setText("＋  Submit report");
                        binding.descriptionInput.setError(result.getError());
                        showToast("Submission failed: " + result.getError());
                    }
                });
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;

        if (requestCode == Constants.REQUEST_REPORT_PHOTO) {
            Uri uri = data.getData();
            Result<Uri> photoResult = repository.uploadPhoto(this, uri);
            if (photoResult.isSuccess()) {
                selectedPhoto = photoResult.getData();
                if (binding != null) {
                    binding.btnChoosePhoto.setText("Photo selected · " + (selectedPhoto.getLastPathSegment() != null ? selectedPhoto.getLastPathSegment() : "image"));
                    binding.btnRemovePhoto.setVisibility(View.VISIBLE);
                }
            } else {
                selectedPhoto = null;
                if (binding != null) {
                    binding.btnChoosePhoto.setText("Choose File  No file chosen");
                    binding.btnRemovePhoto.setVisibility(View.GONE);
                }
                showToast("Photo upload error: " + photoResult.getError());
            }
        }
    }
}
