package dev.acemagex.knack.behaviour.strike;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Beat;
import dev.acemagex.knack.TestEnv;
import dev.acemagex.knack.api.ActivationKind;
import dev.acemagex.knack.api.CostWhen;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.RunningKind;
import dev.acemagex.knack.data.KnackReader;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.LogicalSide;
import org.junit.jupiter.api.Test;

/** knack:timed_strike without a game: its settings, its spec, the data its client half reads, what it may break. */
class TimedStrikeTest {

    private static TimedStrike.Settings read(final String json) {
        return TimedStrike.read(TestEnv.json(json)).getOrThrow();
    }

    private static String refused(final String json) {
        return TimedStrike.read(TestEnv.json(json)).error().map(e -> e.message()).orElse("(read)");
    }

    @Test
    void defaultsAreTheContractsStartingValues() {
        final TimedStrike.Settings s = read("{}");
        assertEquals(8, s.period(), "150 to the minute");
        assertEquals(2, s.window(), "2 ticks either side");
        assertEquals(5f, s.maxHardness());
        assertEquals(4, s.missFlashTicks());
        new Beat(s.period(), s.window());   // Heddle's beat takes them
        // a short period with no window given: the default window follows it, so the file still reads
        final TimedStrike.Settings fast = read("{ \"period_ticks\": 3 }");
        assertEquals(0.75, fast.window());
        new Beat(fast.period(), fast.window());
        assertEquals(2, read("{ \"period_ticks\": 200 }").window(), "never above 2 by default");
    }

    @Test
    void everyRangeEdge() {
        assertTrue(refused("{ \"period_ticks\": 1.9 }").contains("period_ticks: from 2"));
        assertTrue(refused("{ \"period_ticks\": 201 }").contains("period_ticks"));
        read("{ \"period_ticks\": 2, \"window_ticks\": 0.9 }");
        assertTrue(refused("{ \"period_ticks\": 8, \"window_ticks\": 4 }").contains("window_ticks: below half of period_ticks (8)"),
                "a window of half the period: Heddle's Beat refuses it, so the reader does first");
        read("{ \"period_ticks\": 8, \"window_ticks\": 3.99 }");
        assertTrue(refused("{ \"window_ticks\": -0.5 }").contains("window_ticks: from 0"));
        assertTrue(refused("{ \"max_hardness\": -1 }").contains("max_hardness"));
        read("{ \"max_hardness\": 0 }");
        assertTrue(refused("{ \"miss_flash_ticks\": 41 }").contains("miss_flash_ticks"));
        final String m = refused("{ \"period\": 8 }");
        assertTrue(m.contains("unknown setting \"period\"") && m.contains("period_ticks") && m.contains("window_ticks"), m);
    }

    @Test
    void itIsAToggledModeCostedPerStrike() {
        assertEquals(ActivationKind.TOGGLE, TimedStrike.INSTANCE.spec().activation());
        assertEquals(RunningKind.MODE, TimedStrike.INSTANCE.spec().running());
        assertEquals(java.util.Set.of(CostWhen.STRIKE), TimedStrike.INSTANCE.spec().costs());
        assertFalse(TimedStrike.INSTANCE.spec().passive(), "an activated knack never sits in a passive slot");
    }

    @Test
    void whatTheStrikeMayBreak() {
        assertTrue(TimedStrike.applies(true, 1.5f, 5), "stone");
        assertTrue(TimedStrike.applies(true, 5f, 5), "the limit itself (a block of iron)");
        assertTrue(TimedStrike.applies(true, 0f, 5), "an instant block");
        assertFalse(TimedStrike.applies(true, 5.01f, 5), "above the limit");
        assertFalse(TimedStrike.applies(true, 50f, 5), "obsidian");
        assertFalse(TimedStrike.applies(true, -1f, 5), "unbreakable (bedrock)");
        assertFalse(TimedStrike.applies(false, 0.5f, 5), "not the right tool (dirt under a pickaxe): mined plainly");
    }

    @Test
    void theClientsDataCarriesTheFilesColoursOrTheDefaults() {
        final KnackDefinition<TimedStrike.Settings> plain = def("{ \"format\": 1, \"behaviour\": \"knack:timed_strike\", \"settings\": { \"max_hardness\": 3 } }");
        final CompoundTag d = TimedStrike.clientData(plain);
        assertEquals(TimedStrike.FADE_TO, d.getInt("fade_to"));
        assertEquals(TimedStrike.WINDOW, d.getInt("window"));
        assertEquals(TimedStrike.MISS, d.getInt("miss"));
        assertEquals(3f, d.getFloat("max_hardness"));
        assertEquals(4, d.getDouble("miss_flash_ticks"));
        final KnackDefinition<TimedStrike.Settings> coloured = def("{ \"format\": 1, \"behaviour\": \"knack:timed_strike\","
                + " \"cues\": { \"fade_to\": \"#0000FF\", \"window\": \"#80FFD700\", \"miss\": \"#FF0000\" },"
                + " \"sounds\": { \"beat\": \"minecraft:block.note_block.hat\" }, \"cost\": { \"when\": \"strike\", \"amount\": 1 } }");
        final CompoundTag c = TimedStrike.clientData(coloured);
        assertEquals(0xFF0000FF, c.getInt("fade_to"));
        assertEquals(0x80FFD700, c.getInt("window"));
        assertEquals(0xFFFF0000, c.getInt("miss"));
    }

    @Test
    void theCostsRefusalIsLeftToKnack() {
        assertTrue(StrikeHandler.aboutTheCost(net.minecraft.network.chat.Component.translatable("knack.cost.would_break")),
                "Knack already showed it, at most once a second");
        assertFalse(StrikeHandler.aboutTheCost(net.minecraft.network.chat.Component.translatable("heddle.break.out_of_reach")));
        assertFalse(StrikeHandler.aboutTheCost(net.minecraft.network.chat.Component.literal("knack.cost.would_break")));
    }

    @Test
    void aFileWithACostItCannotTakeIsRefused() {
        assertTrue(KnackReader.read(ResourceLocation.parse("mypack:bad"), TestEnv.json("{ \"format\": 1, \"behaviour\": \"knack:timed_strike\","
                + " \"cost\": { \"when\": \"block\", \"amount\": 1 } }"), TestEnv.env(LogicalSide.SERVER)).isError());
    }

    @SuppressWarnings("unchecked")
    private static KnackDefinition<TimedStrike.Settings> def(final String json) {
        return (KnackDefinition<TimedStrike.Settings>) KnackReader.read(ResourceLocation.parse("mypack:tempo"), TestEnv.json(json), TestEnv.env(LogicalSide.SERVER)).getOrThrow();
    }
}
