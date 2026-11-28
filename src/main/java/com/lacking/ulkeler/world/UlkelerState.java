package com.lacking.ulkeler.world;

import com.lacking.ulkeler.Ulkeler;
import com.lacking.ulkeler.UlkelerConfig;
import com.lacking.ulkeler.model.WorldModel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** Sunucu boyunca yasayan dunya modeli. Oyuncudan bagimsiz kendi kendine isler. */
public final class UlkelerState {
    private static WorldModel model;
    private static CountrySavedData data;
    private static int tickCounter = 0;

    private UlkelerState() {}

    public static WorldModel model() {
        return model;
    }

    public static boolean atWar(String a, String b) {
        WorldModel m = model;
        return m != null && !a.isEmpty() && !b.isEmpty() && !a.equals(b) && m.isAtWar(a, b);
    }

    public static void load(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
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
        model = data.model;
        tickCounter = 0;
    }

    public static void unload() {
        model = null;
        data = null;
        SpawnManager.reset();
    }

    public static void markDirty() {
        if (data != null) data.setDirty();
    }

    public static void tick(MinecraftServer server) {
        if (model == null) return;
        tickCounter++;

        if (tickCounter % UlkelerConfig.STEP_TICKS.get() == 0) {
            stepNow();
        }
        if (tickCounter % 40 == 0) {
            SpawnManager.tick(server, model);
        }
    }

    /** Bir simulasyon adimi (komutla da cagrilabilir). */
    public static void stepNow() {
        if (model == null) return;
        model.step();
        markDirty();
    }
}
