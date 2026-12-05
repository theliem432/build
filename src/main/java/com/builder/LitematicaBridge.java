package com.builder;

import fi.dy.masa.litematica.data.DataManager;
import fi.dy.masa.litematica.schematic.placement.SchematicPlacement;
import fi.dy.masa.litematica.world.SchematicWorldHandler;
import fi.dy.masa.litematica.world.WorldSchematic;
import fi.dy.masa.malilib.util.IntBoundingBox;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;

/**
 * Moi truy cap vao API cua Litematica nam o day.
 * Neu Litematica doi API o ban moi, chi can sua file nay.
 */
public final class LitematicaBridge {
    private LitematicaBridge() {}

    public record Region(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, String name) {}

    /** Placement dang duoc chon trong Litematica (hoac null). */
    public static Region getSelectedRegion() {
        SchematicPlacement placement = DataManager.getSchematicPlacementManager().getSelectedSchematicPlacement();
        if (placement == null) {
            return null;
        }
        IntBoundingBox box = placement.getEclosingBox();
        if (box == null) {
            return null;
        }
        return new Region(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, placement.getName());
    }

    /** World schematic (toa do da ap dung placement). */
    public static WorldSchematic getSchematicWorld() {
        return SchematicWorldHandler.getSchematicWorld();
    }

    public static BlockState getSchematicState(WorldSchematic world, BlockPos pos) {
        return world.getBlockState(pos);
    }
}
