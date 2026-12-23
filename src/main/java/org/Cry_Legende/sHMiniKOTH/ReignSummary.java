package org.Cry_Legende.sHMiniKOTH;

import java.util.Locale;

/** Les nombres du récapitulatif de fin de règne. */
final class ReignSummary {

    private ReignSummary() {
    }

    /** « 45 s », « 3 min 20 s », « 1 h 05 min ». */
    static String duration(long millis) {
        long seconds = Math.max(0, millis / 1000);
        if (seconds < 60) {
            return seconds + " s";
        }
        if (seconds < 3600) {
            return seconds / 60 + " min" + (seconds % 60 == 0 ? "" : " " + seconds % 60 + " s");
        }
        return String.format(Locale.ROOT, "%d h %02d min", seconds / 3600, seconds / 60 % 60);
    }

    /** « 1 200 » : milliers séparés par une espace, sans décimales inutiles. */
    static String money(double amount) {
        java.math.BigDecimal value = java.math.BigDecimal.valueOf(amount)
                .setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros();
        String[] parts = value.toPlainString().split("\\.", 2);
        String whole = parts[0].replaceAll("\\B(?=(\\d{3})+$)", " ");
        return parts.length == 1 ? whole : whole + "," + parts[1];
    }
}
