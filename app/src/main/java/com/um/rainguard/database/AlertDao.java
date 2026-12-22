package com.um.rainguard.database;

import com.um.rainguard.data.model.Alert;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Query;
import androidx.room.Upsert;

import java.util.List;

@Dao
public interface AlertDao {
    @Upsert
    void upsert(Alert alert);

    @Query("SELECT * FROM alerts WHERE alertId = :alertId")
    Alert getById(String alertId);

    @Query("SELECT * FROM alerts WHERE isActive = 1 ORDER BY createdAt DESC")
    LiveData<List<Alert>> observeActive();

    @Query("SELECT * FROM alerts WHERE isActive = 1 AND (expiresAt IS NULL OR expiresAt > :nowMillis) ORDER BY createdAt DESC")
    LiveData<List<Alert>> observeActiveUnexpired(long nowMillis);

    @Query("SELECT * FROM alerts WHERE isActive = 1 AND (expiresAt IS NULL OR expiresAt > :nowMillis) ORDER BY createdAt DESC")
    List<Alert> getActiveUnexpired(long nowMillis);

    /** Newest first, including alerts that have expired or were switched off. */
    @Query("SELECT * FROM alerts WHERE createdAt >= :sinceMillis ORDER BY createdAt DESC LIMIT 50")
    LiveData<List<Alert>> observeSince(long sinceMillis);

    @Query("UPDATE alerts SET isActive = 0 WHERE alertId = :alertId")
    void deactivate(String alertId);

    @Query("SELECT COUNT(*) FROM alerts")
    int count();
}
