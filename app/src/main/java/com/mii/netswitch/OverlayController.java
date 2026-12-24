package com.mii.netswitch;

import android.content.Context;
import android.graphics.PixelFormat;
import android.os.Build;
import android.provider.Settings;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

/** Floating one line overlay in the status bar area, near the clock. */
public final class OverlayController {
    private final Context ctx;
    private final WindowManager wm;
    private View view;
    private TextView text;
    private boolean appliedRight;
    private int appliedOffsetDp;

    public OverlayController(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        this.wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
    }

    public boolean isShowing() {
        return view != null;
    }

    public void show() {
        if (view != null || wm == null) return;
        if (!Settings.canDrawOverlays(ctx)) return;
        try {
            View v = LayoutInflater.from(ctx).inflate(R.layout.overlay_status, null);
            WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            applyPosition(p, new Prefs(ctx));
            wm.addView(v, p);
            view = v;
            text = v.findViewById(R.id.overlayText);
        } catch (Throwable t) {
            view = null;
            text = null;
        }
    }

    public void hide() {
        if (view == null) return;
        try {
            wm.removeView(view);
        } catch (Throwable ignored) { }
        view = null;
        text = null;
    }

    public void update(Snapshot s) {
        if (text == null || view == null) return;
        Prefs prefs = new Prefs(ctx);
        if (prefs.overlayRight() != appliedRight || prefs.overlayOffsetDp() != appliedOffsetDp) {
            try {
                WindowManager.LayoutParams p = (WindowManager.LayoutParams) view.getLayoutParams();
                applyPosition(p, prefs);
                wm.updateViewLayout(view, p);
            } catch (Throwable ignored) { }
        }
        String line = Fmt.overlayLine(s);
        if (!line.contentEquals(text.getText())) text.setText(line);
    }

    private void applyPosition(WindowManager.LayoutParams p, Prefs prefs) {
        appliedRight = prefs.overlayRight();
        appliedOffsetDp = prefs.overlayOffsetDp();
        p.gravity = Gravity.TOP | (appliedRight ? Gravity.END : Gravity.START);
        float density = ctx.getResources().getDisplayMetrics().density;
        p.x = Math.round(4 * density);
        p.y = Math.round(appliedOffsetDp * density);
        if (Build.VERSION.SDK_INT >= 28) {
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
    }
}
