package com.tac5studios.codextitlescrolls.compat;

import com.tac5studios.codextitlescrolls.data.PlayerTitleData;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Server calls that changed between Minecraft versions. One implementation per version is
 * picked when the mod starts ({@link V}); the rest of the mod only calls these.
 */
public interface Compat {

    /** Keys of an NBT compound (1.21.5 renamed getAllKeys to keySet). */
    Set<String> keys(CompoundTag tag);

    /** The saved player titles (1.21.6 moved attachment saving to MapCodec). */
    AttachmentType<PlayerTitleData> playerTitles();

    /** A player's UUID from the server's name cache (1.21.9 replaced GameProfileCache). */
    Optional<UUID> cachedId(MinecraftServer server, String name);

    /** OP level checks (1.21.11 replaced op levels with permission sets). */
    boolean hasOp(CommandSourceStack source, int level);

    boolean hasOp(Player player, int level);

    /** The style with the titlescrolls:deco font (1.21.9 wraps font ids in FontDescription). */
    net.minecraft.network.chat.Style decoFont(net.minecraft.network.chat.Style style);

    /** The same glyphs with chat-sized plates (font/deco_chat.json). */
    net.minecraft.network.chat.Style decoChatFont(net.minecraft.network.chat.Style style);
}
