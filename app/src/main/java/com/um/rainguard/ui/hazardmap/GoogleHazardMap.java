package com.um.rainguard.ui.hazardmap;

import android.os.Bundle;
import android.view.View;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.MapView;
import com.google.android.gms.maps.UiSettings;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.um.rainguard.data.model.HazardPublic;
import com.um.rainguard.data.model.Severity;
import com.um.rainguard.utils.UIUtils;

import java.util.Collections;
import java.util.List;

/** Manages the real-time Google Maps view when an API key is configured. */
public final class GoogleHazardMap {
    private static final float DEFAULT_ZOOM = 16f;

    private final MapView mapView;
    private final PublicHazards publicUi;
    private final boolean isAdmin;
    private GoogleMap googleMap;
    private Marker selectedMarker;
    private List<HazardPublic> pendingReports = Collections.emptyList();

    public GoogleHazardMap(MapView mapView, PublicHazards publicUi, boolean isAdmin) {
        this.mapView = mapView;
        this.publicUi = publicUi;
        this.isAdmin = isAdmin;
    }

    public void init(Bundle savedInstanceState) {
        mapView.setVisibility(View.VISIBLE);
        mapView.onCreate(savedInstanceState);
        mapView.getMapAsync(map -> {
            googleMap = map;
            configureMap(map);
            renderReports(pendingReports);
        });
    }

    private void configureMap(GoogleMap map) {
        map.setMapType(GoogleMap.MAP_TYPE_NORMAL);
        UiSettings ui = map.getUiSettings();
        ui.setZoomControlsEnabled(true);
        ui.setCompassEnabled(true);
        ui.setAllGesturesEnabled(true);

        LatLng umCenter = new LatLng(CampusMap.UM_CENTER_LAT, CampusMap.UM_CENTER_LNG);
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(umCenter, DEFAULT_ZOOM));

        map.setOnInfoWindowClickListener(marker -> {
            Object tag = marker.getTag();
            if (tag instanceof String) {
                publicUi.details((String) tag);
            }
        });

        map.setOnMapClickListener(latLng -> {
            if (isAdmin) return;
            select(map, latLng, null);
        });

        map.setOnPoiClickListener(poi -> {
            if (isAdmin) return;
            select(map, poi.latLng, poi.name);
        });
    }

    private void select(GoogleMap map, LatLng pos, String knownName) {
        if (selectedMarker != null) {
            selectedMarker.remove();
        }
        selectedMarker = map.addMarker(new MarkerOptions()
                .position(pos)
                .title(knownName != null ? knownName : "Selected place")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)));
        map.animateCamera(CameraUpdateFactory.newLatLng(pos));
        publicUi.choosePlace(pos.latitude, pos.longitude, knownName);
    }

    public void setReports(List<HazardPublic> reports) {
        pendingReports = reports == null ? Collections.emptyList() : reports;
        if (googleMap != null) {
            renderReports(pendingReports);
        }
    }

    private void renderReports(List<HazardPublic> reports) {
        googleMap.clear();
        selectedMarker = null;
        for (HazardPublic h : reports) {
            double[] coords = CampusMap.latLng(h);
            if (coords == null) continue;
            LatLng pos = new LatLng(coords[0], coords[1]);
            Marker marker = googleMap.addMarker(new MarkerOptions()
                    .position(pos)
                    .title(h.locationName)
                    .snippet(UIUtils.categoryLabel(h.category) + " · " + UIUtils.riskLabel(h.severity))
                    .icon(BitmapDescriptorFactory.defaultMarker(hueFor(h.severity))));
            if (marker != null) {
                marker.setTag(h.reportId);
            }
        }
    }

    private float hueFor(Severity severity) {
        if (severity == Severity.HIGH) return BitmapDescriptorFactory.HUE_RED;
        if (severity == Severity.MEDIUM) return BitmapDescriptorFactory.HUE_ORANGE;
        return BitmapDescriptorFactory.HUE_GREEN;
    }

    public void onStart() { mapView.onStart(); }
    public void onResume() { mapView.onResume(); }
    public void onPause() { mapView.onPause(); }
    public void onStop() { mapView.onStop(); }
    public void onDestroy() { mapView.onDestroy(); }
    public void onLowMemory() { mapView.onLowMemory(); }
    public void onSaveInstanceState(Bundle outState) { mapView.onSaveInstanceState(outState); }
}
