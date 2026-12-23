package dev.acemagex.trellis.core.world;

import dev.acemagex.trellis.Trellis;
import dev.acemagex.trellis.core.rules.TileState;
import dev.acemagex.trellis.core.rules.TileState.Top;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The short burst a change of a tile makes, with a sound of its own name ({@code trellis:tile.<name>}, which
 * {@code assets/trellis/sounds.json} gives a vanilla sound until the author has one). Told from the tile before and after,
 * so the rules know nothing of it. Particles are vanilla's: placeholders.
 */
enum TileEffect {

    TILLED(false), CRACKED(false), CLEARED(false), WEED_ROSE(false), WEED_HIT(false), RING(false), PLANTED(false), GREW(true), HARVESTED(false), WATERED(false),
    WITHERED(false), POLLINATING(false), ENCHANTED(false), GONE(false);

    /** One click can harvest, water or cut many tiles at once: each is seen, and this many of a kind are heard in a tick. */
    static final int HEARD_AT_ONCE = 4;

    /** Many plants grow at once and none by a hand: seen, not heard. */
    private final boolean silent;
    private long heardAt = Long.MIN_VALUE;
    private int heard;

    TileEffect(final boolean silent) {
        this.silent = silent;
    }

    /** Trellis's sound events. Apart from the enum, whose choice needs nothing of the game's registries. */
    static final class Sounds {
        private static final DeferredRegister<SoundEvent> ALL = DeferredRegister.create(Registries.SOUND_EVENT, Trellis.MOD_ID);
        private static final Map<TileEffect, DeferredHolder<SoundEvent, SoundEvent>> TILES = new EnumMap<>(TileEffect.class);

        static {
            for (final TileEffect e : TileEffect.values()) if (!e.silent) TILES.put(e, register("tile." + e.key()));
        }

        static final DeferredHolder<SoundEvent, SoundEvent> PEST_HIT = register("pest.hit");
        static final DeferredHolder<SoundEvent, SoundEvent> PEST_GONE = register("pest.gone");

        private static DeferredHolder<SoundEvent, SoundEvent> register(final String name) {
            return ALL.register(name, () -> SoundEvent.createVariableRangeEvent(Trellis.id(name)));
        }

        static void register(final IEventBus modBus) {
            ALL.register(modBus);
        }
    }

    String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** What a player should notice of a tile's change; the more telling where two things changed at once. */
    static Optional<TileEffect> of(final TileState was, final TileState now) {
        final Top a = was.top();
        final Top b = now.top();
        if (!a.getClass().equals(b.getClass())) {
            return Optional.of(switch (b) {
                case Top.Plant p -> PLANTED;
                case Top.Weed w -> WEED_ROSE;
                default -> a instanceof Top.Plant ? GONE : CLEARED;
            });
        }
        if (a instanceof Top.Rock r && b instanceof Top.Rock s && s.size() < r.size()) return Optional.of(CRACKED);
        if (a instanceof Top.Grass g && b instanceof Top.Grass h && g.tall() && !h.tall()) return Optional.of(CLEARED);
        if (a instanceof Top.Weed w && b instanceof Top.Weed x && x.health() < w.health()) return Optional.of(WEED_HIT);
        if (a instanceof Top.Plant p && b instanceof Top.Plant q) {
            if (!p.species().equals(q.species())) return Optional.of(PLANTED);
            if (q.stage() > p.stage()) return Optional.of(GREW);
            if (q.stage() < p.stage()) return Optional.of(HARVESTED);
            if (q.enchanted() && !p.enchanted()) return Optional.of(ENCHANTED);
            if (q.pollinating() && !p.pollinating()) return Optional.of(POLLINATING);
            if (q.dry() != p.dry()) return Optional.of(q.dry() ? WITHERED : WATERED);
        }
        if (now.ring() && !was.ring()) return Optional.of(RING);
        if (now.tilled() && !was.tilled()) return Optional.of(TILLED);
        return Optional.empty();
    }

    /** Whether one more of these makes its sound in this tick. Server thread. */
    boolean heard(final long tick) {
        if (silent) return false;
        if (tick != heardAt) heard = 0;
        heardAt = tick;
        return heard++ < HEARD_AT_ONCE;
    }

    /** {@code was}: the block that stood on the tile before, for its own crumbs. */
    void play(final ServerLevel level, final BlockPos top, final BlockState was) {
        final double y = this == TILLED || this == RING ? 0.1 : 0.4;
        level.sendParticles(particle(was), top.getX() + 0.5, top.getY() + y, top.getZ() + 0.5, count(), 0.25, 0.2, 0.25, 0.02);
        if (heard(level.getGameTime())) level.playSound(null, top, Sounds.TILES.get(this).get(), SoundSource.BLOCKS, 0.7f, 0.9f + level.random.nextFloat() * 0.2f);
    }

    private int count() {
        return this == GREW ? 3 : 8;
    }

    private ParticleOptions particle(final BlockState was) {
        return switch (this) {
            case TILLED -> new BlockParticleOption(ParticleTypes.BLOCK, TrellisRegistry.SOIL.get().defaultBlockState());
            case CRACKED, CLEARED, WEED_HIT, HARVESTED, GONE -> was.isAir() ? ParticleTypes.POOF : new BlockParticleOption(ParticleTypes.BLOCK, was);
            case WEED_ROSE -> new BlockParticleOption(ParticleTypes.BLOCK, TrellisRegistry.WEED.get().defaultBlockState());
            case RING -> ParticleTypes.MYCELIUM;
            case PLANTED -> ParticleTypes.COMPOSTER;
            case GREW -> ParticleTypes.HAPPY_VILLAGER;
            case WATERED -> ParticleTypes.SPLASH;
            case WITHERED -> ParticleTypes.ASH;
            case POLLINATING -> ParticleTypes.CHERRY_LEAVES;
            case ENCHANTED -> ParticleTypes.ENCHANT;
        };
    }
}
