package com.mii.netswitch;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.PowerManager;
import android.telephony.TelephonyCallback;
import android.telephony.TelephonyManager;

/** Background service: samples traffic and cell data every second and updates all views. */
public class MonitorService extends Service {
    public static final String ACTION_START = "com.mii.netswitch.ACTION_START";
    public static final String ACTION_STOP = "com.mii.netswitch.ACTION_STOP";

    private static final String CHANNEL_ID = "monitor";
    private static final int NOTIF_ID = 1001;
    private static final long TICK_MS = 1000;

    private HandlerThread loopThread;
    private Handler handler;
    private volatile boolean running;
    private TrafficSampler sampler;
    private OverlayController overlay;
    private Prefs prefs;
    private Object radioListener;
    private volatile int overrideType = 0;

    public static void start(Context ctx) {
        new Prefs(ctx).setServiceWanted(true);
        Intent i = new Intent(ctx, MonitorService.class).setAction(ACTION_START);
        try {
            ctx.startForegroundService(i);
        } catch (Throwable ignored) { }
    }

    public static void stop(Context ctx) {
        new Prefs(ctx).setServiceWanted(false);
        try {
            ctx.stopService(new Intent(ctx, MonitorService.class));
        } catch (Throwable ignored) { }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        prefs = new Prefs(this);
        sampler = new TrafficSampler();
        overlay = new OverlayController(this);
        loopThread = new HandlerThread("net-monitor");
        loopThread.start();
        handler = new Handler(loopThread.getLooper());
        createChannel();
        registerRadio();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;
        if (ACTION_STOP.equals(action)) {
            stopSelf();
            return START_NOT_STICKY;
        }

        startInForeground(MonitorState.current);

        if (!running) {
            running = true;
            handler.post(tick);
        }
        if (prefs.overlayEnabled() && !overlay.isShowing()) overlay.show();
        return START_STICKY;
    }

    private void startInForeground(Snapshot s) {
        try {
            Notification n = buildNotification(s);
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(NOTIF_ID, n);
            }
        } catch (Throwable ignored) { }
    }

    private void createChannel() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID,
                    getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW);
            ch.setDescription(getString(R.string.channel_desc));
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        } catch (Throwable ignored) { }
    }

    private void registerRadio() {
        if (Build.VERSION.SDK_INT < 31) return;
        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) return;
        try {
            TelephonyManager tm = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
            if (tm == null) return;
            RadioDisplayListener l = new RadioDisplayListener(value -> overrideType = value);
            tm.registerTelephonyCallback(getMainExecutor(), l);
            radioListener = l;
        } catch (Throwable t) {
            radioListener = null;
        }
    }

    private void unregisterRadio() {
        if (Build.VERSION.SDK_INT < 31 || radioListener == null) return;
        try {
            TelephonyManager tm = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
            if (tm != null) tm.unregisterTelephonyCallback((TelephonyCallback) radioListener);
        } catch (Throwable ignored) { }
        radioListener = null;
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            try {
                sampleOnce();
            } catch (Throwable ignored) { }
            if (running) handler.postDelayed(this, TICK_MS);
        }
    };

    private void sampleOnce() {
        long[] sp = sampler.sample();
        CellData cell = CellReader.read(this);
        if (overrideType >= 3) cell.netLabel = "5G";   // 5G non-standalone display override
        Snapshot s = Snapshot.from(sp[0], sp[1], cell);
        MonitorState.current = s;

        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTIF_ID, buildNotification(s));
        } catch (Throwable ignored) { }

        if (prefs.overlayEnabled()) {
            if (!overlay.isShowing()) overlay.show();
            overlay.update(s);
        } else if (overlay.isShowing()) {
            overlay.hide();
        }

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        boolean screenOn = pm == null || pm.isInteractive();
        if (screenOn) SpeedWidgetProvider.updateAll(this, s);
    }

    private Notification buildNotification(Snapshot s) {
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String title = s.netLabel + "  \u2193 " + Fmt.speed(s.rxBps) + "  \u2191 " + Fmt.speed(s.txBps);
        String text = s.operator.isEmpty() ? Fmt.signalLine(s) : s.operator + " \u00b7 " + Fmt.signalLine(s);

        Notification.Builder b = new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_speed)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(open)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setCategory(Notification.CATEGORY_SERVICE)
                .setVisibility(Notification.VISIBILITY_PUBLIC);
        if (Build.VERSION.SDK_INT >= 31) {
            b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        }
        return b.build();
    }

    @Override
    public void onDestroy() {
        running = false;
        if (handler != null) handler.removeCallbacksAndMessages(null);
        if (loopThread != null) loopThread.quitSafely();
        if (overlay != null) overlay.hide();
        unregisterRadio();
        try {
            stopForeground(STOP_FOREGROUND_REMOVE);
        } catch (Throwable ignored) { }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
