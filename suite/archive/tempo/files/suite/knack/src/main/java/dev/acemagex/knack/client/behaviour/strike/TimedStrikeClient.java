package dev.acemagex.knack.client.behaviour.strike;

import dev.acemagex.heddle.api.BeatResult;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.client.BeatCue;
import dev.acemagex.heddle.api.client.BeatCueColours;
import dev.acemagex.heddle.api.client.BlockCue;
import dev.acemagex.heddle.api.client.ClientBeat;
import dev.acemagex.heddle.api.client.ClientJudged;
import dev.acemagex.heddle.api.client.ClientTimedInput;
import dev.acemagex.heddle.api.client.ClientTimedState;
import dev.acemagex.heddle.api.client.ClientTimedTarget;
import dev.acemagex.heddle.api.client.CueFaces;
import dev.acemagex.heddle.api.client.CueHandle;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.RegisterHeddleClientEvent;
import dev.acemagex.heddle.api.client.TimedInputClientHandler;
import dev.acemagex.knack.api.KnackApi;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.client.RegisterKnackClientEvent;
import dev.acemagex.knack.behaviour.strike.TimedStrike;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.fml.LogicalSide;

/**
 * The strike's client half, Heddle's {@link TimedInputClientHandler} for {@code knack:timed_strike}: one cue on the face
 * looked at ({@code CueFaces.LookedAt}) while the held stack carries the knack and the strike may break that block, keeping
 * time with the beat (Heddle's {@link BeatCue}: fading in to {@code fade_to}, {@code window} inside the window); a miss
 * flashes {@code miss}; every beat sounds {@code beat}, whatever is held (the author, 2026-12-09: "The beat should SOUND,
 * even when another tool is held"). The cue's colours come from the beat's data (kept from when it began); the hardness
 * limit from the client's knack set, the beat's data only when the set lacks the knack.
 */
public final class TimedStrikeClient implements TimedInputClientHandler {

    private final Map<ClientTimedInput, Cue> cues = new IdentityHashMap<>();

    private static final class Cue {
        final BeatCue colour;
        CueHandle handle;
        BlockPos at;

        Cue(final BeatCue colour) {
            this.colour = colour;
        }

        void hide() {
            if (handle != null) handle.remove();
            handle = null;
            at = null;
        }
    }

    private TimedStrikeClient() {
    }

    public static void register(final RegisterKnackClientEvent e) {
    }

    public static void registerHeddle(final RegisterHeddleClientEvent e) {
        e.timedInput(TimedStrike.INPUT, new TimedStrikeClient());
    }

    private static Optional<KnackDefinition<TimedStrike.Settings>> knack(final ClientTimedInput input) {
        final ResourceLocation id = ResourceLocation.tryParse(input.ownerKey());
        return id == null ? Optional.empty() : KnackApi.knacks().knack(LogicalSide.CLIENT, id, TimedStrike.INSTANCE);
    }

    private static boolean held(final LocalPlayer player, final ClientTimedInput input) {
        final ResourceLocation id = ResourceLocation.tryParse(input.ownerKey());
        return id != null && KnackApi.knacks().held(player, id).isPresent();
    }

    private static float maxHardness(final ClientTimedInput input) {
        return knack(input).map(k -> k.settings().maxHardness()).orElseGet(() -> input.data().getFloat("max_hardness"));
    }

    private static boolean applies(final LocalPlayer player, final ClientTimedInput input, final BlockPos pos, final BlockState state) {
        return TimedStrike.applies(HeddleApi.tools().correctFor(player.getMainHandItem(), state), state.getDestroySpeed(player.level(), pos), maxHardness(input));
    }

    private Cue cue(final ClientTimedInput input) {
        return cues.computeIfAbsent(input, i -> {
            final CompoundTag d = i.data();
            return new Cue(new BeatCue(i, new BeatCueColours(d.getInt("fade_to"), d.getInt("window"), d.getInt("miss"), d.getDouble("miss_flash_ticks"))));
        });
    }

    @Override
    public boolean engaged(final ClientTimedState state) {
        return held(state.player(), state.input());
    }

    @Override
    public boolean applies(final ClientTimedTarget target) {
        return applies(target.player(), target.input(), target.pos(), target.state());
    }

    /** A new run replaces any older one of the same owner (a start that did not come through stopped or paused). */
    @Override
    public void started(final ClientTimedState state) {
        cues.entrySet().removeIf(e -> {
            final boolean old = e.getKey() != state.input() && e.getKey().ownerKey().equals(state.input().ownerKey());
            if (old) e.getValue().hide();
            return old;
        });
        cue(state.input());
    }

    @Override
    public void stopped(final ClientTimedState state) {
        final Cue c = cues.remove(state.input());
        if (c != null) c.hide();
    }

    /** A resume starts a new run with a new input (Heddle), so the paused run's cue is dropped, not kept. */
    @Override
    public void paused(final ClientTimedState state) {
        final Cue c = cues.remove(state.input());
        if (c != null) c.hide();
    }

    /** Each tick: the cue on the block the crosshair hits, while engaged and the strike may break it; else no cue. */
    @Override
    public void tick(final ClientTimedState state) {
        final Cue c = cue(state.input());
        final HitResult hit = Minecraft.getInstance().hitResult;
        BlockPos pos = null;
        if (hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK && engaged(state)) {
            final BlockState block = state.player().level().getBlockState(b.getBlockPos());
            if (applies(state.player(), state.input(), b.getBlockPos(), block)) pos = b.getBlockPos().immutable();
        }
        if (pos == null) {
            c.hide();
        } else if (c.handle == null || !c.handle.shown()) {
            c.handle = HeddleClientApi.cues().show(new BlockCue(pos, new CueFaces.LookedAt(), c.colour));
            c.at = pos;
        } else if (!pos.equals(c.at)) {
            c.handle.move(pos, new CueFaces.LookedAt());
            c.at = pos;
        }
    }

    /** Every beat of an unpaused run, whatever is held. */
    @Override
    public void beat(final ClientBeat beat) {
        knack(beat.input()).ifPresent(k -> KnackApi.knacks().playSound(beat.player(), k, "beat"));
    }

    /**
     * A judged press, heard at once (B-157, the author's answer of 2026-12-12: "a strike sound, and a different one for a
     * miss"): the knack's {@code strike} sound for a press the client judged inside the window (and so sends as a hit),
     * its {@code miss} sound and the red flash for one outside it. Played here, on the client, on the tick of the press,
     * not on the server's answer. Only a press the client judged a hit sounds as one; the server may still refuse that
     * hit (out of its reach, faster than the beat allows, a run it has paused), and then the strike sounds but no block
     * breaks: the server sends no verdict back to take it back.
     */
    @Override
    public void judged(final ClientJudged judged) {
        final boolean hit = judged.result().kind() == BeatResult.Kind.HIT;
        if (!hit) cue(judged.input()).colour.miss();
        knack(judged.input()).ifPresent(k -> KnackApi.knacks().playSound(judged.player(), k, hit ? "strike" : "miss"));
    }
}
