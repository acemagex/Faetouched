package dev.acemagex.heddle.compat.curios;

import dev.acemagex.heddle.api.WornChangeEvent;
import dev.acemagex.heddle.api.WornSlot;
import dev.acemagex.heddle.api.WornStack;
import dev.acemagex.heddle.worn.WornSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.event.CurioChangeEvent;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

/**
 * Heddle's Curios hook (suite/heddle/docs/zone-watches-and-input.md): an entity's Curios slots ({@code CuriosApi.getCuriosInventory},
 * each slot type's stacks, cosmetic ones left out), and Curios' {@code CurioChangeEvent} (posted on the server, from the
 * entity's tick) posted again as Heddle's {@link WornChangeEvent}. Loaded on either side only when Curios is installed,
 * by name from {@code META-INF/heddle/common-hooks.properties}; nothing else in Heddle names this class. Internal.
 */
public final class CuriosWorn implements WornSource {

    public CuriosWorn() {
        NeoForge.EVENT_BUS.addListener(CurioChangeEvent.class, CuriosWorn::onChange);
    }

    @Override
    public List<WornStack> stacks(final LivingEntity entity) {
        final List<WornStack> out = new ArrayList<>();
        CuriosApi.getCuriosInventory(entity).ifPresent(inventory -> {
            for (final Map.Entry<String, ICurioStacksHandler> slots : inventory.getCurios().entrySet()) {
                final IDynamicStackHandler stacks = slots.getValue().getStacks();
                // a slot a mod switched off (Curios 9.5+, setSlotActive) wears nothing: Curios posts its change to empty then
                final java.util.List<Boolean> active = slots.getValue().getActiveStates();
                for (int i = 0; i < stacks.getSlots(); i++) {
                    if (i < active.size() && !active.get(i)) continue;
                    final ItemStack stack = stacks.getStackInSlot(i);
                    if (!stack.isEmpty()) out.add(new WornStack(new WornSlot(WornSlot.CURIOS, slots.getKey(), i), stack));
                }
            }
        });
        return out;
    }

    private static void onChange(final CurioChangeEvent e) {
        if (e.getEntity().level().isClientSide()) return;
        NeoForge.EVENT_BUS.post(new WornChangeEvent(e.getEntity(), new WornSlot(WornSlot.CURIOS, e.getIdentifier(), e.getSlotIndex()), e.getFrom(), e.getTo()));
    }
}
