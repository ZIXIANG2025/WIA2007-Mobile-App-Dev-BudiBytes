package com.um.rainguard.aitriage;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.Severity;

/** Structured response expected from a configured provider. */
public final class AiTriageResult {
    @NonNull
    public final ReportCategory category;
    @NonNull
    public final Severity severity;
    public final float confidence;
    @NonNull
    public final String summary;
    @NonNull
    public final String nextAction;
    @NonNull
    public final String safetyAdvice;
    @Nullable
    public final String modelName;

    public AiTriageResult(@NonNull ReportCategory category, @NonNull Severity severity,
                          float confidence, @NonNull String summary, @NonNull String nextAction,
                          @NonNull String safetyAdvice, @Nullable String modelName) {
        this.category = category;
        this.severity = severity;
        this.confidence = confidence;
        this.summary = summary;
        this.nextAction = nextAction;
        this.safetyAdvice = safetyAdvice;
        this.modelName = modelName;
    }
}
