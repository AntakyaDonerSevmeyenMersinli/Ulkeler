package com.lacking.ulkeler.net;

import com.lacking.ulkeler.Ulkeler;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Sunucudan istemciye: gazete ya da televizyon ekranini ac. data = GuiData.build(...) ciktisi. */
public record OpenScreenPayload(String mode, String countryId, String data) implements CustomPacketPayload {
    public static final Type<OpenScreenPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Ulkeler.MODID, "open_screen"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenScreenPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(64), OpenScreenPayload::mode,
            ByteBufCodecs.stringUtf8(64), OpenScreenPayload::countryId,
            ByteBufCodecs.stringUtf8(500_000), OpenScreenPayload::data,
            OpenScreenPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
