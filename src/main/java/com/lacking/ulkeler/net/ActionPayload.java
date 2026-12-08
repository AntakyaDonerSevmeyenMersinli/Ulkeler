package com.lacking.ulkeler.net;

import com.lacking.ulkeler.Ulkeler;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Istemciden sunucuya: istasyon ekranindaki bir dugmeye basildi. mode = hangi istasyon, action/arg = ne yapilacak. */
public record ActionPayload(String mode, String action, String arg) implements CustomPacketPayload {
    public static final Type<ActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Ulkeler.MODID, "action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ActionPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(32), ActionPayload::mode,
            ByteBufCodecs.stringUtf8(32), ActionPayload::action,
            ByteBufCodecs.stringUtf8(64), ActionPayload::arg,
            ActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
