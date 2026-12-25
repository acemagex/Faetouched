package dev.acemagex.effluvia.world;

import dev.acemagex.effluvia.api.CloudLook;
import dev.acemagex.effluvia.api.EffluviaApi;
import dev.acemagex.effluvia.api.GasCell;
import dev.acemagex.effluvia.cloud.CloudBlock;
import dev.acemagex.effluvia.engine.CellAccess;
import dev.acemagex.effluvia.engine.Pos;
import dev.acemagex.effluvia.gear.BlankFilterItem;
import dev.acemagex.effluvia.gear.CollectorBlock;
import dev.acemagex.effluvia.gear.ImprintedFilterItem;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** The api over the running gas. The definitions are asked for before the level: that takes up a new data load. */
public record ApiBackend(GasService service) implements EffluviaApi.Backend {

    @Override
    public Block cloud(final CloudLook look) {
        return new CloudBlock(look);
    }

    @Override
    public Block collector(final BlockBehaviour.Properties properties) {
        return new CollectorBlock(properties);
    }

    @Override
    public Item blankFilter(final Item.Properties properties, final String imprinted) {
        return new BlankFilterItem(properties, ResourceLocation.parse(imprinted));
    }

    @Override
    public Item imprintedFilter(final Item.Properties properties) {
        return new ImprintedFilterItem(properties);
    }

    @Override
    public String gasAt(final ServerLevel level, final BlockPos pos) {
        final var gases = service.definitions().gases();
        final int cell = cell(level, pos);
        return cell < 0 ? null : gases.get(CellAccess.gasOf(cell)).id();
    }

    @Override
    public int layersAt(final ServerLevel level, final BlockPos pos) {
        service.definitions();
        return CellAccess.layersOf(cell(level, pos));
    }

    @Override
    public GasCell cellAt(final ServerLevel level, final BlockPos pos) {
        final var gases = service.definitions().gases();
        final int cell = cell(level, pos);
        return switch (cell) {
            case CellAccess.AIR -> GasCell.OPEN;
            case CellAccess.PERMEABLE -> GasCell.THROUGH;
            case CellAccess.BLOCKED -> GasCell.BLOCKED;
            default -> GasCell.of(gases.get(CellAccess.gasOf(cell)).id(), CellAccess.layersOf(cell));
        };
    }

    @Override
    public int add(final ServerLevel level, final BlockPos pos, final String gas, final int layers) {
        final int number = service.definitions().gasIndex(gas);
        if (number < 0) {
            throw new IllegalArgumentException("Effluvia runs no gas " + gas);
        }
        return layers - service.of(level).add(pos.getX(), pos.getY(), pos.getZ(), number, layers, level.getGameTime());
    }

    @Override
    public int take(final ServerLevel level, final BlockPos pos, final int layers) {
        service.definitions();
        return service.of(level).take(pos.getX(), pos.getY(), pos.getZ(), layers, level.getGameTime());
    }

    @Override
    public int move(final ServerLevel level, final BlockPos from, final BlockPos to, final int layers) {
        service.definitions();
        return service.of(level).move(Pos.of(from.getX(), from.getY(), from.getZ()), Pos.of(to.getX(), to.getY(), to.getZ()), layers, level.getGameTime());
    }

    @Override
    public void hold(final ServerLevel level, final BlockPos pos, final long until) {
        service.definitions();
        service.of(level).hold(pos.getX(), pos.getY(), pos.getZ(), until);
    }

    @Override
    public void release(final ServerLevel level, final BlockPos pos) {
        service.definitions();
        service.of(level).release(pos.getX(), pos.getY(), pos.getZ(), level.getGameTime());
    }

    private int cell(final ServerLevel level, final BlockPos pos) {
        return service.of(level).cellAt(pos.getX(), pos.getY(), pos.getZ());
    }
}
