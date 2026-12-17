package com.tac5studios.codextitlescrolls.network;

import com.tac5studios.codextitlescrolls.TitleScrolls;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nonnull;

/**
 * Server -> client. Answer to a save: ok, or conflict (the file changed since the designer opened it),
 * a message, and when ok the designer's data again.
 */
public record DesignResultPayload(boolean ok, boolean conflict, String message, String data) implements CustomPacketPayload {

    public static final Type<DesignResultPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(TitleScrolls.MOD_ID, "design_result"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DesignResultPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, DesignResultPayload::ok,
            ByteBufCodecs.BOOL, DesignResultPayload::conflict,
            ByteBufCodecs.STRING_UTF8, DesignResultPayload::message,
            ByteBufCodecs.stringUtf8(1 << 21), DesignResultPayload::data,
            DesignResultPayload::new);

    @Override
    @Nonnull
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
