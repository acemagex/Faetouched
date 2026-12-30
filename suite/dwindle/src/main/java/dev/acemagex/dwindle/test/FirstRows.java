package dev.acemagex.dwindle.test;

import dev.acemagex.dwindle.api.DwindleApi;
import dev.acemagex.dwindle.body.Settings;
import dev.acemagex.dwindle.tiny.Crossed;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;

/** The rows about what a tiny player meets first: their sounds, things on the ground, twigs. Test only. */
final class FirstRows {

    private FirstRows() {
    }

    static void add(final Map<String, Consumer<Scene>> rows) {
        rows.put("sounds", FirstRows::sounds);
        rows.put("picks", FirstRows::picks);
        rows.put("twigs", FirstRows::twigs);
    }

    /** What they sound like is higher and softer, and nobody else's sound beside them is. */
    private static void sounds(final Scene s) {
        final ServerPlayer p = s.who.player();
        final float[] heard = {0, 0};
        final Consumer<PlayLevelSoundEvent.AtPosition> ear = e -> {
            if (e.getLevel() != s.level || e.getSound() == null || e.getSound().value() != SoundEvents.PLAYER_BURP) return;
            heard[0] = e.getNewVolume();
            heard[1] = e.getNewPitch();
        };
        final float[] along = {0, 0};
        final Consumer<PlayLevelSoundEvent.AtEntity> other = e -> {
            if (e.getEntity() != p) return;
            along[0] = e.getNewVolume();
            along[1] = e.getNewPitch();
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, PlayLevelSoundEvent.AtPosition.class, ear);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, PlayLevelSoundEvent.AtEntity.class, other);
        try {
            p.playSound(SoundEvents.PLAYER_BURP, 1, 1);
            s.near(heard[0], 1, 0, "how loud a full-size player is");
            s.near(heard[1], 1, 0, "how high they sound");
            s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
            p.playSound(SoundEvents.PLAYER_BURP, 1, 1);
            s.near(heard[0], Settings.server().loud(p.getScale()), 1e-6, "how loud a tiny player is");
            s.near(heard[1], Settings.server().pitch(p.getScale()), 1e-6, "how high they sound");
            s.check(heard[0] < 1 && heard[1] > 1, "as shipped they are softer and higher");
            s.level.playSound(null, p, SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 1, 1);
            s.near(along[0], Settings.server().loud(p.getScale()), 1e-6, "how loud a sound that goes along with them is");
            s.near(along[1], Settings.server().pitch(p.getScale()), 1e-6, "how high it is");
            s.level.playSound(null, p.getX() + 1, p.getY(), p.getZ(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 1, 1);
            s.near(heard[0], 1, 0, "how loud somebody beside them is");
        } finally {
            NeoForge.EVENT_BUS.unregister(ear);
            NeoForge.EVENT_BUS.unregister(other);
        }
        s.ok();
    }

    /** A thing half a block away stays there. One beside their feet is theirs, and so is the first once they are big. */
    private static void picks(final Scene s) {
        final ServerPlayer p = s.who.player();
        final Vec3 here = Vec3.atBottomCenterOf(s.at);
        s.smallAt(s.level, here);
        final ItemEntity far = lies(s, here.add(0.5, 0, 0));
        far.playerTouch(p);
        s.check(!far.isRemoved(), "a thing half a block away flew to them");
        final ItemEntity near = lies(s, here.add(0.2, 0, 0));
        near.playerTouch(p);
        s.check(near.isRemoved(), "a thing beside their feet stays there");
        DwindleApi.grow(p);
        s.bigAndFree();
        far.playerTouch(p);
        s.check(far.isRemoved(), "a full-size player doesn't get it either, so this shows nothing");
        s.ok();
    }

    private static ItemEntity lies(final Scene s, final Vec3 at) {
        final ItemEntity item = new ItemEntity(s.level, at.x, at.y, at.z, new ItemStack(Items.STICK), 0, 0, 0);
        item.setNoPickUpDelay();
        s.level.addFreshEntity(item);
        return item;
    }

    /** Between the twigs of a bush nothing pricks them; at the twigs it does. */
    private static void twigs(final Scene s) {
        final ServerPlayer p = s.who.player();
        final BlockPos at = s.at.east(2);
        final BlockState bush = Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3);
        s.level.setBlock(at, bush, 2 | 16);
        // nothing harms a player who has just joined
        s.later(70, () -> {
            s.smallAt(s.level, new Vec3(at.getX() + 0.5, at.getY(), at.getZ() + 0.1));
            final float whole = p.getHealth();
            s.check(Crossed.spares(p, bush), "the air between its twigs holds them");
            p.hurt(s.level.damageSources().sweetBerryBush(), 1);
            s.near(p.getHealth(), whole, 0, "their health between its twigs");
            s.stands(s.level, new Vec3(at.getX() + 0.7, at.getY(), at.getZ() + 0.7));
            s.check(!Crossed.spares(p, bush), "its twigs hold nobody");
            p.hurt(s.level.damageSources().sweetBerryBush(), 1);
            s.check(p.getHealth() < whole, "its twigs prick nobody");
            s.level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            s.ok();
        });
    }
}
