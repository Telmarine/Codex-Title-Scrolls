package com.tac5studios.codextitlescrolls.compat.v26;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tac5studios.codextitlescrolls.client.TitleScreen;
import com.tac5studios.codextitlescrolls.compat.ClientCompat;
import com.tac5studios.codextitlescrolls.network.OpenTitleScreenPayload;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import javax.annotation.Nonnull;

/** Minecraft 26.x. Built with the 26.x renames applied. */
@SuppressWarnings("unused") // loaded by name in V
public final class Client26 implements ClientCompat {

    /** One line of name tag text, in world units (same as vanilla's below-name line). */
    private static final float LINE = 9.0F * 1.15F * 0.025F;

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        ClientPacketDistributor.sendToServer(payload);
    }

    @Override
    public Screen titleScreen(OpenTitleScreenPayload payload) {
        return new Menu(payload);
    }

    /**
     * Sends the line as a second name tag, one line higher. The pose already sits above the
     * below-name score when there is one. The scale is applied around the name tag's anchor.
     */
    @Override
    public void drawAbove(RenderNameTagEvent.DoRender e, Component title, float scale) {
        EntityRenderState state = e.getEntityRenderState();
        Vec3 anchor = state.nameTagAttachment;
        if (anchor == null) return;
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        double pivot = anchor.y + 0.5;
        pose.translate(anchor.x, pivot + LINE * scale, anchor.z);
        pose.scale(scale, scale, scale);
        pose.translate(-anchor.x, -pivot, -anchor.z);
        e.getSubmitNodeCollector().submitNameTag(pose, anchor, 0, title, !state.isDiscrete, state.lightCoords,
                state.distanceToCameraSq, e.getCameraRenderState());
        pose.popPose();
    }

    /** The /title menu with the mouse input of this version. */
    private static final class Menu extends TitleScreen {
        Menu(OpenTitleScreenPayload payload) {
            super(payload);
        }

        @Override
        public boolean mouseClicked(@Nonnull MouseButtonEvent event, boolean doubleClick) {
            return click() || super.mouseClicked(event, doubleClick);
        }
    }
}
