package com.lacking.ulkeler.world;

import com.lacking.ulkeler.UlkelerConfig;
import com.lacking.ulkeler.model.Country;
import com.lacking.ulkeler.model.Outpost;
import com.lacking.ulkeler.model.VillageKey;
import com.lacking.ulkeler.model.War;
import com.lacking.ulkeler.model.WorldModel;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Dunya Savasi atmosferi: firtina, top atesi (blok hasari yok), siren, uyari ve haber yayini.
 * Savas cepheden uzaktaki oyuncuya da hissettirilir; cephe bolgesinde gercekten tehlikelidir.
 */
public final class WarAtmosphere {
    private WarAtmosphere() {}

    /** Bekleyen mermiler: {x, y, z, patlama zamani (oyun tick), guc}. */
    private static final List<double[]> SHELLS = new ArrayList<>();

    public static void reset() {
        SHELLS.clear();
    }

    /** Her 5 tickte bir cagrilir. */
    public static void tick(MinecraftServer server, WorldModel m, int tickCounter) {
        ServerLevel level = server.overworld();
        long now = level.getGameTime();
        // bekleyen mermileri patlat
        for (Iterator<double[]> it = SHELLS.iterator(); it.hasNext(); ) {
            double[] s = it.next();
            if (now < (long) s[3]) continue;
            it.remove();
            if (!level.hasChunkAt(BlockPos.containing(s[0], s[1], s[2]))) continue;
            level.explode(null, s[0], s[1], s[2], (float) s[4], false, Level.ExplosionInteraction.NONE);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, s[0], s[1] + 1, s[2], 24, 1.2, 1.0, 1.2, 0.02);
            level.sendParticles(ParticleTypes.FLAME, s[0], s[1] + 0.5, s[2], 12, 1.0, 0.4, 1.0, 0.03);
        }
        if (!m.wwActive) {
            if (!SHELLS.isEmpty() && SHELLS.size() > 40) SHELLS.clear();
            return;
        }
        if (tickCounter % 20 != 0) return;
        RandomSource rnd = level.getRandom();

        // firtina: ara ara hava bozulur
        if (UlkelerConfig.WW_STORM.get() && tickCounter % 600 == 0 && !level.isRaining() && rnd.nextFloat() < 0.55f) {
            level.setWeatherParameters(0, 4000 + rnd.nextInt(8000), true, rnd.nextFloat() < 0.7f);
        }

        if (!UlkelerConfig.WW_SHELLING.get()) return;
        Set<String> bel = belligerents(m);
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            boolean front = nearFront(m, bel, p, 450);
            float chance = front ? 0.10f : 0.03f;
            if (rnd.nextFloat() >= chance) continue;
            if (front) {
                double ang = rnd.nextDouble() * Math.PI * 2;
                double dist = 10 + rnd.nextDouble() * 26;
                double x = p.getX() + Math.cos(ang) * dist, z = p.getZ() + Math.sin(ang) * dist;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) x, (int) z);
                // ıslik sesi, ardindan patlama
                level.playSound(null, x, y + 30, z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.HOSTILE, 4.0f, 0.5f);
                SHELLS.add(new double[]{x, y, z, level.getGameTime() + 30 + rnd.nextInt(20), 2.6 + rnd.nextFloat() * 1.2});
            } else {
                // uzaktan gok gurultusu gibi top sesi
                double ang = rnd.nextDouble() * Math.PI * 2;
                level.playSound(null, p.getX() + Math.cos(ang) * 60, p.getY(), p.getZ() + Math.sin(ang) * 60,
                        SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.AMBIENT, 2.0f, 0.5f + rnd.nextFloat() * 0.2f);
            }
        }
    }

    public static Set<String> belligerents(WorldModel m) {
        Set<String> s = new HashSet<>();
        for (War w : m.wars) {
            s.add(w.a);
            s.add(w.b);
        }
        return s;
    }

    public static boolean nearFront(WorldModel m, Set<String> bel, ServerPlayer p, double r) {
        double r2 = r * r;
        for (String id : bel) {
            Country c = m.countries.get(id);
            if (c == null) continue;
            if (d2(p, c.capX, c.capZ) < r2) return true;
            for (long v : c.villages) if (d2(p, VillageKey.x(v), VillageKey.z(v)) < r2) return true;
        }
        for (Outpost q : m.outposts) if (bel.contains(q.owner) && d2(p, q.x, q.z) < r2) return true;
        return false;
    }

    private static double d2(ServerPlayer p, double x, double z) {
        double dx = p.getX() - x, dz = p.getZ() - z;
        return dx * dx + dz * dz;
    }

    // ------------------------------------------------------------ yayin

    /** Simulasyon adimindan sonra: yeni olaylari sohbete yayinla, dunya savasi baslangic/bitis uyarisi ver. */
    public static void afterStep(MinecraftServer server, WorldModel m, String[] lastBefore, boolean wasWw) {
        List<String[]> fresh = new ArrayList<>();
        for (int i = m.events.size() - 1; i >= 0; i--) {
            String[] e = m.events.get(i);
            if (e == lastBefore) break;
            fresh.add(0, e);
            if (fresh.size() > 12) break;
        }
        boolean broadcast = m.wwActive || wasWw;
        if (broadcast) {
            for (String[] e : fresh) {
                ChatFormatting col = e[1].contains("DÜNYA SAVAŞI") || e[1].contains("SOYKIRIM") ? ChatFormatting.DARK_RED
                        : e[1].contains("halka seslendi") ? ChatFormatting.GOLD
                        : e[1].contains("bağımsız") ? ChatFormatting.RED : ChatFormatting.GRAY;
                server.getPlayerList().broadcastSystemMessage(Component.literal("[Savaş Radyosu] " + e[1]).withStyle(col), false);
            }
        }
        ServerLevel level = server.overworld();
        if (m.wwActive && !wasWw) {
            for (ServerPlayer p : level.players()) {
                p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 100, 30));
                p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("DÜNYA SAVAŞI").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
                p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("Kimse tarafsız kalamayacak. Hayatta kal.").withStyle(ChatFormatting.GRAY)));
                level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.MASTER, 3.0f, 0.6f);
                level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BELL_BLOCK, SoundSource.MASTER, 3.0f, 0.5f);
            }
            if (UlkelerConfig.WW_STORM.get()) level.setWeatherParameters(0, 12000, true, true);
        } else if (!m.wwActive && wasWw) {
            for (ServerPlayer p : level.players()) {
                p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 100, 30));
                p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("SAVAŞ BİTTİ").withStyle(ChatFormatting.GRAY, ChatFormatting.BOLD)));
                p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("Ama kaybedilenler geri gelmeyecek.").withStyle(ChatFormatting.DARK_GRAY)));
            }
            level.setWeatherParameters(6000, 0, false, false);
        }
    }
}
