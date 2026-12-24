package com.mii.netswitch;

import android.content.Context;
import android.content.SharedPreferences;

/** Simple settings storage. */
public final class Prefs {
    private final SharedPreferences sp;

    public Prefs(Context c) {
        sp = c.getApplicationContext().getSharedPreferences("net_informant", Context.MODE_PRIVATE);
    }

    public boolean serviceWanted() {
        return sp.getBoolean("service_wanted", false);
    }

    public void setServiceWanted(boolean v) {
        sp.edit().putBoolean("service_wanted", v).apply();
    }

    public boolean overlayEnabled() {
        return sp.getBoolean("overlay_enabled", false);
    }

    public void setOverlayEnabled(boolean v) {
        sp.edit().putBoolean("overlay_enabled", v).apply();
    }

    public boolean overlayRight() {
        return sp.getBoolean("overlay_right", true);
    }

    public void setOverlayRight(boolean v) {
        sp.edit().putBoolean("overlay_right", v).apply();
    }

    public int overlayOffsetDp() {
        return sp.getInt("overlay_offset_dp", 0);
    }

    public void setOverlayOffsetDp(int dp) {
        sp.edit().putInt("overlay_offset_dp", dp).apply();
    }
}
