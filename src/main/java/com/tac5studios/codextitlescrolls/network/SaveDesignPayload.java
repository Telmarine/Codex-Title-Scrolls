package com.tac5studios.codextitlescrolls.network;

import com.tac5studios.codextitlescrolls.TitleScrolls;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nonnull;

/**
 * Client -> server. Saves (or deletes, json = "") one title, plate style or rank design from the designer.
 * kind = "title", "plate" or "rank". base = the file as the designer opened it, so a file changed in the
 * meantime isn't overwritten unless force is set.
 */
public record SaveDesignPayload(String kind, String id, String json, String base, boolean force) implements CustomPacketPayload {

    public static final Type<SaveDesignPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(TitleScrolls.MOD_ID, "save_design"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SaveDesignPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, SaveDesignPayload::kind,
            ByteBufCodecs.STRING_UTF8, SaveDesignPayload::id,
            ByteBufCodecs.stringUtf8(1 << 21), SaveDesignPayload::json,
            ByteBufCodecs.stringUtf8(1 << 21), SaveDesignPayload::base,
            ByteBufCodecs.BOOL, SaveDesignPayload::force,
            SaveDesignPayload::new);

    @Override
    @Nonnull
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
