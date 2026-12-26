package dev.acemagex.haftandhelm.wear;

import dev.acemagex.haftandhelm.api.item.WearingArmor;
import dev.acemagex.haftandhelm.data.Cause;
import dev.acemagex.haftandhelm.data.Piece;
import dev.acemagex.haftandhelm.data.Symptoms;
import dev.acemagex.haftandhelm.data.Tool;
import dev.acemagex.haftandhelm.data.Trait;
import dev.acemagex.heddle.api.RuleContext;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.ArmorHurtEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** What garments of parts do to a blow, what it does to them, and what wearing them does. On the server only. */
public final class Garments {

    /** How often a worn garment is asked what wears it for being worn: once a second. */
    private static final int WORN_TICKS = 20;

    /** How far from the wearer, body to body, someone may stand and be pricked: past any arm's reach, short of a beam's or a boom's. */
    private static final double PRICKS_WITHIN = 6;

    private final Wearing wearing;

    public Garments(final Wearing wearing) {
        this.wearing = wearing;
    }

    /** One garment on a body. */
    private record On(EquipmentSlot slot, ItemStack stack) { }

    private static List<On> on(final LivingEntity who) {
        final List<On> out = new ArrayList<>();
        for (final EquipmentSlot slot : EquipmentSlot.values()) {
            final ItemStack stack = who.getItemBySlot(slot);
            if (slot.isArmor() && stack.getItem() instanceof WearingArmor) out.add(new On(slot, stack));
        }
        return out;
    }

    /** Asks to have the last word on what armour takes off this blow, which is also where its size is known: past shields and helmets. */
    public void incoming(final LivingIncomingDamageEvent e) {
        final LivingEntity who = e.getEntity();
        if (who.level().isClientSide() || on(who).isEmpty()) return;
        e.addReductionModifier(DamageContainer.Reduction.ARMOR, (blow, taken) -> struck(who, blow.getSource(), blow.getNewDamage(), taken));
    }

    /** The game's own count of armour wear, a quarter of the blow in whole points: ours is by the blow itself. */
    public void counted(final ArmorHurtEvent e) {
        for (final ArmorHurtEvent.ArmorEntry entry : e.getArmorMap().values()) if (entry.armorItemStack.getItem() instanceof WearingArmor) entry.newDamage = 0;
    }

    /** @return what armour takes off the blow, of which the game would have it take {@code taken} */
    private float struck(final LivingEntity who, final DamageSource source, final float blow, final float taken) {
        if (!(blow > 0)) return taken;
        final List<On> garments = on(who);
        final boolean stopped = !source.is(DamageTypeTags.BYPASSES_ARMOR);
        double past = 0;
        if (stopped) for (final On g : garments) if (finds(g, who)) past += share(g, who);
        final double by = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) ? 1 : let(garments, who, source);
        final float off = off(blow, taken, past, by);
        if (stopped) {
            for (final On g : garments) wearing.wear(g.stack(), Cause.On.STRUCK, blow, who, about(who, source), cause -> cause.by().isEmpty() || cause.by().get().test(source));
        }
        return off;
    }

    /**
     * What is taken off a blow in all.
     *
     * @param taken what the game would have armour take off
     * @param past the shares of that armour which the blow went past, together. They can come to more than the whole: something
     *     else may lower the wearer's armour to less than what their garments give
     * @param by how much of what is left the garments' pieces let by, 0 to 1
     */
    static float off(final float blow, final float taken, final double past, final double by) {
        final double left = blow - taken * (1 - Math.min(1, past));
        return (float) (blow - left * by);
    }

    /** Whether this blow finds a gap in the garment. In one that is of no use there is none to be heard. */
    private boolean finds(final On g, final LivingEntity who) {
        final Tool tool = wearing.toolOf(g.stack(), who.level()).orElse(null);
        if (tool == null || !wearing.symptoms(g.stack()).works()) return false;
        final Wear wear = wearing.wearOf(g.stack());
        for (final String place : tool.parts().keySet()) {
            final Symptoms.Gap gap = wear.state(tool, place).symptoms().gap().orElse(null);
            if (gap == null || who.getRandom().nextDouble() >= gap.chance()) continue;
            gap.sound().ifPresent(s -> Effects.play(s, who, 1));
            return true;
        }
        return false;
    }

    /** How much of the wearer's armour is this garment, 0 to 1. */
    private static float share(final On g, final LivingEntity who) {
        final double all = who.getAttributeValue(Attributes.ARMOR);
        final double[] own = {0};
        g.stack().forEachModifier(g.slot(), (attribute, m) -> {
            if (attribute.is(Attributes.ARMOR) && m.operation() == AttributeModifier.Operation.ADD_VALUE) own[0] += m.amount();
        });
        return all > 0 ? (float) Math.clamp(own[0] / all, 0, 1) : 0;
    }

    /** How much of such a blow what the garments are made of lets by, 0 to 1: each piece takes its share of what the others leave. */
    private double let(final List<On> garments, final LivingEntity who, final DamageSource source) {
        double by = 1;
        for (final On g : garments) {
            final double stands = wearing.symptoms(g.stack()).guards();
            for (final double share : shares(g.stack(), who.level(), source)) by *= 1 - Math.clamp(share * stands, 0, 1);
        }
        return by;
    }

    /** What each piece of a sound garment takes off such a blow: by its file, and by its traits. */
    private List<Double> shares(final ItemStack stack, final Level level, final DamageSource source) {
        final List<Double> out = new ArrayList<>();
        for (final Piece piece : wearing.pieces(stack, wearing.catalog(level))) for (final Piece.Against a : piece.against()) if (a.what().test(source)) out.add(a.share());
        for (final Wearing.Has has : wearing.traits(stack, wearing.catalog(level), level)) {
            for (final Trait.Against a : has.trait().against()) if (a.what().test(source)) out.add(a.share().value(has.piece()));
        }
        return out;
    }

    /**
     * What the garments' pieces do to whoever struck their wearer, by the rule of a guardian's spines: to the one who is there to be
     * pricked, not to one who shot or struck from afar, and never for a prick.
     */
    public void pricks(final LivingDamageEvent.Post e) {
        final LivingEntity who = e.getEntity();
        final DamageSource source = e.getSource();
        if (who.level().isClientSide() || source.is(DamageTypeTags.AVOIDS_GUARDIAN_THORNS)) return;
        if (!(source.getDirectEntity() instanceof LivingEntity other) || other == who || !landed(e)) return;
        if (!who.getBoundingBox().inflate(PRICKS_WITHIN).intersects(other.getBoundingBox())) return;
        double all = 0;
        for (final On g : on(who)) all += pricks(g.stack(), who.level()) * wearing.symptoms(g.stack()).guards();
        if (all > 0) other.hurt(who.damageSources().thorns(who), (float) all);
    }

    /** Whether any of the blow got past a shield: what was lost to it, and what armour and the rest took off since. A blow that armour stops whole has landed. */
    static boolean landed(final LivingDamageEvent.Post e) {
        double all = e.getNewDamage();
        for (final DamageContainer.Reduction by : DamageContainer.Reduction.values()) all += e.getReduction(by);
        return all > 0;
    }

    /** What the pieces of a sound garment do together. */
    private double pricks(final ItemStack stack, final Level level) {
        double all = 0;
        for (final Piece piece : wearing.pieces(stack, wearing.catalog(level))) all += piece.pricks();
        for (final Wearing.Has has : wearing.traits(stack, wearing.catalog(level), level)) if (has.trait().pricks().isPresent()) all += has.trait().pricks().get().value(has.piece());
        return all;
    }

    private static RuleContext.Builder about(final LivingEntity who, final DamageSource source) {
        final RuleContext.Builder about = about(who);
        // under the names by which the game's own predicates ask for them
        if (source.getEntity() != null) about.entitySubject("attacking_entity", source.getEntity());
        if (source.getDirectEntity() != null) about.entitySubject("direct_attacking_entity", source.getDirectEntity());
        return about;
    }

    private static RuleContext.Builder about(final LivingEntity who) {
        return RuleContext.of(who.level()).position(who.blockPosition()).entity(who);
    }

    /** Once a second, for what a player wears: time passes over a garment on a creature without a trace. */
    public void tick(final PlayerTickEvent.Post e) {
        final Player who = e.getEntity();
        if (who.level().isClientSide() || !who.isAlive() || who.tickCount % WORN_TICKS != 0 || !wearing.wornWears()) return;
        for (final On g : on(who)) wearing.wear(g.stack(), Cause.On.WORN, 1, who, about(who), cause -> true);
    }
}
