package com.mii.netswitch;

/** Mutable result of one cell info read. */
public final class CellData {
    public static final int UNKNOWN_DBM = Integer.MIN_VALUE;
    public static final double UNKNOWN_DB = Double.NaN;

    public String netLabel = "\u2014";
    public String tech = "";
    public String operator = "";
    public String metric = "";
    public String snrName = "";
    public String band = "";
    public String mcc = "";
    public String mnc = "";
    public String error = "";

    public int dbm = UNKNOWN_DBM;
    public double snrDb = UNKNOWN_DB;

    // Raw values shown by the system Phone info screen (All Cell Measurement Info).
    public int rsrpDb = UNKNOWN_DBM;
    public double rsrqDb = UNKNOWN_DB;
    public int ta = -1;
    public int tac = -1;
    public long cid = -1;

    public int level = -1;
    public int pci = -1;
    public long arfcn = -1;
    public boolean registered = false;
}
