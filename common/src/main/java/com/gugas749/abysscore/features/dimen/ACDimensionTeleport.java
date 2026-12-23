package com.gugas749.abysscore.features.dimen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

import javax.annotation.Nullable;
import java.util.List;

public final class ACDimensionTeleport {
    private ACDimensionTeleport() {
    }

    /** False = another mod cancelled it */
    public static boolean send(ServerPlayer player, ServerLevel level) {
        BlockPos at = arrivalPos(level, player);
        return move(player, level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
    }

    /** To the staff member if they are in that dimension, otherwise to its spawn */
    public static boolean pull(ServerPlayer staff, ServerPlayer target, ServerLevel level) {
        if (staff.level() == level && staff != target && (canFly(target) || hasGroundBelow(level, staff.blockPosition()))) {
            return move(target, level, staff.getX(), staff.getY(), staff.getZ());
        }
        return send(target, level);
    }

    /** Made by staff: the player that is moved needs no permission */
    private static boolean move(ServerPlayer player, ServerLevel level, double x, double y, double z) {
        ACDimensionManager.authorizeEntry(player);
        player.teleportTo(level, x, y, z, player.getYRot(), player.getXRot());
        return player.level() == level;
    }

    private static boolean canFly(ServerPlayer player) {
        return player.getAbilities().mayfly;
    }

    /** The staff member may be flying; a small drop is fine */
    private static boolean hasGroundBelow(ServerLevel level, BlockPos feet) {
        for (int i = 1; i <= 4; i++) {
            BlockPos pos = feet.below(i);
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** The configured spawn, under the roof in the Nether, on solid ground elsewhere */
    private static BlockPos arrivalPos(ServerLevel level, ServerPlayer player) {
        BlockPos spawn = level.getSharedSpawnPos();
        ACDimensionData data = ACDimensionManager.getManaged(level.dimension().location());
        if (data != null && data.spawn != null) {
            return data.spawn;
        }
        if (level.dimensionType().hasCeiling()) {
            // Below the 5-block bedrock roof: its air pockets would trap you
            BlockPos found = standingSpotBelow(level, spawn.getX(), spawn.getZ(),
                    level.getMinBuildHeight() + level.getLogicalHeight() - 7);
            return found != null ? found : spawn;
        }
        for (BlockPos column : List.of(spawn, BlockPos.ZERO)) {
            level.getChunk(column.getX() >> 4, column.getZ() >> 4);   // getHeight reads min height for unloaded chunks
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
            if (top > level.getMinBuildHeight()) {
                return new BlockPos(column.getX(), top, column.getZ());
            }
        }
        if (data != null && data.style == ACDimensionData.Style.VOID && !canFly(player)) {
            // Empty void: without a floor the player would fall to their death
            for (BlockPos pos : BlockPos.betweenClosed(spawn.offset(-1, -1, -1), spawn.offset(1, -1, 1))) {
                level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            }
        }
        return spawn;
    }

    /** Scans down from startY for solid, fluid-free ground with two air blocks above it */
    @Nullable
    private static BlockPos standingSpotBelow(ServerLevel level, int x, int z, int startY) {
        for (int y = startY; y > level.getMinBuildHeight(); y--) {
            BlockPos feet = new BlockPos(x, y, z);
            BlockPos ground = feet.below();
            if (level.getBlockState(feet).isAir() && level.getBlockState(feet.above()).isAir()
                    && level.getFluidState(ground).isEmpty()
                    && level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)) {
                return feet;
            }
        }
        return null;
    }
}
