package com.example.moneymanager;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;

import org.maplibre.android.annotations.Marker;
import org.maplibre.android.annotations.MarkerOptions;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;

public class LocationPickerActivity extends CashMapActivity {
    private CashScreen.Field placeName;
    private TextView status;
    private MaterialButton locateButton;
    private MaterialButton saveButton;
    private MaterialButton clearButton;
    private LatLng selectedPin;
    private LatLng pendingCenter;
    private Marker marker;
    private boolean hadLocation;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        TransactionLocation original = TransactionLocation.from(getIntent().getExtras());
        TransactionLocation draft = state == null ? original : TransactionLocation.from(state.getBundle("draft"));
        hadLocation = original.hasPin() || !original.label.isEmpty();
        selectedPin = draft.hasPin() ? point(draft) : null;
        screen = new CashScreen(this, getString(R.string.cash_map_picker_title), this::finish, true);
        setContentView(screen.root);
        attachMap(state, selectedPin == null ? camera(INDONESIA, 4) : camera(selectedPin, 16), null);

        screen.body.addView(screen.heading(getString(R.string.cash_map_picker_heading), 20));
        TextView instructions = screen.text(getString(R.string.cash_map_picker_help), 14, screen.muted, false);
        screen.body.addView(instructions);
        screen.space(screen.body, 12);

        locateButton = screen.button(getString(R.string.cash_map_current_location), false, this::requestCurrentLocation);
        screen.body.addView(locateButton, screen.size(CashScreen.MATCH, CashScreen.WRAP));
        status = screen.text("", 14, screen.muted, true);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        screen.body.addView(status);
        onLocationStatus(0);

        screen.space(screen.body, 12);
        placeName = screen.field(getString(R.string.cash_map_place_name), getString(R.string.cash_map_place_hint),
                "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 16);
        placeName.hint.setVisibility(View.GONE);
        placeName.input.setText(draft.label);
        screen.body.addView(placeName.group);
        screen.space(screen.body, 12);
        saveButton = screen.button(getString(R.string.cash_map_save_pin), true, () -> sendResult(draft()));
        screen.body.addView(saveButton, screen.size(CashScreen.MATCH, CashScreen.WRAP));
        clearButton = screen.button(getString(R.string.cash_map_clear_location), false,
                () -> sendResult(new TransactionLocation("", null, null)));
        screen.body.addView(clearButton, screen.size(CashScreen.MATCH, CashScreen.WRAP));
        screen.body.addView(screen.button(getString(R.string.cash_map_skip), false, this::finish),
                screen.size(CashScreen.MATCH, CashScreen.WRAP));
        placeName.input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateActions();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        updateActions();
    }

    private TransactionLocation draft() {
        return new TransactionLocation(placeName.input.getText().toString(),
                selectedPin == null ? null : selectedPin.getLatitude(),
                selectedPin == null ? null : selectedPin.getLongitude());
    }

    private void updateActions() {
        boolean canSave = selectedPin != null || !placeName.input.getText().toString().trim().isEmpty();
        saveButton.setText(selectedPin != null ? R.string.cash_map_save_pin : R.string.cash_map_save_name);
        saveButton.setEnabled(canSave);
        saveButton.setAlpha(canSave ? 1f : .55f);
        clearButton.setVisibility(hadLocation || canSave ? View.VISIBLE : View.GONE);
    }

    private void sendResult(TransactionLocation location) {
        setResult(RESULT_OK, new Intent().putExtras(location.toBundle()));
        finish();
    }

    @Override void onMapReady() {
        map.addOnMapClickListener(tapped -> {
            LatLng pin = tapped.wrap();
            if (!TransactionLocation.valid(pin.getLatitude(), pin.getLongitude())) return false;
            cancelLocation();
            usePin(pin);
            return true;
        });
        map.setOnMarkerClickListener(pressed -> true);
        if (pendingCenter != null) {
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(pendingCenter, 16));
            pendingCenter = null;
        }
        drawPin();
    }

    @Override void onTilesReady() {
        drawPin();
    }

    private void drawPin() {
        if (map == null || selectedPin == null) return;
        if (marker != null) map.removeMarker(marker);
        marker = map.addMarker(new MarkerOptions().position(selectedPin).icon(pinIcon()));
    }

    private void usePin(LatLng pin) {
        selectedPin = pin;
        drawPin();
        onLocationStatus(0);
        updateActions();
    }

    @Override void onCurrentLocation(LatLng location) {
        usePin(location);
        if (map != null) map.animateCamera(CameraUpdateFactory.newLatLngZoom(location, 16));
        else pendingCenter = location;
    }

    @Override void onLocationStatus(int message) {
        boolean locating = message == R.string.cash_map_locating;
        locateButton.setEnabled(!locating);
        int label = message == 0 && selectedPin != null ? R.string.cash_map_pin_selected : message;
        status.setVisibility(label == 0 ? View.GONE : View.VISIBLE);
        if (label != 0) status.setText(label);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBundle("draft", draft().toBundle());
    }
}
