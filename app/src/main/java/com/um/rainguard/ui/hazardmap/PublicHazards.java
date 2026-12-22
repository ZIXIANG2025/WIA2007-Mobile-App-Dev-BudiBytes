package com.um.rainguard.ui.hazardmap;

import android.app.AlertDialog;
import android.content.Intent;
import android.location.Address;
import android.location.Geocoder;
import android.os.Build;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;

import com.um.rainguard.data.model.HazardPublic;
import com.um.rainguard.data.model.ReportStatus;
import com.um.rainguard.data.model.Severity;
import com.um.rainguard.data.repository.ReportRepository;
import com.um.rainguard.database.RainGuardDatabase;
import com.um.rainguard.databinding.ItemReportCardBinding;
import com.um.rainguard.databinding.ScreenDashboardBinding;
import com.um.rainguard.ui.report.ReportSubmissionActivity;
import com.um.rainguard.utils.Constants;
import com.um.rainguard.utils.UIUtils;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

/** Public cards and detail always use Room's restricted projection, including on Home. */
public final class PublicHazards {
    private final ComponentActivity host;
    private final ReportRepository repository;
    private final String role, email;

    public PublicHazards(ComponentActivity host, ReportRepository repository, String role, String email) {
        this.host = host;
        this.repository = repository;
        this.role = role;
        this.email = email;
    }

    public void bindHome(ScreenDashboardBinding home) {
        repository.observeResolvedCount().observe(host, n -> home.statResolvedCount.setText(String.valueOf(n)));
        repository.getMapHazards().observe(host, rows -> {
            int open = 0, high = 0;
            for (HazardPublic h : rows) {
                if (h.status == ReportStatus.VERIFIED) open++;
                if (h.severity == Severity.HIGH) high++;
            }
            home.statOpenCount.setText(String.valueOf(open));
            home.statProgressCount.setText(String.valueOf(rows.size() - open));
            home.dashRainAlert.setText("High-risk hazards: " + high);
            home.nearbyReportsContainer.removeAllViews();
            for (int i = 0; i < Math.min(3, rows.size()); i++) {
                addCard(home.nearbyReportsContainer, rows.get(i), true);
            }
        });
    }

    public void addCard(LinearLayout container, HazardPublic h, boolean actions) {
        ItemReportCardBinding card = ItemReportCardBinding.inflate(host.getLayoutInflater(), container, false);
        String status = UIUtils.statusLabel(h.status);
        card.reportDot.setTextColor(UIUtils.riskColor(h.severity));
        card.reportPlace.setText(h.locationName);
        card.reportTime.setText(UIUtils.relativeTime(h.createdAt));
        card.reportSubtitle.setText(UIUtils.categoryLabel(h.category) + " · "
                + UIUtils.riskLabel(h.severity) + " risk · " + UIUtils.reportCode(h.reportId));
        card.reportStatusPill.setText(status);
        card.reportStatusPill.setTextColor(UIUtils.statusColor(status));
        card.reportStatusPill.setBackground(UIUtils.createButtonDrawable(host,
                UIUtils.statusBgColor(status), UIUtils.statusBgColor(status), 8));
        card.reportConfirmedText.setText(h.stillThereCount + " confirmed");
        card.getRoot().setOnClickListener(v -> details(h.reportId));
        card.reportActionRow.setVisibility(actions ? View.VISIBLE : View.GONE);
        if (actions) {
            card.btnStillThere.setText("Still there (" + h.stillThereCount + ")");
            card.btnCleared.setText("Cleared (" + h.clearedCount + ")");
            card.btnStillThere.setOnClickListener(v -> vote(h.reportId, true));
            card.btnCleared.setOnClickListener(v -> vote(h.reportId, false));
        }
        container.addView(card.getRoot());
    }

    /** One vote of each kind per person, the same rule as on the report page. */
    private void vote(String reportId, boolean stillThere) {
        String userId = ReportRepository.userIdForEmail(email);
        boolean admin = "admin".equals(role);
        int count = stillThere ? repository.confirmStillThere(reportId, !admin, userId)
                : repository.markCleared(reportId, admin, userId);
        Toast.makeText(host, count == -2 ? "You have already recorded your vote for this hazard."
                : count == -1 ? "Campus users only." : "Thank you. Your vote was recorded.",
                Toast.LENGTH_SHORT).show();
    }

    /** Opens the tapped hazard, or asks which one when several share the same spot. */
    void chooseHazard(List<HazardPublic> hits) {
        if (hits.size() == 1) {
            details(hits.get(0).reportId);
            return;
        }
        String[] labels = new String[hits.size()];
        for (int i = 0; i < labels.length; i++) {
            HazardPublic item = hits.get(i);
            labels[i] = item.locationName + " · " + UIUtils.categoryLabel(item.category)
                    + " · " + UIUtils.reportCode(item.reportId);
        }
        new AlertDialog.Builder(host).setTitle("Select a hazard")
                .setItems(labels, (dialog, index) -> details(hits.get(index).reportId)).show();
    }

    public void details(String id) {
        LiveData<HazardPublic> source = repository.getHazardDetails(id);
        AlertDialog dialog = new AlertDialog.Builder(host).setTitle("Hazard details")
                .setMessage("Loading…").setNegativeButton("Close", null)
                .setPositiveButton("Report here", null).create();
        Observer<HazardPublic> observer = h -> {
            dialog.setTitle(h == null ? "Hazard not found" : h.locationName);
            View button = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            button.setVisibility(h == null || "admin".equals(role) ? View.GONE : View.VISIBLE);
            if (h == null) {
                dialog.setMessage("This report is no longer publicly available.");
                return;
            }
            // Omit unreviewed free text and photos, which could identify the reporter.
            dialog.setMessage(h.zone + "  ·  " + UIUtils.statusLabel(h.status) + "\n\n"
                    + UIUtils.categoryLabel(h.category) + "  ·  " + UIUtils.riskLabel(h.severity)
                    + " risk\n" + UIUtils.formatStamp(h.createdAt) + "\n\n"
                    + h.stillThereCount + " still there   ·   " + h.clearedCount + " cleared");
            button.setOnClickListener(v -> {
                dialog.dismiss();
                Intent intent = reportIntent(h.locationName, h.zone, CampusMap.position(h));
                // Use the same coordinates as the rendered pin, including legacy reports.
                double[] coordinates = CampusMap.latLng(h);
                if (coordinates != null) {
                    intent.putExtra("latitude", coordinates[0]).putExtra("longitude", coordinates[1]);
                }
                host.startActivity(intent);
            });
        };
        dialog.setOnDismissListener(d -> source.removeObserver(observer));
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setVisibility(View.GONE);
        source.observe(host, observer);
    }

    public void chooseLocation(float x, float y) {
        if ("admin".equals(role)) return;
        CampusMap.Site site = CampusMap.nearest(x, y);
        new AlertDialog.Builder(host).setTitle("Report near " + site.label + "?")
                .setMessage(site.zone + " · " + site.name)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Report here", (d, w) -> host.startActivity(
                        reportIntent(site.name, site.zone, new CampusMap.Site(site.name, site.zone, "", x, y))))
                .show();
    }

    public void choosePlace(double lat, double lng, @Nullable String knownName) {
        if ("admin".equals(role)) return;
        String cleanKnown = knownName != null && !knownName.trim().isEmpty() ? knownName.trim() : null;
        final String[] place = {cleanKnown != null ? cleanKnown : CampusMap.fallbackLabel(lat, lng)};
        String zone = CampusMap.zoneFor(lat, lng);
        String coordLine = String.format(Locale.US, "%.5f, %.5f", lat, lng);
        float[] pct = CampusMap.percent(lat, lng);

        AlertDialog dialog = new AlertDialog.Builder(host)
                .setTitle("Report here?")
                .setMessage(place[0] + "\n" + coordLine)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Report here", (d, w) -> {
                    Intent intent = reportIntent(place[0], zone,
                            new CampusMap.Site(place[0], zone, "", pct[0], pct[1], lat, lng));
                    intent.putExtra("latitude", lat).putExtra("longitude", lng);
                    host.startActivity(intent);
                })
                .show();

        if (cleanKnown == null && Geocoder.isPresent()) {
            reverseGeocode(lat, lng, resolved -> host.runOnUiThread(() -> {
                if (resolved != null && !resolved.isEmpty() && dialog.isShowing()) {
                    place[0] = resolved;
                    dialog.setMessage(resolved + "\n" + coordLine);
                }
            }));
        }
    }

    private interface PlaceCallback {
        void onResolved(@Nullable String name);
    }

    private void reverseGeocode(double lat, double lng, PlaceCallback callback) {
        Geocoder geocoder = new Geocoder(host, Locale.getDefault());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocation(lat, lng, 1, new Geocoder.GeocodeListener() {
                @Override
                public void onGeocode(@NonNull List<Address> addresses) {
                    callback.onResolved(extractPlaceName(addresses));
                }

                @Override
                public void onError(@Nullable String errorMessage) {
                    callback.onResolved(null);
                }
            });
        } else {
            RainGuardDatabase.databaseExecutor.execute(() -> {
                try {
                    @SuppressWarnings("deprecation")
                    List<Address> addresses = geocoder.getFromLocation(lat, lng, 1);
                    callback.onResolved(extractPlaceName(addresses));
                } catch (IOException | IllegalArgumentException ignored) {
                    callback.onResolved(null);
                }
            });
        }
    }

    @Nullable
    private static String extractPlaceName(@Nullable List<Address> addresses) {
        if (addresses == null || addresses.isEmpty()) return null;
        Address address = addresses.get(0);
        String feature = address.getFeatureName();
        if (feature != null) {
            String trimmed = feature.trim();
            if (!trimmed.isEmpty() && !trimmed.matches("\\d+")) {
                return trimmed;
            }
        }
        String thoroughfare = address.getThoroughfare();
        if (thoroughfare != null && !thoroughfare.trim().isEmpty()) {
            return thoroughfare.trim();
        }
        String line = address.getAddressLine(0);
        if (line != null && !line.trim().isEmpty()) {
            String[] parts = line.split(",");
            if (parts.length >= 2) {
                return (parts[0].trim() + ", " + parts[1].trim()).trim();
            }
            return parts[0].trim();
        }
        return null;
    }

    private Intent reportIntent(String place, String zone, CampusMap.Site site) {
        Intent intent = new Intent(host, ReportSubmissionActivity.class)
                .putExtra(Constants.EXTRA_ROLE, role).putExtra(Constants.EXTRA_EMAIL, email)
                .putExtra("place", place).putExtra("zone", zone);
        if (site != null) intent.putExtra("pinX", site.x).putExtra("pinY", site.y);
        return intent;
    }
}
