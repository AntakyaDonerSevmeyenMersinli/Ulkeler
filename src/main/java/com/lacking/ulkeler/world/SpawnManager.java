package com.lacking.ulkeler.world;

import com.lacking.ulkeler.ModEntities;
import com.lacking.ulkeler.Ulkeler;
import com.lacking.ulkeler.UlkelerConfig;
import com.lacking.ulkeler.entity.SoldierEntity;
import com.lacking.ulkeler.model.Country;
import com.lacking.ulkeler.model.Operation;
import com.lacking.ulkeler.model.Rank;
import com.lacking.ulkeler.model.VillageKey;
import com.lacking.ulkeler.model.WorldModel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Model ile dunya arasindaki kopru: baskent insa eder, koyleri bulur, oyuncunun yakinindaki
 * ulke topraklarina garnizon asker koyar, operasyonlari askerlerle gorsellestirir.
 * Sonuclari BELIRLEMEZ; sonuclar WorldModel'de zaten karar verilmistir.
 */
public final class SpawnManager {
    private static int scanIndex = 0;

    private SpawnManager() {}

    public static void reset() {
        scanIndex = 0;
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
                // baskent
                if (near(p, c.capX, c.capZ, range)) {
                    if (!c.capitalBuilt) buildCapital(level, c);
                    else garrison(level, model, c, c.capX, c.capZ, 4 + c.military / 25, true);
                }
                // koyler
                for (long v : c.villages) {
                    int vx = VillageKey.x(v), vz = VillageKey.z(v);
                    if (near(p, vx, vz, range)) {
                        garrison(level, model, c, vx, vz, 2 + c.military / 60, false);
                    }
                }
            }
            // operasyonlar: saldiran ulkenin askerleri koye gelir
            for (Operation op : model.ops) {
                int vx = VillageKey.x(op.village), vz = VillageKey.z(op.village);
                if (near(p, vx, vz, range)) {
                    Country att = model.get(op.attacker);
                    if (att != null) raid(level, model, att, vx, vz);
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
        int[][] offs = {{0, 0}, {600, 0}, {-600, 0}, {0, 600}, {0, -600}};
        int found = 0;
        for (int[] o : offs) {
            try {
                BlockPos origin = new BlockPos(c.capX + o[0], 64, c.capZ + o[1]);
                BlockPos v = level.findNearestMapStructure(StructureTags.VILLAGE, origin, 40, false);
                if (v != null) {
                    int before = c.villages.size();
                    model.addVillage(c.id, v.getX(), v.getZ());
                    if (c.villages.size() > before) found++;
                }
            } catch (Throwable t) {
                Ulkeler.LOGGER.warn("[Ulkeler] Koy aranirken hata ({}): {}", c.id, t.toString());
            }
        }
        UlkelerState.markDirty();
        Ulkeler.LOGGER.info("[Ulkeler] {}: {} koy bulundu.", c.name, found);
    }

    // ------------------------------------------------------------ baskent

    private static void buildCapital(ServerLevel level, Country c) {
        int r = 7;
        for (int dx : new int[]{-r, r}) {
            for (int dz : new int[]{-r, r}) {
                if (!level.hasChunkAt(new BlockPos(c.capX + dx, 64, c.capZ + dz))) return;
            }
        }
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, c.capX, c.capZ) - 1;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                boolean edge = Math.abs(dx) == r || Math.abs(dz) == r;
                BlockPos pos = new BlockPos(c.capX + dx, y, c.capZ + dz);
                level.setBlock(pos, (edge ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS).defaultBlockState(), 2);
                for (int h = 1; h <= 6; h++) level.setBlock(pos.above(h), Blocks.AIR.defaultBlockState(), 2);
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
        // merkez: bayrak diregi + kursu
        BlockPos mid = new BlockPos(c.capX, y, c.capZ);
        level.setBlock(mid, Blocks.GOLD_BLOCK.defaultBlockState(), 2);
        for (int h = 1; h <= 5; h++) level.setBlock(mid.above(h), Blocks.OAK_FENCE.defaultBlockState(), 2);
        level.setBlock(mid.above(6), Blocks.RED_BANNER.defaultBlockState(), 2);

        c.capitalBuilt = true;
        UlkelerState.markDirty();
        Ulkeler.LOGGER.info("[Ulkeler] {} baskenti insa edildi: {}, {}", c.name, c.capX, c.capZ);
    }

    // ------------------------------------------------------------ asker

    private static void garrison(ServerLevel level, WorldModel model, Country c, int x, int z, int target, boolean capital) {
        target = Math.min(target, capital ? 10 : 6);
        BlockPos center = new BlockPos(x, 64, z);
        if (!level.hasChunkAt(center)) return;
        AABB box = new AABB(x - 40, level.getMinBuildHeight(), z - 40, x + 40, level.getMaxBuildHeight(), z + 40);
        List<SoldierEntity> existing = level.getEntitiesOfClass(SoldierEntity.class, box, s -> s.getCountryId().equals(c.id));
        if (existing.size() >= target) return;

        boolean needGeneral = capital && existing.stream().noneMatch(s -> s.getRank() == Rank.GENERAL);
        Rank rank = needGeneral ? Rank.GENERAL : randomRank(level.getRandom());
        spawn(level, c, rank, x, z, 10, new BlockPos(x, 64, z), 24);
    }

    private static void raid(ServerLevel level, WorldModel model, Country att, int vx, int vz) {
        if (!level.hasChunkAt(new BlockPos(vx, 64, vz))) return;
        AABB box = new AABB(vx - 70, level.getMinBuildHeight(), vz - 70, vx + 70, level.getMaxBuildHeight(), vz + 70);
        List<SoldierEntity> existing = level.getEntitiesOfClass(SoldierEntity.class, box, s -> s.getCountryId().equals(att.id));
        if (existing.size() >= 6) return;
        RandomSource rnd = level.getRandom();
        double ang = rnd.nextDouble() * Math.PI * 2;
        int sx = vx + (int) Math.round(Math.cos(ang) * 32);
        int sz = vz + (int) Math.round(Math.sin(ang) * 32);
        spawn(level, att, randomRank(rnd), sx, sz, 3, new BlockPos(vx, 64, vz), 18);
    }

    private static void spawn(ServerLevel level, Country c, Rank rank, int x, int z, int scatter, BlockPos home, int homeRadius) {
        RandomSource rnd = level.getRandom();
        int sx = x + rnd.nextInt(scatter * 2 + 1) - scatter;
        int sz = z + rnd.nextInt(scatter * 2 + 1) - scatter;
        if (!level.hasChunkAt(new BlockPos(sx, 64, sz))) return;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sx, sz);
        SoldierEntity s = ModEntities.SOLDIER.get().create(level);
        if (s == null) return;
        s.moveTo(sx + 0.5, y, sz + 0.5, rnd.nextFloat() * 360f, 0f);
        s.init(c.id, c.name, rank, WorldModel.randomName(new java.util.Random(rnd.nextLong())),
                new BlockPos(home.getX(), y, home.getZ()), homeRadius);
        level.addFreshEntity(s);
    }

    public static SoldierEntity spawnNear(ServerLevel level, Country c, BlockPos pos) {
        RandomSource rnd = level.getRandom();
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
        SoldierEntity s = ModEntities.SOLDIER.get().create(level);
        if (s == null) return null;
        s.moveTo(pos.getX() + 0.5, y, pos.getZ() + 0.5, rnd.nextFloat() * 360f, 0f);
        s.init(c.id, c.name, randomRank(rnd), WorldModel.randomName(new java.util.Random(rnd.nextLong())), null, 0);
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
