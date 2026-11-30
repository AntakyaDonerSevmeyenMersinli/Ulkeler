package com.lacking.ulkeler.model;

public final class VillageKey {
    private VillageKey() {}

    public static long pack(int x, int z) {
        return ((long) x << 32) | (z & 0xffffffffL);
    }

    public static int x(long k) {
        return (int) (k >> 32);
    }

    public static int z(long k) {
        return (int) k;
    }
}
