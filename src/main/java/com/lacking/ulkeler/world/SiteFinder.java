package com.lacking.ulkeler.world;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Hedef noktanin etrafinda DUZ KARA arar: okyanus, nehir ve dik yamac olmayan bir alan.
 * Chunk uretmez; arazi yuksekligini dunya jeneratorunden hesaplar, o yuzden hizlidir.
 */
public final class SiteFinder {
    public record Site(int x, int z, int y) {}

    private SiteFinder() {}

    /**
     * @param half    alanin yarim genisligi (blok)
     * @param maxRing arama halkasi sayisi
     * @param step    halkalar arasi mesafe (blok)
     * @param maxDiff alan icindeki en buyuk yukseklik farki
     * @return y = platformun yerlesecegi zemin blogunun yuksekligi; bulunamazsa null
     */
    public static Site find(ServerLevel level, int tx, int tz, int half, int maxRing, int step, int maxDiff) {
        ChunkGenerator gen = level.getChunkSource().getGenerator();
        RandomState rs = level.getChunkSource().randomState();
        int sea = gen.getSeaLevel();
        for (int ring = 0; ring <= maxRing; ring++) {
            int n = ring == 0 ? 1 : 6 + ring * 2;
            for (int k = 0; k < n; k++) {
                double ang = Math.PI * 2 * k / n + ring * 0.7;
                int x = tx + (int) Math.round(Math.cos(ang) * ring * step);
                int z = tz + (int) Math.round(Math.sin(ang) * ring * step);
                Site s = check(gen, rs, level, sea, x, z, half, maxDiff);
                if (s != null) return s;
            }
        }
        return null;
    }

    private static Site check(ChunkGenerator gen, RandomState rs, ServerLevel level, int sea,
                              int x, int z, int half, int maxDiff) {
        // merkez, koseler, kenar ortalari. Erken eleme: ilk basarisiz noktada birak.
        int[][] pts = {{0, 0}, {-half, -half}, {half, -half}, {-half, half}, {half, half},
                {0, -half}, {0, half}, {-half, 0}, {half, 0}};
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        for (int[] p : pts) {
            int h = gen.getBaseHeight(x + p[0], z + p[1], Heightmap.Types.OCEAN_FLOOR_WG, level, rs);
            if (h <= sea + 1) return null; // su ya da cok alcak kumsal
            min = Math.min(min, h);
            max = Math.max(max, h);
            if (max - min > maxDiff) return null;
        }
        // getBaseHeight = ilk bos blok; zemin blogu bir altinda
        return new Site(x, z, (min + max) / 2 - 1);
    }
}
