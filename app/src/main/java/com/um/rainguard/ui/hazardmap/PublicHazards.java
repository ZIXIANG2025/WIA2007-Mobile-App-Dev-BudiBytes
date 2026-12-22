package com.um.rainguard.ui.hazardmap;

import android.content.Intent;
import android.view.View;
import android.widget.LinearLayout;

import android.app.AlertDialog;
import androidx.activity.ComponentActivity;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;

import com.um.rainguard.data.model.HazardPublic;
import com.um.rainguard.data.model.ReportStatus;
import com.um.rainguard.data.model.Severity;
import com.um.rainguard.data.repository.ReportRepository;
import com.um.rainguard.databinding.ItemReportCardBinding;
import com.um.rainguard.databinding.ScreenDashboardBinding;
import com.um.rainguard.ui.report.ReportSubmissionActivity;
import com.um.rainguard.utils.Constants;
import com.um.rainguard.utils.UIUtils;

import java.util.List;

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
            card.btnStillThere.setOnClickListener(v -> repository.addStillThere(h.reportId));
            card.btnCleared.setOnClickListener(v -> repository.addCleared(h.reportId));
        }
        container.addView(card.getRoot());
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
                intent.putExtra("latitude", h.latitude).putExtra("longitude", h.longitude);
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

    public void chooseLatLng(double lat, double lng) {
        if ("admin".equals(role)) return;
        CampusMap.Site site = CampusMap.nearest(lat, lng);
        float[] pct = CampusMap.percent(lat, lng);
        new AlertDialog.Builder(host).setTitle("Report here?")
                .setMessage(site.zone + " · " + site.name)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Report here", (d, w) -> {
                    Intent intent = reportIntent(site.name, site.zone,
                            new CampusMap.Site(site.name, site.zone, "", pct[0], pct[1], lat, lng));
                    intent.putExtra("latitude", lat).putExtra("longitude", lng);
                    host.startActivity(intent);
                })
                .show();
    }

    private Intent reportIntent(String place, String zone, CampusMap.Site site) {
        Intent intent = new Intent(host, ReportSubmissionActivity.class)
                .putExtra(Constants.EXTRA_ROLE, role).putExtra(Constants.EXTRA_EMAIL, email)
                .putExtra("place", place).putExtra("zone", zone);
        if (site != null) intent.putExtra("pinX", site.x).putExtra("pinY", site.y);
        return intent;
    }
}
