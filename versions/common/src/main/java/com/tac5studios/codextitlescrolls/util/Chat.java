package com.tac5studios.codextitlescrolls.util;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** Messages to one player, kept in one place since the calls changed in 26.1. */
public final class Chat {

    private Chat() {}

    /** A chat line. */
    public static void tell(Player player, Component message) {
        player.displayClientMessage(message, false);
    }

    /** A line above the hotbar. */
    public static void actionBar(Player player, Component message) {
        player.displayClientMessage(message, true);
    }
}
