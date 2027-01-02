package dev.acemagex.effluvia.world;

import dev.acemagex.effluvia.api.CloudLook;
import dev.acemagex.effluvia.api.EffluviaApi;
import dev.acemagex.effluvia.api.GasCell;
import dev.acemagex.effluvia.cloud.CloudBlock;
import dev.acemagex.effluvia.engine.CellAccess;
import dev.acemagex.effluvia.engine.Pos;
import dev.acemagex.effluvia.gear.BlankFilterItem;
import dev.acemagex.effluvia.gear.CollectorBlock;
import dev.acemagex.effluvia.gear.CollectorEntity;
import dev.acemagex.effluvia.gear.ImprintedFilterItem;
import dev.acemagex.effluvia.land.GivingBlock;
import dev.acemagex.effluvia.land.SeepBlock;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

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
    public Block giving(final BlockBehaviour.Properties properties) {
        return new GivingBlock(properties);
    }

    @Override
    public Block seep(final BlockBehaviour.Properties properties) {
        return new SeepBlock(properties);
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
    public int roomAt(final ServerLevel level, final BlockPos pos, final String gas) {
        final int number = number(gas);
        return service.of(level).roomAt(pos.getX(), pos.getY(), pos.getZ(), number);
    }

    @Override
    public int add(final ServerLevel level, final BlockPos pos, final String gas, final int layers) {
        final int number = number(gas);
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
        final long source = Pos.of(from.getX(), from.getY(), from.getZ());
        final int moved = service.of(level).move(source, Pos.of(to.getX(), to.getY(), to.getZ()), layers, level.getGameTime());
        if (moved > 0) {
            return moved;
        }
        final BlockState there = ReadyBlocks.at(level, to);
        return there != null && there.hasBlockEntity() && level.getBlockEntity(to) instanceof final CollectorEntity collector
                ? collector.draw(level, source, layers) : 0;
    }

    @Override
    public void hold(final ServerLevel level, final BlockPos pos, final int ticks) {
        service.definitions();
        service.of(level).hold(pos.getX(), pos.getY(), pos.getZ(), level.getGameTime() + ticks);
    }

    @Override
    public void release(final ServerLevel level, final BlockPos pos) {
        service.definitions();
        service.of(level).release(pos.getX(), pos.getY(), pos.getZ(), level.getGameTime());
    }

    @Override
    public String gasOf(final String fluid) {
        final var gases = service.definitions().gases();
        return Optional.ofNullable(ResourceLocation.tryParse(fluid)).flatMap(BuiltInRegistries.FLUID::getOptional)
                .map(f -> service.fluids().indexOf(f)).filter(number -> number >= 0).map(number -> gases.get(number).id()).orElse(null);
    }

    @Override
    public boolean rises(final String gas) {
        return service.definitions().gases().get(number(gas)).motion().rising();
    }

    private int number(final String gas) {
        final int number = service.definitions().gasIndex(gas);
        if (number < 0) {
            throw new IllegalArgumentException("Effluvia runs no gas " + gas);
        }
        return number;
    }

    private int cell(final ServerLevel level, final BlockPos pos) {
        return service.of(level).cellAt(pos.getX(), pos.getY(), pos.getZ());
    }
}
