package com.mii.netswitch;

/** One complete measurement: traffic speed and cell data. */
public final class Snapshot {
    private static final int UNAVAILABLE = Integer.MAX_VALUE;

    public final long rxBps;
    public final long txBps;
    public final String netLabel;
    public final String tech;
    public final String operator;
    public final String metric;
    public final String snrName;
    public final String band;
    public final String mcc;
    public final String mnc;
    public final int dbm;
    public final double snrDb;
    public final int rsrpDb;
    public final double rsrqDb;
    public final int ta;
    public final int tac;
    public final long cid;
    public final int level;
    public final int pci;
    public final long arfcn;
    public final boolean registered;
    public final boolean hasCell;

    private Snapshot(long rxBps, long txBps, CellData c) {
        this.rxBps = rxBps;
        this.txBps = txBps;
        this.netLabel = c.netLabel;
        this.tech = c.tech;
        this.operator = c.operator;
        this.metric = c.metric;
        this.snrName = c.snrName;
        this.band = c.band;
        this.mcc = c.mcc;
        this.mnc = c.mnc;
        this.dbm = c.dbm;
        this.snrDb = c.snrDb;
        this.rsrpDb = c.rsrpDb;
        this.rsrqDb = c.rsrqDb;
        this.ta = c.ta;
        this.tac = c.tac;
        this.cid = c.cid;
        this.level = c.level;
        this.pci = c.pci;
        this.arfcn = c.arfcn;
        this.registered = c.registered;
        this.hasCell = c.dbm != CellData.UNKNOWN_DBM && c.dbm != UNAVAILABLE && c.dbm != 0;
    }

    public static Snapshot from(long rxBps, long txBps, CellData c) {
        return new Snapshot(rxBps, txBps, c);
    }

    public static Snapshot empty() {
        return new Snapshot(0, 0, new CellData());
    }
}
