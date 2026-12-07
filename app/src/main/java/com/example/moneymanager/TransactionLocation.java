package com.example.moneymanager;

import android.os.Bundle;

final class TransactionLocation {
    static final double MAX_MAP_LATITUDE = 85.05112878;

    final String label;
    final Double latitude;
    final Double longitude;

    TransactionLocation(String label, Double latitude, Double longitude) {
        this.label = label == null ? "" : label.trim();
        boolean valid = valid(latitude, longitude);
        this.latitude = valid ? latitude : null;
        this.longitude = valid ? longitude : null;
    }

    static boolean valid(Double latitude, Double longitude) {
        return latitude != null && longitude != null
                && Math.abs(latitude) <= MAX_MAP_LATITUDE && Math.abs(longitude) <= 180;
    }

    boolean hasPin() {
        return latitude != null;
    }

    Bundle toBundle() {
        Bundle out = new Bundle();
        out.putString("location", label);
        if (hasPin()) {
            out.putDouble("locationLatitude", latitude);
            out.putDouble("locationLongitude", longitude);
        }
        return out;
    }

    static TransactionLocation from(Bundle data) {
        if (data == null) return new TransactionLocation("", null, null);
        return new TransactionLocation(data.getString("location"),
                data.getDouble("locationLatitude", Double.NaN),
                data.getDouble("locationLongitude", Double.NaN));
    }
}
