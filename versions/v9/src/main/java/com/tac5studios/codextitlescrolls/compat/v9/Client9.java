package com.tac5studios.codextitlescrolls.compat.v9;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tac5studios.codextitlescrolls.client.TitleScreen;
import com.tac5studios.codextitlescrolls.compat.ClientCompat;
import com.tac5studios.codextitlescrolls.network.OpenTitleScreenPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import javax.annotation.Nonnull;

/** Minecraft 1.21.9 - 1.21.10. */
@SuppressWarnings("unused") // loaded by name in V
public final class Client9 implements ClientCompat {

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
    public void drawAbove(RenderNameTagEvent.DoRender e, Component title, float scale, boolean withBackground, float raise) {
        EntityRenderState state = e.getEntityRenderState();
        Vec3 anchor = state.nameTagAttachment;
        if (anchor == null) return;
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        double pivot = anchor.y + 0.5;
        pose.translate(anchor.x, pivot + LINE * scale + raise, anchor.z);
        pose.scale(scale, scale, scale);
        pose.translate(-anchor.x, -pivot, -anchor.z);
        if (withBackground) {
            e.getSubmitNodeCollector().submitNameTag(pose, anchor, 0, title, !state.isDiscrete, state.lightCoords,
                    state.distanceToCameraSq, e.getCameraRenderState());
        } else {
            // The same as a name tag, without the dark box.
            pose.pushPose();
            pose.translate(anchor.x, anchor.y + 0.5, anchor.z);
            pose.mulPose(e.getCameraRenderState().orientation);
            pose.scale(0.025F, -0.025F, 0.025F);
            float x = -net.minecraft.client.Minecraft.getInstance().font.width(title) / 2.0F;
            net.minecraft.util.FormattedCharSequence text = title.getVisualOrderText();
            var out = e.getSubmitNodeCollector();
            if (!state.isDiscrete) {
                out.submitText(pose, x, 0, text, false, net.minecraft.client.gui.Font.DisplayMode.SEE_THROUGH,
                        state.lightCoords, 0x80FFFFFF, 0, 0);
                out.submitText(pose, x, 0, text, false, net.minecraft.client.gui.Font.DisplayMode.NORMAL,
                        net.minecraft.client.renderer.LightTexture.lightCoordsWithEmission(state.lightCoords, 2), -1, 0, 0);
            } else {
                out.submitText(pose, x, 0, text, false, net.minecraft.client.gui.Font.DisplayMode.NORMAL,
                        state.lightCoords, 0x80FFFFFF, 0, 0);
            }
            pose.popPose();
        }
        pose.popPose();
    }

    /** NeoForge 21.9 - 21.10 never post RenderNameTagEvent.CanRender, so the player is found from the render state. */
    @Override
    public Entity nameTagOwner(EntityRenderState state) {
        ClientLevel level = Minecraft.getInstance().level;
        return level != null && state instanceof AvatarRenderState avatar ? level.getEntity(avatar.id) : null;
    }

    /** Sends the name tag with this text in place of the original, the way vanilla sends a player's name. */
    @Override
    public void replaceName(RenderNameTagEvent.DoRender e, Component text) {
        EntityRenderState state = e.getEntityRenderState();
        e.setCanceled(true);
        int offset = state instanceof AvatarRenderState avatar && avatar.showExtraEars ? -10 : 0;
        e.getSubmitNodeCollector().submitNameTag(e.getPoseStack(), state.nameTagAttachment, offset, text, !state.isDiscrete,
                state.lightCoords, state.distanceToCameraSq, e.getCameraRenderState());
    }

    @Override
    public void text(GuiGraphics graphics, Font font, String text, int x, int y, int color, boolean shadow) {
        graphics.drawString(font, text, x, y, color, shadow);
    }

    @Override
    public void text(GuiGraphics graphics, Font font, Component text, int x, int y, int color, boolean shadow) {
        graphics.drawString(font, text, x, y, color, shadow);
    }

    @Override
    public Screen designerScreen(String data) {
        return new Designer(data);
    }

    /** The designer with the mouse input of this version. */
    private static final class Designer extends com.tac5studios.codextitlescrolls.client.DesignerScreen {
        Designer(String data) {
            super(data);
        }

        @Override
        public boolean mouseClicked(@Nonnull MouseButtonEvent event, boolean doubleClick) {
            return super.mouseClicked(event, doubleClick) || click(event.x(), event.y());
        }

        @Override
        public boolean mouseDragged(@Nonnull MouseButtonEvent event, double dx, double dy) {
            return drag(event.x(), event.y()) || super.mouseDragged(event, dx, dy);
        }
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
