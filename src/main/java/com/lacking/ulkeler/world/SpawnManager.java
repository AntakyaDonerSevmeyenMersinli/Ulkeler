package com.lacking.ulkeler.world;

import com.lacking.ulkeler.ModEntities;
import com.lacking.ulkeler.Ulkeler;
import com.lacking.ulkeler.UlkelerConfig;
import com.lacking.ulkeler.entity.SoldierEntity;
import com.lacking.ulkeler.model.Country;
import com.lacking.ulkeler.model.Operation;
import com.lacking.ulkeler.model.Outpost;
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

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Model ile dunya arasindaki kopru: baskent insa eder, koyleri bulur, oyuncunun yakinindaki
 * ulke topraklarina garnizon, lider ve orgut uyelerini koyar. Sonuclari BELIRLEMEZ;
 * sonuclar WorldModel'de zaten karar verilmistir.
 */
public final class SpawnManager {
    private static int scanIndex = 0;
    /** Yeniden takviye hizi siniri: ulke -> son asker cikis zamani (oyun tick). */
    private static final Map<String, Long> LAST_SPAWN = new HashMap<>();
    /** Ilk kez hedef sayiya ulasmis bolgeler: bundan sonra yeni asker sadece bekleme suresiyle gelir. */
    private static final Set<String> FILLED = new HashSet<>();
    private static final int MAX_VILLAGES = 4;
    private static final int MAX_VILLAGE_DIST = 900;

    private SpawnManager() {}

    public static void reset() {
        scanIndex = 0;
        LAST_SPAWN.clear();
        FILLED.clear();
    }

    /** Yeni asker cikarilabilir mi? Dolu bolgede takviye, ayarlanan bekleme suresine baglidir. */
    private static boolean mayReinforce(ServerLevel level, String siteKey, String limitKey, int seconds) {
        if (!FILLED.contains(siteKey)) return true;
        Long last = LAST_SPAWN.get(limitKey);
        return last == null || level.getGameTime() - last >= seconds * 20L;
    }

    private static void markSpawned(ServerLevel level, String limitKey) {
        LAST_SPAWN.put(limitKey, level.getGameTime());
    }

    /** Isim etiketi rengi: cok koyu renkler (kara, gri) okunmaz; acilir. */
    public static int colorOf(Country c) {
        int rgb = DyeColor.byName(c.colorName, DyeColor.WHITE).getTextColor();
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        double lum = 0.299 * r + 0.587 * g + 0.114 * b;
        if (lum >= 110) return rgb;
        int add = (int) (110 - lum) + 40;
        return (Math.min(255, r + add) << 16) | (Math.min(255, g + add) << 8) | Math.min(255, b + add);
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
            if (model.wwActive && UlkelerConfig.WW_SQUADS.get()) warSquads(level, model, p);
            for (Country c : model.countries.values()) {
                if (near(p, c.capX, c.capZ, range)) {
                    if (!c.capitalBuilt || c.structVersion < CapitalBuilder.VERSION) {
                        buildCapital(level, c);
                    } else {
                        ensureLeader(level, c);
                        garrison(level, c, c.capX, c.capZ, c.capitalGarrison(), 5, true);
                        civilians(level, c);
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
            for (Outpost q : model.outposts) {
                if (q.resolved && near(p, q.x, q.z, range)) {
                    Country oc = model.get(q.owner);
                    if (oc == null) continue;
                    if (!q.built) buildOutpost(level, q, oc);
                    else garrisonOutpost(level, oc, q, model.isAtWarWithAnyone(oc.id) ? 5 : 3);
                }
            }
            for (Organization o : model.orgs) {
                if (o.resolved && near(p, o.hx, o.hz, range)) {
                    if (!o.campBuilt) buildCamp(level, o);
                    else rebels(level, model, o);
                }
                Country tc = model.get(o.target);
                if (o.siege > 0 && tc != null && near(p, tc.capX, tc.capZ, range + 64)) siegeWave(level, model, o, tc);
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
        int r = CapitalBuilder.R + 1;
        for (int dx : new int[]{-r, 0, r}) {
            for (int dz : new int[]{-r, 0, r}) {
                if (!level.hasChunkAt(new BlockPos(c.capX + dx, 64, c.capZ + dz))) return;
            }
        }
        int y = c.capY != 0 ? c.capY : CapitalBuilder.medianGround(level, c.capX, c.capZ, CapitalBuilder.R) ;
        c.capY = y;
        new CapitalBuilder(level, c, y).build();
        c.capitalBuilt = true;
        c.structVersion = CapitalBuilder.VERSION;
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
        int y = o.hy != 0 ? o.hy : CapitalBuilder.groundY(level, o.hx, o.hz);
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
        String siteKey = c.id + ":" + x + "," + z;
        if (existing.size() >= target) {
            FILLED.add(siteKey);
            return;
        }
        if (!mayReinforce(level, siteKey, c.id, UlkelerConfig.REINFORCE_SECONDS.get())) return;
        WorldModel m = UlkelerState.model();
        if (m == null || !m.takeManpower(c.id)) return; // yedek asker yok: nufus yetistirene kadar bekle
        UlkelerState.markDirty();
        markSpawned(level, c.id);

        boolean needGeneral = capital && existing.stream().noneMatch(s -> s.getRank() == Rank.GENERAL);
        Rank rank = needGeneral ? Rank.GENERAL : randomRank(level.getRandom());
        if (capital) {
            int[] post = CapitalBuilder.POSTS[existing.size() % CapitalBuilder.POSTS.length];
            int px = x + post[0], pz = z + post[1];
            spawn(level, c.id, c.name, colorOf(c), rank, px, pz, 1, new BlockPos(px, c.capitalY() + 1, pz), 7,
                    c.capitalY() + 1, "", false);
        } else {
            spawn(level, c.id, c.name, colorOf(c), rank, x, z, scatter, new BlockPos(x, 64, z), 24, -1, "", false);
        }
    }

    private static void ensureLeader(ServerLevel level, Country c) {
        BlockPos center = new BlockPos(c.capX, 64, c.capZ);
        if (!level.hasChunkAt(center)) return;
        int ty = c.capitalY() + 1;
        int tx = c.capX + CapitalBuilder.LEADER_DX, tz = c.capZ + CapitalBuilder.LEADER_DZ;
        AABB box = new AABB(c.capX - 48, level.getMinBuildHeight(), c.capZ - 48, c.capX + 48, level.getMaxBuildHeight(), c.capZ + 48);
        List<SoldierEntity> found = level.getEntitiesOfClass(SoldierEntity.class, box,
                s -> s.isLeader() && s.getCountryId().equals(c.id));
        // makam bos (lider oldurulmus) ya da lider bir oyuncu: NPC lider DOGMAZ
        if (c.leaderVacant > 0 || !c.leaderPlayer.isEmpty()) {
            for (SoldierEntity s : found) if (s.isAlive() && s.getHealth() > 0) s.discard();
            return;
        }
        boolean ok = false;
        for (SoldierEntity s : found) {
            boolean atThrone = s.hasRestriction() && s.getRestrictCenter().distSqr(new BlockPos(tx, ty, tz)) <= 4;
            if (!ok && atThrone && s.getSoldierName().equals(c.leader)) {
                ok = true; // dogru lider dogru yerde
            } else {
                s.discard(); // eski lider, kopya ya da eski baskentten kalan lider
            }
        }
        if (!ok) {
            spawn(level, c.id, c.name, colorOf(c), Rank.GENERAL, tx, tz, 0,
                    new BlockPos(tx, ty, tz), 4, ty, c.gov.leaderTitle, true, c.leader);
        }
    }

    private static void raid(ServerLevel level, Country att, int vx, int vz) {
        if (!level.hasChunkAt(new BlockPos(vx, 64, vz))) return;
        AABB box = new AABB(vx - 70, level.getMinBuildHeight(), vz - 70, vx + 70, level.getMaxBuildHeight(), vz + 70);
        List<SoldierEntity> existing = level.getEntitiesOfClass(SoldierEntity.class, box, s -> s.getCountryId().equals(att.id));
        if (existing.size() >= 6) return;
        if (!mayReinforce(level, "raid:" + att.id, "raid:" + att.id, 45)) return;
        WorldModel m = UlkelerState.model();
        if (m == null || !m.takeManpower(att.id)) return;
        UlkelerState.markDirty();
        FILLED.add("raid:" + att.id);
        markSpawned(level, "raid:" + att.id);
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
        if (existing.size() >= target) {
            FILLED.add(o.factionId());
            return;
        }
        if (!mayReinforce(level, o.factionId(), o.factionId(), 60)) return;
        if (!model.takeManpower(o.factionId())) return;
        UlkelerState.markDirty();
        markSpawned(level, o.factionId());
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
        BlockPos safe = findSafe(level, sx, y, sz);
        if (safe == null) return null; // duvar/ictigi yerde dogma: bu seferlik vazgec
        sx = safe.getX();
        y = safe.getY();
        sz = safe.getZ();
        SoldierEntity s = ModEntities.SOLDIER.get().create(level);
        if (s == null) return null;
        s.moveTo(sx + 0.5, y, sz + 0.5, rnd.nextFloat() * 360f, 0f);
        String name = fixedName != null ? fixedName : WorldModel.randomName(new java.util.Random(rnd.nextLong()));
        s.init(faction, factionName, color, rank, name, title, home == null ? null : new BlockPos(home.getX(), y, home.getZ()),
                homeRadius, leader);
        level.addFreshEntity(s);
        return s;
    }

    /** Ayaklari ve kafasi bos, altinda saglam zemin olan en yakin nokta (yaricap 3). Yoksa null. */
    static BlockPos findSafe(ServerLevel level, int x, int y, int z) {
        for (int r = 0; r <= 3; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    for (int dy : new int[]{0, 1, -1, 2}) {
                        BlockPos p = new BlockPos(x + dx, y + dy, z + dz);
                        if (!level.hasChunkAt(p)) continue;
                        if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) continue;
                        if (!level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) continue;
                        if (!level.getFluidState(p).isEmpty()) continue;
                        BlockPos below = p.below();
                        if (!level.getBlockState(below).isFaceSturdy(level, below, net.minecraft.core.Direction.UP)) continue;
                        return p;
                    }
                }
            }
        }
        return null;
    }

    // ------------------------------------------------------------ siviller, karakol, kusatma

    /** Dunya Savasi: oyuncunun yakininda iki dusman manga cephe kurar; oyuncu savasin icinde kalir. */
    private static void warSquads(ServerLevel level, WorldModel model, ServerPlayer p) {
        if (model.wars.isEmpty() || p.isSpectator()) return;
        String key = "sq:" + p.getUUID();
        Long last = LAST_SPAWN.get(key);
        if (last != null && level.getGameTime() - last < 900) return;
        AABB box = p.getBoundingBox().inflate(70);
        int near = level.getEntitiesOfClass(SoldierEntity.class, box).size();
        if (near >= 16) return;
        List<com.lacking.ulkeler.model.War> ws = model.wars;
        com.lacking.ulkeler.model.War w = ws.get(level.getRandom().nextInt(ws.size()));
        Country a = model.get(w.a), b = model.get(w.b);
        if (a == null || b == null) return;
        RandomSource rnd = level.getRandom();
        double ang = rnd.nextDouble() * Math.PI * 2;
        int bx = p.getBlockX() + (int) (Math.cos(ang) * 48), bz = p.getBlockZ() + (int) (Math.sin(ang) * 48);
        int px = (int) (-Math.sin(ang) * 16), pz = (int) (Math.cos(ang) * 16);
        LAST_SPAWN.put(key, level.getGameTime());
        for (int i = 0; i < 3; i++) {
            if (model.takeManpower(a.id)) {
                SoldierEntity s = spawn(level, a.id, a.name, colorOf(a), i == 0 ? Rank.CAVUS : Rank.ER, bx, bz, 4, null, 0, -1, "", false);
                if (s != null) s.addTag("cephe");
            }
            if (model.takeManpower(b.id)) {
                SoldierEntity s = spawn(level, b.id, b.name, colorOf(b), i == 0 ? Rank.CAVUS : Rank.ER, bx + px, bz + pz, 4, null, 0, -1, "", false);
                if (s != null) s.addTag("cephe");
            }
        }
        UlkelerState.markDirty();
    }

    private static void civilians(ServerLevel level, Country c) {
        if (!UlkelerConfig.CIVILIANS.get()) return;
        BlockPos center = new BlockPos(c.capX, c.capitalY(), c.capZ);
        if (!level.hasChunkAt(center)) return;
        AABB box = new AABB(c.capX - 16, c.capitalY() - 2, c.capZ - 16, c.capX + 16, c.capitalY() + 10, c.capZ + 16);
        int have = level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, box).size();
        if (have >= 5) return;
        String key = "civ:" + c.id;
        Long last = LAST_SPAWN.get(key);
        if (last != null && level.getGameTime() - last < 600) return;
        RandomSource rnd = level.getRandom();
        int[] spot = CapitalBuilder.CIVIL_SPOTS[rnd.nextInt(CapitalBuilder.CIVIL_SPOTS.length)];
        BlockPos safe = findSafe(level, c.capX + spot[0], c.capitalY() + 1, c.capZ + spot[1]);
        if (safe == null) return;
        net.minecraft.world.entity.npc.Villager v = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
        if (v == null) return;
        v.moveTo(safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5, rnd.nextFloat() * 360f, 0f);
        v.setPersistenceRequired();
        level.addFreshEntity(v);
        LAST_SPAWN.put(key, level.getGameTime());
    }

    private static void buildOutpost(ServerLevel level, Outpost q, Country c) {
        int r = OutpostBuilder.R + 8;
        for (int dx : new int[]{-r, 0, r}) {
            for (int dz : new int[]{-r, 0, r}) {
                if (!level.hasChunkAt(new BlockPos(q.x + dx, 64, q.z + dz))) return;
            }
        }
        int y = q.y != 0 ? q.y : CapitalBuilder.medianGround(level, q.x, q.z, OutpostBuilder.R);
        q.y = y;
        new OutpostBuilder(level, q, c).build();
        q.built = true;
        UlkelerState.markDirty();
        Ulkeler.LOGGER.info("[Ulkeler] Karakol insa edildi: {} ({}, {}, y {})", c.name, q.x, q.z, y);
    }

    private static void garrisonOutpost(ServerLevel level, Country c, Outpost q, int target) {
        BlockPos center = new BlockPos(q.x, 64, q.z);
        if (!level.hasChunkAt(center)) return;
        AABB box = new AABB(q.x - 30, level.getMinBuildHeight(), q.z - 30, q.x + 30, level.getMaxBuildHeight(), q.z + 30);
        List<SoldierEntity> existing = level.getEntitiesOfClass(SoldierEntity.class, box,
                s -> s.getCountryId().equals(c.id) && !s.isLeader());
        String siteKey = "post:" + q.id;
        if (existing.size() >= target) {
            FILLED.add(siteKey);
            return;
        }
        if (!mayReinforce(level, siteKey, c.id, UlkelerConfig.REINFORCE_SECONDS.get())) return;
        WorldModel m = UlkelerState.model();
        if (m == null || !m.takeManpower(c.id)) return;
        UlkelerState.markDirty();
        markSpawned(level, c.id);
        int[] post = OutpostBuilder.POSTS[existing.size() % OutpostBuilder.POSTS.length];
        int px = q.x + post[0], pz = q.z + post[1];
        spawn(level, c.id, c.name, colorOf(c), randomRank(level.getRandom()), px, pz, 1,
                new BlockPos(px, q.y + 1, pz), 8, q.y + 1, "", false);
    }

    /** Baskent kusatmasi: orgut askerleri baskentin cevresinde belirir ve saldirir. */
    private static void siegeWave(ServerLevel level, WorldModel model, Organization o, Country c) {
        BlockPos center = new BlockPos(c.capX, 64, c.capZ);
        if (!level.hasChunkAt(center)) return;
        AABB box = new AABB(c.capX - 90, level.getMinBuildHeight(), c.capZ - 90, c.capX + 90, level.getMaxBuildHeight(), c.capZ + 90);
        List<SoldierEntity> existing = level.getEntitiesOfClass(SoldierEntity.class, box,
                s -> s.getCountryId().equals(o.factionId()));
        if (existing.size() >= 10) return;
        if (!mayReinforce(level, "siege:" + o.id, "siege:" + o.id, 15)) return;
        FILLED.add("siege:" + o.id);
        if (!model.takeManpower(o.factionId())) {
            o.manpower = Math.max(o.manpower, 1); // kusatma sirasinda orgut seferber olur
            return;
        }
        UlkelerState.markDirty();
        markSpawned(level, "siege:" + o.id);
        RandomSource rnd = level.getRandom();
        double ang = rnd.nextDouble() * Math.PI * 2;
        int sx = c.capX + (int) Math.round(Math.cos(ang) * 46);
        int sz = c.capZ + (int) Math.round(Math.sin(ang) * 46);
        spawn(level, o.factionId(), o.name, 0xB0B0B0, rnd.nextInt(4) == 0 ? Rank.ONBASI : Rank.ER, sx, sz, 3,
                null, 0, -1, "", false);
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
