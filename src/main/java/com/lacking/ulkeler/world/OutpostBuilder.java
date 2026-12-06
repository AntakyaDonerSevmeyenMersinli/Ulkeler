package com.lacking.ulkeler.world;

import com.lacking.ulkeler.model.Country;
import com.lacking.ulkeler.model.Outpost;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Karakol: 11x11 cevrili kucuk ussu, gozetleme kulesi, cadir, kamp ates, bayrak. dy 0 = zemin yuzeyi. */
final class OutpostBuilder {
    static final int R = 5;
    /** Nobet yerleri (dx, dz). */
    static final int[][] POSTS = {{0, 3}, {-3, -1}, {3, -1}, {0, -3}, {-3, 3}, {3, 3}};

    private final ServerLevel level;
    private final Outpost q;
    private final int cx, cy, cz;
    private final DyeColor dye;

    OutpostBuilder(ServerLevel level, Outpost q, Country c) {
        this.level = level;
        this.q = q;
        this.cx = q.x;
        this.cz = q.z;
        this.cy = q.y;
        this.dye = DyeColor.byName(c.colorName, DyeColor.WHITE);
    }

    private BlockState col(String suffix) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(dye.getName() + "_" + suffix)).defaultBlockState();
    }

    private void set(int dx, int dy, int dz, BlockState s) {
        level.setBlock(new BlockPos(cx + dx, cy + dy, cz + dz), s, 2);
    }

    void build() {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        BlockState air = Blocks.AIR.defaultBlockState();
        int ext = R + 5;
        for (int dx = -ext - 3; dx <= ext + 3; dx++) {
            for (int dz = -ext - 3; dz <= ext + 3; dz++) {
                int d = Math.max(Math.abs(dx), Math.abs(dz));
                int x = cx + dx, z = cz + dz;
                if (d <= R) {
                    set(dx, 0, dz, (dx + dz) % 5 == 0 ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.GRAVEL.defaultBlockState());
                    for (int dd = 1; dd <= 10; dd++) {
                        BlockPos b = new BlockPos(x, cy - dd, z);
                        BlockState bs = level.getBlockState(b);
                        if (!(bs.isAir() || !bs.getFluidState().isEmpty() || bs.canBeReplaced())) break;
                        level.setBlock(b, Blocks.DIRT.defaultBlockState(), 2);
                    }
                    for (int h = 1; h <= 14; h++) set(dx, h, dz, air);
                } else if (d <= ext) {
                    int g = CapitalBuilder.groundY(level, x, z);
                    int t = cy - (d - R) / 2;
                    if (g > t) {
                        for (int y = g; y > t; y--) level.setBlock(m.set(x, y, z), air, 2);
                        level.setBlock(m.set(x, t, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                    } else if (g < t) {
                        for (int y = g + 1; y < t; y++) level.setBlock(m.set(x, y, z), Blocks.DIRT.defaultBlockState(), 2);
                        level.setBlock(m.set(x, t, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                    }
                    for (int y = t + 1; y <= t + 30; y++) {
                        BlockState b = level.getBlockState(m.set(x, y, z));
                        if (b.is(BlockTags.LOGS) || b.is(BlockTags.LEAVES) || b.canBeReplaced()) level.setBlock(m, air, 2);
                        else if (b.isAir() && y > t + 4) break;
                    }
                } else {
                    for (int y = cy + 6; y <= cy + 30; y++) {
                        BlockState b = level.getBlockState(m.set(x, y, z));
                        if (b.is(BlockTags.LOGS) || b.is(BlockTags.LEAVES)) level.setBlock(m, air, 2);
                    }
                }
            }
        }
        // cevre duvari (kuzey kapi acik degil: guney kapisi)
        BlockState wall = Blocks.COBBLESTONE_WALL.defaultBlockState();
        BlockState stone = Blocks.STONE_BRICKS.defaultBlockState();
        for (int d = -R; d <= R; d++) {
            for (int[] e : new int[][]{{d, -R}, {d, R}, {-R, d}, {R, d}}) {
                boolean gate = e[1] == R && Math.abs(e[0]) <= 1;
                if (gate) continue;
                set(e[0], 1, e[1], stone);
                set(e[0], 2, e[1], (d & 1) == 0 ? stone : Blocks.STONE_BRICK_SLAB.defaultBlockState());
            }
        }
        // gozetleme kulesi (kuzeydogu kose, 3x3)
        for (int dx = 2; dx <= 4; dx++) {
            for (int dz = -4; dz <= -2; dz++) {
                for (int y = 1; y <= 5; y++) set(dx, y, dz, y == 4 ? col("concrete") : stone);
                set(dx, 6, dz, stone);
            }
        }
        for (int h = 7; h <= 9; h++) set(3, h, -3, Blocks.OAK_FENCE.defaultBlockState());
        set(3, 10, -3, BannerBlock.byColor(dye).defaultBlockState());
        for (int[] e : new int[][]{{2, -4}, {4, -4}, {2, -2}, {4, -2}}) set(e[0], 7, e[1], Blocks.STONE_BRICK_WALL.defaultBlockState());
        set(3, 7, -2, Blocks.LANTERN.defaultBlockState());
        // kule kapisi ve merdiven (ic bosluk)
        set(3, 1, -2, Blocks.AIR.defaultBlockState());
        set(3, 2, -2, Blocks.AIR.defaultBlockState());
        set(3, 1, -2, Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH));
        set(3, 2, -2, Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        // cadir (batida)
        BlockState wool = col("wool");
        for (int dz = -3; dz <= -1; dz++) {
            set(-4, 1, dz, wool);
            set(-2, 1, dz, wool);
        }
        for (int dz = -3; dz <= -1; dz++) for (int dx = -4; dx <= -2; dx++) set(dx, 2, dz, wool);
        set(-3, 1, -3, wool);
        set(-3, 1, -2, Blocks.AIR.defaultBlockState());
        set(-3, 1, -1, Blocks.AIR.defaultBlockState());
        set(-4, 0, -2, Blocks.OAK_PLANKS.defaultBlockState());
        set(-3, 0, -2, Blocks.OAK_PLANKS.defaultBlockState());
        set(-2, 0, -2, Blocks.OAK_PLANKS.defaultBlockState());
        set(-3, 1, -2, col("carpet"));
        // sandik, hasir torbasi, kamp atesi, fener
        set(-4, 1, 2, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST));
        set(-4, 1, 3, Blocks.HAY_BLOCK.defaultBlockState());
        set(0, 1, 0, Blocks.CAMPFIRE.defaultBlockState());
        set(1, 1, 0, Blocks.OAK_LOG.defaultBlockState());
        set(-1, 1, 0, Blocks.OAK_LOG.defaultBlockState());
        set(4, 1, 3, Blocks.BARREL.defaultBlockState());
        set(0, 3, R, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        set(-2, 1, R, Blocks.OAK_FENCE.defaultBlockState());
        set(-2, 2, R, Blocks.OAK_FENCE.defaultBlockState());
        set(-2, 3, R, Blocks.LANTERN.defaultBlockState());
        set(2, 1, R, Blocks.OAK_FENCE.defaultBlockState());
        set(2, 2, R, Blocks.OAK_FENCE.defaultBlockState());
        set(2, 3, R, Blocks.LANTERN.defaultBlockState());
        // gecit ustune lento
        for (int dx = -1; dx <= 1; dx++) set(dx, 3, R, col("concrete"));
        set(0, 3, R, col("concrete"));
        set(0, 2, R, Blocks.AIR.defaultBlockState());
        set(0, 4, R, BannerBlock.byColor(dye).defaultBlockState());
    }
}
