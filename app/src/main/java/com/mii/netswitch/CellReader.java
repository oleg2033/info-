package com.mii.netswitch;

import android.content.Context;
import android.os.Build;
import android.telephony.CellIdentityGsm;
import android.telephony.CellIdentityLte;
import android.telephony.CellIdentityWcdma;
import android.telephony.CellInfo;
import android.telephony.CellInfoGsm;
import android.telephony.CellInfoLte;
import android.telephony.CellInfoWcdma;
import android.telephony.CellSignalStrengthGsm;
import android.telephony.CellSignalStrengthLte;
import android.telephony.CellSignalStrengthWcdma;
import android.telephony.TelephonyManager;

import java.util.List;

/**
 * Reads network type, signal level and cell data from the serving cell.
 * Uses the same source as the system "Phone info" screen:
 * TelephonyManager.getAllCellInfo() (All Cell Measurement Info).
 */
public final class CellReader {
    private static final int UNAVAILABLE = Integer.MAX_VALUE;

    private CellReader() { }

    public static CellData read(Context ctx) {
        CellData d = new CellData();
        TelephonyManager tm = (TelephonyManager) ctx.getSystemService(Context.TELEPHONY_SERVICE);
        if (tm == null) {
            d.error = "no telephony service";
            return d;
        }

        try {
            String op = tm.getNetworkOperatorName();
            if (op != null && !op.isEmpty()) d.operator = op;
        } catch (SecurityException ignored) { }

        try {
            String label = labelFromType(tm.getDataNetworkType());
            if (label == null) label = labelFromType(tm.getVoiceNetworkType());
            if (label != null) d.netLabel = label;
        } catch (SecurityException ignored) { }

        List<CellInfo> cells = null;
        try {
            cells = tm.getAllCellInfo();
        } catch (SecurityException e) {
            d.error = "permission";
        } catch (Throwable t) {
            d.error = t.getClass().getSimpleName();
        }
        if (cells == null || cells.isEmpty()) {
            if (d.error.isEmpty()) d.error = "no cell info";
            return d;
        }

        CellInfo best = pick(cells);
        if (best == null) return d;
        d.registered = best.isRegistered();

        try {
            if (best instanceof CellInfoLte) {
                readLte((CellInfoLte) best, d);
            } else if (best instanceof CellInfoWcdma) {
                readWcdma((CellInfoWcdma) best, d);
            } else if (best instanceof CellInfoGsm) {
                readGsm((CellInfoGsm) best, d);
            } else if (Build.VERSION.SDK_INT >= 29 && NrCellReader.isNr(best)) {
                NrCellReader.read(best, d);
            }
        } catch (Throwable ignored) { }

        if ("\u2014".equals(d.netLabel)) {
            String techLabel = labelFromTech(d.tech);
            if (techLabel != null) d.netLabel = techLabel;
        }
        return d;
    }

    private static CellInfo pick(List<CellInfo> cells) {
        CellInfo best = null;
        int bestScore = Integer.MIN_VALUE;
        for (CellInfo c : cells) {
            int score = 0;
            if (c.isRegistered()) score += 10;
            if (Build.VERSION.SDK_INT >= 30) {
                try {
                    if (c.getCellConnectionStatus() == CellInfo.CONNECTION_PRIMARY_SERVING) score += 5;
                } catch (Throwable ignored) { }
            }
            if (score > bestScore) {
                bestScore = score;
                best = c;
            }
        }
        return best;
    }

    private static void readLte(CellInfoLte ci, CellData d) {
        CellSignalStrengthLte s = ci.getCellSignalStrength();
        CellIdentityLte id = ci.getCellIdentity();
        d.tech = "LTE";
        d.metric = "RSRP";
        d.dbm = s.getDbm();
        d.level = s.getLevel();

        // Raw RSRP and RSRQ, the same values as in Phone info.
        int rsrp = s.getRsrp();
        if (rsrp == UNAVAILABLE || rsrp == 0) rsrp = s.getDbm();
        if (rsrp != UNAVAILABLE) d.rsrpDb = rsrp;

        int rsrq = s.getRsrq();
        if (rsrq != UNAVAILABLE) d.rsrqDb = rsrq / 10.0;

        int ta = s.getTimingAdvance();
        if (ta != UNAVAILABLE && ta >= 0) d.ta = ta;

        int snr = s.getRssnr();
        if (snr != UNAVAILABLE) {
            d.snrDb = snr / 10.0;
            d.snrName = "RSSNR";
        } else if (!Double.isNaN(d.rsrqDb)) {
            d.snrDb = d.rsrqDb;
            d.snrName = "RSRQ";
        }

        d.pci = id.getPci();
        int earfcn = id.getEarfcn();
        if (earfcn != UNAVAILABLE && earfcn > 0) d.arfcn = earfcn;

        int tac = id.getTac();
        if (tac != UNAVAILABLE && tac >= 0) d.tac = tac;
        int cellId = id.getCi();
        if (cellId != UNAVAILABLE && cellId >= 0) d.cid = cellId;
        readMccMnc(id.getMccString(), id.getMncString(), d);

        if (Build.VERSION.SDK_INT >= 30) {
            try {
                int[] bands = id.getBands();
                if (bands != null && bands.length > 0 && bands[0] > 0) d.band = "B" + bands[0];
            } catch (Throwable ignored) { }
        }
    }

    private static void readWcdma(CellInfoWcdma ci, CellData d) {
        CellSignalStrengthWcdma s = ci.getCellSignalStrength();
        CellIdentityWcdma id = ci.getCellIdentity();
        d.tech = "WCDMA";
        d.metric = "RSCP";
        d.dbm = s.getDbm();
        d.level = s.getLevel();

        int ecno = s.getEcNo();
        if (ecno != UNAVAILABLE && ecno <= 0 && ecno >= -300) {
            double v = ecno;
            if (v < -30) v = v / 10.0;   // some modems report 0.1 dB units
            d.snrDb = v;
            d.snrName = "Ec/Io";
        }

        d.pci = id.getPsc();
        int uarfcn = id.getUarfcn();
        if (uarfcn != UNAVAILABLE && uarfcn > 0) d.arfcn = uarfcn;

        int lac = id.getLac();
        if (lac != UNAVAILABLE && lac >= 0) d.tac = lac;
        int cid = id.getCid();
        if (cid != UNAVAILABLE && cid >= 0) d.cid = cid;
        readMccMnc(id.getMccString(), id.getMncString(), d);
    }

    private static void readGsm(CellInfoGsm ci, CellData d) {
        CellSignalStrengthGsm s = ci.getCellSignalStrength();
        CellIdentityGsm id = ci.getCellIdentity();
        d.tech = "GSM";
        d.metric = "RSSI";
        d.dbm = s.getDbm();
        d.level = s.getLevel();
        // GSM has no SNR value in the public API.
        int arfcn = id.getArfcn();
        if (arfcn != UNAVAILABLE && arfcn > 0) d.arfcn = arfcn;

        int lac = id.getLac();
        if (lac != UNAVAILABLE && lac >= 0) d.tac = lac;
        int cid = id.getCid();
        if (cid != UNAVAILABLE && cid >= 0) d.cid = cid;
        readMccMnc(id.getMccString(), id.getMncString(), d);
    }

    private static void readMccMnc(String mcc, String mnc, CellData d) {
        if (mcc != null && !mcc.isEmpty()) d.mcc = mcc;
        if (mnc != null && !mnc.isEmpty()) d.mnc = mnc;
    }

    public static String labelFromType(int type) {
        switch (type) {
            case TelephonyManager.NETWORK_TYPE_NR:
                return "5G";
            case TelephonyManager.NETWORK_TYPE_LTE:
                return "4G";
            case TelephonyManager.NETWORK_TYPE_HSPAP:
            case TelephonyManager.NETWORK_TYPE_HSPA:
            case TelephonyManager.NETWORK_TYPE_HSDPA:
            case TelephonyManager.NETWORK_TYPE_HSUPA:
            case TelephonyManager.NETWORK_TYPE_UMTS:
            case TelephonyManager.NETWORK_TYPE_EVDO_0:
            case TelephonyManager.NETWORK_TYPE_EVDO_A:
            case TelephonyManager.NETWORK_TYPE_EVDO_B:
            case TelephonyManager.NETWORK_TYPE_EHRPD:
            case TelephonyManager.NETWORK_TYPE_TD_SCDMA:
                return "3G";
            case TelephonyManager.NETWORK_TYPE_EDGE:
            case TelephonyManager.NETWORK_TYPE_GPRS:
            case TelephonyManager.NETWORK_TYPE_GSM:
            case TelephonyManager.NETWORK_TYPE_CDMA:
            case TelephonyManager.NETWORK_TYPE_1xRTT:
            case TelephonyManager.NETWORK_TYPE_IDEN:
                return "2G";
            default:
                return null;
        }
    }

    public static String labelFromTech(String tech) {
        if ("NR".equals(tech)) return "5G";
        if ("LTE".equals(tech)) return "4G";
        if ("WCDMA".equals(tech) || "HSPA".equals(tech) || "HSPAP".equals(tech) || "UMTS".equals(tech)) return "3G";
        if ("GSM".equals(tech)) return "2G";
        return null;
    }
}
