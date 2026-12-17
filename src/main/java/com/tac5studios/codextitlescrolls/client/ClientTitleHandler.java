package com.tac5studios.codextitlescrolls.client;

import com.tac5studios.codextitlescrolls.network.DesignResultPayload;
import com.tac5studios.codextitlescrolls.network.OpenDesignerPayload;
import com.tac5studios.codextitlescrolls.network.OpenTitleScreenPayload;
import net.minecraft.client.Minecraft;

public class ClientTitleHandler {
    public static void openScreen(OpenTitleScreenPayload payload) {
        Minecraft.getInstance().setScreen(new TitleScreen(payload));
    }

    public static void openDesigner(OpenDesignerPayload payload) {
        Minecraft.getInstance().setScreen(new Designer(payload.data()));
    }

    /** The server's answer to a save; only the open designer cares. */
    public static void designResult(DesignResultPayload payload) {
        if (Minecraft.getInstance().screen instanceof DesignerScreen designer) designer.result(payload);
    }

    /** The designer with this version's mouse input. */
    private static final class Designer extends DesignerScreen {
        Designer(String data) {
            super(data);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            return super.mouseClicked(mouseX, mouseY, button) || click(mouseX, mouseY);
        }

        @Override
        public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
            return drag(mouseX, mouseY) || super.mouseDragged(mouseX, mouseY, button, dx, dy);
        }
    }

    private ClientTitleHandler() {}
}
