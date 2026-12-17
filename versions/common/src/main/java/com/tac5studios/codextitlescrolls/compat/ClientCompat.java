package com.tac5studios.codextitlescrolls.compat;

import com.tac5studios.codextitlescrolls.network.OpenTitleScreenPayload;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;

/** Client calls that changed between Minecraft versions, picked by {@link V#client()}. */
public interface ClientCompat {

    /** 1.21.7 moved sending to the server to ClientPacketDistributor. */
    void sendToServer(CustomPacketPayload payload);

    /** The /title menu (1.21.9 changed mouse input). */
    Screen titleScreen(OpenTitleScreenPayload payload);

    /**
     * Draws the title one line above a player's name tag. Called while the name tag is drawn, so it
     * only shows when the name does (1.21.9 moved name tags to the submit system).
     * background = the dark box behind the text (left off for titles on a plate).
     */
    void drawAbove(RenderNameTagEvent.DoRender event, Component title, float scale, boolean background, float raise);

    /** Left-aligned text (GuiGraphics.drawString stopped returning a value in 1.21.6). */
    void text(GuiGraphics graphics, Font font, String text, int x, int y, int color, boolean shadow);

    /** Left-aligned text (GuiGraphics.drawString stopped returning a value in 1.21.6). */
    void text(GuiGraphics graphics, Font font, Component text, int x, int y, int color, boolean shadow);

    /** The designer (1.21.9 changed mouse input). */
    Screen designerScreen(String data);

    /**
     * The player a name tag belongs to. Only needed on 1.21.9 - 1.21.10, where NeoForge never posts
     * RenderNameTagEvent.CanRender; null everywhere else.
     */
    default Entity nameTagOwner(EntityRenderState state) {
        return null;
    }

    /** Draws the name tag with this text instead (used together with {@link #nameTagOwner}). */
    default void replaceName(RenderNameTagEvent.DoRender event, Component text) {
    }
}
