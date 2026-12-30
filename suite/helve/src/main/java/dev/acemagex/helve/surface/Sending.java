package dev.acemagex.helve.surface;

import dev.acemagex.helve.api.Answer;
import dev.acemagex.helve.api.Look;
import dev.acemagex.helve.api.Offer;
import dev.acemagex.helve.api.Place;
import dev.acemagex.helve.api.Places;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.api.Use;
import dev.acemagex.helve.surface.SurfaceService.Surface;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * An arrow sends a thing from its surface to one nearby (the author's ruling, 2026-12-22). Both owners are asked before either is told to
 * do anything, and both are told within one call, so the thing is always in one place.
 */
final class Sending {

    /** Blocks between two surfaces at most, sideways and up or down. */
    private static final int NEAR = 4;
    private static final int NEAR_UP = 2;

    private final SurfaceService service;

    Sending(final SurfaceService service) {
        this.service = service;
    }

    private record To(Surface surface, Place place) {
    }

    /** @param why the nearest surface's reason for taking nothing */
    private record Found(List<SendOrder.Spot<To>> spots, Optional<Component> why) {
    }

    private Optional<Offer> offer(final ServerPlayer p, final Surface s, final String arrow) {
        return service.ask(s, "offers", () -> s.owner().offers(p, arrow), Optional.<Offer>empty()).filter(o -> s.parts().revision(o.from()).isPresent());
    }

    private static boolean near(final BlockPos a, final BlockPos b) {
        return Math.abs(a.getX() - b.getX()) <= NEAR && Math.abs(a.getZ() - b.getZ()) <= NEAR && Math.abs(a.getY() - b.getY()) <= NEAR_UP;
    }

    /** Protected land is told of only where the thing would go otherwise: what never takes it has nothing to say. */
    Places places(final ServerPlayer p, final Surface to, final ItemStack thing) {
        final Places here = service.ask(to, "places", () -> to.owner().places(p, thing.copy()), Places.NONE);
        return here.places().isEmpty() || SurfaceService.open(p, to) ? here : Places.none(SurfaceService.PROTECTED);
    }

    private Found find(final ServerPlayer p, final Surface from, final ItemStack thing) {
        final List<SendOrder.Spot<To>> spots = new ArrayList<>();
        Optional<Component> why = Optional.empty();
        double nearest = Double.MAX_VALUE;
        for (final Surface to : service.all(p)) {
            if (to == from || !near(from.id().pos(), to.id().pos()) || !SurfaceService.loaded(to)) continue;
            final Places here = places(p, to, thing);
            final double far = from.origin().distanceToSqr(to.origin());
            for (final Place x : here.places()) {
                if (to.parts().revision(x.part()).isPresent()) spots.add(new SendOrder.Spot<>(new To(to, x), x.full(), x.preferred(), far, to.id().pos(), to.id().kind().toString()));
            }
            if (here.places().isEmpty() && here.why().isPresent() && far < nearest) {
                nearest = far;
                why = here.why();
            }
        }
        return new Found(SendOrder.sorted(spots), why);
    }

    /** Where the arrow points for this player, and what it says. */
    void asked(final ServerPlayer p, final SurfaceMessages.AskSend m) {
        final Surface s = service.within(p, m.id(), m.part());
        if (s == null || !s.parts().part(m.part()).arrow()) return;
        final Optional<Offer> offer = offer(p, s, m.part());
        if (offer.isEmpty()) {
            PacketDistributor.sendToPlayer(p, new SurfaceMessages.Aims(m.id(), m.part(), Look.NOTHING, Optional.empty(), m.turn()));
            return;
        }
        final ItemStack thing = offer.get().thing();
        final Found found = find(p, s, thing);
        final Component what = Component.translatable("helve.send.what", thing.getHoverName());
        final Optional<To> to = SendOrder.choose(found.spots(), t -> m.chosen().filter(c -> c.to().equals(t.surface().id()) && c.part().equals(t.place().part())).isPresent(),
                m.chosen().filter(SurfaceMessages.Choice::full).isPresent(), m.next());
        final Look look;
        if (to.isPresent()) look = Look.words(Component.translatable("helve.send.to", to.get().place().name()), to.get().place().note(),
                grey(found.spots().size() == 1 ? "helve.send.click" : "helve.send.click_or_step"));
        else if (found.spots().isEmpty()) look = Look.words(what, found.why().orElseGet(() -> Component.translatable("helve.send.nowhere").withStyle(ChatFormatting.RED)));
        else look = Look.words(what, Component.translatable("helve.send.full").withStyle(ChatFormatting.RED), grey("helve.send.choose"));
        // An owner may have changed something while it was asked: then this answer has no aim, and the next one is right.
        final var here = s.parts().revision(offer.get().from());
        PacketDistributor.sendToPlayer(p, new SurfaceMessages.Aims(m.id(), m.part(), look, to.flatMap(t -> {
            final var there = t.surface().parts().revision(t.place().part());
            return here.isPresent() && there.isPresent()
                    ? Optional.of(new SurfaceMessages.Aim(t.surface().id(), t.place().part(), here.getAsInt(), there.getAsInt(), t.place().full(), thing)) : Optional.empty();
        }), m.turn()));
    }

    private static Component grey(final String key) {
        return Component.translatable(key).withStyle(ChatFormatting.GRAY);
    }

    void send(final ServerPlayer p, final SurfaceMessages.Send m) {
        final Surface s = service.within(p, m.id(), m.part());
        if (s == null || !s.parts().part(m.part()).arrow()) return;
        final Surface to = service.find(p, m.to());
        // First everything is asked. Nothing below this line and above "from here on" changes anything.
        if (service.refused(s, new Use(p, m.id(), m.part(), Use.Phase.PRESS))) return;
        final Optional<Offer> offer = offer(p, s, m.part());
        if (offer.isEmpty() || to == null || to == s || !near(m.id().pos(), m.to().pos()) || !SurfaceService.loaded(to)) {
            changed(p);
            return;
        }
        final ItemStack thing = offer.get().thing();
        final Places places = places(p, to, thing);
        if (places.places().stream().noneMatch(x -> x.part().equals(m.toPart()))) {
            SurfaceService.tell(p, places.why().orElseGet(() -> Component.translatable("helve.refused.changed")));
            return;
        }
        final Answer may = service.ask(to, "mayReceive", () -> to.owner().mayReceive(p, m.toPart(), thing.copy()), Answer.NO);
        if (!may.yes()) {
            may.reason().ifPresent(r -> SurfaceService.tell(p, r));
            return;
        }
        if (!SurfaceService.still(s, offer.get().from(), m.seen()) || !SurfaceService.still(to, m.toPart(), m.seenThere())) {
            changed(p);
            return;
        }
        final Vec3 start = s.box(offer.get().from()).getCenter();
        // From here on the thing is on its way: whatever goes wrong, it ends with one of the two owners or with the player.
        final String from = offer.get().from();
        ItemStack given;
        try {
            given = Objects.requireNonNull(s.owner().give(p, m.part()), "give").copy();
        } catch (final RuntimeException | LinkageError | AssertionError | StackOverflowError e) {
            service.fault(s, "give", e);
            given = SurfaceService.still(s, from, m.seen()) ? ItemStack.EMPTY : thing.copy();   // a changed part: it was taken off already
        }
        if (given.isEmpty()) {
            changed(p);
            return;
        }
        if (SurfaceService.still(s, from, m.seen())) s.parts().touch(from);   // so that a second click can't send what the player hasn't seen
        boolean taken = false;
        if (ItemStack.matches(given, thing) && SurfaceService.still(to, m.toPart(), m.seenThere())) {
            try {
                to.owner().receive(p, m.toPart(), given.copy());
                taken = true;
            } catch (final RuntimeException | LinkageError | AssertionError | StackOverflowError e) {
                service.fault(to, "receive", e);
                taken = !SurfaceService.still(to, m.toPart(), m.seenThere());   // a changed part: it was laid down already
            }
            if (taken && SurfaceService.still(to, m.toPart(), m.seenThere())) to.parts().touch(m.toPart());
        }
        if (!taken) {
            p.getInventory().placeItemBackInInventory(given);
            changed(p);
            return;
        }
        // From a surface of their own, only they see it fly: where that surface stands is nobody else's business.
        (s.isPrivate() ? s : to).tell(new SurfaceMessages.Flew(p.serverLevel().dimension(), start, m.to(), m.toPart(), p.serverLevel().getGameTime()));
    }

    private static void changed(final ServerPlayer p) {
        SurfaceService.tell(p, SurfaceService.CHANGED);
    }
}
