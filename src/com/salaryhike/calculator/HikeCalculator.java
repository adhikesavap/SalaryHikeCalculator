package com.salaryhike.calculator;

import java.util.Locale;

/**
 * Pure salary-hike maths. Deliberately free of any Android dependency so the
 * logic can be exercised on a plain JVM.
 *
 * <p>Take-home figures are exact arithmetic. The new CTC uses the "statutory
 * gross-up" model: the annual take-home increase is grossed up by the
 * employer's statutory on-cost (PF 12% + gratuity 4.81% = 16.81%), rounded to
 * the nearest CTC revision step, and added to the previous CTC.</p>
 *
 * <p>Worked example: 25,000 -> 31,000 take-home on a 3,40,000 CTC yields
 * 6,000 / 24.00% / 4,24,000 / 24.71%.</p>
 */
public final class HikeCalculator {

    /** Employer PF 12% + gratuity 4.81%. */
    public static final double DEFAULT_LOADING_PCT = 16.81d;

    /** CTC revisions are issued in whole steps of this many rupees. */
    public static final double CTC_STEP = 1000d;

    /** Inputs, echoed back for display. */
    public final double prevTakeHome;
    public final double presTakeHome;
    public final double prevCtc;
    public final double loadingPct;

    /** Outputs. */
    public final double monthlyIncrement;
    public final double takeHomeHikePct;
    public final double annualIncrement;
    public final double employerCostRaw;
    public final double ctcIncrease;
    public final double newCtc;
    public final double ctcHikePct;

    public HikeCalculator(double prevTakeHome, double presTakeHome, double prevCtc) {
        this(prevTakeHome, presTakeHome, prevCtc, DEFAULT_LOADING_PCT);
    }

    public HikeCalculator(double prevTakeHome, double presTakeHome, double prevCtc,
                          double loadingPct) {
        if (prevTakeHome <= 0d) {
            throw new IllegalArgumentException("previous take-home must be > 0");
        }
        if (prevCtc <= 0d) {
            throw new IllegalArgumentException("previous CTC must be > 0");
        }

        this.prevTakeHome = prevTakeHome;
        this.presTakeHome = presTakeHome;
        this.prevCtc = prevCtc;
        this.loadingPct = loadingPct;

        // --- take-home side: exact, no modelling ---
        this.monthlyIncrement = presTakeHome - prevTakeHome;
        this.takeHomeHikePct = monthlyIncrement / prevTakeHome * 100d;
        this.annualIncrement = monthlyIncrement * 12d;

        // --- CTC side: statutory gross-up model ---
        this.employerCostRaw = annualIncrement * (1d + loadingPct / 100d);
        this.ctcIncrease = Math.round(employerCostRaw / CTC_STEP) * CTC_STEP;
        this.newCtc = prevCtc + ctcIncrease;
        this.ctcHikePct = ctcIncrease / prevCtc * 100d;
    }

    /** Human-readable audit trail of how the new CTC was reached. */
    public String basis() {
        return "Annual take-home increase = " + inr(monthlyIncrement) + " x 12 = "
                + inr(annualIncrement) + "\n"
                + "Employer cost @ " + trimPct(loadingPct) + "% loading = "
                + inr(employerCostRaw) + "\n"
                + "Rounded to nearest " + inr(CTC_STEP) + " CTC step = " + inr(ctcIncrease) + "\n"
                + "New CTC = " + inr(prevCtc) + " + " + inr(ctcIncrease) + " = " + inr(newCtc);
    }

    // ------------------------------------------------------------------
    //  Formatting
    // ------------------------------------------------------------------

    /** Formats using the Indian numbering system, e.g. 1234567 -> "₹12,34,567". */
    public static String inr(double amount) {
        boolean negative = amount < 0d;
        double abs = Math.abs(amount);

        long whole = (long) Math.floor(abs);
        long paise = Math.round((abs - whole) * 100d);
        if (paise == 100L) {
            whole++;
            paise = 0L;
        }

        StringBuilder sb = new StringBuilder();
        if (negative) {
            sb.append('-');
        }
        sb.append('₹').append(groupIndian(whole));
        if (paise != 0L) {
            sb.append('.');
            if (paise < 10L) {
                sb.append('0');
            }
            sb.append(paise);
        }
        return sb.toString();
    }

    /** 1234567 -> "12,34,567"  (last three digits, then pairs). */
    static String groupIndian(long n) {
        String s = Long.toString(n);
        if (s.length() <= 3) {
            return s;
        }
        String last3 = s.substring(s.length() - 3);
        String rest = s.substring(0, s.length() - 3);

        StringBuilder sb = new StringBuilder();
        while (rest.length() > 2) {
            sb.insert(0, "," + rest.substring(rest.length() - 2));
            rest = rest.substring(0, rest.length() - 2);
        }
        if (rest.length() > 0) {
            sb.insert(0, rest);
        }
        return sb.append(',').append(last3).toString();
    }

    /** Two-decimal percentage, e.g. "36.64%". */
    public static String pct(double value) {
        return String.format(Locale.US, "%.2f", Double.valueOf(value)) + "%";
    }

    /** Drops a pointless trailing ".00" from the loading factor in prose. */
    static String trimPct(double value) {
        String s = String.format(Locale.US, "%.2f", Double.valueOf(value));
        if (s.endsWith(".00")) {
            s = s.substring(0, s.length() - 3);
        }
        return s;
    }
}
