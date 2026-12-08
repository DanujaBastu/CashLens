package com.example.moneymanager;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.PointF;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import org.maplibre.android.annotations.MarkerOptions;
import org.maplibre.android.camera.CameraUpdate;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;
import org.maplibre.android.maps.Projection;

import java.io.File;
import java.math.BigInteger;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class SpendingMapActivity extends CashMapActivity {
    private final Map<LatLng, List<Transaction>> locations = new LinkedHashMap<>();
    private final SimpleDateFormat storageDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    private final SimpleDateFormat visibleDate = new SimpleDateFormat("d MMM yyyy", MainActivity.INDONESIAN);
    private final SimpleDateFormat monthKey = new SimpleDateFormat("yyyy-MM", Locale.US);
    private final SimpleDateFormat monthLabel = new SimpleDateFormat("MMMM yyyy", MainActivity.INDONESIAN);
    private final Calendar month = Calendar.getInstance();
    private String category = "";
    private String userId;
    private DBHelper db;
    private boolean tilesReady;
    private boolean fitOnLoad;
    private boolean locationMap;
    private LatLng selection;
    private LatLng pendingCenter;
    private TextView filterLabel;
    private TextView locationStatus;
    private TextView total;
    private TextView count;
    private MaterialButton locateButton;
    private LinearLayout summary;
    private LinearLayout selectionPanel;
    private LinearLayout empty;
    private Map<Long, String> walletNames = new HashMap<>();
    private int loadToken;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        CashScreen.disableTabTransitions(this);
        userId = SessionManager.getActiveUserId(this);
        if (userId == null) {
            startActivity(AuthActivity.intent(this, false, false));
            finish();
            return;
        }
        db = DBHelper.getInstance(this);
        if (state != null) {
            month.setTimeInMillis(state.getLong("month"));
            category = state.getString("category", "");
            selection = state.getParcelable("selection");
            locationMap = state.getBoolean("locationMap");
        }
        month.set(Calendar.DAY_OF_MONTH, 1);
        fitOnLoad = state == null || state.getBoolean("fit");
        screen = new CashScreen(this, getString(R.string.cash_map_title), this::finish, true);
        screen.navigation(R.id.navMap, this::navigate,
                () -> startActivity(new Intent(this, FormActivity.class)));
        setContentView(screen.root);
        attachMapCard(state, camera(INDONESIA, 4), () -> navigate(R.id.navHistory), 300);
        showMap(false);
        buildPanel();
        mapFrame.addOnLayoutChangeListener((view, left, top, right, bottom,
                oldLeft, oldTop, oldRight, oldBottom) -> {
            if (!tilesReady || right <= left || bottom <= top) return;
            if (fitOnLoad) mapFrame.post(this::fitPins);
            else updateArea();
        });
    }

    private void buildPanel() {
        screen.space(screen.body, 12);
        LinearLayout actions = screen.horizontal();
        actions.setBackgroundColor(getColor(R.color.cash_background));
        MaterialButton filter = createControlPill(
                getString(R.string.cash_map_filter), R.drawable.ic_cash_categories, this::showFilters);
        LinearLayout.LayoutParams filterLp = new LinearLayout.LayoutParams(0, CashScreen.WRAP, 1f);
        filterLp.setMarginEnd(screen.dp(10));
        actions.addView(filter, filterLp);

        locateButton = createControlPill(
                getString(R.string.cash_map_my_location), R.drawable.ic_cash_map, this::requestCurrentLocation);
        actions.addView(locateButton, new LinearLayout.LayoutParams(0, CashScreen.WRAP, 1f));
        screen.body.addView(actions, screen.size(CashScreen.MATCH, CashScreen.WRAP));

        screen.space(screen.body, 10);
        filterLabel = screen.text("", 13, screen.muted, true);
        screen.body.addView(filterLabel);
        locationStatus = screen.text("", 14, screen.muted, true);
        locationStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        screen.body.addView(locationStatus);
        onLocationStatus(0);
        screen.space(screen.body, 14);

        summary = screen.column();
        summary.setPadding(screen.dp(14), screen.dp(12), screen.dp(14), screen.dp(12));
        summary.setBackground(screen.shape(screen.mint, 12, 0));
        summary.addView(screen.heading(getString(R.string.cash_map_area), 16));
        total = screen.heading("", 24);
        summary.addView(total);
        count = screen.text("", 13, screen.muted, false);
        summary.addView(count);
        screen.body.addView(summary);
        selectionPanel = screen.column();
        screen.body.addView(selectionPanel);

        empty = screen.column();
        empty.setGravity(Gravity.CENTER_HORIZONTAL);
        empty.setPadding(screen.dp(20), screen.dp(26), screen.dp(20), screen.dp(20));
        empty.setBackground(screen.shape(screen.surface, 12, screen.outline));
        empty.addView(screen.icon(R.drawable.ic_cash_map), screen.size(36, 36));
        screen.space(empty, 10);
        TextView heading = screen.heading(getString(R.string.cash_map_empty_title), 20);
        heading.setGravity(Gravity.CENTER);
        empty.addView(heading);
        TextView message = screen.text(getString(R.string.cash_map_empty_body), 14, screen.muted, false);
        message.setGravity(Gravity.CENTER);
        empty.addView(message);
        screen.space(empty, 10);
        empty.addView(screen.button(getString(R.string.cash_map_view_history), true,
                () -> navigate(R.id.navHistory)));
        screen.body.addView(empty, screen.size(CashScreen.MATCH, CashScreen.WRAP));
    }

    private MaterialButton createControlPill(String label, int iconRes, Runnable action) {
        MaterialButton btn = screen.button(label, false, action);
        btn.setBackgroundTintList(ColorStateList.valueOf(Color.WHITE));
        btn.setTextColor(screen.green);
        btn.setStrokeColor(ColorStateList.valueOf(screen.outline));
        btn.setStrokeWidth(screen.dp(1));
        btn.setCornerRadius(screen.dp(14));
        btn.setIcon(screen.icon(iconRes).getDrawable());
        btn.setIconTint(ColorStateList.valueOf(screen.green));
        btn.setIconPadding(screen.dp(6));
        btn.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        return btn;
    }

    @Override protected void onResume() {
        super.onResume();
        userId = SessionManager.getActiveUserId(this);
        if (userId == null) {
            startActivity(AuthActivity.intent(this, false, false));
            finish();
            return;
        }
        AppLockHelper.enforceLock(this, userId, findViewById(android.R.id.content));
        refresh();
    }

    private void refresh() {
        final String activeUser = userId;
        final String targetMonth = monthKey.format(month.getTime());
        final String targetCategory = category;
        final int token = ++loadToken;
        String categoryLabel = targetCategory.isEmpty()
                ? getString(R.string.cash_map_all_categories) : targetCategory;
        filterLabel.setText(getString(R.string.cash_map_filter_value,
                monthLabel.format(month.getTime()), categoryLabel));
        AppExecutors.diskIO(() -> {
            List<Transaction> mapped = db.getMappedExpenses(activeUser, targetMonth);
            Map<Long, String> loadedWalletNames = db.getWalletNamesMap(activeUser);
            AppExecutors.mainThread(() -> {
                if (isFinishing() || isDestroyed() || token != loadToken) return;
                walletNames = loadedWalletNames;
                applyMappedExpenses(mapped, targetCategory);
            });
        });
    }

    private void applyMappedExpenses(List<Transaction> mapped, String targetCategory) {
        locations.clear();
        for (Transaction transaction : mapped) {
            if (!targetCategory.isEmpty()
                    && !targetCategory.equals(Transaction.displayCategory(transaction.category))) continue;
            LatLng point = new LatLng(transaction.latitude, transaction.longitude);
            locations.computeIfAbsent(point, key -> new ArrayList<>()).add(transaction);
        }
        if (!locations.containsKey(selection)) selection = null;
        boolean hasPins = !locations.isEmpty();
        showMap(hasPins || locationMap);
        empty.setVisibility(hasPins ? View.GONE : View.VISIBLE);
        summary.setVisibility(hasPins ? View.VISIBLE : View.GONE);
        selectionPanel.setVisibility(hasPins ? View.VISIBLE : View.GONE);
        updateSelection();
        if (tilesReady) renderPins();
        updateArea();
    }

    @Override void onMapReady() {
        map.addOnCameraIdleListener(this::updateArea);
        map.setOnMarkerClickListener(marker -> {
            selection = marker.getPosition();
            updateSelection();
            return true;
        });
        map.addOnMapClickListener(point -> {
            selection = null;
            updateSelection();
            return false;
        });
    }

    @Override void onTilesReady() {
        tilesReady = true;
        renderPins();
        if (pendingCenter != null) centerOnCurrentLocation();
    }

    private void renderPins() {
        map.clear();
        List<MarkerOptions> pins = new ArrayList<>();
        for (LatLng point : locations.keySet()) {
            pins.add(new MarkerOptions().position(point).icon(pinIcon()));
        }
        map.addMarkers(pins);
        if (fitOnLoad && !pins.isEmpty()) mapFrame.post(this::fitPins);
    }

    private void fitPins() {
        if (!fitOnLoad || locations.isEmpty() || isDestroyed() || mapFrame.getWidth() == 0) return;
        LatLng first = locations.keySet().iterator().next();
        CameraUpdate position = locations.size() == 1
                ? CameraUpdateFactory.newLatLngZoom(first, 15)
                : CameraUpdateFactory.newLatLngBounds(
                        new LatLngBounds.Builder().includes(new ArrayList<>(locations.keySet())).build(),
                        screen.dp(40));
        fitOnLoad = false;
        map.moveCamera(position);
        updateArea();
    }

    private void updateArea() {
        BigInteger amount = BigInteger.ZERO;
        int visible = 0;
        if (map != null && mapFrame.isShown()) {
            Projection projection = map.getProjection();
            for (Map.Entry<LatLng, List<Transaction>> entry : locations.entrySet()) {
                PointF point = projection.toScreenLocation(entry.getKey());
                if (point.x < 0 || point.x > mapFrame.getWidth()
                        || point.y < 0 || point.y > mapFrame.getHeight()) continue;
                visible += entry.getValue().size();
                amount = amount.add(totalFor(entry.getValue()));
            }
        }
        total.setText(Transaction.rupiah(amount));
        count.setText(getResources().getQuantityString(R.plurals.cash_map_area_count, visible, visible));
    }

    private void updateSelection() {
        selectionPanel.removeAllViews();
        if (locations.isEmpty()) return;
        screen.space(selectionPanel, 14);
        selectionPanel.addView(screen.heading(getString(R.string.cash_map_transaction_locations), 16));
        screen.space(selectionPanel, 6);
        List<Transaction> group = locations.get(selection);
        if (group == null) {
            selectionPanel.addView(screen.text(getString(R.string.cash_map_tap_pin), 14, screen.muted, false));
            selectionPanel.addView(screen.button(getString(R.string.cash_map_pick_transaction_location), false,
                    this::chooseLocation));
            return;
        }
        Transaction first = group.get(0);
        String detail = group.size() == 1 ? dateAndAmount(first)
                : groupDetails(group);
        selectionPanel.addView(screen.row(placeName(group), detail, R.drawable.ic_cash_map,
                () -> openGroup(group)));
    }

    private void chooseLocation() {
        List<LatLng> points = new ArrayList<>(locations.keySet());
        String[] labels = new String[points.size()];
        for (int i = 0; i < points.size(); i++) {
            List<Transaction> group = locations.get(points.get(i));
            labels[i] = getString(R.string.cash_map_pin_list_item, placeName(group), groupDetails(group));
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.cash_map_transaction_locations)
                .setItems(labels, (dialog, index) -> {
                    selection = points.get(index);
                    if (map != null) {
                        fitOnLoad = false;
                        map.animateCamera(CameraUpdateFactory.newLatLngZoom(selection, 15));
                    }
                    updateSelection();
                })
                .setNegativeButton(R.string.cash_map_cancel, null)
                .show();
    }

    private String placeName(List<Transaction> group) {
        for (Transaction transaction : group) {
            if (transaction.location != null && !transaction.location.trim().isEmpty()) {
                return transaction.location;
            }
        }
        return getString(R.string.cash_map_unnamed_place);
    }

    private String dateAndAmount(Transaction transaction) {
        String date = transaction.date;
        try {
            date = visibleDate.format(storageDate.parse(date));
        } catch (ParseException ignored) {
            // Use the stored date if it does not match the display formatter.
        }
        return getString(R.string.cash_map_date_amount, Transaction.rupiah(transaction.amount), date);
    }

    private BigInteger totalFor(List<Transaction> group) {
        BigInteger amount = BigInteger.ZERO;
        for (Transaction transaction : group) amount = amount.add(BigInteger.valueOf(transaction.amount));
        return amount;
    }

    private String groupDetails(List<Transaction> group) {
        return getResources().getQuantityString(R.plurals.cash_map_location_count,
                group.size(), group.size(), Transaction.rupiah(totalFor(group)));
    }

    private void openGroup(List<Transaction> group) {
        if (group.size() == 1) {
            openTransaction(group.get(0));
            return;
        }
        String[] labels = new String[group.size()];
        for (int i = 0; i < group.size(); i++) {
            Transaction transaction = group.get(i);
            String title = transaction.title;
            if (title == null || title.trim().isEmpty()) title = getString(R.string.cash_map_transaction);
            labels[i] = getString(R.string.cash_map_pin_list_item, title, dateAndAmount(transaction));
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(placeName(group))
                .setItems(labels, (dialog, index) -> openTransaction(group.get(index)))
                .setNegativeButton(R.string.cash_map_cancel, null)
                .show();
    }

    private void openTransaction(Transaction transaction) {
        TransactionDetailSheet.show(this, transaction, walletNames, new TransactionDetailSheet.Listener() {
            @Override
            public void onEdit(Transaction target) {
                startActivity(new Intent(SpendingMapActivity.this, FormActivity.class)
                        .putExtra("id", target.id));
            }

            @Override
            public void onDelete(Transaction target) {
                deleteTransaction(target);
            }
        });
    }

    private void deleteTransaction(Transaction transaction) {
        if (userId == null || transaction == null) return;
        final String activeUser = userId;
        final long deleteId = transaction.id;
        final String photoPath = transaction.photoPath;
        AppExecutors.diskIO(() -> {
            boolean ok = db.delete(activeUser, deleteId) == 1;
            if (ok && photoPath != null && !photoPath.trim().isEmpty()) {
                new File(photoPath).delete();
            }
            AppExecutors.mainThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (ok) {
                    refresh();
                    Snackbar.make(screen.root, "Transaksi dihapus", Snackbar.LENGTH_SHORT).show();
                } else {
                    Snackbar.make(screen.root, "Transaksi gagal dihapus", Snackbar.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void showFilters() {
        Calendar draftMonth = (Calendar) month.clone();
        String[] categories = new String[Transaction.CATEGORIES.length + 1];
        categories[0] = getString(R.string.cash_map_all_categories);
        System.arraycopy(Transaction.CATEGORIES, 0, categories, 1, Transaction.CATEGORIES.length);
        int[] selectedCategory = {0};
        for (int i = 1; i < categories.length; i++) {
            if (categories[i].equals(category)) selectedCategory[0] = i;
        }
        LinearLayout fields = screen.column();
        fields.setPadding(screen.dp(24), screen.dp(8), screen.dp(24), 0);
        fields.addView(screen.text(getString(R.string.cash_map_month), 14, screen.muted, true));
        LinearLayout monthRow = screen.horizontal();
        TextView monthText = screen.text(monthLabel.format(draftMonth.getTime()), 16, screen.ink, true);
        monthText.setGravity(Gravity.CENTER);
        MaterialButton previous = screen.button("‹", false, () -> {
            draftMonth.add(Calendar.MONTH, -1);
            monthText.setText(monthLabel.format(draftMonth.getTime()));
        });
        previous.setContentDescription(getString(R.string.cash_map_previous_month));
        MaterialButton next = screen.button("›", false, () -> {
            draftMonth.add(Calendar.MONTH, 1);
            monthText.setText(monthLabel.format(draftMonth.getTime()));
        });
        next.setContentDescription(getString(R.string.cash_map_next_month));
        monthRow.addView(previous, screen.size(52, 48));
        monthRow.addView(monthText, new LinearLayout.LayoutParams(0, CashScreen.WRAP, 1f));
        monthRow.addView(next, screen.size(52, 48));
        fields.addView(monthRow);
        screen.space(fields, 8);
        fields.addView(screen.text(getString(R.string.cash_map_category), 14, screen.muted, true));
        TextView categoryText = screen.text(categories[selectedCategory[0]], 16, screen.green, true);
        categoryText.setGravity(Gravity.CENTER_VERTICAL);
        categoryText.setPadding(screen.dp(12), 0, screen.dp(12), 0);
        categoryText.setBackground(screen.clickable(screen.surface, 8, screen.outline));
        categoryText.setFocusable(true);
        categoryText.setOnClickListener(view -> new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.cash_map_category)
                .setSingleChoiceItems(categories, selectedCategory[0], (dialog, index) -> {
                    selectedCategory[0] = index;
                    categoryText.setText(categories[index]);
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.cash_map_cancel, null)
                .show());
        fields.addView(categoryText, screen.size(CashScreen.MATCH, 48));
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.cash_map_filter)
                .setView(fields)
                .setNegativeButton(R.string.cash_map_cancel, null)
                .setPositiveButton(R.string.cash_map_apply, (dialog, button) -> {
                    month.setTimeInMillis(draftMonth.getTimeInMillis());
                    category = selectedCategory[0] == 0 ? "" : categories[selectedCategory[0]];
                    selection = null;
                    locationMap = false;
                    fitOnLoad = true;
                    refresh();
                })
                .show();
    }

    @Override void onCurrentLocation(LatLng location) {
        pendingCenter = location;
        locationMap = true;
        fitOnLoad = false;
        showMap(true);
        if (map != null && tilesReady) centerOnCurrentLocation();
    }

    private void centerOnCurrentLocation() {
        map.animateCamera(CameraUpdateFactory.newLatLngZoom(pendingCenter, 15));
        pendingCenter = null;
    }

    @Override void onLocationStatus(int message) {
        locateButton.setEnabled(message != R.string.cash_map_locating);
        locationStatus.setVisibility(message == 0 ? View.GONE : View.VISIBLE);
        if (message != 0) locationStatus.setText(message);
    }

    private boolean navigate(int id) {
        if (id == R.id.navMap) return true;
        if (id == R.id.navInsight) {
            CashScreen.switchTab(this, new Intent(this, AnalysisActivity.class));
        } else {
            CashScreen.switchTab(this, new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(MainActivity.EXTRA_INSIGHT_DESTINATION, id));
        }
        finish();
        return false;
    }

    @Override
    public void finish() {
        super.finish();
        CashScreen.disableCloseTransition(this);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putLong("month", month.getTimeInMillis());
        state.putString("category", category);
        state.putParcelable("selection", selection);
        state.putBoolean("fit", fitOnLoad);
        state.putBoolean("locationMap", locationMap);
    }
}
