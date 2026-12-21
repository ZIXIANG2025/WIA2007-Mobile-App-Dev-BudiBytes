package com.um.rainguard.alerts;

import androidx.annotation.NonNull;

import com.um.rainguard.data.model.User;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AlertPreferences {

    public final boolean notifyHeavyRain;
    public final boolean notifyFlashFlood;
    public final boolean weeklySummary;
    @NonNull
    public final List<String> subscribedZones;

    public AlertPreferences(boolean notifyHeavyRain,
                            boolean notifyFlashFlood,
                            boolean weeklySummary,
                            @NonNull List<String> subscribedZones) {
        this.notifyHeavyRain = notifyHeavyRain;
        this.notifyFlashFlood = notifyFlashFlood;
        this.weeklySummary = weeklySummary;
        this.subscribedZones = Collections.unmodifiableList(new ArrayList<>(subscribedZones));
    }

    public static AlertPreferences fromUser(@NonNull User user) {
        return new AlertPreferences(
                user.notifyHeavyRain,
                user.notifyFlashFlood,
                user.weeklySummary,
                user.zones()
        );
    }
}
