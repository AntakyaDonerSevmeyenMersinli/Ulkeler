package com.lacking.ulkeler.world;

import com.lacking.ulkeler.model.PlayerLogic;
import com.lacking.ulkeler.model.PlayerRec;
import com.lacking.ulkeler.model.WorldModel;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Oyuncu sistemini Minecraft olaylarina baglar: oldurme, gorev kontrolu, odul verme. */
public final class PlayerHooks {
    private PlayerHooks() {}

    public static PlayerRec rec(ServerPlayer p) {
        WorldModel m = UlkelerState.model();
        if (m == null) return null;
        return m.player(p.getUUID().toString(), p.getGameProfile().getName());
    }

    /** Var olan kaydi dondurur, yoksa olusturmaz. */
    public static PlayerRec existing(net.minecraft.world.entity.player.Player p) {
        WorldModel m = UlkelerState.model();
        return m == null ? null : m.players.get(p.getUUID().toString());
    }

    public static void apply(ServerPlayer p, PlayerLogic.Result r) {
        if (r == null) return;
        for (String s : r.messages) {
            p.sendSystemMessage(Component.literal(s).withStyle(r.error ? ChatFormatting.RED : ChatFormatting.GOLD));
        }
        give(p, r.rewardItem, r.rewardCount);
        give(p, r.rank2Item, r.rank2Count);
        UlkelerState.markDirty();
    }

    public static void give(ServerPlayer p, String id, int n) {
        if (id == null || id.isEmpty() || n <= 0) return;
        try {
            Item it = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
            ItemStack st = new ItemStack(it, n);
            if (!p.getInventory().add(st)) p.drop(st, false);
        } catch (RuntimeException ignored) {
            // gecersiz esya kimligi: odul atlanir
        }
    }

    /** Bir asker oldu; oldurense oyuncuysa itibar/gorev/aranma islenir. */
    public static void onSoldierDeath(DamageSource src, String victimFaction) {
        Entity k = src.getEntity();
        WorldModel m = UlkelerState.model();
        if (m == null || !(k instanceof ServerPlayer sp)) return;
        PlayerRec rec = rec(sp);
        apply(sp, PlayerLogic.onKill(m, rec, victimFaction));
    }

    public static void onMonsterDeath(DamageSource src) {
        Entity k = src.getEntity();
        WorldModel m = UlkelerState.model();
        if (m == null || !(k instanceof ServerPlayer sp)) return;
        PlayerRec rec = m.players.get(sp.getUUID().toString());
        if (rec == null || !rec.mission.active()) return;
        apply(sp, PlayerLogic.onMonsterKill(m, rec));
    }

    /** Saniyede bir: devriye/kesif gorevlerinin varis kontrolu. */
    public static void tickPlayers(net.minecraft.server.level.ServerLevel level) {
        WorldModel m = UlkelerState.model();
        if (m == null) return;
        for (ServerPlayer sp : level.players()) {
            PlayerRec rec = m.players.get(sp.getUUID().toString());
            if (rec == null || !rec.mission.active() || !rec.mission.type.equals("VISIT")) continue;
            apply(sp, PlayerLogic.checkVisit(m, rec, sp.getX(), sp.getZ()));
        }
    }

    /** Oyuncunun katilim faksiyonu (yoksa bos). */
    public static String factionOf(Entity e) {
        if (e instanceof ServerPlayer sp) {
            PlayerRec r = existing(sp);
            return r == null ? "" : r.faction;
        }
        return "";
    }
}
