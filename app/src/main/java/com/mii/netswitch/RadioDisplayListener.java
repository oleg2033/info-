package com.mii.netswitch;

import android.telephony.TelephonyCallback;
import android.telephony.TelephonyDisplayInfo;

/** Reports the display override type (for example 5G non-standalone) on Android 12+. */
class RadioDisplayListener extends TelephonyCallback implements TelephonyCallback.DisplayInfoListener {

    interface Callback {
        void onOverride(int overrideType);
    }

    private final Callback callback;

    RadioDisplayListener(Callback callback) {
        this.callback = callback;
    }

    @Override
    public void onDisplayInfoChanged(TelephonyDisplayInfo info) {
        callback.onOverride(info.getOverrideNetworkType());
    }
}
