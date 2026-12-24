package com.mii.netswitch;

import java.util.Locale;

/** Text formatting helpers. */
public final class Fmt {
    private Fmt() { }

    /** Full speed text, for example "12.3 MB/s". */
    public static String speed(long bps) {
        if (bps < 1024) return bps + " B/s";
        double k = bps / 1024.0;
        if (k < 1024) return String.format(Locale.US, "%.1f KB/s", k);
        double m = k / 1024.0;
        if (m < 1024) return String.format(Locale.US, "%.1f MB/s", m);
        return String.format(Locale.US, "%.2f GB/s", m / 1024.0);
    }

    /** Short speed text, for example "12.4M". */
    public static String speedShort(long bps) {
        if (bps < 1024) return String.valueOf(bps);
        double k = bps / 1024.0;
        if (k < 1024) return String.format(Locale.US, "%.0fK", k);
        double m = k / 1024.0;
        if (m < 1024) return String.format(Locale.US, "%.1fM", m);
        return String.format(Locale.US, "%.2fG", m / 1024.0);
    }

    /** Signal to noise ratio, for example "SS-SINR 12.3 dB". */
    public static String snr(Snapshot s) {
        if (!s.hasCell || Double.isNaN(s.snrDb)) return "\u2014";
        String name = s.snrName.isEmpty() ? "SNR" : s.snrName;
        return name + " " + String.format(Locale.US, "%.1f dB", s.snrDb);
    }

    /** Signal level and signal to noise ratio in one line, for example "RSRP -89 dBm · RSSNR 12.3 dB". */
    public static String signalLine(Snapshot s) {
        if (!s.hasCell) return "\u2014";
        String base = (s.metric.isEmpty() ? "" : s.metric + " ") + s.dbm + " dBm";
        String snr = snr(s);
        if ("\u2014".equals(snr)) return base;
        return base + " \u00b7 " + snr;
    }

    /** Raw values like in Phone info: RSRP, RSRQ, TA. */
    public static String measureLine(Snapshot s) {
        StringBuilder sb = new StringBuilder();
        if (s.rsrpDb != CellData.UNKNOWN_DBM && s.rsrpDb != Integer.MAX_VALUE && s.rsrpDb != 0) {
            sb.append("RSRP ").append(s.rsrpDb);
        }
        if (!Double.isNaN(s.rsrqDb)) {
            if (sb.length() > 0) sb.append(" \u00b7 ");
            sb.append("RSRQ ").append(String.format(Locale.US, "%.0f", s.rsrqDb));
        }
        if (s.ta >= 0) {
            if (sb.length() > 0) sb.append(" \u00b7 ");
            sb.append("TA ").append(s.ta);
        }
        return sb.length() == 0 ? "\u2014" : sb.toString();
    }

    /** Cell tower data line: technology, band, MCC/MNC, TAC, CID, PCI, channel number. */
    public static String towerLine(Snapshot s) {
        if (s.tech.isEmpty()) return "\u2014";
        StringBuilder sb = new StringBuilder(s.tech);
        if (!s.band.isEmpty()) sb.append(' ').append(s.band);
        if (!s.mcc.isEmpty() || !s.mnc.isEmpty()) {
            sb.append(" \u00b7 MCC ").append(s.mcc).append(" MNC ").append(s.mnc);
        }
        if (s.tac >= 0) sb.append(" \u00b7 TAC ").append(s.tac);
        if (s.cid >= 0) sb.append(" \u00b7 CID ").append(s.cid);
        if (s.pci >= 0) sb.append(" \u00b7 PCI ").append(s.pci);
        if (s.arfcn > 0) sb.append(" \u00b7 ARFCN ").append(s.arfcn);
        return sb.toString();
    }

    /** One short line for the overlay near the clock. */
    public static String overlayLine(Snapshot s) {
        StringBuilder sb = new StringBuilder();
        sb.append('\u2193').append(speedShort(s.rxBps));
        sb.append(' ').append('\u2191').append(speedShort(s.txBps));
        sb.append(" \u00b7 ").append(s.netLabel);
        if (s.hasCell) {
            sb.append(" \u00b7 ").append(s.dbm).append("dBm");
            if (!Double.isNaN(s.snrDb)) {
                String name = s.snrName.isEmpty() ? "SNR" : s.snrName;
                sb.append(" \u00b7 ").append(name).append(' ')
                        .append(String.format(Locale.US, "%.0f", s.snrDb)).append("dB");
            }
        }
        return sb.toString();
    }
}
