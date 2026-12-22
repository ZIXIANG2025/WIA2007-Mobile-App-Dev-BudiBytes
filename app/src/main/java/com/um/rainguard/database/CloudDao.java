package com.um.rainguard.database;

import com.um.rainguard.data.model.AiTriage;
import com.um.rainguard.data.model.Alert;
import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.VerificationLog;

import androidx.room.Dao;
import androidx.room.Query;

import java.util.List;

/** Whole-table reads for the cloud sync. Call from a background thread only. */
@Dao
public interface CloudDao {
    @Query("SELECT * FROM reports")
    List<Report> allReports();

    @Query("SELECT * FROM ai_triage")
    List<AiTriage> allTriage();

    @Query("SELECT * FROM verification_logs")
    List<VerificationLog> allLogs();

    @Query("SELECT * FROM alerts")
    List<Alert> allAlerts();

    @Query("SELECT * FROM verification_logs WHERE logId = :logId")
    VerificationLog logById(String logId);
}
