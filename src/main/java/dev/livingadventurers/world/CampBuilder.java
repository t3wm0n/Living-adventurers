package dev.livingadventurers.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/** Block placement relative to a camp centre. */
class CampBuilder {
    final ServerLevel level;
    final BlockPos origin;
    /** Fences, walls and stairs, whose shapes are recomputed once everything is placed. */
    private final List<BlockPos> connecting = new ArrayList<>();

    /** Quarter turns clockwise, an optional mirror and a vertical lift, applied to everything placed. */
    int rotation;
    boolean mirror;
    int lift;

    CampBuilder(ServerLevel level, BlockPos origin) {
        this.level = level;
        this.origin = origin;
    }

    BlockPos pos(int x, int y, int z) {
        if (mirror) x = -x;
        return switch (rotation & 3) {
            case 1 -> origin.offset(-z, y + lift, x);
            case 2 -> origin.offset(-x, y + lift, -z);
            case 3 -> origin.offset(z, y + lift, -x);
            default -> origin.offset(x, y + lift, z);
        };
    }

    private BlockState transform(BlockState state) {
        if (mirror) state = state.mirror(net.minecraft.world.level.block.Mirror.FRONT_BACK);
        return state.rotate(switch (rotation & 3) {
            case 1 -> net.minecraft.world.level.block.Rotation.CLOCKWISE_90;
            case 2 -> net.minecraft.world.level.block.Rotation.CLOCKWISE_180;
            case 3 -> net.minecraft.world.level.block.Rotation.COUNTERCLOCKWISE_90;
            default -> net.minecraft.world.level.block.Rotation.NONE;
        });
    }

    void set(int x, int y, int z, BlockState state) {
        BlockPos pos = pos(x, y, z);
        state = transform(state);
        // Never destroy inventories: players may have stored things at the camp.
        if (level.getBlockEntity(pos) instanceof Container) return;
        level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    void set(int x, int y, int z, Block block) {
        set(x, y, z, block.defaultBlockState());
    }

    void connect(int x, int y, int z, BlockState state) {
        set(x, y, z, state);
        connecting.add(pos(x, y, z));
    }

    void connect(int x, int y, int z, Block block) {
        connect(x, y, z, block.defaultBlockState());
    }

    void fill(int x1, int y1, int z1, int x2, int y2, int z2, Block block) {
        for (int x = x1; x <= x2; x++)
            for (int y = y1; y <= y2; y++)
                for (int z = z1; z <= z2; z++) set(x, y, z, block);
    }

    static Block randomBed(net.minecraft.util.RandomSource random) {
        Block[] beds = {Blocks.RED_BED, Blocks.WHITE_BED, Blocks.BROWN_BED, Blocks.GREEN_BED, Blocks.BLUE_BED, Blocks.GRAY_BED};
        return beds[random.nextInt(beds.length)];
    }

    /** The foot is at the given position, the head one step further in the facing direction. */
    void bed(int x, int y, int z, Direction facing, Block bed) {
        BlockState foot = bed.defaultBlockState().setValue(BedBlock.FACING, facing).setValue(BedBlock.PART, BedPart.FOOT);
        set(x, y, z, foot);
        set(x + facing.getStepX(), y, z + facing.getStepZ(), foot.setValue(BedBlock.PART, BedPart.HEAD));
    }

    /** A wool sleeping mat with a pillow, for camps without real beds. */
    void bedroll(int x, int y, int z, boolean alongZ, Block wool) {
        set(x, y, z, wool);
        set(alongZ ? x : x + 1, y, alongZ ? z + 1 : z, wool);
        set(x, y + 1, z, Blocks.WHITE_CARPET);
    }

    void finishShapes() {
        for (BlockPos pos : connecting) {
            BlockState state = level.getBlockState(pos);
            level.setBlock(pos, Block.updateFromNeighbourShapes(state, level, pos), Block.UPDATE_ALL);
        }
        connecting.clear();
    }
}
