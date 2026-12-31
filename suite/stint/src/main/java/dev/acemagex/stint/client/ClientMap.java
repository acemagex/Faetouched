package dev.acemagex.stint.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.api.StepType;
import dev.acemagex.stint.api.client.ClientChoreography;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientRecords;
import dev.acemagex.stint.api.client.ClientStep;
import dev.acemagex.stint.api.client.ClientStepQuery;
import dev.acemagex.stint.api.client.StepClient;
import dev.acemagex.stint.api.client.StintClientApi;
import dev.acemagex.stint.net.ClientSink;
import dev.acemagex.stint.net.Payloads;
import dev.acemagex.stint.net.Summary;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

/**
 * The client's map of the records it holds, filled by summaries and emptied by forgets (and on leaving a world), and
 * the client's api: reading it, sending an act. Client thread only (payload handlers hand their work to it).
 */
public final class ClientMap implements ClientSink, ClientRecords, StintClientApi.Services {

    private static final Logger LOG = LogUtils.getLogger();

    private final Map<String, ClientRecord> byKey = new HashMap<>();
    private final Map<Long, String> byMember = new HashMap<>();
    private final List<Consumer<ClientRecord>> updated = new ArrayList<>();
    private final List<Consumer<TargetIdentity>> removed = new ArrayList<>();
    private final Function<ResourceLocation, Optional<StepType<?, ?, ?>>> types;
    private final Function<ResourceLocation, Optional<StepClient<?>>> clients;
    /** 0.9.0: the live mechanics (registered on both sides), and their client halves. */
    private final Function<ResourceLocation, Optional<dev.acemagex.stint.api.LiveMechanic<?, ?, ?, ?>>> mechanics;
    private final Function<ResourceLocation, Optional<dev.acemagex.stint.api.client.LiveClient<?>>> lives;

    public ClientMap(final Function<ResourceLocation, Optional<StepType<?, ?, ?>>> types, final Function<ResourceLocation, Optional<StepClient<?>>> clients,
                     final Function<ResourceLocation, Optional<dev.acemagex.stint.api.LiveMechanic<?, ?, ?, ?>>> mechanics,
                     final Function<ResourceLocation, Optional<dev.acemagex.stint.api.client.LiveClient<?>>> lives) {
        this.types = types;
        this.clients = clients;
        this.mechanics = mechanics;
        this.lives = lives;
    }

    private final dev.acemagex.stint.net.LiveKnown<ResourceLocation> known = new dev.acemagex.stint.net.LiveKnown<>();

    private void tellForgotten(final TargetIdentity identity, final Set<ResourceLocation> gone) {
        for (final ResourceLocation m : gone) lives.apply(m).ifPresent(c -> {
            try {
                c.forgotten(new dev.acemagex.stint.api.client.LiveForgotten(identity));
            } catch (final RuntimeException ex) {
                LOG.error("Stint: the client half of the live mechanic {} threw on a forget: {}", m, ex.toString());
            }
        });
    }

    /** Mechanics whose views could not be read, each logged once. */
    private final Set<ResourceLocation> unread = new java.util.HashSet<>();

    @Override
    public void live(final Payloads.Live p) {
        Minecraft.getInstance().execute(() -> receiveLive(p));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void receiveLive(final Payloads.Live p) {
        final ClientRecord r = byKey.get(p.identity().asKey());
        final Optional<dev.acemagex.stint.api.client.LiveClient<?>> client = lives.apply(p.mechanic());
        if (r == null || client.isEmpty() || Minecraft.getInstance().level == null) return;
        final Optional<dev.acemagex.stint.api.LiveMechanic<?, ?, ?, ?>> m = mechanics.apply(p.mechanic());
        known.seen(p.identity().asKey(), p.mechanic());
        try {
            final Object view = dev.acemagex.stint.net.LiveWire.view(m.orElseThrow(() -> new IllegalStateException("it is not registered here")), p.bytes(), Minecraft.getInstance().level.registryAccess());
            ((dev.acemagex.stint.api.client.LiveClient) client.get()).received(new dev.acemagex.stint.api.client.LiveReceived<>(r, p.step(), p.mechanic(), view));
        } catch (final RuntimeException ex) {
            if (unread.add(p.mechanic())) LOG.error("Stint: a view of the live mechanic {} failed: {}", p.mechanic(), ex.toString(), ex);
        }
    }

    // ---- the payloads (arriving on the network thread: handed to the client thread) -------------------------------

    @Override
    public void summaries(final Payloads.SummaryBatch batch) {
        Minecraft.getInstance().execute(() -> batch.summaries().forEach(this::put));
    }

    @Override
    public void forget(final Payloads.Forget forget) {
        Minecraft.getInstance().execute(() -> forget.identities().forEach(this::drop));
    }

    @Override
    public void holders(final Payloads.Holders h) {
        Minecraft.getInstance().execute(() -> {
            final ClientRecord r = byKey.get(h.identity().asKey());
            if (r == null) return;
            final ClientRecord next = new ClientRecord(r.identity(), r.targetFile(), r.released(), r.sequence(), r.steps(), r.numbers(), r.members(), Set.copyOf(h.holders()), r.replayed());
            byKey.put(r.identity().asKey(), next);
            tell(next);
        });
    }

    @Override
    public void choreography(final Payloads.Choreography c) {
        // 0.2.0: told to the client halves of the record's begun, pending steps (a drive's sounds; its moves are in the props)
        Minecraft.getInstance().execute(() -> {
            final ClientRecord r = byKey.get(c.identity().asKey());
            if (r != null) tellChoreography(r, c.id(), c.start(), c.ticks(), c.params());
        });
    }

    /** Choreographies already told, by identity key: (ID, start), so the start message and a summary's "playing" tell it once. */
    private final Map<String, String> told = new HashMap<>();

    private void tellChoreography(final ClientRecord r, final ResourceLocation id, final long start, final int ticks, final net.minecraft.nbt.CompoundTag params) {
        final String mark = id + "@" + start;
        if (mark.equals(told.put(r.identity().asKey(), mark))) return;
        {
            final ClientChoreography cc = new ClientChoreography(r, id, start, ticks, params);
            for (final ClientStep st : r.steps()) {
                if (st.state() != dev.acemagex.stint.api.StepState.PENDING || !dev.acemagex.stint.data.HandRule.begun(st.shown())) continue;
                clients.apply(st.type()).ifPresent(cl -> {
                    try {
                        cl.choreography(cc);
                    } catch (final RuntimeException ex) {
                        LOG.error("Stint: the client half of {} threw on a choreography: {}", st.type(), ex.toString());
                    }
                });
            }
        }
    }

    private void put(final Summary s) {
        final String key = s.identity().asKey();
        final ClientRecord old = byKey.get(key);
        if (old != null) old.members().forEach(m -> byMember.remove(m.asLong(), key));
        final List<ClientStep> steps = s.steps().stream().map(l -> new ClientStep(l.id(), l.type(), l.state(), l.score(), l.deadline(), l.shown())).toList();
        final List<BlockPos> members = s.members().stream().map(BlockPos::of).toList();
        final ClientRecord r = new ClientRecord(s.identity(), s.file(), s.released(), s.sequence(), steps, s.numbers(), members,
                old == null ? Set.of() : old.holders(), s.replayed());
        byKey.put(key, r);
        for (final BlockPos m : members) byMember.put(m.asLong(), key);
        // 0.9.0: a summary with no live step any more (a reset) is the end of it for its mechanic's client half
        final Set<ResourceLocation> live = new java.util.HashSet<>();
        for (final ClientStep st : steps) dev.acemagex.stint.net.LiveWire.mechanic(st.shown()).ifPresent(live::add);
        tellForgotten(s.identity(), known.shows(key, live));
        // 0.11.0: and the steps it no longer has (a reset's released record has none) are the end of them for theirs: the
        // chisel's line would stay drawn
        if (old != null) forgetSteps(old, steps.stream().map(ClientStep::type).collect(java.util.stream.Collectors.toSet()));
        tell(r);
        PropScene.put(r);
        // 0.5.0: how the vein is shown, from the target file's look the summary carries (B-171)
        RevealClient.INSTANCE.put(r, s.reveal());
        // a summary carries the choreography playing: a player who starts watching mid-way plays it from the moment reached
        s.playing().ifPresent(p -> tellChoreography(r, p.id(), p.start(), p.ticks(), p.params()));
    }

    private void tell(final ClientRecord r) {
        // 0.8.0: the hammer's volumes, which stand before its step begins too
        try {
            HammerClient.INSTANCE.update(r);
        } catch (final RuntimeException ex) {
            LOG.error("Stint: the hammer's volumes on {} failed: {}", r.identity().asKey(), ex.toString());
        }
        // 0.11.0: a finish's light, along whichever step's line it runs
        try {
            LightClient.INSTANCE.update(r);
        } catch (final RuntimeException ex) {
            LOG.error("Stint: the light on {} failed: {}", r.identity().asKey(), ex.toString());
        }
        for (final Consumer<ClientRecord> l : updated) {
            try {
                l.accept(r);
            } catch (final RuntimeException ex) {
                LOG.error("Stint: a client record listener threw: {}", ex.toString());
            }
        }
        for (final ClientStep st : r.steps()) clients.apply(st.type()).ifPresent(c -> {
            try {
                c.shown(new ClientStepQuery(r, st));
            } catch (final RuntimeException ex) {
                LOG.error("Stint: the client half of {} threw: {}", st.type(), ex.toString());
            }
        });
    }

    private void drop(final TargetIdentity identity) {
        final ClientRecord r = byKey.remove(identity.asKey());
        if (r == null) return;
        PropScene.remove(identity);
        RevealClient.INSTANCE.remove(identity);
        HammerClient.INSTANCE.remove(identity);
        LightClient.INSTANCE.remove(identity);
        told.remove(identity.asKey());
        tellForgotten(identity, known.forget(identity.asKey()));
        r.members().forEach(m -> byMember.remove(m.asLong(), identity.asKey()));
        for (final Consumer<TargetIdentity> l : removed) {
            try {
                l.accept(identity);
            } catch (final RuntimeException ex) {
                LOG.error("Stint: a client record listener threw: {}", ex.toString());
            }
        }
        forgetSteps(r, Set.of());
    }

    /** Tells the client halves of a record's steps that they are forgotten, but for the types named. */
    private void forgetSteps(final ClientRecord r, final Set<ResourceLocation> but) {
        for (final ClientStep st : r.steps()) if (!but.contains(st.type())) clients.apply(st.type()).ifPresent(c -> {
            try {
                c.forgotten(new ClientStepQuery(r, st));
            } catch (final RuntimeException ex) {
                LOG.error("Stint: the client half of {} threw: {}", st.type(), ex.toString());
            }
        });
    }

    /** The record held under an identity key (a timed input names its owner by key), 0.2.0. */
    public Optional<ClientRecord> byKey(final String key) {
        return Optional.ofNullable(byKey.get(key));
    }

    /** Every record this client holds. */
    public List<ClientRecord> all() {
        return List.copyOf(byKey.values());
    }

    /** Leaving a world or a dimension: every record goes. */
    public void clear() {
        for (final ClientRecord r : List.copyOf(byKey.values())) drop(r.identity());
    }

    // ---- reading ---------------------------------------------------------------------------------------------------

    @Override
    public Optional<ClientRecord> get(final TargetIdentity identity) {
        return Optional.ofNullable(byKey.get(identity.asKey()));
    }

    @Override
    public Optional<ClientRecord> at(final BlockPos pos) {
        final String key = byMember.get(pos.asLong());
        if (key != null) return Optional.ofNullable(byKey.get(key));
        for (final ClientRecord r : byKey.values()) {
            if (r.identity().id() instanceof TargetId.Zone z && pos.getX() >= z.corner().getX() && pos.getX() < z.corner().getX() + z.size().getX()
                    && pos.getY() >= z.corner().getY() && pos.getY() < z.corner().getY() + z.size().getY()
                    && pos.getZ() >= z.corner().getZ() && pos.getZ() < z.corner().getZ() + z.size().getZ()) return Optional.of(r);
        }
        return Optional.empty();
    }

    @Override
    public Optional<ClientRecord> of(final Entity entity) {
        for (final ClientRecord r : byKey.values()) {
            if (r.identity().id() instanceof TargetId.OfEntity e && e.uuid().equals(entity.getUUID())) return Optional.of(r);
        }
        return Optional.empty();
    }

    @Override
    public void onUpdate(final Consumer<ClientRecord> listener) {
        updated.add(listener);
    }

    @Override
    public void onRemoved(final Consumer<TargetIdentity> listener) {
        removed.add(listener);
    }

    @Override
    public ClientRecords records() {
        return this;
    }

    // ---- acting ----------------------------------------------------------------------------------------------------

    @Override
    public void linked(final dev.acemagex.stint.net.Payloads.Linked linked) {
        LinkClient.INSTANCE.linked(linked);
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void act(final TargetIdentity target, final String step, final Object act) {
        final ClientRecord r = byKey.get(target.asKey());
        if (r == null) return;
        final Optional<ClientStep> st = r.steps().stream().filter(s -> s.id().equals(step)).findFirst();
        final Optional<StepType<?, ?, ?>> t = st.map(ClientStep::type).flatMap(types);
        if (t.isEmpty() || Minecraft.getInstance().level == null) return;
        // 0.9.0: a live session's act is its mechanic's, named in the step's shown data
        final Optional<dev.acemagex.stint.api.LiveMechanic<?, ?, ?, ?>> m = dev.acemagex.stint.net.LiveWire.mechanic(st.get().shown()).flatMap(mechanics);
        if (m.isPresent()) {
            send(target, step, dev.acemagex.stint.net.LiveWire.act(m.get(), act, Minecraft.getInstance().level.registryAccess()));
            return;
        }
        send(target, step, dev.acemagex.stint.net.LiveWire.bytes(((StepType) t.get()).acts(), act, Minecraft.getInstance().level.registryAccess()));
    }

    private static void send(final TargetIdentity target, final String step, final byte[] bytes) {
        if (bytes.length > dev.acemagex.stint.api.Acts.MAX_BYTES) {
            LOG.error("Stint: an act on {} is {} bytes, past {}: not sent", step, bytes.length, dev.acemagex.stint.api.Acts.MAX_BYTES);
            return;
        }
        PacketDistributor.sendToServer(new Payloads.Act(target, step, bytes));
    }
}
