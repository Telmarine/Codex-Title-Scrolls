package com.tac5studios.codextitlescrolls.network;

import com.tac5studios.codextitlescrolls.TitleScrolls;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nonnull;

/** Server -> client. Opens the designer: titles, plate styles, Nexus ranks and rank designs as JSON. */
public record OpenDesignerPayload(String data) implements CustomPacketPayload {

    public static final Type<OpenDesignerPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(TitleScrolls.MOD_ID, "open_designer"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenDesignerPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(1 << 21), OpenDesignerPayload::data,
            OpenDesignerPayload::new);

    @Override
    @Nonnull
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
