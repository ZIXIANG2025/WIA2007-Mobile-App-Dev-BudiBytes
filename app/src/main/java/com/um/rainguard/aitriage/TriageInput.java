package com.um.rainguard.aitriage;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.Severity;

/** The complete provider input allowlist; reporterId and account fields are not representable. */
public final class TriageInput {
    @NonNull
    public final ReportCategory category;
    @Nullable
    public final Severity severity;
    @NonNull
    public final String description;
    @NonNull
    public final String zone;
    @NonNull
    public final String locationName;
    @Nullable
    public final String photoUri;

    public TriageInput(Report report) {
        category = report.category;
        severity = report.severity;
        description = AiTriagePrivacy.redact(report.description);
        zone = AiTriagePrivacy.redact(report.zone);
        locationName = AiTriagePrivacy.redact(report.locationName);
        photoUri = AiTriagePrivacy.safePhotoUri(report.photoUri);
    }
}
