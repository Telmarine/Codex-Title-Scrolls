package com.tac5studios.codextitlescrolls.compat.v7;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tac5studios.codextitlescrolls.client.TitleScreen;
import com.tac5studios.codextitlescrolls.compat.ClientCompat;
import com.tac5studios.codextitlescrolls.network.OpenTitleScreenPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.joml.Matrix4f;

/** Minecraft 1.21.7 - 1.21.8. */
@SuppressWarnings("unused") // loaded by name in V
public final class Client7 implements ClientCompat {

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

    /** Draws the line the way vanilla draws a name tag, one line higher. */
    @Override
    public void drawAbove(RenderNameTagEvent.DoRender e, Component title, float scale, boolean withBackground, float raise) {
        EntityRenderState state = e.getEntityRenderState();
        Vec3 anchor = state.nameTagAttachment;
        if (anchor == null) return;
        double lift = 0.5 + LINE * scale + raise;
        if (state instanceof PlayerRenderState player && player.scoreText != null) {
            lift += LINE; // vanilla puts the below-name score under the name and moves the name up
        }
        Minecraft mc = Minecraft.getInstance();
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(anchor.x, anchor.y + lift, anchor.z);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        float s = 0.025F * scale;
        pose.scale(s, -s, s);
        Matrix4f matrix = pose.last().pose();
        boolean seeThrough = !state.isDiscrete;
        int background = withBackground ? (int) (mc.options.getBackgroundOpacity(0.25F) * 255.0F) << 24 : 0;
        Font font = e.getEntityRenderer().getFont();
        float x = -font.width(title) / 2.0F;
        font.drawInBatch(title, x, 0, 0x80FFFFFF, false, matrix, e.getMultiBufferSource(),
                seeThrough ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL, background, e.getPackedLight());
        if (seeThrough) {
            font.drawInBatch(title, x, 0, -1, false, matrix, e.getMultiBufferSource(), Font.DisplayMode.NORMAL, 0,
                    LightTexture.lightCoordsWithEmission(e.getPackedLight(), 2));
        }
        pose.popPose();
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
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            return super.mouseClicked(mouseX, mouseY, button) || click(mouseX, mouseY);
        }

        @Override
        public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
            return drag(mouseX, mouseY) || super.mouseDragged(mouseX, mouseY, button, dx, dy);
        }
    }

    /** The /title menu with the mouse input of this version. */
    private static final class Menu extends TitleScreen {
        Menu(OpenTitleScreenPayload payload) {
            super(payload);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            return click() || super.mouseClicked(mouseX, mouseY, button);
        }
    }
}
