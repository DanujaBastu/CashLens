package com.example.moneymanager;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.location.LocationManagerCompat;
import androidx.core.os.CancellationSignal;

import com.google.android.material.card.MaterialCardView;

import org.maplibre.android.MapLibre;
import org.maplibre.android.annotations.Icon;
import org.maplibre.android.annotations.IconFactory;
import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapLibreMapOptions;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.maps.Style;
import org.maplibre.android.module.http.HttpRequestUtil;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

import okhttp3.Cache;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

abstract class CashMapActivity extends AppCompatActivity {
    static final LatLng INDONESIA = new LatLng(-2.5, 118);
    private static final String VIEW_STATE = "cashMapView";
    private static final Set<Runnable> TILE_ERRORS = new CopyOnWriteArraySet<>();
    private static final String OSM_HOST = "tile.openstreetmap.org";
    private static boolean httpConfigured;

    CashScreen screen;
    MapLibreMap map;
    FrameLayout mapFrame;
    View mapContainer;
    private MapView mapView;
    private LinearLayout mapStatus;
    private TextView mapMessage;
    private LinearLayout mapActions;
    private Icon pinIcon;
    private boolean mapActive;
    private boolean styleRequested;
    private boolean mapFailed;
    private ConnectivityManager connectivity;
    private final ConnectivityManager.NetworkCallback networkCallback = new ConnectivityManager.NetworkCallback() {
        @Override public void onLost(Network network) {
            main.post(() -> {
                if (mapActive && mapFrame.isShown() && !hasNetwork()) showMapStatus(true);
            });
        }
    };
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable tileError = () -> main.post(() -> {
        if (mapActive && mapFrame.isShown()) showMapStatus(true);
    });
    private final Runnable locationTimeout = () -> finishLocation(null);
    private final List<CancellationSignal> locationRequests = new ArrayList<>();
    private long locationAttempt;
    private ActivityResultLauncher<String[]> permission;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        connectivity = getSystemService(ConnectivityManager.class);
        permission = registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),
                result -> {
                    if (hasLocationPermission()) findLocation();
                    else onLocationStatus(R.string.cash_map_location_denied);
                });
    }

    void attachMap(Bundle state, CameraPosition initial, Runnable openHistory) {
        mapFrame = new FrameLayout(this);
        mapFrame.setBackgroundColor(0xFFE5ECE6);
        mapFrame.setClipChildren(true);
        mapFrame.setClipToPadding(true);
        mapContainer = mapFrame;
        screen.root.addView(mapFrame, 1, new LinearLayout.LayoutParams(CashScreen.MATCH, 0, 1.45f));
        setupMapInsideFrame(state, initial, openHistory);
    }

    void attachMapCard(Bundle state, CameraPosition initial, Runnable openHistory, int heightDp) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(screen.dp(20));
        card.setCardElevation(0f);
        card.setCardBackgroundColor(0xFFE5ECE6);
        card.setStrokeColor(screen.outline);
        card.setStrokeWidth(screen.dp(1));
        card.setPreventCornerOverlap(true);
        card.setClipChildren(true);
        card.setClipToPadding(true);

        mapFrame = new FrameLayout(this) {
            @Override
            public boolean dispatchTouchEvent(MotionEvent ev) {
                int action = ev.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                    if (screen != null && screen.scroll != null) {
                        screen.scroll.requestDisallowInterceptTouchEvent(true);
                    }
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    if (screen != null && screen.scroll != null) {
                        screen.scroll.requestDisallowInterceptTouchEvent(false);
                    }
                }
                return super.dispatchTouchEvent(ev);
            }
        };
        mapFrame.setBackgroundColor(0xFFE5ECE6);
        mapFrame.setClipChildren(true);
        mapFrame.setClipToPadding(true);
        card.addView(mapFrame, new MaterialCardView.LayoutParams(CashScreen.MATCH, screen.dp(heightDp)));

        mapContainer = card;
        screen.body.addView(card, 0, screen.size(CashScreen.MATCH, CashScreen.WRAP));
        setupMapInsideFrame(state, initial, openHistory);
    }

    private void setupMapInsideFrame(Bundle state, CameraPosition initial, Runnable openHistory) {
        MapLibre.getInstance(getApplicationContext());
        configureHttp(getApplicationContext());
        MapLibreMapOptions options = MapLibreMapOptions.createFromAttributes(this, null)
                .camera(initial).textureMode(true).compassEnabled(false).logoEnabled(false)
                .attributionEnabled(false).rotateGesturesEnabled(false).tiltGesturesEnabled(false)
                .setPrefetchZoomDelta(0);

        mapView = new MapView(this, options);
        mapFrame.addView(mapView, new FrameLayout.LayoutParams(CashScreen.MATCH, CashScreen.MATCH));
        mapView.onCreate(state == null ? null : state.getBundle(VIEW_STATE));

        TextView credits = screen.text(getString(R.string.cash_map_osm_attribution), 11, screen.ink, false);
        credits.setPadding(screen.dp(8), screen.dp(4), screen.dp(8), screen.dp(4));
        credits.setBackground(screen.shape(0xF5FFFFFF, 8, screen.outline));
        credits.setFocusable(true);
        credits.setOnClickListener(view -> {
            Intent link = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.openstreetmap.org/copyright"));
            try {
                startActivity(link);
            } catch (android.content.ActivityNotFoundException ignored) {
                // The attribution remains visible on devices without a browser.
            }
        });
        FrameLayout.LayoutParams creditPosition = new FrameLayout.LayoutParams(
                CashScreen.WRAP, CashScreen.WRAP, Gravity.BOTTOM | Gravity.END);
        creditPosition.setMargins(screen.dp(10), 0, screen.dp(10), screen.dp(10));
        mapFrame.addView(credits, creditPosition);

        mapStatus = screen.column();
        mapStatus.setPadding(screen.dp(12), screen.dp(8), screen.dp(12), screen.dp(4));
        mapStatus.setBackground(screen.shape(screen.surface, 12, screen.outline));
        mapMessage = screen.text("", 14, screen.ink, true);
        mapMessage.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        mapStatus.addView(mapMessage);
        mapActions = screen.horizontal();
        mapActions.addView(screen.button(getString(R.string.cash_map_retry), false, () -> {
            if (map != null) loadTiles();
        }));
        if (openHistory != null) {
            mapActions.addView(screen.button(getString(R.string.cash_map_view_history), false, openHistory));
        }
        mapStatus.addView(mapActions);
        FrameLayout.LayoutParams statusPosition = new FrameLayout.LayoutParams(
                CashScreen.WRAP, CashScreen.WRAP, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        statusPosition.topMargin = screen.dp(10);
        mapFrame.addView(mapStatus, statusPosition);
        showMapStatus(false);

        mapView.addOnDidFailLoadingMapListener(error -> showMapStatus(true));
        mapView.addOnDidFinishLoadingMapListener(() -> {
            if (!mapFailed) mapStatus.setVisibility(View.GONE);
        });
        mapView.getMapAsync(ready -> {
            map = ready;
            onMapReady();
            if (isMapVisible() && !styleRequested) loadTiles();
        });
    }

    private boolean isMapVisible() {
        View target = mapContainer != null ? mapContainer : mapFrame;
        return target != null && target.getVisibility() == View.VISIBLE;
    }

    void showMap(boolean visible) {
        View target = mapContainer != null ? mapContainer : mapFrame;
        if (target != null) target.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (visible && map != null && !styleRequested) loadTiles();
    }

    private void loadTiles() {
        styleRequested = true;
        showMapStatus(!hasNetwork());
        String style = "{\"version\":8,\"sources\":{\"osm\":{\"type\":\"raster\",\"tileSize\":256,"
                + "\"maxzoom\":19,\"tiles\":[\"" + getString(R.string.cash_map_osm_url) + "\"]}},"
                + "\"layers\":[{\"id\":\"osm\",\"type\":\"raster\",\"source\":\"osm\"}]}";
        map.setStyle(new Style.Builder().fromJson(style), loaded -> onTilesReady());
    }

    private boolean hasNetwork() {
        return connectivity == null || connectivity.getActiveNetwork() != null;
    }

    private void showMapStatus(boolean failed) {
        mapFailed = failed;
        mapMessage.setText(failed ? R.string.cash_map_load_failure : R.string.cash_map_loading);
        mapActions.setVisibility(failed ? View.VISIBLE : View.GONE);
        mapStatus.setVisibility(View.VISIBLE);
    }

    private static synchronized void configureHttp(Context context) {
        if (httpConfigured) return;
        OkHttpClient client = new OkHttpClient.Builder()
                .cache(new Cache(new File(context.getCacheDir(), "osm-tiles"), 64L * 1024 * 1024))
                .addInterceptor(chain -> {
                    Request request = chain.request();
                    if (!OSM_HOST.equals(request.url().host())) return chain.proceed(request);
                    request = request.newBuilder()
                            .header("User-Agent", "CashLens/1.0 (Android; " + context.getPackageName() + ")")
                            .build();
                    try {
                        Response response = chain.proceed(request);
                        if (!response.isSuccessful() && response.code() != 304 && !chain.call().isCanceled()) {
                            TILE_ERRORS.forEach(Runnable::run);
                        }
                        return response;
                    } catch (IOException error) {
                        if (!chain.call().isCanceled()) TILE_ERRORS.forEach(Runnable::run);
                        throw error;
                    }
                }).build();
        HttpRequestUtil.setOkHttpClient(client);
        httpConfigured = true;
    }

    Icon pinIcon() {
        if (pinIcon == null) {
            int size = screen.dp(36);
            Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Drawable icon = ContextCompat.getDrawable(this, R.drawable.ic_cash_map).mutate();
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            Canvas canvas = new Canvas(bitmap);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint);
            paint.setColor(screen.green);
            canvas.drawCircle(size / 2f, size / 2f, size / 2f - screen.dp(2), paint);
            int inset = screen.dp(8);
            icon.setBounds(inset, inset, size - inset, size - inset);
            icon.setTint(Color.WHITE);
            icon.draw(canvas);
            pinIcon = IconFactory.getInstance(this).fromBitmap(bitmap);
        }
        return pinIcon;
    }

    static LatLng point(TransactionLocation value) {
        return new LatLng(value.latitude, value.longitude);
    }

    static CameraPosition camera(LatLng target, double zoom) {
        return new CameraPosition.Builder().target(target).zoom(zoom).build();
    }

    abstract void onMapReady();

    abstract void onTilesReady();

    abstract void onCurrentLocation(LatLng location);

    abstract void onLocationStatus(int message);

    void requestCurrentLocation() {
        if (hasLocationPermission()) findLocation();
        else permission.launch(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION});
    }

    private boolean hasFineLocation() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasLocationPermission() {
        return hasFineLocation() || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressLint("MissingPermission")
    private void findLocation() {
        cancelLocation();
        onLocationStatus(R.string.cash_map_locating);
        LocationManager manager = getSystemService(LocationManager.class);
        if (manager == null || !LocationManagerCompat.isLocationEnabled(manager)) {
            finishLocation(null);
            return;
        }
        List<String> providers = manager.getProviders(true);
        long attempt = locationAttempt;
        for (String provider : providers) {
            if (!provider.equals("fused") && !provider.equals(LocationManager.NETWORK_PROVIDER)
                    && !(provider.equals(LocationManager.GPS_PROVIDER) && hasFineLocation())) continue;
            CancellationSignal signal = new CancellationSignal();
            try {
                locationRequests.add(signal);
                LocationManagerCompat.getCurrentLocation(manager, provider, signal,
                        ContextCompat.getMainExecutor(this), location -> {
                            if (attempt != locationAttempt) return;
                            if (location != null && TransactionLocation.valid(
                                    location.getLatitude(), location.getLongitude())) {
                                finishLocation(new LatLng(location.getLatitude(), location.getLongitude()));
                            } else {
                                locationRequests.remove(signal);
                                if (locationRequests.isEmpty()) finishLocation(null);
                            }
                        });
            } catch (IllegalArgumentException | SecurityException error) {
                locationRequests.remove(signal);
                signal.cancel();
            }
        }
        if (locationRequests.isEmpty()) finishLocation(null);
        else main.postDelayed(locationTimeout, 12_000);
    }

    void cancelLocation() {
        locationAttempt++;
        main.removeCallbacks(locationTimeout);
        for (CancellationSignal signal : locationRequests) signal.cancel();
        locationRequests.clear();
    }

    private void finishLocation(LatLng fix) {
        cancelLocation();
        onLocationStatus(fix == null ? R.string.cash_map_location_unavailable : 0);
        if (fix != null) onCurrentLocation(fix);
    }

    @Override protected void onStart() {
        super.onStart();
        if (mapView == null || mapFrame == null) return;
        mapActive = true;
        TILE_ERRORS.add(tileError);
        if (connectivity != null) connectivity.registerDefaultNetworkCallback(networkCallback);
        if (isMapVisible() && !hasNetwork()) showMapStatus(true);
        mapView.onStart();
    }

    @Override protected void onResume() {
        super.onResume();
        if (mapView != null) mapView.onResume();
    }

    @Override protected void onPause() {
        if (mapView != null) mapView.onPause();
        super.onPause();
    }

    @Override protected void onStop() {
        if (mapView != null) {
            mapActive = false;
            TILE_ERRORS.remove(tileError);
            if (connectivity != null) connectivity.unregisterNetworkCallback(networkCallback);
            if (!locationRequests.isEmpty()) {
                cancelLocation();
                onLocationStatus(0);
            }
            mapView.onStop();
        }
        super.onStop();
    }

    @Override protected void onDestroy() {
        if (mapView != null) mapView.onDestroy();
        super.onDestroy();
    }

    @Override public void onLowMemory() {
        super.onLowMemory();
        if (mapView != null) mapView.onLowMemory();
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (mapView != null) {
            Bundle viewState = new Bundle();
            mapView.onSaveInstanceState(viewState);
            outState.putBundle(VIEW_STATE, viewState);
        }
    }
}
