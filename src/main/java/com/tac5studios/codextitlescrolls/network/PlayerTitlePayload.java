package com.tac5studios.codextitlescrolls.network;

import com.tac5studios.codextitlescrolls.TitleScrolls;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nonnull;
import java.util.UUID;

/**
 * Server -> client. How one player's active title and rank tag look (Look JSON, "" = none), sent to
 * players who can see them. Only the title the player wears; nothing about locked titles.
 */
public record PlayerTitlePayload(UUID player, String title, String rank) implements CustomPacketPayload {

    public static final Type<PlayerTitlePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(TitleScrolls.MOD_ID, "player_title"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerTitlePayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, PlayerTitlePayload::player,
            ByteBufCodecs.stringUtf8(1 << 16), PlayerTitlePayload::title,
            ByteBufCodecs.stringUtf8(1 << 16), PlayerTitlePayload::rank,
            PlayerTitlePayload::new);

    @Override
    @Nonnull
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
