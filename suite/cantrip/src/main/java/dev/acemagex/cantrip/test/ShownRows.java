package dev.acemagex.cantrip.test;

import static dev.acemagex.cantrip.test.StaffRows.data;
import static dev.acemagex.cantrip.test.StaffRows.give;
import static dev.acemagex.cantrip.test.StaffRows.slice;
import static dev.acemagex.cantrip.test.WorldRows.mob;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.cantrip.test.Rows.Row;
import dev.acemagex.cantrip.world.CreatureView;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.RuleContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

/** What shows of a creature: the pack's resistance displays, and what is seen by looking at it. The slice's one display, Fire's,
 *  runs {@code cantrip:test_note}, which writes down whom it was run for and the number it was given. */
public final class ShownRows {

    private ShownRows() {
    }

    private record Note(UUID who, int value) { }

    private static final List<Note> NOTES = new ArrayList<>();

    /** {@code cantrip:test_note}, only under the test switch. */
    public static void registerHeddle(final RegisterHeddleEvent e) {
        e.outcome(Cantrip.id("test_note"), (settings, reader) -> {
            final DataResult<Quantity> value = reader.quantity(settings.get("value"));
            return value.map(q -> new Outcome() {
                @Override
                public void apply(final RuleContext ctx, final Outputs outputs) {
                    ctx.entity().ifPresent(x -> NOTES.add(new Note(x.getUUID(), (int) q.value(ctx))));
                }

                @Override
                public JsonObject source() {
                    return settings;
                }
            });
        });
    }

    static void add(final Map<String, Consumer<Row>> rows) {
        rows.put("resistance-shown", ShownRows::shown);
        rows.put("resistance-shown-staff", ShownRows::shownStaff);
        rows.put("resistance-shown-again", ShownRows::shownAgain);
        rows.put("creature-view", ShownRows::view);
    }

    private static List<Integer> notes(final Entity e) {
        return NOTES.stream().filter(n -> n.who().equals(e.getUUID())).map(Note::value).toList();
    }

    /** A creature that comes into a level is shown for what it resists, once; one that resists nothing is not. */
    private static void shown(final Row r) {
        final LivingEntity[] e = new LivingEntity[3];
        r.then(5, () -> {
            e[0] = mob(r, EntityType.IRON_GOLEM, 0, 5);
            e[1] = mob(r, EntityType.SILVERFISH, 3, 5);
            e[2] = mob(r, EntityType.RAVAGER, -4, 5);
        }).then(10, () -> {
            r.equal(List.of(50), notes(e[0]), "shown of a golem's Fire");
            r.equal(List.of(-25), notes(e[1]), "shown of a silverfish's Fire");
            r.equal(List.of(), notes(e[2]), "shown of a creature Fire is nothing special to");
        });
    }

    /** A player is shown at 0 as they come, and again whenever another staff makes it another number. */
    private static void shownStaff(final Row r) {
        final StandIn s = r.player("shownstaff");
        final ServerPlayer p = s.player;
        final StaffData birch = data("s1").withWood(Optional.of(slice("w2"))).withId(UUID.randomUUID());
        r.then(5, () -> {
            r.equal(List.of(0), notes(p), "shown of a player who comes with no staff");
            give(r, p, birch);
        }).then(3, () -> {
            r.equal(List.of(0, 20), notes(p), "shown once they bear a staff of birch");
            give(r, p, data("s1").withWood(Optional.of(slice("w1"))).withId(UUID.randomUUID()));
        }).then(3, () -> {
            r.equal(List.of(0, 20, 0), notes(p), "shown once their staff is of oak");
            give(r, p, data("s2").withWood(Optional.of(slice("w1"))).withId(UUID.randomUUID()));
        }).then(3, () -> {
            r.equal(List.of(0, 20, 0), notes(p), "shown for a staff that makes no difference");
            give(r, p, birch);
        }).then(3, () -> p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY)).then(3, () -> r.equal(List.of(0, 20, 0, 20, 0), notes(p), "shown once the staff is gone"));
    }

    /** When the files have been read again everyone in the level is shown again: the pack may show it another way now. */
    private static void shownAgain(final Row r) {
        final Mob[] m = new Mob[2];
        final Object[] was = new Object[1];
        final CompletableFuture<?>[] done = new CompletableFuture<?>[1];
        r.then(5, () -> {
            m[0] = mob(r, EntityType.IRON_GOLEM, 0, 5);
            m[1] = mob(r, EntityType.RAVAGER, -4, 5);
        }).then(10, () -> {
            r.equal(List.of(50), notes(m[0]), "shown of a golem that has just come");
            was[0] = Cantrip.definitions();
            done[0] = r.level.getServer().reloadResources(r.level.getServer().getPackRepository().getSelectedIds());
        }).until(() -> done[0].isDone() && Cantrip.definitions() != was[0], "the files were never read again").then(10, () -> {
            r.equal(List.of(50, 50), notes(m[0]), "shown of the golem after a reload");
            r.equal(List.of(), notes(m[1]), "shown of a creature Fire is nothing special to, after a reload");
        });
    }

    private static List<String> keys(final CreatureView v) {
        return v.lines().stream().map(Component::getContents).map(c -> c instanceof TranslatableContents t ? t.getKey() : "words of no key").toList();
    }

    private static Map<ResourceLocation, Integer> resists(final CreatureView v) {
        final Map<ResourceLocation, Integer> out = new java.util.TreeMap<>();
        v.resists().forEach(x -> out.put(x.element(), x.value()));
        return out;
    }

    private static CreatureView seen(final Row r, final LivingEntity e) {
        final CreatureView v = CreatureView.of(e).orElseThrow(() -> new IllegalStateException("nothing is seen of " + e));
        final var sent = CreatureView.CODEC.encodeStart(NbtOps.INSTANCE, v).getOrThrow();
        r.equal(v, CreatureView.CODEC.parse(NbtOps.INSTANCE, sent).getOrThrow(), "what a client is sent");
        return v;
    }

    /** What a player sees by looking: a Kind, what it resists as it stands now, and its break meter. */
    private static void view(final Row r) {
        final StandIn s = r.player("looker");
        final ServerPlayer p = s.player;
        final LivingEntity[] e = new LivingEntity[2];
        r.then(5, () -> {
            give(r, p, data("s3"));
            e[0] = mob(r, EntityType.IRON_GOLEM, 0, 5);
            e[1] = mob(r, EntityType.PIG, 4, 5);
        }).then(5, () -> {
            final CreatureView v = seen(r, e[0]);
            r.equal(its("k2"), v.kind(), "the golem's Kind");
            r.equal(Map.of(Cantrip.id("fire"), 50, Cantrip.id("ice"), 50, Cantrip.id("physical"), 50, Cantrip.id("lightning"), -50, Cantrip.id("holy"), 10, Cantrip.id("poison"), 100), resists(v), "what it resists");
            r.equal(List.of("cantrip.creature.kind", "cantrip.creature.resists", "cantrip.creature.weak"), keys(v), "said of a golem nobody has hit");
            r.check(CreatureView.of(e[1]).isEmpty(), "something is seen of a pig");
            WorldRows.lookAt(p, e[0]);
            r.equal(dev.acemagex.cantrip.engine.Battle.CastResult.CAST, Cantrip.worlds().at(r.level).battle().cast(Cantrip.worlds().at(r.level).combatant(p), 0), "the cast");
        }).until(() -> CreatureView.of(e[0]).orElseThrow().fill() > 0, "the golem's meter never filled").then(0, () ->
                r.equal(List.of("cantrip.creature.kind", "cantrip.creature.resists", "cantrip.creature.weak", "cantrip.creature.break"), keys(seen(r, e[0])), "said of a golem that was hit"));
    }

    private static Optional<ResourceLocation> its(final String path) {
        return Optional.of(slice(path));
    }
}
