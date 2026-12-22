package com.um.rainguard.ui.report;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;

import com.um.rainguard.R;
import com.um.rainguard.data.model.AiStatus;
import com.um.rainguard.data.model.AiTriage;
import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.Result;
import com.um.rainguard.data.model.Severity;
import com.um.rainguard.data.model.UserRole;
import com.um.rainguard.database.RainGuardDatabase;
import com.um.rainguard.databinding.ScreenReportSubmissionBinding;
import com.um.rainguard.ui.base.BaseActivity;
import com.um.rainguard.ui.hazardmap.CampusMap;
import com.um.rainguard.utils.Constants;
import com.um.rainguard.utils.UIUtils;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class ReportSubmissionActivity extends BaseActivity {
    private ScreenReportSubmissionBinding binding;
    private Uri selectedPhoto;
    private Report activeSimilarReport;
    private boolean submissionConfirmationShown;
    /** Kept when the phone is turned, so the same report cannot be sent twice. */
    private String submittedReportId;

    private double inputLatitude = 0.0;
    private double inputLongitude = 0.0;
    private String prefilledZone = null;

    /** Where the camera app was asked to save its photo. */
    private File cameraFile;
    private final ActivityResultLauncher<Uri> camera = registerForActivityResult(
            new ActivityResultContracts.TakePicture(), this::onCameraClosed);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Android may close this screen while the camera is open, so remember the file first.
        String path = savedInstanceState == null ? null : savedInstanceState.getString("key_camera_file");
        if (path != null) cameraFile = new File(path);
        super.onCreate(savedInstanceState);
    }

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
        observe(repository.observeReports(), reports -> checkSimilarReport());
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
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (selectedPhoto != null) {
            outState.putString("key_selected_photo", selectedPhoto.toString());
        }
        if (submittedReportId != null) outState.putString("key_submitted_report", submittedReportId);
        if (cameraFile != null) outState.putString("key_camera_file", cameraFile.getPath());
    }

    @Override
    protected void onRestoreInstanceState(@NonNull Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        String submitted = savedInstanceState.getString("key_submitted_report");
        if (submitted != null && binding != null) waitForAdvice(submitted);
        String photoStr = savedInstanceState.getString("key_selected_photo");
        if (photoStr != null && !photoStr.isEmpty()) {
            selectedPhoto = Uri.parse(photoStr);
            if (binding != null) {
                String label = selectedPhoto.getLastPathSegment() != null
                        ? selectedPhoto.getLastPathSegment() : "image";
                binding.btnChoosePhoto.setText("Photo selected · " + label);
                binding.btnRemovePhoto.setVisibility(View.VISIBLE);
            }
        }
    }

    private void setupReportFormUI() {
        if (binding == null) return;

        List<String> places = new ArrayList<>();
        for (CampusMap.Site site : CampusMap.SITES) places.add(site.name);
        String selected = getIntent().getStringExtra("place");
        if (selected != null && !places.contains(selected)) places.add(selected);
        setupSpinner(binding.placeSpinner, places.toArray(new String[0]));
        if (selected != null) binding.placeSpinner.setSelection(places.indexOf(selected));

        List<String> categories = new ArrayList<>();
        for (ReportCategory c : ReportCategory.values()) categories.add(UIUtils.categoryLabel(c));
        setupSpinner(binding.categorySpinner, categories.toArray(new String[0]));
        setupSpinner(binding.riskSpinner, new String[]{"Medium", "Low", "High"});

        binding.activeReportBox.setVisibility(View.GONE);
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

        binding.btnContinueNew.setOnClickListener(v -> {
            binding.activeReportBox.setVisibility(View.GONE);
            binding.descriptionInput.requestFocus();
        });

        binding.btnConfirmExisting.setOnClickListener(v -> {
            if (activeSimilarReport == null) return;
            int count = repository.confirmStillThere(activeSimilarReport.reportId, !isAdmin(), userId);
            if (count == -2) {
                showToast("You have already recorded your vote for this hazard.");
            } else if (count == -1) {
                showToast("Campus users only.");
            } else {
                showToast("Existing report confirmed.");
            }
            navigate("map");
        });

        binding.btnPlaceOnMap.setOnClickListener(v -> navigate("map"));
        binding.btnTakePhoto.setOnClickListener(v -> takePhoto());

        binding.btnChoosePhoto.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            startActivityForResult(intent, Constants.REQUEST_REPORT_PHOTO);
        });

        binding.btnRemovePhoto.setOnClickListener(v -> {
            selectedPhoto = null;
            binding.btnChoosePhoto.setText("Choose photo");
            binding.btnRemovePhoto.setVisibility(View.GONE);
        });

        binding.btnSubmitReport.setOnClickListener(v -> submitReportForm());
        checkSimilarReport();
    }

    private void checkSimilarReport() {
        if (binding == null
                || binding.placeSpinner.getSelectedItem() == null
                || binding.categorySpinner.getSelectedItem() == null) {
            return;
        }

        String place = String.valueOf(binding.placeSpinner.getSelectedItem());
        ReportCategory category = UIUtils.categoryFromLabel(
                String.valueOf(binding.categorySpinner.getSelectedItem()));

        activeSimilarReport = repository.findSimilarReport(place, category);
        if (activeSimilarReport != null) {
            binding.activeReportBox.setVisibility(View.VISIBLE);
            binding.activeReportTitle.setText(
                    "Similar active report: " + UIUtils.reportCode(activeSimilarReport.reportId));
            boolean isOwnReport = userId != null && userId.equals(activeSimilarReport.reporterId);
            binding.activeReportSubtitle.setText(activeSimilarReport.locationName + " · "
                    + UIUtils.categoryLabel(activeSimilarReport.category) + " · "
                    + (isOwnReport ? "You filed this report" : UIUtils.statusLabel(activeSimilarReport.status)));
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

        String place = binding.placeSpinner.getSelectedItem().toString();
        String categoryLabel = binding.categorySpinner.getSelectedItem().toString();
        String riskLabel = binding.riskSpinner.getSelectedItem().toString();

        ReportCategory category = UIUtils.categoryFromLabel(categoryLabel);
        Severity severity = UIUtils.severityFromLabel(riskLabel);
        String zone = prefilledZone != null && !prefilledZone.isEmpty()
                ? prefilledZone : UIUtils.zoneForPlace(place);
        String photoUri = selectedPhoto == null ? null : selectedPhoto.toString();

        Float x = null;
        Float y = null;
        double lat = 0.0;
        double lon = 0.0;

        for (CampusMap.Site site : CampusMap.SITES) {
            if (site.name.equals(place)) {
                x = site.x;
                y = site.y;
                zone = site.zone;
                lat = site.lat;
                lon = site.lng;
                break;
            }
        }

        Intent launch = getIntent();
        if (place.equals(launch.getStringExtra("place"))) {
            String suppliedZone = launch.getStringExtra("zone");
            if (suppliedZone != null && !suppliedZone.isEmpty()) zone = suppliedZone;
            if (launch.hasExtra("pinX") && launch.hasExtra("pinY")) {
                x = launch.getFloatExtra("pinX", 0);
                y = launch.getFloatExtra("pinY", 0);
            }
            double selectedLat = launch.getDoubleExtra("latitude", inputLatitude);
            double selectedLon = launch.getDoubleExtra("longitude", inputLongitude);
            if (Double.isFinite(selectedLat) && Double.isFinite(selectedLon)
                    && (selectedLat != 0.0 || selectedLon != 0.0)) {
                lat = selectedLat;
                lon = selectedLon;
            }
        }
        Result<String> result = repository.createReport(
                userId, place, zone, category, severity, details, photoUri, x, y, lat, lon);
        if (!result.isSuccess() || result.getData() == null) {
            String error = result.getErrorMessage() != null
                    ? result.getErrorMessage() : "Unable to submit report.";
            binding.descriptionInput.setError(error);
            showToast(error);
            return;
        }

        selectedPhoto = null;
        binding.btnRemovePhoto.setVisibility(View.GONE);
        showToast("Report submitted. Preparing safety advice.");
        waitForAdvice(result.getData());
    }

    private void waitForAdvice(String reportId) {
        submittedReportId = reportId;
        binding.btnSubmitReport.setEnabled(false);
        observe(repository.getAiSuggestion(reportId, UserRole.STUDENT), this::showSubmissionConfirmation);
    }

    private void showSubmissionConfirmation(AiTriage suggestion) {
        if (submissionConfirmationShown || suggestion == null) return;
        submissionConfirmationShown = true;

        String advice = suggestion.status == AiStatus.SUCCESS
                && suggestion.safetyAdviceGenerated != null
                && !suggestion.safetyAdviceGenerated.trim().isEmpty()
                ? suggestion.safetyAdviceGenerated
                : "AI unavailable, manual review";
        new AlertDialog.Builder(this)
                .setTitle("Report submitted")
                .setMessage("Your report has been sent for administrator review.\n"
                        + "Reference: " + UIUtils.reportCode(suggestion.reportId)
                        + "\n\nSafety advice\n" + advice)
                .setPositiveButton("Continue", (dialog, which) -> navigate("reports"))
                .setCancelable(false)
                .show();
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;

        if (requestCode == Constants.REQUEST_REPORT_PHOTO) {
            attachPhoto(data.getData());
        }
    }

    private void takePhoto() {
        try {
            cameraFile = CameraPhotos.newFile(this);
            camera.launch(CameraPhotos.uriFor(this, cameraFile));
        } catch (ActivityNotFoundException noCamera) {
            cameraFile = null;
            showToast("No camera app found. Choose a photo instead.");
        } catch (IOException noSpace) {
            cameraFile = null;
            showToast("Could not prepare the camera. Choose a photo instead.");
        }
    }

    private void onCameraClosed(boolean saved) {
        File file = cameraFile;
        cameraFile = null;
        if (file == null) return;
        if (!saved) {
            file.delete(); // the user pressed Back, so keep whatever was selected before
            return;
        }
        if (binding != null) binding.btnSubmitReport.setEnabled(false);
        RainGuardDatabase.databaseExecutor.execute(() -> {
            boolean ready;
            try {
                CameraPhotos.shrink(file);
                ready = true;
            } catch (IOException | OutOfMemoryError failed) {
                file.delete();
                ready = false;
            }
            boolean photoReady = ready;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (binding != null) binding.btnSubmitReport.setEnabled(submittedReportId == null);
                if (photoReady) attachPhoto(CameraPhotos.uriFor(this, file));
                else showToast("Could not use that photo. Please try again.");
            });
        });
    }

    /** Same checks for a camera photo and a chosen photo. */
    private void attachPhoto(Uri uri) {
        Result<Uri> photoResult = repository.uploadPhoto(this, uri);
        if (photoResult.isSuccess() && photoResult.getData() != null) {
            selectedPhoto = photoResult.getData();
            if (binding != null) {
                String label = selectedPhoto.getLastPathSegment() != null
                        ? selectedPhoto.getLastPathSegment() : "image";
                binding.btnChoosePhoto.setText("Photo selected · " + label);
                binding.btnRemovePhoto.setVisibility(View.VISIBLE);
            }
        } else {
            selectedPhoto = null;
            if (binding != null) {
                binding.btnChoosePhoto.setText("Choose photo");
                binding.btnRemovePhoto.setVisibility(View.GONE);
            }
            showToast("Photo upload error: " + photoResult.getErrorMessage());
        }
    }
}
