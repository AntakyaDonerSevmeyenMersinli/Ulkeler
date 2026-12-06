package com.lacking.ulkeler.world;

import com.lacking.ulkeler.ModItems;
import com.lacking.ulkeler.item.NewspaperItem;
import com.lacking.ulkeler.model.Country;
import com.lacking.ulkeler.model.Organization;
import com.lacking.ulkeler.model.VillageKey;
import com.lacking.ulkeler.model.Waypoint;
import com.lacking.ulkeler.model.WorldModel;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.lacking.ulkeler.model.Outpost;
import com.lacking.ulkeler.model.PlayerLogic;
import com.lacking.ulkeler.model.PlayerRec;
import com.lacking.ulkeler.net.ScreenSender;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.item.ItemStack;

public final class UlkelerCommands {
    private static final SuggestionProvider<CommandSourceStack> COUNTRIES = (ctx, b) -> {
        WorldModel m = UlkelerState.model();
        java.util.List<String> ids = new java.util.ArrayList<>();
        if (m != null) ids.addAll(m.countries.keySet());
        return SharedSuggestionProvider.suggest(ids, b);
    };

    private UlkelerCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("ulkeler")
                .then(Commands.literal("liste").executes(c -> list(c)))
                .then(Commands.literal("durum")
                        .then(Commands.argument("ulke", StringArgumentType.word()).suggests(COUNTRIES)
                                .executes(c -> status(c, StringArgumentType.getString(c, "ulke")))))
                .then(Commands.literal("haber").executes(c -> news(c)))
                .then(Commands.literal("konum").executes(c -> locations(c)))
                .then(Commands.literal("gazete")
                        .then(Commands.argument("ulke", StringArgumentType.word()).suggests(COUNTRIES)
                                .executes(c -> paper(c, StringArgumentType.getString(c, "ulke")))))
                .then(Commands.literal("ac").executes(c -> openUi(c, "paper")))
                .then(Commands.literal("tv").executes(c -> openUi(c, "tv")))
                .then(Commands.literal("katil")
                        .then(Commands.argument("ulke", StringArgumentType.word()).suggests(COUNTRIES)
                                .executes(c -> join(c, StringArgumentType.getString(c, "ulke")))))
                .then(Commands.literal("orgut")
                        .then(Commands.literal("liste").executes(c -> orgList(c)))
                        .then(Commands.literal("katil")
                                .then(Commands.argument("no", IntegerArgumentType.integer(1))
                                        .executes(c -> join(c, "org:" + IntegerArgumentType.getInteger(c, "no"))))))
                .then(Commands.literal("ayril").executes(c -> leave(c)))
                .then(Commands.literal("profil").executes(c -> profile(c)))
                .then(Commands.literal("gorev")
                        .executes(c -> mission(c, "yeni"))
                        .then(Commands.literal("teslim").executes(c -> mission(c, "teslim")))
                        .then(Commands.literal("iptal").executes(c -> mission(c, "iptal"))))
                .then(Commands.literal("secim")
                        .executes(c -> election(c, null))
                        .then(Commands.argument("ulke", StringArgumentType.word()).suggests(COUNTRIES)
                                .executes(c -> election(c, StringArgumentType.getString(c, "ulke")))))
                .then(Commands.literal("oyver")
                        .then(Commands.argument("aday", IntegerArgumentType.integer(1, 9))
                                .executes(c -> vote(c, IntegerArgumentType.getInteger(c, "aday")))))
                .then(Commands.literal("aday").executes(c -> runFor(c)))
                .then(Commands.literal("adim").requires(s -> s.hasPermission(2)).executes(c -> step(c)))
                .then(Commands.literal("asker").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("ulke", StringArgumentType.word()).suggests(COUNTRIES)
                                .executes(c -> soldier(c, StringArgumentType.getString(c, "ulke")))))
                .then(Commands.literal("git").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("ulke", StringArgumentType.word()).suggests(COUNTRIES)
                                .executes(c -> teleport(c, StringArgumentType.getString(c, "ulke"))))));
    }

    private static WorldModel model(CommandContext<CommandSourceStack> c) {
        WorldModel m = UlkelerState.model();
        if (m == null) c.getSource().sendFailure(Component.literal("Dünya henüz hazır değil."));
        return m;
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        WorldModel m = model(c);
        if (m == null) return 0;
        for (Country k : m.countries.values()) {
            c.getSource().sendSuccess(() -> Component.literal(k.id + " — " + k.name + " (" + k.gov.displayName + ", "
                    + k.leaderLine() + ") başkent: " + k.capX + ", " + k.capZ), false);
        }
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> c, String id) {
        WorldModel m = model(c);
        if (m == null) return 0;
        if (m.get(id) == null) {
            c.getSource().sendFailure(Component.literal("Böyle bir ülke yok: " + id));
            return 0;
        }
        for (String s : m.describe(id)) c.getSource().sendSuccess(() -> Component.literal(s), false);
        for (String s : m.relationsSummary(id)) c.getSource().sendSuccess(() -> Component.literal("  " + s), false);
        return 1;
    }

    private static int news(CommandContext<CommandSourceStack> c) {
        WorldModel m = model(c);
        if (m == null) return 0;
        var n = m.newsFor("", 10);
        if (n.isEmpty()) c.getSource().sendSuccess(() -> Component.literal("Haber yok."), false);
        for (String s : n) c.getSource().sendSuccess(() -> Component.literal(s), false);
        return 1;
    }

    private static int paper(CommandContext<CommandSourceStack> c, String id) {
        WorldModel m = model(c);
        if (m == null) return 0;
        Country k = m.get(id);
        if (k == null) {
            c.getSource().sendFailure(Component.literal("Böyle bir ülke yok: " + id));
            return 0;
        }
        ServerPlayer p = c.getSource().getPlayer();
        if (p == null) return 0;
        ItemStack st = NewspaperItem.forCountry(ModItems.NEWSPAPER.get(), k);
        if (!p.getInventory().add(st)) p.drop(st, false);
        return 1;
    }

    private static int step(CommandContext<CommandSourceStack> c) {
        if (model(c) == null) return 0;
        UlkelerState.stepNow();
        c.getSource().sendSuccess(() -> Component.literal("Simülasyon bir adım ilerledi (gün " + UlkelerState.model().step + ")."), true);
        return 1;
    }

    private static int soldier(CommandContext<CommandSourceStack> c, String id) {
        WorldModel m = model(c);
        if (m == null) return 0;
        Country k = m.get(id);
        ServerPlayer p = c.getSource().getPlayer();
        if (k == null || p == null) return 0;
        var s = SpawnManager.spawnNear(c.getSource().getLevel(), k, BlockPos.containing(p.position().add(p.getLookAngle().scale(3))));
        c.getSource().sendSuccess(() -> Component.literal(s == null ? "Asker oluşturulamadı." : "Asker çağrıldı: " + k.name), true);
        return 1;
    }

    private static int teleport(CommandContext<CommandSourceStack> c, String id) {
        WorldModel m = model(c);
        if (m == null) return 0;
        Country k = m.get(id);
        ServerPlayer p = c.getSource().getPlayer();
        if (k == null || p == null) return 0;
        ServerLevel level = c.getSource().getServer().overworld();
        int y;
        if (k.capitalBuilt && k.capY != 0) {
            y = k.capY + 2;
        } else {
            // chunk yuklu degilse getHeight en alt seviyeyi (bedrock) dondurur; once chunk'i yukle
            level.getChunk(k.capX >> 4, k.capZ >> 4);
            y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, k.capX, k.capZ) + 1;
        }
        p.teleportTo(level, k.capX + 0.5, y, k.capZ + 3.5, p.getYRot(), p.getXRot());
        return 1;
    }

    // ------------------------------------------------------------ oyuncu komutlari

    private static ServerPlayer player(CommandContext<CommandSourceStack> c) {
        ServerPlayer p = c.getSource().getPlayer();
        if (p == null) c.getSource().sendFailure(Component.literal("Bu komut sadece oyuncular içindir."));
        return p;
    }

    private static int openUi(CommandContext<CommandSourceStack> c, String mode) {
        ServerPlayer p = player(c);
        if (p == null || model(c) == null) return 0;
        ScreenSender.open(p, mode, null);
        return 1;
    }

    private static int join(CommandContext<CommandSourceStack> c, String faction) {
        ServerPlayer p = player(c);
        WorldModel m = model(c);
        if (p == null || m == null) return 0;
        PlayerHooks.apply(p, PlayerLogic.join(m, PlayerHooks.rec(p), faction));
        return 1;
    }

    private static int orgList(CommandContext<CommandSourceStack> c) {
        WorldModel m = model(c);
        if (m == null) return 0;
        if (m.orgs.isEmpty()) c.getSource().sendSuccess(() -> Component.literal("Şu an faal örgüt yok."), false);
        for (Organization o : m.orgs) {
            c.getSource().sendSuccess(() -> Component.literal("Örgüt no " + o.id + ": " + o.name + " — hedef: "
                    + m.get(o.target).name + ", güç " + o.strength + (o.siege > 0 ? ", BAŞKENT KUŞATMASINDA" : "")
                    + ". Katılmak için: /ulkeler orgut katil " + o.id), false);
        }
        return 1;
    }

    private static int leave(CommandContext<CommandSourceStack> c) {
        ServerPlayer p = player(c);
        WorldModel m = model(c);
        if (p == null || m == null) return 0;
        PlayerRec r = PlayerHooks.rec(p);
        if (!r.member()) {
            c.getSource().sendFailure(Component.literal("Zaten hiçbir tarafa bağlı değilsin."));
            return 0;
        }
        PlayerLogic.leave(m, r, true);
        UlkelerState.markDirty();
        c.getSource().sendSuccess(() -> Component.literal("Bağlı olduğun taraftan ayrıldın."), false);
        return 1;
    }

    private static int profile(CommandContext<CommandSourceStack> c) {
        ServerPlayer p = player(c);
        WorldModel m = model(c);
        if (p == null || m == null) return 0;
        PlayerRec r = PlayerHooks.rec(p);
        String side = r.member() ? m.factionName(r.faction) : "bağımsız";
        int next = r.nextThreshold();
        c.getSource().sendSuccess(() -> Component.literal("Taraf: " + side + " | Rütbe: " + r.rank().displayName
                + " | İtibar: " + r.points + (next > 0 ? "/" + next : " (en üst rütbe)") + " | Görev: " + r.missionsDone
                + " | Öldürme: " + r.kills), false);
        r.heat.forEach((k, v) -> {
            if (v >= 3 && m.get(k) != null) {
                c.getSource().sendSuccess(() -> Component.literal("UYARI: " + m.get(k).name + " seni arıyor (aranma " + v + ")."), false);
            }
        });
        if (r.mission.active()) c.getSource().sendSuccess(() -> Component.literal("Aktif görev: " + r.mission.describe(m)), false);
        return 1;
    }

    private static int mission(CommandContext<CommandSourceStack> c, String what) {
        ServerPlayer p = player(c);
        WorldModel m = model(c);
        if (p == null || m == null) return 0;
        PlayerRec r = PlayerHooks.rec(p);
        switch (what) {
            case "iptal" -> PlayerHooks.apply(p, PlayerLogic.cancelMission(r));
            case "teslim" -> {
                if (!r.mission.active() || !r.mission.type.equals("DELIVER")) {
                    c.getSource().sendFailure(Component.literal("Teslim edilecek bir görevin yok."));
                    return 0;
                }
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                        net.minecraft.resources.ResourceLocation.parse(r.mission.item));
                int need = r.mission.need, have = 0;
                for (ItemStack st : p.getInventory().items) if (st.is(item)) have += st.getCount();
                if (have < need) {
                    c.getSource().sendFailure(Component.literal("Yeterli eşyan yok: " + have + "/" + need));
                    return 0;
                }
                int left = need;
                for (ItemStack st : p.getInventory().items) {
                    if (left <= 0) break;
                    if (st.is(item)) {
                        int take = Math.min(left, st.getCount());
                        st.shrink(take);
                        left -= take;
                    }
                }
                PlayerHooks.apply(p, PlayerLogic.complete(m, r));
            }
            default -> {
                if (r.mission.active()) {
                    c.getSource().sendSuccess(() -> Component.literal("Aktif görev: " + r.mission.describe(m)), false);
                } else {
                    PlayerHooks.apply(p, PlayerLogic.newMission(m, r, new java.util.Random()));
                }
            }
        }
        return 1;
    }

    private static int election(CommandContext<CommandSourceStack> c, String id) {
        ServerPlayer p = player(c);
        WorldModel m = model(c);
        if (p == null || m == null) return 0;
        String cid = id != null ? id : PlayerHooks.rec(p).faction;
        if (cid == null || cid.isEmpty() || m.get(cid) == null) {
            c.getSource().sendFailure(Component.literal("Bir ülke belirt: /ulkeler secim <ülke> (ya da önce bir ülkeye katıl)."));
            return 0;
        }
        for (String s : PlayerLogic.electionLines(m, m.get(cid))) c.getSource().sendSuccess(() -> Component.literal(s), false);
        return 1;
    }

    private static int vote(CommandContext<CommandSourceStack> c, int idx) {
        ServerPlayer p = player(c);
        WorldModel m = model(c);
        if (p == null || m == null) return 0;
        PlayerRec r = PlayerHooks.rec(p);
        PlayerHooks.apply(p, PlayerLogic.vote(m, r, r.faction, idx));
        return 1;
    }

    private static int runFor(CommandContext<CommandSourceStack> c) {
        ServerPlayer p = player(c);
        WorldModel m = model(c);
        if (p == null || m == null) return 0;
        PlayerRec r = PlayerHooks.rec(p);
        PlayerHooks.apply(p, PlayerLogic.runFor(m, r, r.faction));
        return 1;
    }

    /** Tum baskent, koy ve orgut konumlari; JourneyMap tiklanabilir yol noktasi olarak. */
    private static int locations(CommandContext<CommandSourceStack> c) {
        WorldModel m = model(c);
        if (m == null) return 0;
        for (Country k : m.countries.values()) {
            c.getSource().sendSuccess(() -> Component.literal(k.name + " başkenti: "
                    + Waypoint.of(k.name + " Başkenti", k.capX, k.capitalY(), k.capZ)), false);
            int i = 1;
            for (long v : k.villages) {
                final int n = i++;
                c.getSource().sendSuccess(() -> Component.literal("  köy " + n + ": "
                        + Waypoint.of(k.name + " köyü " + n, VillageKey.x(v), 70, VillageKey.z(v))), false);
            }
        }
        for (Outpost q : m.outposts) {
            c.getSource().sendSuccess(() -> Component.literal("Karakol (" + m.factionName(q.owner) + "): "
                    + Waypoint.of(m.factionName(q.owner) + " karakolu", q.x, q.y == 0 ? 70 : q.y, q.z)), false);
        }
        for (Organization o : m.orgs) {
            if (o.resolved) {
                c.getSource().sendSuccess(() -> Component.literal("Örgüt " + o.name + ": "
                        + Waypoint.of(o.name + " üssü", o.hx, o.hy == 0 ? 70 : o.hy, o.hz)), false);
            }
        }
        return 1;
    }
}
