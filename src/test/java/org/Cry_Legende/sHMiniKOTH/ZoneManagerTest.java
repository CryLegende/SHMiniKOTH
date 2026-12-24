package org.Cry_Legende.sHMiniKOTH;

import org.Cry_Legende.sHMiniKOTH.ZoneManager.Pos;
import org.Cry_Legende.sHMiniKOTH.ZoneManager.Zone;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZoneManagerTest {

    @Test
    void unCoinSeLitEtSEcritPareil() {
        assertEquals(new Pos("spawn", -14, 74, 36), Pos.parse("spawn, -13.2, 74, 36.9"));
        assertEquals("spawn,-14,74,36", Pos.parse("spawn,-14,74,36").serialize());
        assertNull(Pos.parse("spawn,-14,74"));
        assertNull(Pos.parse("spawn,x,74,36"));
        assertNull(Pos.parse(null));
    }

    @Test
    void lesDeuxCoinsSontDansLaZone() {
        Zone z = new Zone("spawn", -19, 71, 31, -9, 78, 41);
        assertTrue(z.contains(-19, 71, 31));
        assertTrue(z.contains(-8.01, 78.9, 41.99));
        assertFalse(z.contains(-8, 74, 36));
        assertEquals(11, z.width());
        assertNull(z.grown(-6));
        assertEquals(13, z.grown(1).depth());
    }
}
