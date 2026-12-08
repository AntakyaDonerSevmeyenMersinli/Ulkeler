package com.lacking.ulkeler.world;

import com.lacking.ulkeler.ModBlocks;
import com.lacking.ulkeler.ModItems;
import com.lacking.ulkeler.block.TelevisionBlock;
import com.lacking.ulkeler.item.NewspaperItem;
import com.lacking.ulkeler.model.Country;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Baskent: 29x29 duvarli kale. Kapilar guney/dogu/bati; kuzeyde saray (tahtli salon), kuzeydogu kisla,
 * kuzeybati basin merkezi (televizyonlar + bedava gazete sandigi), guneybati cephanelik, guneydogu hastane,
 * meydanda bayrak diregi, bahceler, sokak lambalari, kum torbasi siperleri, kose kuleleri.
 * Koordinatlar: dx dogu(+), dz guney(+), dy 0 = platform yuzeyi.
 */
final class CapitalBuilder {
    static final int R = 14;
    static final int VERSION = 4;
    /** Sivillerin dogdugu yerler (dx, dz). */
    static final int[][] CIVIL_SPOTS = {{-3, 3}, {3, 3}, {0, 6}, {-5, 6}, {5, 6}, {0, -3}, {-3, 9}, {3, 9}};
    /** Zemin duzenleme yaricapi (duvardan disari). */
    static final int GRADE = 10;
    static final int CLEAR = 14;

    /** Askerlerin nobet yerleri (dx, dz). */
    static final int[][] POSTS = {
            {-2, 12}, {2, 12}, {12, -2}, {12, 2}, {-12, -2}, {-12, 2},
            {-5, -4}, {5, -4}, {-5, 4}, {5, 4}, {-3, -4}, {3, -4}, {0, 8}, {8, 0}, {-8, 0}};
    /** Liderin durdugu yer: sarayin tahti onu. */
    static final int LEADER_DX = 0, LEADER_DZ = -8;

    private final ServerLevel level;
    private final Country c;
    private final int cx, cy, cz;
    private final DyeColor dye;

    CapitalBuilder(ServerLevel level, Country c, int y) {
        this.level = level;
        this.c = c;
        this.cx = c.capX;
        this.cz = c.capZ;
        this.cy = y;
        this.dye = DyeColor.byName(c.colorName, DyeColor.WHITE);
    }

    // ------------------------------------------------------------ yardimcilar

    private BlockState col(String suffix) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(dye.getName() + "_" + suffix)).defaultBlockState();
    }

    private static BlockState st(Block b) {
        return b.defaultBlockState();
    }

    private void set(int dx, int dy, int dz, BlockState s) {
        level.setBlock(new BlockPos(cx + dx, cy + dy, cz + dz), s, 2);
    }

    private void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState s) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) set(x, y, z, s);
    }

    private static boolean replaceable(BlockState s) {
        return s.isAir() || !s.getFluidState().isEmpty() || s.canBeReplaced();
    }

    private void door(int dx, int dz, Direction facing, Block door) {
        set(dx, 1, dz, door.defaultBlockState().setValue(DoorBlock.FACING, facing));
        set(dx, 2, dz, door.defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    private void bed(int dx, int dz, Direction headDir) {
        Block bedBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(dye.getName() + "_bed"));
        set(dx, 1, dz, bedBlock.defaultBlockState().setValue(BedBlock.FACING, headDir).setValue(BedBlock.PART, BedPart.FOOT));
        set(dx + headDir.getStepX(), 1, dz + headDir.getStepZ(),
                bedBlock.defaultBlockState().setValue(BedBlock.FACING, headDir).setValue(BedBlock.PART, BedPart.HEAD));
    }

    private void bed(int dx, int dz, Direction headDir, Block whiteBed) {
        set(dx, 1, dz, whiteBed.defaultBlockState().setValue(BedBlock.FACING, headDir).setValue(BedBlock.PART, BedPart.FOOT));
        set(dx + headDir.getStepX(), 1, dz + headDir.getStepZ(),
                whiteBed.defaultBlockState().setValue(BedBlock.FACING, headDir).setValue(BedBlock.PART, BedPart.HEAD));
    }

    private void hangingLantern(int dx, int dy, int dz) {
        set(dx, dy, dz, st(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
    }

    private void tv(int dx, int dy, int dz, Direction facing) {
        set(dx, dy, dz, ModBlocks.TELEVISION.get().defaultBlockState().setValue(TelevisionBlock.FACING, facing));
    }

    /** Duvar + tavan kabugu; ic hava. wallS = duvar, roofS = tavan. Yukseklik: duvar 1..h, tavan h+1. */
    private void shell(int x1, int z1, int x2, int z2, int h, BlockState wall, BlockState roof) {
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                boolean border = x == x1 || x == x2 || z == z1 || z == z2;
                for (int y = 1; y <= h; y++) set(x, y, z, border ? wall : st(Blocks.AIR));
                set(x, h + 1, z, roof);
            }
        }
    }

    // ------------------------------------------------------------ ana insa

    /** Gercek zemin yuksekligi: yaprak, kutuk, bitki ve havayi atlayarak asagi iner. */
    static int groundY(ServerLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        while (y > level.getMinBuildHeight() + 2) {
            BlockState b = level.getBlockState(q.set(x, y, z));
            boolean skip = b.isAir() || b.is(BlockTags.LEAVES) || b.is(BlockTags.LOGS) || b.is(Blocks.VINE)
                    || (b.getFluidState().isEmpty() && b.canBeReplaced());
            if (!skip) break;
            y--;
        }
        return y;
    }

    /** Orta (medyan) zemin yuksekligi: bir tepeye ya da cukura gore degil, cevreye gore. */
    static int medianGround(ServerLevel level, int cx, int cz, int r) {
        int[] v = new int[25];
        int n = 0;
        for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) v[n++] = groundY(level, cx + i * r / 2, cz + j * r / 2);
        java.util.Arrays.sort(v);
        return v[12];
    }

    /** Duvarin disinda yumusak bir yamac olusturur, uzerindeki agaclari temizler. */
    private void grade() {
        int ext = R + GRADE;
        int clr = R + CLEAR;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        BlockState air = st(Blocks.AIR);
        for (int dx = -clr; dx <= clr; dx++) {
            for (int dz = -clr; dz <= clr; dz++) {
                int d = Math.max(Math.abs(dx), Math.abs(dz));
                int x = cx + dx, z = cz + dz;
                if (d > R && d <= ext) {
                    int g = groundY(level, x, z);
                    int t = cy - (d - R) / 3;
                    boolean lane = (Math.abs(dx) <= 2 && dz > 0) || (Math.abs(dz) <= 2 && Math.abs(dx) > R - 1);
                    if (lane) t = cy - (d - R) / 4;
                    if (g > t) {
                        for (int y = g; y > t; y--) level.setBlock(q.set(x, y, z), air, 2);
                        level.setBlock(q.set(x, t, z), lane ? st(Blocks.DIRT_PATH) : st(Blocks.GRASS_BLOCK), 2);
                    } else if (g < t) {
                        for (int y = g + 1; y < t; y++) level.setBlock(q.set(x, y, z), st(Blocks.DIRT), 2);
                        level.setBlock(q.set(x, t, z), lane ? st(Blocks.DIRT_PATH) : st(Blocks.GRASS_BLOCK), 2);
                    } else {
                        level.setBlock(q.set(x, t, z), st(Blocks.GRASS_BLOCK), 2);
                    }
                    // yuzey ustundeki her sey (agac, cim) gitsin
                    for (int y = t + 1; y <= t + 40; y++) {
                        BlockState b = level.getBlockState(q.set(x, y, z));
                        if (b.isAir()) { if (y > t + 6) break; else continue; }
                        if (b.is(BlockTags.LOGS) || b.is(BlockTags.LEAVES) || b.canBeReplaced() || b.is(Blocks.VINE)) level.setBlock(q, air, 2);
                        else break;
                    }
                } else if (d > ext) {
                    // sadece havada kalan agac parcalari
                    for (int y = cy + 1; y <= cy + 40; y++) {
                        BlockState b = level.getBlockState(q.set(x, y, z));
                        if (b.is(BlockTags.LOGS) || b.is(BlockTags.LEAVES)) level.setBlock(q, air, 2);
                    }
                } else {
                    for (int y = cy + 15; y <= cy + 40; y++) {
                        BlockState b = level.getBlockState(q.set(x, y, z));
                        if (b.is(BlockTags.LOGS) || b.is(BlockTags.LEAVES)) level.setBlock(q, air, 2);
                    }
                }
            }
        }
    }

    void build() {
        grade();
        platform();
        wall();
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) tower(sx * (R - 1), sz * (R - 1));
        plaza();
        palace();
        barracks();
        pressHouse();
        armory();
        hospital();
        gardens();
        lamps();
        bunkers();
        extras();
    }

    private void platform() {
        BlockState lane = st(Blocks.POLISHED_ANDESITE);
        BlockState brick = st(Blocks.STONE_BRICKS);
        BlockState cracked = st(Blocks.CRACKED_STONE_BRICKS);
        BlockState edge = col("concrete");
        BlockState air = st(Blocks.AIR);
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                boolean border = Math.abs(dx) == R || Math.abs(dz) == R;
                boolean cross = dx == 0 || dz == 0;
                BlockState top = border ? edge : cross ? lane : (Math.floorMod(dx * 7 + dz * 13, 6) == 0 ? cracked : brick);
                set(dx, 0, dz, top);
                for (int d = 1; d <= 16; d++) {
                    BlockPos q = new BlockPos(cx + dx, cy - d, cz + dz);
                    if (!replaceable(level.getBlockState(q))) break;
                    level.setBlock(q, d <= 2 ? brick : st(Blocks.STONE), 2);
                }
                for (int h = 1; h <= 14; h++) set(dx, h, dz, air);
            }
        }
    }

    private void wall() {
        BlockState brick = st(Blocks.STONE_BRICKS);
        BlockState cracked = st(Blocks.CRACKED_STONE_BRICKS);
        BlockState concrete = col("concrete");
        BlockState slab = st(Blocks.STONE_BRICK_SLAB);
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                if (Math.abs(dx) != R && Math.abs(dz) != R) continue;
                boolean gate = (dz == R && Math.abs(dx) <= 1) || (dx == R && Math.abs(dz) <= 1) || (dx == -R && Math.abs(dz) <= 1);
                if (gate) {
                    set(dx, 4, dz, concrete);
                    continue;
                }
                BlockState b = Math.floorMod(dx * 5 + dz * 11, 7) == 0 ? cracked : brick;
                set(dx, 1, dz, b);
                set(dx, 2, dz, b);
                set(dx, 3, dz, concrete);
                if (((dx + dz) & 1) == 0) set(dx, 4, dz, slab);
            }
        }
    }

    private void tower(int tx, int tz) {
        BlockState brick = st(Blocks.STONE_BRICKS);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int y = 1; y <= 7; y++) set(tx + dx, y, tz + dz, y == 5 ? col("concrete") : brick);
                set(tx + dx, 8, tz + dz, brick); // tam blok tepe: uzerindekiler havada kalmaz
            }
        }
        // siper dis cevre
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if ((dx + dz) % 2 == 0 && !(dx == 0 && dz == 0)) set(tx + dx, 9, tz + dz, st(Blocks.STONE_BRICK_WALL));
            }
        }
        for (int h = 9; h <= 12; h++) set(tx, h, tz, st(Blocks.OAK_FENCE));
        set(tx, 13, tz, BannerBlock.byColor(dye).defaultBlockState());
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) set(tx + sx, 10, tz + sz, st(Blocks.LANTERN));
    }

    private void plaza() {
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                int r2 = dx * dx + dz * dz;
                if (r2 > 20) continue;
                BlockState b = r2 <= 4 ? st(Blocks.QUARTZ_BLOCK) : r2 >= 12 ? col("concrete") : st(Blocks.SMOOTH_STONE);
                set(dx, 0, dz, b);
            }
        }
        set(0, 0, 0, st(Blocks.GOLD_BLOCK));
        for (int h = 1; h <= 7; h++) set(0, h, 0, st(Blocks.OAK_FENCE));
        set(0, 8, 0, BannerBlock.byColor(dye).defaultBlockState());
    }

    private void palace() {
        BlockState brick = st(Blocks.STONE_BRICKS);
        BlockState floor = st(Blocks.DARK_OAK_PLANKS);
        BlockState concrete = col("concrete");
        // zemin
        for (int x = -4; x <= 4; x++) for (int z = -10; z <= -6; z++) set(x, 0, z, floor);
        shell(-5, -11, 5, -5, 4, brick, floor);
        for (int x = -5; x <= 5; x++) {
            for (int z = -11; z <= -5; z++) {
                boolean border = x == -5 || x == 5 || z == -11 || z == -5;
                if (border) set(x, 5, z, concrete);
                if (border) set(x, 6, z, st(Blocks.STONE_BRICK_SLAB));
            }
        }
        // on cephe: sutunlar, pencereler, giris kemeri
        for (int x : new int[]{-4, -2, 2, 4}) for (int y = 1; y <= 4; y++) set(x, y, -5, st(Blocks.QUARTZ_PILLAR));
        for (int x : new int[]{-3, 3}) { set(x, 2, -5, st(Blocks.GLASS)); set(x, 3, -5, st(Blocks.GLASS)); }
        for (int x = -1; x <= 1; x++) { for (int y = 1; y <= 3; y++) set(x, y, -5, st(Blocks.AIR)); set(x, 4, -5, concrete); }
        // yan pencereler
        for (int z : new int[]{-10, -6}) for (int sx : new int[]{-5, 5}) { set(sx, 2, z, st(Blocks.GLASS)); set(sx, 3, z, st(Blocks.GLASS)); }
        // hali seridi + tahtli kursu
        for (int z = -9; z <= -6; z++) for (int x = -1; x <= 1; x++) set(x, 1, z, col("carpet"));
        for (int x = -1; x <= 1; x++) set(x, 1, -10, concrete);
        set(0, 2, -10, st(Blocks.QUARTZ_STAIRS).setValue(StairBlock.FACING, Direction.SOUTH));
        set(-1, 2, -10, st(Blocks.GOLD_BLOCK));
        set(1, 2, -10, st(Blocks.GOLD_BLOCK));
        // kitapliklar, televizyonlar, bayraklar, fenerler
        for (int sx : new int[]{-4, 4}) for (int z = -9; z <= -7; z++) { set(sx, 1, z, st(Blocks.BOOKSHELF)); set(sx, 2, z, st(Blocks.BOOKSHELF)); }
        for (int sx : new int[]{-2, 2}) { set(sx, 1, -10, st(Blocks.DARK_OAK_PLANKS)); tv(sx, 2, -10, Direction.SOUTH); }
        for (int sx : new int[]{-4, 4}) {
            set(sx, 3, -10, col("wall_banner").setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        }
        hangingLantern(-2, 4, -8);
        hangingLantern(0, 4, -8);
        hangingLantern(2, 4, -8);
    }

    private void barracks() {
        shell(7, -11, 11, -5, 3, st(Blocks.STONE_BRICKS), col("wool"));
        for (int x = 8; x <= 10; x++) for (int z = -10; z <= -6; z++) set(x, 0, z, st(Blocks.SPRUCE_PLANKS));
        door(7, -8, Direction.WEST, Blocks.OAK_DOOR);
        set(11, 2, -8, st(Blocks.GLASS));
        set(9, 2, -11, st(Blocks.GLASS));
        for (int bx : new int[]{8, 10}) {
            bed(bx, -6, Direction.NORTH);
            bed(bx, -9, Direction.NORTH);
        }
        hangingLantern(9, 3, -8);
    }

    private void pressHouse() {
        shell(-11, -11, -7, -5, 3, st(Blocks.SPRUCE_PLANKS), col("concrete"));
        for (int x = -10; x <= -8; x++) for (int z = -10; z <= -6; z++) set(x, 0, z, st(Blocks.DARK_OAK_PLANKS));
        door(-7, -8, Direction.EAST, Blocks.OAK_DOOR);
        set(-11, 2, -8, st(Blocks.GLASS));
        for (int x = -10; x <= -8; x++) tv(x, 1, -10, Direction.SOUTH);
        set(-8, 1, -7, st(Blocks.LECTERN));
        // bedava gazete sandigi
        set(-10, 1, -7, st(Blocks.CHEST).setValue(ChestBlock.FACING, Direction.EAST));
        BlockEntity be = level.getBlockEntity(new BlockPos(cx - 10, cy + 1, cz - 7));
        if (be instanceof ChestBlockEntity chest) {
            for (int i = 0; i < 4; i++) chest.setItem(i, NewspaperItem.forCountry(ModItems.NEWSPAPER.get(), c.id, c.name));
        }
        hangingLantern(-9, 3, -8);
    }

    private void armory() {
        shell(-11, 5, -7, 11, 3, st(Blocks.STONE_BRICKS), st(Blocks.SMOOTH_STONE));
        for (int x = -10; x <= -8; x++) for (int z = 6; z <= 10; z++) set(x, 0, z, st(Blocks.POLISHED_ANDESITE));
        door(-9, 5, Direction.NORTH, Blocks.IRON_DOOR);
        set(-11, 2, 8, st(Blocks.GLASS));
        for (int x = -10; x <= -8; x++) set(x, 1, 10, st(Blocks.BARREL));
        set(-10, 1, 6, st(Blocks.ANVIL));
        set(-8, 1, 6, st(Blocks.GRINDSTONE));
        set(-8, 1, 8, st(Blocks.SMITHING_TABLE));
        hangingLantern(-9, 3, 8);
    }

    private void hospital() {
        BlockState white = st(Blocks.WHITE_CONCRETE);
        shell(7, 5, 11, 11, 3, white, white);
        for (int x = 7; x <= 11; x++) set(x, 4, 8, st(Blocks.RED_CONCRETE)); // cati: kirmizi haç
        for (int z = 5; z <= 11; z++) set(9, 4, z, st(Blocks.RED_CONCRETE));
        for (int x = 8; x <= 10; x++) for (int z = 6; z <= 10; z++) set(x, 0, z, st(Blocks.WHITE_CONCRETE));
        door(9, 5, Direction.NORTH, Blocks.OAK_DOOR);
        set(11, 2, 8, st(Blocks.GLASS));
        for (int bx : new int[]{8, 10}) {
            bed(bx, 10, Direction.NORTH, Blocks.WHITE_BED);
            bed(bx, 7, Direction.NORTH, Blocks.WHITE_BED);
        }
        hangingLantern(9, 3, 8);
    }

    private void gardens() {
        Block[] flowers = {Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.AZURE_BLUET};
        int[][] origins = {{8, 2}, {-10, 2}, {8, -4}, {-10, -4}};
        int n = 0;
        for (int[] o : origins) {
            for (int x = o[0]; x < o[0] + 3; x++) {
                for (int z = o[1]; z < o[1] + 3; z++) {
                    set(x, 0, z, st(Blocks.GRASS_BLOCK));
                    if (!(x == o[0] + 1 && z == o[1] + 1)) set(x, 1, z, flowers[Math.floorMod(n++, flowers.length)].defaultBlockState());
                }
            }
            set(o[0] + 1, 1, o[1] + 1, st(Blocks.OAK_LEAVES).setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
        }
    }

    private void lamps() {
        for (int sx : new int[]{-6, 6}) {
            for (int sz : new int[]{-2, 2}) {
                for (int h = 1; h <= 3; h++) set(sx, h, sz, st(Blocks.OAK_FENCE));
                set(sx, 4, sz, st(Blocks.LANTERN));
            }
        }
    }

    private void bunkers() {
        BlockState hay = st(Blocks.HAY_BLOCK);
        for (int s : new int[]{-1, 1}) {
            for (int k : new int[]{3, 4}) {
                set(s * k, 1, 11, hay); // guney kapi
                set(11, 1, s * k, hay); // dogu kapi
                set(-11, 1, s * k, hay); // bati kapi
            }
            set(s * 3, 2, 11, hay);
            set(11, 2, s * 3, hay);
            set(-11, 2, s * 3, hay);
        }
    }

    /** Pazar tezgahlari, bayrak direkleri, kuyu, egitim alani ve ek mobilya. */
    private void extras() {
        // pazar tezgahlari (guney meydan)
        for (int sx : new int[]{-1, 1}) {
            int x0 = sx < 0 ? -6 : 4;
            for (int x = x0; x <= x0 + 2; x++) for (int z = 7; z <= 9; z++) set(x, 0, z, st(Blocks.SMOOTH_STONE));
            for (int x : new int[]{x0, x0 + 2}) for (int z : new int[]{7, 9}) { set(x, 1, z, st(Blocks.OAK_FENCE)); set(x, 2, z, st(Blocks.OAK_FENCE)); }
            for (int x = x0; x <= x0 + 2; x++) for (int z = 7; z <= 9; z++) set(x, 3, z, (x + z) % 2 == 0 ? col("wool") : st(Blocks.WHITE_WOOL));
            set(x0 + 1, 1, 7, st(Blocks.BARREL));
            set(x0, 1, 8, st(Blocks.COMPOSTER));
            set(x0 + 2, 1, 8, st(Blocks.CRAFTING_TABLE));
            set(x0 + 1, 2, 7, st(Blocks.FLOWER_POT));
            hangingLantern(x0 + 1, 2, 9);
        }
        // saray onunde bayrak direkleri
        for (int sx : new int[]{-2, 2}) {
            for (int h = 1; h <= 5; h++) set(sx, h, -4, st(Blocks.STONE_BRICK_WALL));
            set(sx, 6, -4, BannerBlock.byColor(dye).defaultBlockState());
        }
        // kuyu
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            if (dx == 0 && dz == 0) { set(-9 + 0, 0, 12, st(Blocks.WATER)); continue; }
            set(-9 + dx, 1, 12 + dz, st(Blocks.COBBLESTONE));
        }
        set(-9, 1, 12, st(Blocks.WATER));
        for (int dx : new int[]{-1, 1}) { set(-9 + dx, 2, 12, st(Blocks.OAK_FENCE)); set(-9 + dx, 3, 12, st(Blocks.OAK_FENCE)); }
        for (int dx = -1; dx <= 1; dx++) set(-9 + dx, 4, 12, st(Blocks.OAK_SLAB));
        // egitim alani: hedefler ve saman adamlar
        for (int x : new int[]{9, 11}) { set(x, 1, 13 - 1, st(Blocks.HAY_BLOCK)); set(x, 2, 13 - 1, st(Blocks.TARGET)); }
        set(10, 1, 12, st(Blocks.HAY_BLOCK));
        set(10, 2, 12, st(Blocks.CARVED_PUMPKIN).setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
        // saray mobilyasi: yemek masasi
        for (int z = -9; z <= -7; z++) { set(-3, 1, z, st(Blocks.SPRUCE_FENCE)); set(-3, 2, z, st(Blocks.SPRUCE_PRESSURE_PLATE)); }
        set(-2, 1, -8, st(Blocks.SPRUCE_STAIRS).setValue(StairBlock.FACING, Direction.WEST));
        set(-4, 1, -8, st(Blocks.SPRUCE_STAIRS).setValue(StairBlock.FACING, Direction.EAST));
        // kislada silah rafi, cephanelikte sandik
        set(10, 1, -10, st(Blocks.BOOKSHELF));
        set(8, 1, -10, st(Blocks.CHEST).setValue(ChestBlock.FACING, Direction.SOUTH));
        set(-8, 1, 10, st(Blocks.CHEST).setValue(ChestBlock.FACING, Direction.WEST));
        // hastane: ilac dolabi
        set(11, 1, 6, st(Blocks.BREWING_STAND));
        // devlet istasyonlari (saray onu): kayit, gorev, secim
        set(4, 1, -3, ModBlocks.BUREAU.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        set(-4, 1, -3, ModBlocks.MISSION_BOARD.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        set(-2, 1, -3, ModBlocks.BALLOT_BOX.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        // basin merkezi: harita masasi
        set(-10, 1, -9, st(Blocks.CARTOGRAPHY_TABLE));
    }
}
