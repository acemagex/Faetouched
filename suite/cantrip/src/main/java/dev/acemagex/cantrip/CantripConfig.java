package dev.acemagex.cantrip;

import dev.acemagex.cantrip.engine.Settings;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Cantrip's server config, {@code config/cantrip-server.toml} (a world's serverconfig copy overrides it), refreshed into
 * the engine's plain {@link Settings} on load and reload, so a change needs no restart (sketch 10). Until the file is
 * read the engine runs on {@link Settings#DEFAULTS}. Ranges, and one list whose validator must bear null (a missing key's
 * is asked about null: Heddle 0.7.2's and Qualia 0.6.0's lesson), which {@code instanceof} does.
 */
public final class CantripConfig {

    public static final String FILE = "cantrip-server.toml";
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.IntValue MAX_DEPTH;
    private static final ModConfigSpec.IntValue ROOT_BUDGET;
    private static final ModConfigSpec.IntValue PLAYER_TICK_BUDGET;
    private static final ModConfigSpec.IntValue HITS_PER_TARGET_TICK;
    private static final ModConfigSpec.IntValue QUEUE_CAP;
    private static final ModConfigSpec.IntValue ROOT_EXPIRY;
    private static final ModConfigSpec.IntValue COMBAT_LINGER;
    private static final ModConfigSpec.IntValue ASSIST_WINDOW;
    private static final ModConfigSpec.IntValue HURT_LINK_WINDOW;
    private static final ModConfigSpec.IntValue RESISTANCE_FLOOR;
    private static final ModConfigSpec.IntValue RESISTANCE_CEILING;
    private static final ModConfigSpec.IntValue PLAYER_RESISTANCE_CEILING;
    private static final ModConfigSpec.IntValue SUMMON_CAP;
    private static final ModConfigSpec.IntValue BOLT_CAP;
    private static final ModConfigSpec.BooleanValue CREATIVE_FREE;
    private static final ModConfigSpec.IntValue CAST_BUFFER;
    private static final ModConfigSpec.EnumValue<dev.acemagex.cantrip.engine.Rounding> ROUNDING;
    private static final ModConfigSpec.IntValue CREATURE_TICK_BUDGET;
    private static final ModConfigSpec.IntValue BREAK_SHARE;
    private static final ModConfigSpec.IntValue BREAK_WEAKNESS_FILL;
    private static final ModConfigSpec.IntValue BREAK_WINDOW;
    private static final ModConfigSpec.IntValue BREAK_DECAY;
    private static final ModConfigSpec.IntValue BREAK_LOCKOUT;
    private static final ModConfigSpec.IntValue PHYSICAL_CEILING;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> PHYSICAL_ELEMENTS;

    private static final int DEFAULT_BUFFER = 10;
    private static volatile Settings current = Settings.DEFAULTS;
    private static volatile int castBuffer = DEFAULT_BUFFER;

    static {
        final Settings d = Settings.DEFAULTS;
        final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("chains");
        MAX_DEPTH = b.comment("How deep a chain of triggers may go: a paid cast is depth 0, each trigger one deeper; deeper actions are dropped.")
                .defineInRange("max_depth", d.maxDepth(), 0, 64);
        ROOT_BUDGET = b.comment("At most this many triggered actions in a chain from one paid cast, however long it lasts.")
                .defineInRange("root_budget", d.rootBudget(), 0, 4096);
        PLAYER_TICK_BUDGET = b.comment("At most this many triggered actions per bearer per tick.")
                .defineInRange("player_tick_budget", d.playerTickBudget(), 0, 4096);
        CREATURE_TICK_BUDGET = b.comment("At most this many actions per tick set off by one creature's own reactions (its Kind's, Types' and Species'); never",
                "charged to a player.")
                .defineInRange("creature_tick_budget", d.creatureTickBudget(), 0, 4096);
        QUEUE_CAP = b.comment("At most this many triggered actions waiting in one caster's queue.")
                .defineInRange("queue_cap", d.queueCap(), 0, 4096);
        ROOT_EXPIRY = b.comment("Ticks a chain's count is kept after the last thing carrying it is gone.")
                .defineInRange("root_expiry", d.rootExpiry(), 0, 72000);
        HURT_LINK_WINDOW = b.comment("Ticks within which a hurt from outside Cantrip, caused by something the bearer's chain struck, carries that chain.")
                .defineInRange("hurt_link_window", d.hurtLinkWindow(), 0, 1200);
        b.pop();
        b.push("hits");
        HITS_PER_TARGET_TICK = b.comment("At most this many Cantrip hits of one player (or one creature) land on one target in one tick; a player's minions' attacks",
                "are counted apart from the player's own spells.")
                .defineInRange("hits_per_target_tick", d.hitsPerTargetTick(), 1, 1024);
        RESISTANCE_FLOOR = b.comment("The lowest a resistance counts as where it is used, a percentage: -100 doubles a hit, -200 triples it.",
                "The default, -10000, is no floor (the author: a weakness \"can go over 100% (doubling)\").")
                .defineInRange("resistance_floor", d.resistanceFloor(), -10000, 0);
        RESISTANCE_CEILING = b.comment("The highest a creature's resistance counts as: 100 is immunity; past 100 a hit heals (150 heals half the hit, rounded toward zero).",
                "The default, 10000, is no ceiling (the author, 2026-12-12: a resistance past 100% heals).")
                .defineInRange("resistance_ceiling", d.resistanceCeiling(), 0, 10000);
        PLAYER_RESISTANCE_CEILING = b.comment("The highest a player's resistance counts as, and a player's summon's. 100 (the pack's rule): a player is at",
                "most immune, never healed by an element, so standing in their own fire with enough resistance heals nothing.")
                .defineInRange("player_resistance_ceiling", d.playerResistanceCeiling(), 0, 10000);
        PHYSICAL_CEILING = b.comment("The highest a creature's resistance to the elements of physical_elements counts as, so a weapon always gets through (the",
                "author: \"cannot go above 99%\"). With rounding TOWARD_ZERO a hit of 6 still needs 83 or less here to land anything.")
                .defineInRange("physical_ceiling", d.physicalCeiling(), 0, 10000);
        PHYSICAL_ELEMENTS = b.comment("The elements physical_ceiling holds.")
                .defineListAllowEmpty("physical_elements", d.physicalElements().stream().map(ResourceLocation::toString).sorted().toList(), () -> "",
                        o -> o instanceof String s && ResourceLocation.tryParse(s) != null);
        ASSIST_WINDOW = b.comment("Ticks within which a player whose spell touched a victim gets an assist when it dies.")
                .defineInRange("assist_window", d.assistWindow(), 0, 1200);
        ROUNDING = b.comment("How a hit's amount rounds, once, after its resistance and every percentage on it, and a heal piece's amount. UP (the default,",
                "the reference game's rule): 3 at 50% lands 2. TOWARD_ZERO: 3 at 50% lands 1, and 1 against any resistance above 0 lands nothing.",
                "A heal by resistance past 100 rounds toward zero either way: 3 at 150% heals 1.")
                .defineEnum("rounding", d.rounding());
        b.pop();
        b.push("break");
        BREAK_SHARE = b.comment("A creature's break meter, as a percentage of its maximum health. A Species may have its own.")
                .defineInRange("break_share", d.breaks().share(), 1, 100);
        BREAK_WEAKNESS_FILL = b.comment("How much more a hit on a weakness fills the meter, as a percentage of what it lands: 100 fills double.")
                .defineInRange("break_weakness_fill", d.breaks().weaknessFill(), 0, 10000);
        BREAK_WINDOW = b.comment("Ticks a creature stays broken: its resistances halved, its weaknesses doubled. A Species may have its own.")
                .defineInRange("break_window", d.breaks().window(), 1, 72000);
        BREAK_DECAY = b.comment("Ticks without a fill after which a meter empties; 0: never.")
                .defineInRange("break_decay", d.breaks().decay(), 0, 72000);
        BREAK_LOCKOUT = b.comment("Ticks after a break ends during which the meter does not fill. A Species may have its own.")
                .defineInRange("break_lockout", d.breaks().lockout(), 0, 72000);
        b.pop();
        b.push("casting");
        COMBAT_LINGER = b.comment("Ticks a player stays in combat after the last hit dealt or taken (time recharges wait for it to end).")
                .defineInRange("combat_linger", d.combatLinger(), 0, 6000);
        SUMMON_CAP = b.comment("At most this many summons a player owns at once.")
                .defineInRange("summon_cap", d.summonCap(), 0, 256);
        BOLT_CAP = b.comment("At most this many bolts in one volley, whatever its spell's num_projectiles comes to.")
                .defineInRange("bolt_cap", d.boltCap(), 1, 1024);
        CREATIVE_FREE = b.comment("A player in creative mode casts without spending charges.")
                .define("creative_free", d.creativeFree());
        CAST_BUFFER = b.comment("A press on a spell whose cooldown has at most this many ticks left is kept and cast when it is ready; 0: none is kept.",
                "A press during the recovery after a cast is always kept, one for each face.")
                .defineInRange("cast_buffer", DEFAULT_BUFFER, 0, 40);
        b.pop();
        SPEC = b.build();
    }

    private CantripConfig() {
    }

    public static Settings current() {
        return current;
    }

    /** The hand's, not the engine's: the last ticks of a cooldown in which a press is kept. */
    public static int castBuffer() {
        return castBuffer;
    }

    static void onLoad(final ModConfigEvent e) {
        if (e.getConfig().getSpec() != SPEC) return;
        castBuffer = CAST_BUFFER.get();
        current = new Settings(MAX_DEPTH.get(), ROOT_BUDGET.get(), PLAYER_TICK_BUDGET.get(), HITS_PER_TARGET_TICK.get(), QUEUE_CAP.get(),
                ROOT_EXPIRY.get(), COMBAT_LINGER.get(), ASSIST_WINDOW.get(), HURT_LINK_WINDOW.get(), RESISTANCE_FLOOR.get(), SUMMON_CAP.get(),
                CREATIVE_FREE.get(), RESISTANCE_CEILING.get(), PLAYER_RESISTANCE_CEILING.get(), ROUNDING.get(), CREATURE_TICK_BUDGET.get(),
                new Settings.Breaks(BREAK_SHARE.get(), BREAK_WEAKNESS_FILL.get(), BREAK_WINDOW.get(), BREAK_DECAY.get(), BREAK_LOCKOUT.get()),
                PHYSICAL_CEILING.get(), PHYSICAL_ELEMENTS.get().stream().map(ResourceLocation::parse).collect(Collectors.toSet()),
                BOLT_CAP.get());
    }
}
