package dev.acemagex.nock.test;

import java.util.List;
import java.util.Locale;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/** What a bow's arrows did as they left it: their mean speed, their mean angle off the aim in degrees, and how many flew at full power. Test only. */
record Volley(double speed, double stray, int crits) {

    /** With fewer the spread of one bow can look like another's: with forty the row failed once in 700 runs. */
    static final int ARROWS = 60;

    /** That many of the game's arrows, each after a draw of so many ticks; the bow is left in the main hand. */
    static Volley of(final Scene s, final FakePlayer p, final ItemStack bow, final int ticks) {
        return of(s, p, bow, ticks, new ItemStack(Items.ARROW, 64));
    }

    static Volley of(final Scene s, final FakePlayer p, final ItemStack bow, final int ticks, final ItemStack arrows) {
        p.setItemInHand(InteractionHand.MAIN_HAND, bow);
        p.getInventory().setItem(9, arrows);
        final Vec3 aim = p.getLookAngle();
        final AABB near = p.getBoundingBox().inflate(3);
        double speed = 0;
        double stray = 0;
        int crits = 0;
        for (int i = 0; i < ARROWS; i++) {
            bow.getItem().releaseUsing(bow, s.level, p, bow.getUseDuration(p) - ticks);
            final List<AbstractArrow> flying = s.level.getEntitiesOfClass(AbstractArrow.class, near);
            s.check(flying.size() == 1, "one arrow flies, not " + flying.size());
            final AbstractArrow arrow = flying.getFirst();
            final Vec3 way = arrow.getDeltaMovement();
            speed += way.length() / ARROWS;
            stray += Math.toDegrees(Math.acos(Math.min(1, way.normalize().dot(aim)))) / ARROWS;
            if (arrow.isCritArrow()) crits++;
            arrow.discard();
        }
        return new Volley(speed, stray, crits);
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "%.2f fast, %.2f degrees off, %d at full power", speed, stray, crits);
    }
}
