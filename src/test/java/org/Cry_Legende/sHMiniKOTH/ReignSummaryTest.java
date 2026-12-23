package org.Cry_Legende.sHMiniKOTH;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReignSummaryTest {

    @Test
    void durees() {
        assertEquals("45 s", ReignSummary.duration(45_900));
        assertEquals("3 min", ReignSummary.duration(180_000));
        assertEquals("3 min 20 s", ReignSummary.duration(200_000));
        assertEquals("1 h 05 min", ReignSummary.duration(3_900_000));
    }

    @Test
    void montants() {
        assertEquals("100", ReignSummary.money(100));
        assertEquals("1 200", ReignSummary.money(1200));
        assertEquals("1 234 567", ReignSummary.money(1234567));
        assertEquals("2,5", ReignSummary.money(2.5));
    }
}
