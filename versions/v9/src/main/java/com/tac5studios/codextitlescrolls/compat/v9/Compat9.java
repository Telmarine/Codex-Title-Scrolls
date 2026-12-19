package com.tac5studios.codextitlescrolls.compat.v9;

import com.tac5studios.codextitlescrolls.compat.Compat;
import com.tac5studios.codextitlescrolls.data.PlayerTitleData;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Minecraft 1.21.9 - 1.21.10. */
@SuppressWarnings("unused") // loaded by name in V
public final class Compat9 implements Compat {

    @Override
    public Set<String> keys(CompoundTag tag) {
        return tag.keySet();
    }

    @Override
    public AttachmentType<PlayerTitleData> playerTitles() {
        return AttachmentType.builder(PlayerTitleData::empty).serialize(PlayerTitleData.MAP_CODEC).copyOnDeath().build();
    }

    @Override
    public Optional<UUID> cachedId(MinecraftServer server, String name) {
        return server.services().nameToIdCache().get(name).map(NameAndId::id);
    }

    @Override
    public boolean hasOp(CommandSourceStack source, int level) {
        return source.hasPermission(level);
    }

    @Override
    public boolean hasOp(Player player, int level) {
        return player.hasPermissions(level);
    }

    @Override
    public net.minecraft.network.chat.Style decoFont(net.minecraft.network.chat.Style style) {
        return style.withFont(new net.minecraft.network.chat.FontDescription.Resource(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("titlescrolls", "deco")));
    }

    @Override
    public net.minecraft.network.chat.Style decoChatFont(net.minecraft.network.chat.Style style) {
        return style.withFont(new net.minecraft.network.chat.FontDescription.Resource(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("titlescrolls", "deco_chat")));
    }
}
