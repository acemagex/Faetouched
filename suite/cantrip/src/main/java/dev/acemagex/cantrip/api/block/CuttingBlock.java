package dev.acemagex.cantrip.api.block;

/**
 * The cutting block: raw gems lie on it, the cuts each player knows stand over it for that player alone, and holding one cuts a gem
 * onto its tray. Everything on it is laid out for its {@code facing}, the side it was placed from, and stays there.
 */
public class CuttingBlock extends WorkshopBlock {

    public CuttingBlock(final Properties properties) {
        super(properties, 12);
    }
}
