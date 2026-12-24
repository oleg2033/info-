package com.mii.netswitch;

import android.os.Build;
import android.telephony.CellIdentityNr;
import android.telephony.CellInfo;
import android.telephony.CellInfoNr;
import android.telephony.CellSignalStrengthNr;

/** Reads 5G NR cell data. Loaded only on Android 10 and newer. */
final class NrCellReader {
    private static final int UNAVAILABLE = Integer.MAX_VALUE;

    private NrCellReader() { }

    static boolean isNr(CellInfo ci) {
        return ci instanceof CellInfoNr;
    }

    static void read(CellInfo ci, CellData d) {
        CellInfoNr nr = (CellInfoNr) ci;
        CellSignalStrengthNr s = (CellSignalStrengthNr) nr.getCellSignalStrength();
        CellIdentityNr id = (CellIdentityNr) nr.getCellIdentity();

        d.tech = "NR";
        d.metric = "SS-RSRP";
        int rsrp = s.getSsRsrp();
        if (rsrp == UNAVAILABLE || rsrp == 0) rsrp = s.getDbm();
        d.dbm = rsrp;
        d.rsrpDb = rsrp;
        d.level = s.getLevel();

        int rsrq = s.getSsRsrq();
        if (rsrq != UNAVAILABLE && rsrq != 0) d.rsrqDb = rsrq / 2.0;   // 0.5 dB steps

        int sinr = s.getSsSinr();
        if (sinr != UNAVAILABLE) {
            d.snrDb = sinr / 10.0;
            d.snrName = "SS-SINR";
        }

        d.pci = id.getPci();
        long nrarfcn = id.getNrarfcn();
        if (nrarfcn > 0 && nrarfcn != Long.MAX_VALUE) d.arfcn = nrarfcn;

        int tac = id.getTac();
        if (tac != UNAVAILABLE && tac >= 0) d.tac = tac;
        long nci = id.getNci();
        if (nci != Long.MAX_VALUE && nci >= 0) d.cid = nci;
        String mcc = id.getMccString();
        String mnc = id.getMncString();
        if (mcc != null && !mcc.isEmpty()) d.mcc = mcc;
        if (mnc != null && !mnc.isEmpty()) d.mnc = mnc;

        if (Build.VERSION.SDK_INT >= 30) {
            try {
                int[] bands = id.getBands();
                if (bands != null && bands.length > 0 && bands[0] > 0) d.band = "n" + bands[0];
            } catch (Throwable ignored) { }
        }
    }
}
