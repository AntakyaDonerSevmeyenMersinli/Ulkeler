package com.lacking.ulkeler.client;

import com.lacking.ulkeler.net.OpenScreenPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Istemci tarafi paket isleyici. Burada hicbir istemci sinifi (Screen, Minecraft) dogrudan anilmaz;
 * dedicated sunucuda bu sinif yuklense bile cokmesin diye is ScreenOpener'a devredilir.
 */
public final class ClientPayloads {
    private ClientPayloads() {}

    public static void handle(OpenScreenPayload p, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ScreenOpener.open(p.mode(), p.countryId(), p.data()));
    }
}
