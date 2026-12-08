package com.lacking.ulkeler.world;

import com.lacking.ulkeler.Ulkeler;
import com.lacking.ulkeler.UlkelerConfig;
import com.lacking.ulkeler.model.Country;
import com.lacking.ulkeler.model.Organization;
import com.lacking.ulkeler.model.WorldModel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** Sunucu boyunca yasayan dunya modeli. Oyuncudan bagimsiz kendi kendine isler. */
public final class UlkelerState {
    private static WorldModel model;
    private static CountrySavedData data;
    private static ServerLevel overworld;
    private static MinecraftServer server;
    private static int tickCounter = 0;

    private UlkelerState() {}

    public static WorldModel model() {
        return model;
    }

    public static boolean hostile(String a, String b) {
        WorldModel m = model;
        return m != null && m.hostile(a, b);
    }

    public static boolean friendly(String a, String b) {
        WorldModel m = model;
        return m != null && m.friendly(a, b);
    }

    public static void load(MinecraftServer srv0) {
        MinecraftServer server = srv0;
        UlkelerState.server = srv0;
        overworld = server.overworld();
        data = overworld.getDataStorage().computeIfAbsent(CountrySavedData.factory(), CountrySavedData.NAME);
        if (data.model == null) {
            BlockPos spawn = overworld.getSharedSpawnPos();
            long seed = overworld.getSeed();
            data.model = WorldModel.createDefault(seed, spawn.getX(), spawn.getZ(), UlkelerConfig.WORLD_RADIUS.get());
            data.setDirty();
            Ulkeler.LOGGER.info("[Ulkeler] Yeni dunya olusturuldu: {} ulke.", data.model.countries.size());
        } else {
            Ulkeler.LOGGER.info("[Ulkeler] Dunya yuklendi: gun {}, {} ulke.", data.model.step, data.model.countries.size());
        }
        BlockPos sp = overworld.getSharedSpawnPos();
        data.model.migrate(sp.getX(), sp.getZ(), UlkelerConfig.WORLD_RADIUS.get());
        data.setDirty();
        model = data.model;
        WorldModel.SUCCESSION_STEPS = UlkelerConfig.SUCCESSION_STEPS.get();
        tickCounter = 0;
        resolveSites();
    }

    /** Henuz yeri secilmemis baskentleri ve orgut uslerini duz karaya tasir. */
    private static void resolveSites() {
        boolean changed = false;
        for (Country c : model.countries.values()) {
            if (c.capitalBuilt || c.capY != 0) continue;
            try {
                SiteFinder.Site s = SiteFinder.find(overworld, c.capX, c.capZ, 12, 16, 96, 4);
                if (s != null) {
                    Ulkeler.LOGGER.info("[Ulkeler] {} baskenti duz karaya tasindi: {},{} -> {},{} (y {})",
                            c.name, c.capX, c.capZ, s.x(), s.z(), s.y());
                    c.capX = s.x();
                    c.capZ = s.z();
                    c.capY = s.y();
                } else {
                    Ulkeler.LOGGER.warn("[Ulkeler] {} icin duz kara bulunamadi, ilk konum kullanilacak.", c.name);
                }
                changed = true;
            } catch (Throwable t) {
                Ulkeler.LOGGER.warn("[Ulkeler] Baskent yeri aranirken hata ({}): {}", c.id, t.toString());
            }
        }
        for (Organization o : model.orgs) {
            if (o.resolved) continue;
            resolveOrg(o);
            changed = true;
        }
        for (com.lacking.ulkeler.model.Outpost q : model.outposts) {
            if (q.resolved) continue;
            resolveOutpost(q);
            changed = true;
        }
        if (changed) markDirty();
    }

    private static void resolveOrg(Organization o) {
        try {
            SiteFinder.Site s = SiteFinder.find(overworld, o.hx, o.hz, 5, 6, 24, 3);
            if (s != null) {
                o.hx = s.x();
                o.hz = s.z();
                o.hy = s.y();
            }
        } catch (Throwable t) {
            Ulkeler.LOGGER.warn("[Ulkeler] Orgut ussu aranirken hata: {}", t.toString());
        }
        o.resolved = true;
    }

    private static void resolveOutpost(com.lacking.ulkeler.model.Outpost q) {
        try {
            SiteFinder.Site s = SiteFinder.find(overworld, q.x, q.z, 6, 6, 24, 3);
            if (s != null) {
                q.x = s.x();
                q.z = s.z();
                q.y = s.y();
            }
        } catch (Throwable t) {
            Ulkeler.LOGGER.warn("[Ulkeler] Karakol yeri aranirken hata: {}", t.toString());
        }
        q.resolved = true;
    }

    public static void unload() {
        model = null;
        data = null;
        overworld = null;
        SpawnManager.reset();
        WarAtmosphere.reset();
        server = null;
    }

    public static void markDirty() {
        if (data != null) data.setDirty();
    }

    public static void tick(MinecraftServer srv) {
        if (model == null) return;
        MinecraftServer server = srv;
        UlkelerState.server = srv;
        tickCounter++;

        if (tickCounter % UlkelerConfig.STEP_TICKS.get() == 0) {
            stepNow();
        }
        if (tickCounter % 1200 == 0) {
            model.recruitTick(UlkelerConfig.RECRUIT_RATE.get());
            markDirty();
        }
        if (tickCounter % 40 == 0) {
            SpawnManager.tick(server, model);
        }
        if (tickCounter % 5 == 0) {
            WarAtmosphere.tick(server, model, tickCounter);
        }
        if (tickCounter % 20 == 0 && overworld != null) {
            PlayerHooks.tickPlayers(overworld);
        }
    }

    /** Bir simulasyon adimi (komutla da cagrilabilir). */
    public static void stepNow() {
        if (model == null) return;
        boolean wasWw = model.wwActive;
        String[] lastEvent = model.events.isEmpty() ? null : model.events.get(model.events.size() - 1);
        model.step();
        if (server != null) WarAtmosphere.afterStep(server, model, lastEvent, wasWw);
        if (overworld != null) {
            for (Organization o : model.orgs) if (!o.resolved) resolveOrg(o);
            for (com.lacking.ulkeler.model.Outpost q : model.outposts) if (!q.resolved) resolveOutpost(q);
        }
        markDirty();
    }
}
