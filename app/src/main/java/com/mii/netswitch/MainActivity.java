package com.mii.netswitch;

import android.Manifest;
import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Button;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int REQ_PERMS = 10;
    private static final String[] RUNTIME_PERMS = {
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS
    };

    private Prefs prefs;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private TextView tvNet;
    private TextView tvOperator;
    private TextView tvDown;
    private TextView tvUp;
    private TextView tvSignal;
    private TextView tvMeasure;
    private TextView tvCell;
    private TextView tvPermPhone;
    private TextView tvPermNotif;
    private TextView tvPermOverlay;
    private TextView tvOffset;
    private Button btnGrantPerms;
    private Button btnOverlayPerms;
    private Button btnSide;
    private Button btnOffsetDown;
    private Button btnOffsetUp;
    private Button btnAddWidget;
    private Switch switchOverlay;
    private Switch switchService;

    private boolean updatingSwitches = false;

    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            updateUi();
            ui.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        prefs = new Prefs(this);

        tvNet = findViewById(R.id.tvNet);
        tvOperator = findViewById(R.id.tvOperator);
        tvDown = findViewById(R.id.tvDown);
        tvUp = findViewById(R.id.tvUp);
        tvSignal = findViewById(R.id.tvSignal);
        tvMeasure = findViewById(R.id.tvMeasure);
        tvCell = findViewById(R.id.tvCell);
        tvPermPhone = findViewById(R.id.tvPermPhone);
        tvPermNotif = findViewById(R.id.tvPermNotif);
        tvPermOverlay = findViewById(R.id.tvPermOverlay);
        tvOffset = findViewById(R.id.tvOffset);
        btnGrantPerms = findViewById(R.id.btnGrantPerms);
        btnOverlayPerms = findViewById(R.id.btnOverlayPerms);
        btnSide = findViewById(R.id.btnSide);
        btnOffsetDown = findViewById(R.id.btnOffsetDown);
        btnOffsetUp = findViewById(R.id.btnOffsetUp);
        btnAddWidget = findViewById(R.id.btnAddWidget);
        switchOverlay = findViewById(R.id.switchOverlay);
        switchService = findViewById(R.id.switchService);

        btnGrantPerms.setOnClickListener(v -> requestPermissions(RUNTIME_PERMS, REQ_PERMS));
        btnOverlayPerms.setOnClickListener(v -> openOverlaySettings());
        btnAddWidget.setOnClickListener(v -> addWidget());

        switchOverlay.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (updatingSwitches) return;
            if (isChecked && !Settings.canDrawOverlays(this)) {
                setSwitch(switchOverlay, false);
                Toast.makeText(this, R.string.overlay_perm_needed, Toast.LENGTH_SHORT).show();
                openOverlaySettings();
                return;
            }
            prefs.setOverlayEnabled(isChecked);
            if (isChecked) MonitorService.start(this);
        });

        btnSide.setOnClickListener(v -> {
            prefs.setOverlayRight(!prefs.overlayRight());
            updateOverlayControls();
        });
        btnOffsetDown.setOnClickListener(v -> {
            prefs.setOverlayOffsetDp(Math.max(0, prefs.overlayOffsetDp() - 4));
            updateOverlayControls();
        });
        btnOffsetUp.setOnClickListener(v -> {
            prefs.setOverlayOffsetDp(Math.min(120, prefs.overlayOffsetDp() + 4));
            updateOverlayControls();
        });

        switchService.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (updatingSwitches) return;
            if (isChecked) MonitorService.start(this);
            else MonitorService.stop(this);
        });

        updateOverlayControls();

        // Start monitoring as soon as the screen is open.
        if (!prefs.overlayEnabled() || Settings.canDrawOverlays(this)) {
            MonitorService.start(this);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        ui.post(refresh);
    }

    @Override
    protected void onPause() {
        super.onPause();
        ui.removeCallbacks(refresh);
    }

    private void updateUi() {
        Snapshot s = MonitorState.current;
        tvNet.setText(s.netLabel);
        tvOperator.setText(s.operator.isEmpty() ? getString(R.string.no_data) : s.operator);
        tvDown.setText(getString(R.string.speed_down, Fmt.speed(s.rxBps)));
        tvUp.setText(getString(R.string.speed_up, Fmt.speed(s.txBps)));
        tvSignal.setText(s.hasCell ? Fmt.signalLine(s) : getString(R.string.signal_unknown));
        tvMeasure.setText(Fmt.measureLine(s));
        tvCell.setText(Fmt.towerLine(s));

        boolean phoneLoc = granted(Manifest.permission.READ_PHONE_STATE)
                && granted(Manifest.permission.ACCESS_FINE_LOCATION);
        boolean notif = Build.VERSION.SDK_INT < 33 || granted(Manifest.permission.POST_NOTIFICATIONS);
        boolean overlayPerm = Settings.canDrawOverlays(this);

        tvPermPhone.setText(getString(R.string.perm_phone_location) + ": "
                + getString(phoneLoc ? R.string.perm_yes : R.string.perm_no));
        tvPermNotif.setText(getString(R.string.perm_notifications) + ": "
                + getString(notif ? R.string.perm_yes : R.string.perm_no));
        tvPermOverlay.setText(getString(R.string.perm_overlay) + ": "
                + getString(overlayPerm ? R.string.perm_yes : R.string.perm_no));

        setSwitch(switchOverlay, prefs.overlayEnabled() && overlayPerm);
        setSwitch(switchService, prefs.serviceWanted());
        updateOverlayControls();
    }

    private void updateOverlayControls() {
        btnSide.setText(prefs.overlayRight() ? R.string.side_right : R.string.side_left);
        tvOffset.setText(getString(R.string.offset_fmt, prefs.overlayOffsetDp()));
    }

    private boolean granted(String permission) {
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private void setSwitch(Switch sw, boolean value) {
        if (sw.isChecked() == value) return;
        updatingSwitches = true;
        sw.setChecked(value);
        updatingSwitches = false;
    }

    private void openOverlaySettings() {
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
        } catch (Throwable t) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
            } catch (Throwable ignored) { }
        }
    }

    private void addWidget() {
        AppWidgetManager mgr = AppWidgetManager.getInstance(this);
        ComponentName cn = new ComponentName(this, SpeedWidgetProvider.class);
        if (mgr.isRequestPinAppWidgetSupported()) {
            boolean ok = mgr.requestPinAppWidget(cn, null, null);
            Toast.makeText(this, ok ? R.string.widget_pin_requested : R.string.widget_pin_unsupported,
                    Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, R.string.widget_pin_unsupported, Toast.LENGTH_LONG).show();
        }
    }

}
