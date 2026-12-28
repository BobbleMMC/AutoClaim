package uz.akmalbek.autoclaim;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RiskGuardTest {
    @Test
    public void detectsKnownHighRiskGames() {
        assertTrue(RiskGuard.isHighRisk("com.supercell.clashofclans"));
        assertTrue(RiskGuard.isHighRisk("com.HoYoverse.hkrpgoversea"));
        assertTrue(RiskGuard.isHighRisk("com.tencent.ig"));
        assertTrue(RiskGuard.isHighRisk("com.roblox.client"));
        assertTrue(RiskGuard.isHighRisk("com.riotgames.league.wildrift"));
        assertTrue(RiskGuard.isHighRisk("com.dts.freefireth"));
        assertTrue(RiskGuard.isHighRisk("com.mobile.legends"));
    }

    @Test
    public void allowsOrdinaryGames() {
        assertFalse(RiskGuard.isHighRisk("com.example.offlinepuzzle"));
        assertFalse(RiskGuard.isHighRisk(""));
        assertFalse(RiskGuard.isHighRisk(null));
    }

    @Test
    public void checklistHasSevenValidItems() {
        List<RiskGuard.ChecklistItem> items = RiskGuard.checklistItems();
        assertEquals(7, items.size());
        for (RiskGuard.ChecklistItem item : items) {
            assertFalse(item.id.trim().isEmpty());
            assertFalse(item.title.trim().isEmpty());
            assertFalse(item.description.trim().isEmpty());
        }
    }
}
