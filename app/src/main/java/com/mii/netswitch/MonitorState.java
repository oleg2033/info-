package com.mii.netswitch;

/** Latest snapshot, shared between the service, the activity and the widget. */
public final class MonitorState {
    public static volatile Snapshot current = Snapshot.empty();

    private MonitorState() { }
}
