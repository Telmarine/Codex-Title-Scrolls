package com.tac5studios.codextitlescrolls.client;

import com.tac5studios.codextitlescrolls.compat.V;
import com.tac5studios.codextitlescrolls.network.OpenTitleScreenPayload;
import net.minecraft.client.Minecraft;

public class ClientTitleHandler {
    public static void openScreen(OpenTitleScreenPayload payload) {
        Minecraft.getInstance().setScreen(V.client().titleScreen(payload));
    }

    private ClientTitleHandler() {}
}
