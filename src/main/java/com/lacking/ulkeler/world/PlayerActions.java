package com.lacking.ulkeler.world;

import com.lacking.ulkeler.ModBlocks;
import com.lacking.ulkeler.model.PlayerLogic;
import com.lacking.ulkeler.model.PlayerRec;
import com.lacking.ulkeler.model.WorldModel;
import com.lacking.ulkeler.net.ActionPayload;
import com.lacking.ulkeler.net.ScreenSender;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * Oyuncu eylemleri (katil, ayril, gorev, oy, aday). Eskiden /ulkeler komutlariydi; artik
 * Kayit Burosu, Gorev Panosu ve Secim Sandigi bloklarinin ekranindan gelir.
 */
public final class PlayerActions {
    private PlayerActions() {}

    /** Istemciden gelen dugme basimini isle, sonra ekrani guncel veriyle yeniden ac. */
    public static void handle(ServerPlayer p, ActionPayload a) {
        WorldModel m = UlkelerState.model();
        if (m == null) return;
        Block station = switch (a.mode()) {
            case "bureau" -> ModBlocks.BUREAU.get();
            case "board" -> ModBlocks.MISSION_BOARD.get();
            case "ballot" -> ModBlocks.BALLOT_BOX.get();
            default -> null;
        };
        if (station == null || !nearBlock(p, station, 8)) {
            p.sendSystemMessage(Component.literal("Bu işlem için ilgili istasyonun yanında olmalısın.").withStyle(ChatFormatting.RED));
            return;
        }
        PlayerRec r = PlayerHooks.rec(p);
        switch (a.action()) {
            case "join" -> PlayerHooks.apply(p, PlayerLogic.join(m, r, a.arg()));
            case "leave" -> {
                if (!r.member()) {
                    p.sendSystemMessage(Component.literal("Zaten hiçbir tarafa bağlı değilsin.").withStyle(ChatFormatting.RED));
                } else {
                    PlayerLogic.leave(m, r, true);
                    UlkelerState.markDirty();
                    p.sendSystemMessage(Component.literal("Bağlı olduğun taraftan ayrıldın.").withStyle(ChatFormatting.GOLD));
                }
            }
            case "mission_new" -> {
                if (r.mission.active()) {
                    p.sendSystemMessage(Component.literal("Zaten aktif bir görevin var.").withStyle(ChatFormatting.RED));
                } else {
                    PlayerHooks.apply(p, PlayerLogic.newMission(m, r, new java.util.Random()));
                }
            }
            case "mission_cancel" -> PlayerHooks.apply(p, PlayerLogic.cancelMission(r));
            case "mission_deliver" -> deliver(p, m, r);
            case "vote" -> {
                int idx = parse(a.arg());
                PlayerHooks.apply(p, PlayerLogic.vote(m, r, r.faction, idx));
            }
            case "run" -> PlayerHooks.apply(p, PlayerLogic.runFor(m, r, r.faction));
            default -> { }
        }
        ScreenSender.open(p, a.mode(), null);
    }

    private static int parse(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static void deliver(ServerPlayer p, WorldModel m, PlayerRec r) {
        if (!r.mission.active() || !r.mission.type.equals("DELIVER")) {
            p.sendSystemMessage(Component.literal("Teslim edilecek bir görevin yok.").withStyle(ChatFormatting.RED));
            return;
        }
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(r.mission.item));
        int need = r.mission.need, have = 0;
        for (ItemStack st : p.getInventory().items) if (st.is(item)) have += st.getCount();
        if (have < need) {
            p.sendSystemMessage(Component.literal("Yeterli eşyan yok: " + have + "/" + need).withStyle(ChatFormatting.RED));
            return;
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

    public static boolean nearBlock(ServerPlayer p, Block b, int r) {
        BlockPos c = p.blockPosition();
        for (int x = -r; x <= r; x++)
            for (int y = -3; y <= 3; y++)
                for (int z = -r; z <= r; z++)
                    if (p.level().getBlockState(c.offset(x, y, z)).is(b)) return true;
        return false;
    }
}
