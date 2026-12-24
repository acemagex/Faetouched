package dev.acemagex.cantrip.test;

import static dev.acemagex.cantrip.test.StaffRows.data;
import static dev.acemagex.cantrip.test.StaffRows.give;
import static dev.acemagex.cantrip.test.StaffRows.slice;
import static dev.acemagex.cantrip.test.WorldRows.lookAt;
import static dev.acemagex.cantrip.test.WorldRows.mob;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.cast.Messages;
import dev.acemagex.cantrip.cast.Messages.Answer;
import dev.acemagex.cantrip.cast.Messages.CastAnswer;
import dev.acemagex.cantrip.cast.Messages.CastRequest;
import dev.acemagex.cantrip.cast.SpellShape;
import dev.acemagex.cantrip.engine.ResolvedSpell;
import dev.acemagex.cantrip.test.Rows.Row;
import dev.acemagex.cantrip.world.CantripEntities;
import dev.acemagex.cantrip.world.SpellBolt;
import dev.acemagex.heddle.api.ClaimPlace;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.InputClaim;
import dev.acemagex.heddle.api.InputClaimRequest;
import dev.acemagex.heddle.api.InputClaims;
import dev.acemagex.heddle.api.PickButton;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** From a press's message to its answer (the sketch of 0.4.0, section 4): each request goes through the wire form and the
 *  method the network calls. */
final class CastRows {

    private CastRows() {
    }

    static void add(final Map<String, Consumer<Row>> rows) {
        rows.put("cast-key", CastRows::key);
        rows.put("cast-use", CastRows::use);
        rows.put("cast-roll", CastRows::roll);
        rows.put("cast-put-away", CastRows::putAway);
        rows.put("cast-claimed", CastRows::claimed);
        rows.put("cast-no-place", CastRows::noPlace);
        rows.put("cast-empty", CastRows::empty);
        rows.put("cast-slot", CastRows::slot);
        rows.put("cast-nonsense", CastRows::nonsense);
        rows.put("cast-dying", CastRows::dying);
        rows.put("cast-creative", CastRows::creative);
        rows.put("cast-told", CastRows::told);
        rows.put("cast-bolts", CastRows::bolts);
        rows.put("cast-bolt-edge", CastRows::edge);
    }

    private static int presses;

    /** Sends a press as a client would, looking where the player looks; its number. */
    private static int press(final ServerPlayer p, final int face, final InteractionHand hand, final boolean use) {
        return send(p, new CastRequest(++presses, face - 1, hand, use, p.getYRot(), p.getXRot()));
    }

    private static int press(final ServerPlayer p, final int face) {
        return press(p, face, InteractionHand.MAIN_HAND, false);
    }

    private static int send(final ServerPlayer p, final CastRequest m) {
        final FriendlyByteBuf b = new FriendlyByteBuf(Unpooled.buffer());
        CastRequest.CODEC.encode(b, m);
        Cantrip.casting().request(p, CastRequest.CODEC.decode(b));
        return m.press();
    }

    private static List<Answer> answers(final StandIn s) {
        return s.sent(CastAnswer.class).stream().map(CastAnswer::answer).toList();
    }

    private static float lost(final LivingEntity e) {
        return e.getMaxHealth() - e.getHealth();
    }

    /** The hit lands inside the message's own handling, aimed by the look the message brought. */
    private static void key(final Row r) {
        final StandIn s = r.player("key");
        final ServerPlayer p = s.player;
        final Mob[] m = new Mob[1];
        r.then(5, () -> {
            give(r, p, data("s2"));
            m[0] = mob(r, EntityType.RAVAGER, 0, 8);
        }).then(2, () -> {
            lookAt(p, m[0]);
            final float yaw = p.getYRot();
            final float pitch = p.getXRot();
            p.absRotateTo(yaw + 90, 0);
            s.all();
            final int n = send(p, new CastRequest(++presses, 0, InteractionHand.MAIN_HAND, false, yaw, pitch));
            r.check(lost(m[0]) > 0, "nothing was hit when the message had been handled");
            final List<CastAnswer> a = s.sent(CastAnswer.class);
            r.equal(1, a.size(), "answers");
            r.equal(n, a.get(0).press(), "the press answered");
            r.equal(Answer.CAST, a.get(0).answer(), "the answer");
            r.check(a.get(0).micros() > 0, "no time was measured");
            r.equal(1, Cantrip.casting().last(p).orElseThrow().hits(), "hits told by /cantrip last");
        });
    }

    /** Each bolt says which of which press it is, for the client that drew it at the press; one that no press let go says none. */
    private static void bolts(final Row r) {
        final ServerPlayer p = r.player("bolts", 0, -10).player;
        r.then(5, () -> {
            give(r, p, data("s1+l1"));
            p.absRotateTo(0, 0);
        }).then(2, () -> {
            final int n = press(p, 1);
            r.equal(List.of(new SpellBolt.Press(n, 0), new SpellBolt.Press(n, 1), new SpellBolt.Press(n, 2)), said(r), "the bolts of a press");
        }).then(30, () -> {
            r.equal(List.of(), said(r), "bolts still flying");
            WorldRows.cast(r, p, 0);
            r.equal(3, said(r).size(), "a control: bolts of a cast of no press's");
            r.equal(List.of(0), said(r).stream().map(SpellBolt.Press::number).distinct().toList(), "the press they name");
        });
    }

    /** A bolt that flies out of the chunks where creatures move is over: no tick would ever end it there. */
    private static void edge(final Row r) {
        final ServerPlayer p = r.player("edge", 0, 12).player;
        final BlockPos past = r.floor.offset(0, 1, 40);
        r.then(5, () -> {
            give(r, p, data("s1+l1"));
            p.absRotateTo(0, 0);
        }).then(2, () -> {
            r.check(r.level.isLoaded(past), "a control: the place past the edge is not loaded");
            r.check(!r.level.isPositionEntityTicking(past), "a control: creatures move past the edge");
            WorldRows.cast(r, p, 0);
            r.equal(3, said(r).size(), "bolts of the cast");
        }).then(30, () -> r.equal(List.of(), said(r), "bolts left hanging at the edge"));
    }

    private static List<SpellBolt.Press> said(final Row r) {
        return r.level.getEntities(CantripEntities.BOLT.get(), new AABB(r.floor).inflate(40), b -> b.isAlive()).stream().map(SpellBolt::press)
                .sorted(Comparator.comparingInt(SpellBolt.Press::nth)).toList();
    }

    /** By the staff's own use only that hand's staff casts; a key takes either hand's. */
    private static void use(final Row r) {
        final StandIn s = r.player("use");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            give(r, p, data("s3"));
            s.all();
            press(p, 1, InteractionHand.OFF_HAND, true);
            r.equal(List.of(Answer.NOT_ALLOWED), answers(s), "the other hand's use");
            press(p, 1, InteractionHand.MAIN_HAND, true);
            r.equal(List.of(Answer.CAST), answers(s), "the staff's own hand");
        }).then(45, () -> {
            final ItemStack staff = p.getItemInHand(InteractionHand.MAIN_HAND);
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            p.setItemInHand(InteractionHand.OFF_HAND, staff);
            s.all();
            press(p, 1);
            r.equal(List.of(Answer.CAST), answers(s), "a key with the staff in the off hand");
        });
    }

    /** Four faces in four ticks: all four cast, ten ticks apart, in the order pressed. */
    private static void roll(final Row r) {
        final StandIn s = r.player("roll");
        final ServerPlayer p = s.player;
        final List<CastAnswer> all = new ArrayList<>();
        final int[] n = new int[4];
        r.then(5, () -> {
            give(r, p, data("s1", "s2", "s3", "s4"));
            p.absRotateTo(0, 60);
            s.all();
        });
        for (int i = 0; i < 4; i++) {
            final int face = i + 1;
            r.then(1, () -> n[face - 1] = press(p, face));
        }
        for (int i = 0; i < 4; i++) r.then(10, () -> all.addAll(s.sent(CastAnswer.class)));
        r.then(1, () -> {
            all.addAll(s.sent(CastAnswer.class));
            r.equal(List.of(Answer.CAST, Answer.KEPT, Answer.KEPT, Answer.KEPT, Answer.CAST, Answer.CAST, Answer.CAST), all.stream().map(CastAnswer::answer).toList(), "answers");
            r.equal(List.of(n[0], n[1], n[2], n[3], n[1], n[2], n[3]), all.stream().map(CastAnswer::press).toList(), "to the presses");
        });
    }

    private static void putAway(final Row r) {
        final StandIn s = r.player("away2");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            give(r, p, data("s1", "s2"));
            s.all();
            press(p, 1);
            press(p, 2);
            r.equal(List.of(Answer.CAST, Answer.KEPT), answers(s), "two presses");
            p.getInventory().selected = 5;
        }).then(2, () -> r.equal(List.of(Answer.DROPPED), answers(s), "the kept one, with the staff put away"))
                .then(20, () -> {
                    p.getInventory().selected = 0;
                }).then(5, () -> r.equal(List.of(), answers(s), "after taking it up again"));
    }

    /** A place something above the spells has is not cast at; the block beside it is. */
    private static void claimed(final Row r) {
        final StandIn s = r.player("claimed");
        final ServerPlayer p = s.player;
        final InputClaim[] c = new InputClaim[1];
        final BlockPos at = r.floor.offset(0, 2, 2);
        r.then(5, () -> {
            give(r, p, data("s3"));
            r.level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
            c[0] = HeddleApi.inputClaims().claim(new InputClaimRequest(Cantrip.id("test"), r.level, new ClaimPlace.Blocks(java.util.Set.of(at)), InputClaims.STINT_BAND, java.util.Set.of(PickButton.USE)));
            WorldRows.look(p, at.getCenter());
            s.all();
            press(p, 1);
            press(p, 1, InteractionHand.MAIN_HAND, true);
            r.equal(List.of(Answer.CLAIMED, Answer.CLAIMED), answers(s), "a key and a use at a claimed block");
            c[0].stop();
            press(p, 1);
            r.equal(List.of(Answer.CAST), answers(s), "the same with the claim gone");
        });
    }

    /** Nowhere to stand within range: refused, and nothing spent. */
    private static void noPlace(final Row r) {
        final StandIn s = r.player("noplace");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            give(r, p, data("s4", "s5", "s6"));
            WorldRows.look(p, p.getEyePosition().add(0, 20, 0.5));
            s.all();
            press(p, 1);
            press(p, 2);
            press(p, 3);
            r.equal(List.of(Answer.NO_PLACE, Answer.NO_PLACE, Answer.NO_PLACE), answers(s), "a zone, a summon and a blink at the sky");
            r.check(StaffRows.on(p.getItemInHand(InteractionHand.MAIN_HAND)).charges().spells().values().stream().allMatch(x -> x.spent() == 0), "a charge went");
            // Ground under them, taken by another creature, and stone all round it.
            for (final BlockPos b : BlockPos.betweenClosed(r.floor.offset(-4, 1, -4), r.floor.offset(4, 4, 4))) {
                if (b.getX() != r.floor.getX() || b.getZ() != r.floor.getZ()) r.level.setBlockAndUpdate(b, Blocks.STONE.defaultBlockState());
            }
            final Mob there = mob(r, EntityType.SILVERFISH, 0, 0);
            WorldRows.look(p, p.position());
            press(p, 2);
            r.equal(List.of(Answer.NO_PLACE), answers(s), "a summon with no room for its body");
            there.discard();
            for (final BlockPos b : BlockPos.betweenClosed(r.floor.offset(-4, 1, -4), r.floor.offset(4, 4, 4))) r.level.setBlockAndUpdate(b, Blocks.AIR.defaultBlockState());
            WorldRows.look(p, Vec3.atBottomCenterOf(r.floor.offset(0, 1, 4)));
            press(p, 1);
            r.equal(List.of(Answer.CAST), answers(s), "the zone at the ground");
        });
    }

    private static void empty(final Row r) {
        final StandIn s = r.player("empty");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            give(r, p, data("s3", ""));
            for (int i = 0; i < 20; i++) r.staves.of(p.getUUID()).spend(slice("s3"), 0, java.util.Optional.empty(), false, 0);
            s.all();
            press(p, 1);
            press(p, 2);
            r.equal(List.of(Answer.NO_CHARGE, Answer.NO_SPELL), answers(s), "a spent face and an empty one");
        });
    }

    /** The slot's own packet just before the press, as the client sends it: the staff scrolled to a moment ago casts. */
    private static void slot(final Row r) {
        final StandIn s = r.player("slot");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            give(r, p, data("s3"));
            p.connection.handleSetCarriedItem(new ServerboundSetCarriedItemPacket(4));
            s.all();
            press(p, 1);
            r.equal(List.of(Answer.NOT_ALLOWED), answers(s), "with another slot in hand");
            p.connection.handleSetCarriedItem(new ServerboundSetCarriedItemPacket(0));
            press(p, 1);
            r.equal(List.of(Answer.CAST), answers(s), "with the slot sent first");
        });
    }

    private static void nonsense(final Row r) {
        final StandIn s = r.player("nonsense");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            give(r, p, data("s3"));
            s.all();
            send(p, new CastRequest(1, 4, InteractionHand.MAIN_HAND, false, 0, 0));
            send(p, new CastRequest(2, -1, InteractionHand.MAIN_HAND, false, 0, 0));
            send(p, new CastRequest(3, 0, InteractionHand.MAIN_HAND, false, Float.NaN, 0));
            send(p, new CastRequest(4, 0, InteractionHand.MAIN_HAND, false, 0, Float.POSITIVE_INFINITY));
            r.equal(List.of(), answers(s), "answers to nonsense");
            for (int i = 0; i < 20; i++) press(p, 2);
            final List<Answer> many = answers(s);
            r.equal(8L, many.stream().filter(x -> x == Answer.NO_SPELL).count(), "presses looked at of twenty in a tick");
            r.equal(12L, many.stream().filter(x -> x == Answer.DROPPED).count(), "and told let go");
            for (int i = 0; i < 200; i++) press(p, 2);
            r.equal(44, answers(s).size(), "answers to two hundred more");
            final var fake = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(r.level);
            send(fake, new CastRequest(5, 0, InteractionHand.MAIN_HAND, false, 0, 0));
            r.check(Cantrip.casting().last(fake).isEmpty(), "a machine's stand-in was let cast");
        });
    }

    /** A press that comes in after its player has died, and one kept as they died: both are told let go. */
    private static void dying(final Row r) {
        final StandIn s = r.player("dying");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            give(r, p, data("s1", "s2"));
            s.all();
            press(p, 1);
            press(p, 2);
            r.equal(List.of(Answer.CAST, Answer.KEPT), answers(s), "two presses");
            p.hurt(r.level.damageSources().genericKill(), 10_000);
            press(p, 1);
            r.equal(List.of(Answer.DROPPED), answers(s), "one after their death");
        }).then(2, () -> r.equal(List.of(Answer.DROPPED), answers(s), "the one that waited"));
    }

    private static void creative(final Row r) {
        final StandIn s = r.player("creative");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            give(r, p, data("s3"));
            p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            s.all();
            press(p, 1);
            r.equal(List.of(Answer.CAST), answers(s), "in creative");
            r.equal(0, r.staves.of(p.getUUID()).state(slice("s3")).spent(), "charges spent");
            press(p, 1);
            r.equal(List.of(Answer.KEPT), answers(s), "a second in its recovery");
        });
    }

    /** What the caster's client is told: the staff worked out once, its counts when one moves and not as time goes by. */
    private static void told(final Row r) {
        final StandIn s = r.player("told");
        final ServerPlayer p = s.player;
        r.then(5, () -> {
            s.all();
            give(r, p, data("s1+l1", "s3"));
        }).then(12, () -> {
            final List<Messages.LoadoutView> views = new ArrayList<>();
            final List<Messages.Charges> counts = new ArrayList<>();
            for (final Object m : s.all()) {
                if (!(m instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket c)) continue;
                if (c.payload() instanceof Messages.LoadoutView v) views.add(v);
                if (c.payload() instanceof Messages.Charges x) counts.add(x);
            }
            r.equal(1, views.size(), "times the staff was told");
            r.equal(1, counts.size(), "times its charges were told");
            final Messages.FaceView one = views.get(0).faces().get(0);
            r.equal(slice("s1"), one.spell().orElseThrow(), "its first spell");
            r.equal(slice("l1"), one.glyph().orElseThrow(), "its glyph");
            r.equal(ResolvedSpell.Design.DESIGNED, one.design(), "their design");
            r.equal(SpellShape.Kind.BOLT, one.shape().kind(), "how it goes");
            r.equal(SpellShape.Kind.BURST, views.get(0).faces().get(1).shape().kind(), "how the second goes");
            final FriendlyByteBuf b = new FriendlyByteBuf(Unpooled.buffer());
            Messages.LoadoutView.CODEC.encode(b, views.get(0));
            r.equal(views.get(0), Messages.LoadoutView.CODEC.decode(b), "the staff read back");
            Messages.Charges.CODEC.encode(b, counts.get(0));
            r.equal(counts.get(0), Messages.Charges.CODEC.decode(b), "the charges read back");
            p.absRotateTo(0, 0);
            press(p, 1);
            final List<Messages.Charges> after = s.sent(Messages.Charges.class);
            r.equal(1, after.size(), "told at once after a cast");
            r.equal(after.get(0).faces().get(0).max() - 1, after.get(0).faces().get(0).current(), "its count");
            r.equal(10, after.get(0).recovery(), "the recovery");
        }).then(9, () -> r.equal(0, s.sent(Messages.Charges.class).size(), "told again while only time went by"));
    }
}
