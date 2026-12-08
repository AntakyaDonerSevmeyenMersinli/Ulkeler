package com.lacking.ulkeler;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class UlkelerConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue STEP_TICKS;
    public static final ModConfigSpec.IntValue WORLD_RADIUS;
    public static final ModConfigSpec.IntValue SPAWN_RANGE;
    public static final ModConfigSpec.BooleanValue ATTACK_PLAYERS;
    public static final ModConfigSpec.BooleanValue SPAWN_SOLDIERS;
    public static final ModConfigSpec.DoubleValue RECRUIT_RATE;
    public static final ModConfigSpec.IntValue SUCCESSION_STEPS;
    public static final ModConfigSpec.BooleanValue LEADER_SPEECH;
    public static final ModConfigSpec.IntValue REINFORCE_SECONDS;
    public static final ModConfigSpec.BooleanValue CIVILIANS;
    public static final ModConfigSpec.DoubleValue SOLDIER_DAMAGE;
    public static final ModConfigSpec.DoubleValue BOSS_DAMAGE;
    public static final ModConfigSpec.DoubleValue HEALTH_MULT;
    public static final ModConfigSpec.IntValue FIRE_GAP;
    public static final ModConfigSpec.BooleanValue WW_STORM;
    public static final ModConfigSpec.BooleanValue WW_SHELLING;
    public static final ModConfigSpec.BooleanValue WW_HOSTILE;
    public static final ModConfigSpec.BooleanValue WW_SQUADS;
    /** Silah id'leri rutbe seviyesine gore (tier 0..4). */
    public static final ModConfigSpec.ConfigValue<String>[] GUN_TIER;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("simulasyon");
        STEP_TICKS = b.comment("Diplomasi/savas adimi kac tickte bir calissin (20 tick = 1 sn). 12000 = 10 dakika.")
                .defineInRange("adimTicks", 12000, 200, 10_000_000);
        WORLD_RADIUS = b.comment("Ulke baskentlerinin dunya spawn'ina uzakligi (blok). Sadece yeni dunyada gecerli.")
                .defineInRange("baskentUzakligi", 2500, 300, 30000);
        SUCCESSION_STEPS = b.comment("Lider oldurulunca yeni lider kac simulasyon adimi (gun) sonra gelir. Adim = adimTicks.")
                .defineInRange("liderGecisAdim", 3, 1, 100);
        RECRUIT_RATE = b.comment("Nufustan asker yetistirme hizi carpani. 1.0 = nufus 500 iken yaklasik 8 dakikada 1 asker; varsayilan 0.5 (daha yavas). Dusur = daha yavas.")
                .defineInRange("askerYetistirmeHizi", 0.5, 0.0, 100.0);
        REINFORCE_SECONDS = b.comment("Bir bolge ilk kez dolduktan sonra, olen askerin yerine yeni asker gelmesi icin gereken sure (saniye). Ulke basina.")
                .defineInRange("takviyeSaniye", 240, 10, 36000);
        b.pop();

        b.push("askerler");
        CIVILIANS = b.comment("Baskentlerde sivil koylu (villager) belirsin mi.")
                .define("siviller", true);
        LEADER_SPEECH = b.comment("Liderler yakindaki oyunculara ara sira konussun mu.")
                .define("liderKonussun", true);
        SPAWN_SOLDIERS = b.comment("Oyuncu yakinindaki ulke topraklarinda asker belirsin mi.")
                .define("askerBelirsin", true);
        SPAWN_RANGE = b.comment("Oyuncu bu mesafedeki (blok) ulke topraklarina asker getirir.")
                .defineInRange("belirmeMesafesi", 96, 32, 160);
        ATTACK_PLAYERS = b.comment("Askerler oyuncuya saldirsin mi. Kapali: oyuncu tamamen izleyici (mudahalesiz).")
                .define("oyuncuyaSaldir", false);
        SOLDIER_DAMAGE = b.comment("Askerlerin verdigi tum hasarin carpani (TACZ mermisi dahil). 1.0 = silahin kendi hasari.")
                .defineInRange("askerHasarCarpani", 0.45, 0.05, 2.0);
        BOSS_DAMAGE = b.comment("Asker hasarinin boss/cok yuksek canli hedeflere (Wither, Ejder, 150+ can) ek carpani.")
                .defineInRange("bossHasarCarpani", 0.2, 0.01, 1.0);
        HEALTH_MULT = b.comment("Asker cani carpani.")
                .defineInRange("askerCanCarpani", 0.65, 0.2, 3.0);
        FIRE_GAP = b.comment("Bir askerin iki atisi arasindaki asgari tick (20 tick = 1 sn). Yuksek = daha yavas ates.")
                .defineInRange("atesAraligi", 9, 1, 100);
        b.pop();

        b.push("dunyaSavasi");
        WW_STORM = b.comment("Dunya Savasi surerken hava firtinali olsun.")
                .define("firtina", true);
        WW_SHELLING = b.comment("Dunya Savasi surerken oyuncunun cevresine top mermisi (blok hasari yok) dussun.")
                .define("bombardiman", true);
        WW_HOSTILE = b.comment("Dunya Savasi surerken savastaki ulkelerin askerleri oyunculara saldirsin (uye degilse).")
                .define("askerlerOyuncuyaSaldirir", true);
        WW_SQUADS = b.comment("Dunya Savasi surerken oyuncunun yakininda cephe mangalari belirsin.")
                .define("cepheMangalari", true);
        b.pop();

        b.push("silahlar");
        b.comment("TACZ silah id'leri (rutbe seviyesine gore). Yuklu gun pack'te olan id'leri yaz.");
        @SuppressWarnings("unchecked")
        ModConfigSpec.ConfigValue<String>[] arr = new ModConfigSpec.ConfigValue[5];
        String[] defaults = {"tacz:glock_17", "tacz:hk_mp5a5", "tacz:ak47", "tacz:m4a1", "tacz:m700"};
        for (int i = 0; i < 5; i++) {
            arr[i] = b.define("seviye" + i, defaults[i]);
        }
        GUN_TIER = arr;
        b.pop();

        SPEC = b.build();
    }

    private UlkelerConfig() {}
}
