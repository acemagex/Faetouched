package photonproof;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/**
 * The pack's one machine of Multiblocked2, which stands on LDLib2: read from its file, turned by a shaft of Create's, drawn, and the two
 * screens that LDLib2 makes for it. In the pack a script shows a plain inventory in place of the first; no script is here.
 */
final class MachineScene {

    private static final ResourceLocation VENT = ResourceLocation.fromNamespaceAndPath("faetouched", "gas_vent");
    private static final BlockPos AT = new BlockPos(0, -59, 4);

    private static double[] empty;

    static void add(final Driver d) {
        d.client(() -> {
            for (final String mod : new String[]{"neoforge", "photon", "ldlib2", "kilagraph", "mbd2", "create", "heddle"}) {
                final com.google.gson.JsonObject o = new com.google.gson.JsonObject();
                o.addProperty("mod", mod);
                o.addProperty("version", ModList.get().getModContainerById(mod).map(m -> m.getModInfo().getVersion().toString()).orElse("not there"));
                Driver.say(o);
            }
            Driver.check("the vent is read from its file", BuiltInRegistries.BLOCK.containsKey(VENT));
        });
        d.command("time set 6000");
        d.command("tp @s 0.5 -60 0.5 0 0");
        d.ticks(40);
        d.client(() -> empty = Driver.shot("8-empty"));
        d.command("setblock 0 -59 4 faetouched:gas_vent[facing=west]");
        d.command("setblock -1 -59 4 create:creative_motor[facing=east]");
        d.ticks(40);
        d.client(() -> {
            final BlockEntity be = Minecraft.getInstance().level.getBlockEntity(AT);
            final float speed = be == null ? 0 : ((Number) be.getClass().getMethod("getSpeed").invoke(be)).floatValue();
            Driver.check("the shaft turns the vent: " + speed + " RPM", speed != 0);
            final double[] seen = Driver.shot("8-vent");
            Driver.check("the vent and its motor are drawn", Math.abs(seen[0] - empty[0]) + Math.abs(seen[1] - empty[1]) + Math.abs(seen[2] - empty[2]) > 1);
        });
        d.client(() -> {
            final Minecraft mc = Minecraft.getInstance();
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(AT).add(0, 0, -0.5), Direction.NORTH, AT, false));
        });
        screen(d, "Multiblocked2's own screen", "8-screen");
        d.command("mbd2_editor");
        screen(d, "Multiblocked2's editor", "8-editor");
        d.command("setblock -1 -59 4 air");
        d.command("setblock 0 -59 4 air");
        d.command("time set 18000");
        d.ticks(40);
    }

    private static void screen(final Driver d, final String what, final String shot) {
        final int[] waited = {0};
        d.until(() -> Minecraft.getInstance().screen != null || ++waited[0] > 200);
        d.ticks(20);
        d.client(() -> {
            final Minecraft mc = Minecraft.getInstance();
            Driver.check(what + " opens: " + (mc.screen == null ? "none" : mc.screen.getClass().getName()), mc.screen != null && mc.screen.getClass().getName().startsWith("com.lowdragmc.lowdraglib2."));
            Driver.shot(shot);
            if (mc.screen != null) mc.player.closeContainer();
            mc.setScreen(null);
        });
        d.ticks(10);
    }

    private MachineScene() {
    }
}
