package com.lacking.ulkeler.world;

import com.lacking.ulkeler.ModEntities;
import com.lacking.ulkeler.Ulkeler;
import com.lacking.ulkeler.UlkelerConfig;
import com.lacking.ulkeler.entity.SoldierEntity;
import com.lacking.ulkeler.model.Country;
import com.lacking.ulkeler.model.Operation;
import com.lacking.ulkeler.model.Organization;
import com.lacking.ulkeler.model.Rank;
import com.lacking.ulkeler.model.VillageKey;
import com.lacking.ulkeler.model.WorldModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Model ile dunya arasindaki kopru: baskent insa eder, koyleri bulur, oyuncunun yakinindaki
 * ulke topraklarina garnizon, lider ve orgut uyelerini koyar. Sonuclari BELIRLEMEZ;
 * sonuclar WorldModel'de zaten karar verilmistir.
 */
public final class SpawnManager {
    private static int scanIndex = 0;
    private static final int MAX_VILLAGES = 4;
    private static final int MAX_VILLAGE_DIST = 900;

    private SpawnManager() {}

    public static void reset() {
        scanIndex = 0;
    }

    public static int colorOf(Country c) {
        return DyeColor.byName(c.colorName, DyeColor.WHITE).getTextColor();
    }

    public static DyeColor dyeOf(Country c) {
        return DyeColor.byName(c.colorName, DyeColor.WHITE);
    }

    public static void tick(MinecraftServer server, WorldModel model) {
        ServerLevel level = server.overworld();

        if (!model.villagesScanned) {
            scanVillages(level, model);
        }
        if (!UlkelerConfig.SPAWN_SOLDIERS.get()) return;

        int range = UlkelerConfig.SPAWN_RANGE.get();
        for (ServerPlayer p : level.players()) {
            for (Country c : model.countries.values()) {
                if (near(p, c.capX, c.capZ, range)) {
                    if (!c.capitalBuilt) {
                        buildCapital(level, c);
                    } else {
                        ensureLeader(level, c);
                        garrison(level, c, c.capX, c.capZ, c.capitalGarrison(), 5, true);
                    }
                }
                for (long v : c.villages) {
                    int vx = VillageKey.x(v), vz = VillageKey.z(v);
                    if (near(p, vx, vz, range)) {
                        garrison(level, c, vx, vz, c.villageGarrison(), 10, false);
                    }
                }
            }
            for (Operation op : model.ops) {
                int vx = VillageKey.x(op.village), vz = VillageKey.z(op.village);
                if (near(p, vx, vz, range)) {
                    Country att = model.get(op.attacker);
                    if (att != null) raid(level, att, vx, vz);
                }
            }
            for (Organization o : model.orgs) {
                if (o.resolved && near(p, o.hx, o.hz, range)) {
                    if (!o.campBuilt) buildCamp(level, o);
                    else rebels(level, model, o);
                }
            }
        }
    }

    private static boolean near(ServerPlayer p, int x, int z, int range) {
        double dx = p.getX() - x, dz = p.getZ() - z;
        return dx * dx + dz * dz <= (double) range * range;
    }

    // ------------------------------------------------------------ koy tarama

    private static void scanVillages(ServerLevel level, WorldModel model) {
        List<Country> list = List.copyOf(model.countries.values());
        if (scanIndex >= list.size()) {
            model.villagesScanned = true;
            UlkelerState.markDirty();
            Ulkeler.LOGGER.info("[Ulkeler] Koy taramasi bitti.");
            return;
        }
        Country c = list.get(scanIndex++);
        int[][] offs = {{0, 0}, {500, 0}, {-500, 0}, {0, 500}, {0, -500}, {350, 350}, {-350, -350}, {350, -350}, {-350, 350}};
        int found = 0;
        for (int[] o : offs) {
            if (c.villages.size() >= MAX_VILLAGES) break;
            try {
                BlockPos origin = new BlockPos(c.capX + o[0], 64, c.capZ + o[1]);
                BlockPos v = level.findNearestMapStructure(StructureTags.VILLAGE, origin, 24, false);
                if (v == null) continue;
                double dx = v.getX() - c.capX, dz = v.getZ() - c.capZ;
                if (Math.sqrt(dx * dx + dz * dz) > MAX_VILLAGE_DIST) continue; // cok uzak: baska ulkenin bolgesi olabilir
                int before = c.villages.size();
                model.addVillage(c.id, v.getX(), v.getZ());
                if (c.villages.size() > before) found++;
            } catch (Throwable t) {
                Ulkeler.LOGGER.warn("[Ulkeler] Koy aranirken hata ({}): {}", c.id, t.toString());
            }
        }
        UlkelerState.markDirty();
        Ulkeler.LOGGER.info("[Ulkeler] {}: {} koy bulundu (baskentin {} blok icinde).", c.name, found, MAX_VILLAGE_DIST);
    }

    // ------------------------------------------------------------ baskent

    private static boolean replaceable(BlockState st) {
        return st.isAir() || !st.getFluidState().isEmpty() || st.canBeReplaced();
    }

    private static Block concrete(DyeColor color) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(color.getName() + "_concrete"));
    }

    private static void buildCapital(ServerLevel level, Country c) {
        int r = 7;
        for (int dx : new int[]{-r, 0, r}) {
            for (int dz : new int[]{-r, 0, r}) {
                if (!level.hasChunkAt(new BlockPos(c.capX + dx, 64, c.capZ + dz))) return;
            }
        }
        int y = c.capY != 0 ? c.capY : level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, c.capX, c.capZ) - 1;
        c.capY = y;
        DyeColor color = dyeOf(c);
        BlockState edge = concrete(color).defaultBlockState();
        BlockState floor = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState lane = Blocks.POLISHED_ANDESITE.defaultBlockState();

        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                boolean border = Math.abs(dx) == r || Math.abs(dz) == r;
                boolean cross = dx == 0 || dz == 0;
                BlockPos pos = new BlockPos(c.capX + dx, y, c.capZ + dz);
                level.setBlock(pos, border ? edge : (cross ? lane : floor), 2);
                // altini doldur (egimli ya da sulu zeminde platform havada kalmasin)
                for (int d = 1; d <= 14; d++) {
                    BlockPos q = pos.below(d);
                    if (!replaceable(level.getBlockState(q))) break;
                    level.setBlock(q, Blocks.STONE_BRICKS.defaultBlockState(), 2);
                }
                for (int h = 1; h <= 7; h++) level.setBlock(pos.above(h), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        // koseler: sutun + fener
        for (int dx : new int[]{-r, r}) {
            for (int dz : new int[]{-r, r}) {
                BlockPos base = new BlockPos(c.capX + dx, y, c.capZ + dz);
                for (int h = 1; h <= 4; h++) level.setBlock(base.above(h), Blocks.STONE_BRICK_WALL.defaultBlockState(), 2);
                level.setBlock(base.above(5), Blocks.LANTERN.defaultBlockState(), 2);
            }
        }
        // merkez: bayrak diregi, ulkenin renginde bayrak
        BlockPos mid = new BlockPos(c.capX, y, c.capZ);
        level.setBlock(mid, Blocks.GOLD_BLOCK.defaultBlockState(), 2);
        for (int h = 1; h <= 5; h++) level.setBlock(mid.above(h), Blocks.OAK_FENCE.defaultBlockState(), 2);
        level.setBlock(mid.above(6), BannerBlock.byColor(color).defaultBlockState(), 2);

        c.capitalBuilt = true;
        UlkelerState.markDirty();
        Ulkeler.LOGGER.info("[Ulkeler] {} baskenti insa edildi: {}, {}, y {}", c.name, c.capX, c.capZ, y);
    }

    // ------------------------------------------------------------ orgut kampi

    private static void buildCamp(ServerLevel level, Organization o) {
        int r = 5;
        for (int dx : new int[]{-r, 0, r}) {
            for (int dz : new int[]{-r, 0, r}) {
                if (!level.hasChunkAt(new BlockPos(o.hx + dx, 64, o.hz + dz))) return;
            }
        }
        int y = o.hy != 0 ? o.hy : level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, o.hx, o.hz) - 1;
        o.hy = y;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                BlockPos pos = new BlockPos(o.hx + dx, y, o.hz + dz);
                level.setBlock(pos, Blocks.COARSE_DIRT.defaultBlockState(), 2);
                for (int d = 1; d <= 6; d++) {
                    BlockPos q = pos.below(d);
                    if (!replaceable(level.getBlockState(q))) break;
                    level.setBlock(q, Blocks.DIRT.defaultBlockState(), 2);
                }
                for (int h = 1; h <= 5; h++) level.setBlock(pos.above(h), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        BlockPos mid = new BlockPos(o.hx, y, o.hz);
        level.setBlock(mid.above(), Blocks.CAMPFIRE.defaultBlockState(), 2);
        tent(level, new BlockPos(o.hx - 3, y, o.hz - 2));
        tent(level, new BlockPos(o.hx + 3, y, o.hz + 2));
        // kum torbasi siperleri (saman balyasi)
        for (int dx = -3; dx <= 3; dx++) level.setBlock(new BlockPos(o.hx + dx, y + 1, o.hz + 5), Blocks.HAY_BLOCK.defaultBlockState(), 2);
        // siyah bayrak
        BlockPos pole = new BlockPos(o.hx, y, o.hz - 4);
        for (int h = 1; h <= 4; h++) level.setBlock(pole.above(h), Blocks.OAK_FENCE.defaultBlockState(), 2);
        level.setBlock(pole.above(5), Blocks.BLACK_BANNER.defaultBlockState(), 2);

        o.campBuilt = true;
        UlkelerState.markDirty();
        Ulkeler.LOGGER.info("[Ulkeler] Orgut kampi kuruldu: {} ({}, {})", o.name, o.hx, o.hz);
    }

    /** 3x3 siyah yun cadir: yan duvarlar, tavan, kapi bosluğu. */
    private static void tent(ServerLevel level, BlockPos c) {
        BlockState wool = Blocks.BLACK_WOOL.defaultBlockState();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean center = dx == 0 && dz == 0;
                boolean door = dx == 0 && dz == -1;
                for (int h = 1; h <= 2; h++) {
                    if (!center && !door) level.setBlock(c.offset(dx, h, dz), wool, 2);
                }
                level.setBlock(c.offset(dx, 3, dz), wool, 2);
            }
        }
    }

    // ------------------------------------------------------------ asker

    private static void garrison(ServerLevel level, Country c, int x, int z, int target, int scatter, boolean capital) {
        BlockPos center = new BlockPos(x, 64, z);
        if (!level.hasChunkAt(center)) return;
        AABB box = new AABB(x - 40, level.getMinBuildHeight(), z - 40, x + 40, level.getMaxBuildHeight(), z + 40);
        List<SoldierEntity> existing = level.getEntitiesOfClass(SoldierEntity.class, box,
                s -> s.getCountryId().equals(c.id) && !s.isLeader());
        if (existing.size() >= target) return;

        boolean needGeneral = capital && existing.stream().noneMatch(s -> s.getRank() == Rank.GENERAL);
        Rank rank = needGeneral ? Rank.GENERAL : randomRank(level.getRandom());
        int sy = capital ? c.capitalY() + 1 : -1;
        spawn(level, c.id, c.name, colorOf(c), rank, x, z, scatter, new BlockPos(x, 64, z), 24, sy, "", false);
    }

    private static void ensureLeader(ServerLevel level, Country c) {
        BlockPos center = new BlockPos(c.capX, 64, c.capZ);
        if (!level.hasChunkAt(center)) return;
        AABB box = new AABB(c.capX - 48, level.getMinBuildHeight(), c.capZ - 48, c.capX + 48, level.getMaxBuildHeight(), c.capZ + 48);
        List<SoldierEntity> found = level.getEntitiesOfClass(SoldierEntity.class, box,
                s -> s.isLeader() && s.getCountryId().equals(c.id));
        boolean ok = false;
        for (SoldierEntity s : found) {
            if (!ok && s.getSoldierName().equals(c.leader)) {
                ok = true; // dogru lider var
            } else {
                s.discard(); // darbeden once kalan eski lider ya da kopya
            }
        }
        if (!ok) {
            spawn(level, c.id, c.name, colorOf(c), Rank.GENERAL, c.capX + 2, c.capZ + 2, 0,
                    new BlockPos(c.capX, c.capitalY() + 1, c.capZ), 5, c.capitalY() + 1,
                    c.gov.leaderTitle, true, c.leader);
        }
    }

    private static void raid(ServerLevel level, Country att, int vx, int vz) {
        if (!level.hasChunkAt(new BlockPos(vx, 64, vz))) return;
        AABB box = new AABB(vx - 70, level.getMinBuildHeight(), vz - 70, vx + 70, level.getMaxBuildHeight(), vz + 70);
        List<SoldierEntity> existing = level.getEntitiesOfClass(SoldierEntity.class, box, s -> s.getCountryId().equals(att.id));
        if (existing.size() >= 6) return;
        RandomSource rnd = level.getRandom();
        double ang = rnd.nextDouble() * Math.PI * 2;
        int sx = vx + (int) Math.round(Math.cos(ang) * 32);
        int sz = vz + (int) Math.round(Math.sin(ang) * 32);
        spawn(level, att.id, att.name, colorOf(att), randomRank(rnd), sx, sz, 3, new BlockPos(vx, 64, vz), 18, -1, "", false);
    }

    private static void rebels(ServerLevel level, WorldModel model, Organization o) {
        BlockPos center = new BlockPos(o.hx, 64, o.hz);
        if (!level.hasChunkAt(center)) return;
        int target = Math.min(10, 2 + o.strength / 12);
        AABB box = new AABB(o.hx - 40, level.getMinBuildHeight(), o.hz - 40, o.hx + 40, level.getMaxBuildHeight(), o.hz + 40);
        List<SoldierEntity> existing = level.getEntitiesOfClass(SoldierEntity.class, box,
                s -> s.getCountryId().equals(o.factionId()));
        if (existing.size() >= target) return;
        RandomSource rnd = level.getRandom();
        Rank rank = existing.isEmpty() ? Rank.CAVUS : (rnd.nextInt(4) == 0 ? Rank.ONBASI : Rank.ER);
        spawn(level, o.factionId(), o.name, 0xB0B0B0, rank, o.hx, o.hz, 5, new BlockPos(o.hx, 64, o.hz), 14,
                o.hy + 1, "", false);
    }

    private static SoldierEntity spawn(ServerLevel level, String faction, String factionName, int color, Rank rank,
                                       int x, int z, int scatter, BlockPos home, int homeRadius, int fixedY,
                                       String title, boolean leader) {
        return spawn(level, faction, factionName, color, rank, x, z, scatter, home, homeRadius, fixedY, title, leader, null);
    }

    private static SoldierEntity spawn(ServerLevel level, String faction, String factionName, int color, Rank rank,
                                       int x, int z, int scatter, BlockPos home, int homeRadius, int fixedY,
                                       String title, boolean leader, String fixedName) {
        RandomSource rnd = level.getRandom();
        int sx = x + (scatter > 0 ? rnd.nextInt(scatter * 2 + 1) - scatter : 0);
        int sz = z + (scatter > 0 ? rnd.nextInt(scatter * 2 + 1) - scatter : 0);
        if (!level.hasChunkAt(new BlockPos(sx, 64, sz))) return null;
        int y = fixedY >= 0 ? fixedY : level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sx, sz);
        SoldierEntity s = ModEntities.SOLDIER.get().create(level);
        if (s == null) return null;
        s.moveTo(sx + 0.5, y, sz + 0.5, rnd.nextFloat() * 360f, 0f);
        String name = fixedName != null ? fixedName : WorldModel.randomName(new java.util.Random(rnd.nextLong()));
        s.init(faction, factionName, color, rank, name, title, home == null ? null : new BlockPos(home.getX(), y, home.getZ()),
                homeRadius, leader);
        level.addFreshEntity(s);
        return s;
    }

    /** Komut: bir ulkenin askerini cagir. */
    public static SoldierEntity spawnNear(ServerLevel level, Country c, BlockPos pos) {
        RandomSource rnd = level.getRandom();
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
        SoldierEntity s = ModEntities.SOLDIER.get().create(level);
        if (s == null) return null;
        s.moveTo(pos.getX() + 0.5, y, pos.getZ() + 0.5, rnd.nextFloat() * 360f, 0f);
        s.init(c.id, c.name, colorOf(c), randomRank(rnd), WorldModel.randomName(new java.util.Random(rnd.nextLong())),
                "", null, 0, false);
        level.addFreshEntity(s);
        return s;
    }

    private static Rank randomRank(RandomSource r) {
        int n = r.nextInt(100);
        if (n < 50) return Rank.ER;
        if (n < 70) return Rank.ONBASI;
        if (n < 82) return Rank.CAVUS;
        if (n < 90) return Rank.TEGMEN;
        if (n < 95) return Rank.YUZBASI;
        if (n < 98) return Rank.BINBASI;
        return Rank.ALBAY;
    }
}
