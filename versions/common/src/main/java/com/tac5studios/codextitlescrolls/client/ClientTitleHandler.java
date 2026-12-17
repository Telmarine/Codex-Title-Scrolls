package com.tac5studios.codextitlescrolls.client;

import com.tac5studios.codextitlescrolls.compat.V;
import com.tac5studios.codextitlescrolls.network.DesignResultPayload;
import com.tac5studios.codextitlescrolls.network.OpenDesignerPayload;
import com.tac5studios.codextitlescrolls.network.OpenTitleScreenPayload;
import net.minecraft.client.Minecraft;

public class ClientTitleHandler {
    public static void openScreen(OpenTitleScreenPayload payload) {
        Minecraft.getInstance().setScreen(V.client().titleScreen(payload));
    }

    public static void openDesigner(OpenDesignerPayload payload) {
        Minecraft.getInstance().setScreen(V.client().designerScreen(payload.data()));
    }

    /** The server's answer to a save; only the open designer cares. */
    public static void designResult(DesignResultPayload payload) {
        if (Minecraft.getInstance().screen instanceof DesignerScreen designer) designer.result(payload);
    }

    private ClientTitleHandler() {}
}
