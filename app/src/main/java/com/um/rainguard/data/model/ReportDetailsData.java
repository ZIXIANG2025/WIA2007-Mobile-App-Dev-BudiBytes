package com.um.rainguard.data.model;

import java.util.List;

public class ReportDetailsData {
    public final Report report;
    public final List<VerificationLog> timeline;
    public final AiTriage triage;

    public ReportDetailsData(Report report, List<VerificationLog> timeline, AiTriage triage) {
        this.report = report;
        this.timeline = timeline;
        this.triage = triage;
    }
}
