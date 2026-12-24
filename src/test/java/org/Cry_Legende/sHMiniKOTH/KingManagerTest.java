package org.Cry_Legende.sHMiniKOTH;

import org.bukkit.GameMode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KingManagerTest {

    /** Le serveur met un mort en spectateur quelques secondes : la couronne ne se perd que si on la lui prend. */
    @Test
    void unRoiQuiMeurtResteRoi() {
        assertTrue(KingManager.keepsCrown(GameMode.SPECTATOR, false, true));
        assertTrue(KingManager.keepsCrown(GameMode.SURVIVAL, false, true));
    }

    @Test
    void unSpectateurVolontaireLaPerd() {
        assertFalse(KingManager.keepsCrown(GameMode.SPECTATOR, false, false));
    }

    @Test
    void creatifEtVanishLaPerdentToujours() {
        assertFalse(KingManager.keepsCrown(GameMode.CREATIVE, false, true));
        assertFalse(KingManager.keepsCrown(GameMode.SURVIVAL, true, true));
        assertTrue(KingManager.keepsCrown(GameMode.ADVENTURE, false, false));
    }
}
