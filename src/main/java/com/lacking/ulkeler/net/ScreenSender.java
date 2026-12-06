package com.lacking.ulkeler.net;

import com.lacking.ulkeler.model.Country;
import com.lacking.ulkeler.model.GuiData;
import com.lacking.ulkeler.model.WorldModel;
import com.lacking.ulkeler.world.UlkelerState;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Oyuncuya gazete/televizyon ekranini actirir. */
public final class ScreenSender {
    private ScreenSender() {}

    /** mode: "paper" ya da "tv". countryId bos/gecersizse oyuncuya en yakin baskentin ulkesi. */
    public static void open(ServerPlayer p, String mode, String countryId) {
        WorldModel m = UlkelerState.model();
        if (m == null) {
            p.sendSystemMessage(Component.literal("Dünya henüz hazır değil."));
            return;
        }
        String id = countryId;
        if (id == null || (!id.equals("*") && m.get(id) == null)) {
            id = nearest(m, p.getX(), p.getZ());
        }
        PacketDistributor.sendToPlayer(p, new OpenScreenPayload(mode, id == null ? "" : id, GuiData.build(m, com.lacking.ulkeler.world.PlayerHooks.rec(p))));
    }

    public static String nearest(WorldModel m, double x, double z) {
        String best = null;
        double bd = Double.MAX_VALUE;
        for (Country c : m.countries.values()) {
            double d = (c.capX - x) * (c.capX - x) + (c.capZ - z) * (c.capZ - z);
            if (d < bd) {
                bd = d;
                best = c.id;
            }
        }
        return best;
    }
}
