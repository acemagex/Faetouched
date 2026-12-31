package dev.acemagex.trellis.core.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import dev.acemagex.trellis.core.rules.DamageRule.Verdict;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.rules.Staking.Column;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** The world side's pure rules: staking, and the pests' damage filter over every source the contract lists. */
class WorldRulesTest {

    private static Column[] flat(final int w, final int d) {
        final Column[] c = new Column[w * d];
        Arrays.fill(c, new Column(true, 64, true));
        return c;
    }

    /** Fails when the wheel stops at either end, or skips a mode. */
    @Test
    void theModesGoRoundBothWays() {
        assertEquals(Mode.WATERING_CAN, Mode.MATTOCK.turned(1));
        assertEquals(Mode.TROWEL, Mode.MATTOCK.turned(-1));
        assertEquals(Mode.MATTOCK, Mode.TROWEL.turned(1));
        assertEquals(Mode.FIST, Mode.WATERING_CAN.turned(-3));
        for (final Mode m : Mode.values()) assertEquals(m, m.turned(Mode.values().length * -2));
    }

    @Test
    void stakingAsksDirtLevelGroundRoomAboveAndAnInteriorOfFourToTwentyFour() {
        assertNull(Staking.check(6, 6, flat(6, 6), 64, 64));
        assertNull(Staking.check(26, 26, flat(26, 26), 64, 64));
        assertEquals("trellis.stake.small", Staking.check(5, 8, flat(5, 8), 64, 64));
        assertEquals("trellis.stake.large", Staking.check(27, 27, flat(27, 27), 64, 64), "a 25 x 25 interior");
        final Column[] stone = flat(8, 8);
        stone[20] = new Column(false, 64, true);
        assertEquals("trellis.stake.ground", Staking.check(8, 8, stone, 64, 64));
        final Column[] slope = flat(8, 8);
        slope[63] = new Column(true, 65, true);
        assertEquals("trellis.stake.uneven", Staking.check(8, 8, slope, 64, 64));
        final Column[] watery = flat(8, 8);
        watery[9] = new Column(true, 64, false);
        assertEquals("trellis.stake.above", Staking.check(8, 8, watery, 64, 64));
        // the corners given a block above the ground (a command typed at feet level): refused, never a board in the air
        assertEquals("trellis.stake.corner", Staking.check(8, 8, flat(8, 8), 65, 65));
        assertEquals("trellis.stake.corner", Staking.check(8, 8, flat(8, 8), 63, 63));
        // the second corner a block above the first, the first on the ground: refused too
        assertEquals("trellis.stake.level", Staking.check(8, 8, flat(8, 8), 64, 65));
    }

    @Test
    void onlyAHoldersFistHitsAndKillOrTheVoidRemoves() {
        assertEquals(Verdict.HIT, DamageRule.of(DamageRule.PLAYER_ATTACK, true, true, true));
        assertEquals(Verdict.NOTHING, DamageRule.of(DamageRule.PLAYER_ATTACK, true, false, true), "a sword, or the tool in another mode");
        assertEquals(Verdict.NOTHING, DamageRule.of(DamageRule.PLAYER_ATTACK, true, true, false), "a stranger's fist");
        assertEquals(Verdict.NOTHING, DamageRule.of(DamageRule.PLAYER_ATTACK, false, true, true), "not a player's own hit");
        for (final String other : new String[] { "minecraft:arrow", "minecraft:in_fire", "minecraft:on_fire", "minecraft:lava",
                "minecraft:fall", "minecraft:drown", "minecraft:explosion", "minecraft:player_explosion", "minecraft:mob_attack",
                "minecraft:wither", "minecraft:wither_skull", "minecraft:thorns", "minecraft:magic", "minecraft:indirect_magic",
                "minecraft:sweet_berry_bush", "minecraft:cactus", "minecraft:lightning_bolt", "somemod:area_slash" }) {
            assertEquals(Verdict.NOTHING, DamageRule.of(other, true, true, true), other);
        }
        // the vanilla IDs as written in 1.21.1's data (data/minecraft/damage_type/*.json), never the constants themselves
        assertEquals(Verdict.REMOVE, DamageRule.of("minecraft:generic_kill", false, false, false));
        assertEquals(Verdict.REMOVE, DamageRule.of("minecraft:out_of_world", false, false, false));
        assertEquals(Verdict.HIT, DamageRule.of("minecraft:player_attack", true, true, true));
        assertEquals(Verdict.NOTHING, DamageRule.of("minecraft:fell_out_of_world", false, false, false), "no such type in 1.21.1");
    }
}
