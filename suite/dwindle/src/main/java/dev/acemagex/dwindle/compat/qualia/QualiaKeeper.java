package dev.acemagex.dwindle.compat.qualia;

import dev.acemagex.dwindle.cells.Keeper;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.QualiaApi;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Qualia keeps the values of placed blocks. Loaded only with Qualia. */
public final class QualiaKeeper implements Keeper {

    @Override
    public void lifts(final ServerLevel level, final BlockPos pos, final ItemStack onto) {
        QualiaApi.liftPlacedOnto(level, pos, onto);
    }

    @Override
    public void lays(final ServerLevel level, final BlockPos pos, final ItemStack from) {
        QualiaApi.layPlacedFrom(level, pos, from);
    }

    @Override
    public void gives(final BlockState broken, final ItemStack was, final ItemStack drop) {
        QualiaApi.gradeDrops(broken, was, new ArrayList<>(List.of(drop)));
    }

    @Override
    public List<Component> lines(final Level level, final ItemStack of) {
        return QualiaApi.lines(RuleContext.of(level).item(of).build(), Carrier.ITEM);
    }
}
