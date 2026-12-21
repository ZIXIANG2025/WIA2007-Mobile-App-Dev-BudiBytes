package com.um.rainguard.data.repository;

import com.um.rainguard.data.model.AiStatus;
import com.um.rainguard.data.model.AiTriage;
import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.Severity;
import com.um.rainguard.utils.UIUtils;

import java.util.concurrent.TimeoutException;

/** A local label echo, with no trained model or network. Never copy free text to the AI log. */
final class DemoTriage {
    private DemoTriage() {}

    interface Engine {
        Labels propose(ReportCategory category, Severity severity) throws TimeoutException;
    }

    static final class Labels {
        final ReportCategory category;
        final Severity severity;
        Labels(ReportCategory category, Severity severity) {
            this.category = category;
            this.severity = severity;
        }
    }

    static AiTriage evaluate(Report report, long now, Engine engine) {
        AiTriage row = new AiTriage();
        row.reportId = report.reportId;
        row.createdAt = now;
        row.modelName = "demo-rule-based";
        long start = System.nanoTime();
        try {
            Labels labels = engine.propose(report.category, report.severity);
            if (labels == null || labels.category == null || labels.severity == null) {
                throw new IllegalArgumentException("Incomplete labels");
            }
            row.status = AiStatus.SUCCESS;
            row.summary = UIUtils.categoryLabel(labels.category) + " · "
                    + UIUtils.riskLabel(labels.severity)
                    + " risk. Demo based on user selections. Administrator review required.";
            row.suggestedCategory = labels.category;
            row.suggestedSeverity = labels.severity;
            row.suggestedAction = "Check the site and confirm the category and severity before assigning a team.";
            row.safetyAdviceGenerated = "Keep clear of the reported hazard.";
        } catch (TimeoutException | RuntimeException ex) {
            row.status = ex instanceof TimeoutException ? AiStatus.TIMEOUT : AiStatus.FAILED;
            row.errorMessage = "Triage unavailable. Review the original report manually.";
        }
        row.latencyMs = (System.nanoTime() - start) / 1_000_000L;
        return row;
    }
}
