package dev.acemagex.workshoptrial;

import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.StaffData;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.world.item.ItemStack;

/** What the client's half may ask of the common one. */
public final class TrialHooks {

    private TrialHooks() {
    }

    public static void captions(final Consumer<WorkshopTrial.Says> show) {
        WorkshopTrial.shown = show;
    }

    public static void arrows(final Consumer<WorkshopTrial.SendsTo> point) {
        WorkshopTrial.pointed = point;
    }

    public static boolean trayTakes(final TrialEntity cutter, final ItemStack cut) {
        return WorkshopTrial.trayTakes(cutter, cut);
    }

    public static Set<TrialEntity> onClient() {
        return TrialEntity.ON_CLIENT;
    }

    public static boolean isStaff(final ItemStack s) {
        return WorkshopTrial.isStaff(s);
    }

    public static ItemStack gem(final ItemStack staff, final int face) {
        final StaffData d = staff.get(CantripItems.STAFF.get());
        return d == null ? ItemStack.EMPTY : d.faces().get(face).gem().stack();
    }
}
