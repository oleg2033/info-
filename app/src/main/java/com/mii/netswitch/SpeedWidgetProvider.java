package com.mii.netswitch;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/** Home screen widget: net type, speed and cell data. Info only, no mode switch. */
public class SpeedWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        Snapshot s = MonitorState.current;
        for (int id : appWidgetIds) {
            appWidgetManager.updateAppWidget(id, build(context, s));
        }
        MonitorService.start(context);
    }

    @Override
    public void onEnabled(Context context) {
        MonitorService.start(context);
    }

    /** Called by the service on every tick. */
    public static void updateAll(Context context, Snapshot s) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(context, SpeedWidgetProvider.class));
        if (ids == null || ids.length == 0) return;
        RemoteViews rv = build(context, s);
        for (int id : ids) mgr.updateAppWidget(id, rv);
    }

    private static RemoteViews build(Context ctx, Snapshot s) {
        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_speed);
        rv.setTextViewText(R.id.widgetNet, s.netLabel);
        rv.setTextViewText(R.id.widgetOperator, s.operator.isEmpty() ? "\u2014" : s.operator);
        rv.setTextViewText(R.id.widgetSpeed,
                "\u2193 " + Fmt.speedShort(s.rxBps) + "/s   \u2191 " + Fmt.speedShort(s.txBps) + "/s");
        rv.setTextViewText(R.id.widgetSignal, Fmt.signalLine(s));
        rv.setTextViewText(R.id.widgetMeasure, Fmt.measureLine(s));
        rv.setTextViewText(R.id.widgetCell, Fmt.towerLine(s));

        Intent open = new Intent(ctx, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent openPi = PendingIntent.getActivity(ctx, 111, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.widgetOpen, openPi);
        rv.setOnClickPendingIntent(R.id.widgetNet, openPi);
        return rv;
    }
}
