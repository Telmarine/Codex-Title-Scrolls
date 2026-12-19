package com.tac5studios.codextitlescrolls.compat.v26;

import com.tac5studios.codextitlescrolls.compat.Compat;
import com.tac5studios.codextitlescrolls.data.PlayerTitleData;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Minecraft 26.x. Built from the 1.21.11 code with the 26.x renames applied. */
@SuppressWarnings("unused") // loaded by name in V
public final class Compat26 implements Compat {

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
        return opLevel(source.permissions(), level);
    }

    @Override
    public boolean hasOp(Player player, int level) {
        return opLevel(player.permissions(), level);
    }

    /** 1.21.11 checks op levels through permission sets instead of a number. */
    private static boolean opLevel(PermissionSet permissions, int level) {
        return permissions.hasPermission(new Permission.HasCommandLevel(PermissionLevel.byId(level)));
    }

    @Override
    public net.minecraft.network.chat.Style decoFont(net.minecraft.network.chat.Style style) {
        return style.withFont(new net.minecraft.network.chat.FontDescription.Resource(net.minecraft.resources.Identifier.fromNamespaceAndPath("titlescrolls", "deco")));
    }

    @Override
    public net.minecraft.network.chat.Style decoChatFont(net.minecraft.network.chat.Style style) {
        return style.withFont(new net.minecraft.network.chat.FontDescription.Resource(net.minecraft.resources.Identifier.fromNamespaceAndPath("titlescrolls", "deco_chat")));
    }
}
