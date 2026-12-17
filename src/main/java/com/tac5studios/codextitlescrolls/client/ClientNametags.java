package com.tac5studios.codextitlescrolls.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tac5studios.codextitlescrolls.TitleScrolls;
import com.tac5studios.codextitlescrolls.compat.OverlapGuard;
import com.tac5studios.codextitlescrolls.config.ClientSettings;
import com.tac5studios.codextitlescrolls.config.Feature;
import com.tac5studios.codextitlescrolls.deco.Look;
import com.tac5studios.codextitlescrolls.network.NametagStylePayload;
import com.tac5studios.codextitlescrolls.network.PlayerTitlePayload;
import com.tac5studios.codextitlescrolls.util.ColorCodes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.DisplaySlot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import org.joml.Matrix4f;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Draws other players' active titles on them (its own line above the name tag, or after the name) and,
 * with Elements: Nexus, their designed rank tag before the name. Hides whenever the name tag hides
 * (sneaking, invisible, spectator, too far away).
 */
@EventBusSubscriber(modid = TitleScrolls.MOD_ID, value = Dist.CLIENT)
@SuppressWarnings("unused") // handlers are called by the event bus
public final class ClientNametags {

    /** One line of name tag text, in world units (same as vanilla's below-name line). */
    private static final float LINE = 9.0F * 1.15F * 0.025F;

    private record Looks(Look title, Look rank) {}

    private record Line(Component text, boolean plated) {}

    private static final Map<UUID, Looks> LOOKS = new ConcurrentHashMap<>();
    private static volatile NametagStylePayload style = NametagStylePayload.OFF;
    private static Method shouldShowName;
    private static boolean reflectionFailed;

    private ClientNametags() {}

    public static void onStyle(NametagStylePayload payload) {
        style = payload;
    }

    public static void onTitle(PlayerTitlePayload payload) {
        if (payload.title().isEmpty() && payload.rank().isEmpty()) LOOKS.remove(payload.player());
        else LOOKS.put(payload.player(), new Looks(Look.fromJson(payload.title()), Look.fromJson(payload.rank())));
    }

    /** The title in the server's format, on its plate when it has one. */
    private static Line titleLine(Look look) {
        MutableComponent text = Render.text(look, ClientSettings.animateTitles());
        String fmt = style.format();
        int at = fmt.indexOf("{title}");
        MutableComponent inner = at < 0 ? text : Component.empty()
                .append(ColorCodes.translate(fmt.substring(0, at)))
                .append(text)
                .append(ColorCodes.translate(fmt.substring(at + "{title}".length())));
        boolean plated = !look.plate().isEmpty() && ClientSettings.showPlates();
        return new Line(plated ? Render.plate(look, inner) : inner, plated);
    }

    /**
     * Extra height in world units so a plated title clears the name line: the plate hangs 3 px below its
     * text, and a plated rank tag on the name line reaches 4 px above the name.
     */
    private static float raise(boolean titlePlated, Look rank, float scale) {
        boolean rankPlated = rank != null && !rank.empty() && !rank.plate().isEmpty() && ClientSettings.showPlates();
        float px = 0;
        if (titlePlated) px += 3 * scale;
        if (rankPlated) px += 4;
        if (titlePlated || rankPlated) px += 1;
        return px * 0.025F;
    }

    private static Component rankTag(Look look) {
        MutableComponent text = Render.text(look, false);
        return !look.plate().isEmpty() && ClientSettings.showPlates() ? Render.plate(look, text) : text;
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        LOOKS.clear();
        style = NametagStylePayload.OFF;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onNameTag(RenderNameTagEvent e) {
        if (!(e.getEntity() instanceof AbstractClientPlayer player)) return;
        if (player == Minecraft.getInstance().player) return;
        Looks looks = LOOKS.get(player.getUUID());
        if (looks == null) return;

        Line title = null;
        if (!looks.title().empty() && style.enabled() && ClientSettings.showTitles() && !OverlapGuard.blocks(Feature.NAMETAG_TITLES)) {
            title = titleLine(looks.title());
        }
        Component name = e.getContent();
        if (!looks.rank().empty()) name = Component.empty().append(rankTag(looks.rank())).append(" ").append(name);
        if (title != null && "beside".equals(style.position())) {
            name = Component.empty().append(name).append(" ").append(title.text());
            title = null;
        }
        if (name != e.getContent()) e.setContent(name);
        if (title != null && willShow(e, player)) drawAbove(e, player, title, raise(title.plated(), looks.rank(), style.scale()));
    }

    /** Same decision vanilla makes about drawing the name tag. */
    private static boolean willShow(RenderNameTagEvent e, Entity entity) {
        if (e.canRender().isFalse()) return false;
        if (e.canRender().isTrue()) return true;
        if (!reflectionFailed) {
            try {
                if (shouldShowName == null) {
                    shouldShowName = EntityRenderer.class.getDeclaredMethod("shouldShowName", Entity.class);
                    shouldShowName.setAccessible(true);
                }
                return (boolean) shouldShowName.invoke(e.getEntityRenderer(), entity);
            } catch (ReflectiveOperationException | RuntimeException ex) {
                reflectionFailed = true;
                TitleScrolls.LOGGER.warn("[TitleScrolls] Name tag visibility check unavailable, using a simple check: {}", ex.toString());
            }
        }
        Minecraft mc = Minecraft.getInstance();
        return Minecraft.renderNames() && mc.player != null && !entity.isInvisibleTo(mc.player) && !entity.isVehicle();
    }

    /** One line over the name tag, drawn the way vanilla draws the name (without the dark box when plated). */
    private static void drawAbove(RenderNameTagEvent e, AbstractClientPlayer player, Line line, float raise) {
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        double distSq = dispatcher.distanceToSqr(player);
        if (!ClientHooks.isNameplateInRenderDistance(player, distSq)) return;
        Vec3 anchor = player.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, player.getViewYRot(e.getPartialTick()));
        if (anchor == null) return;

        float scale = style.scale();
        double lift = 0.5 + LINE * scale + raise;
        if (distSq < 100.0 && player.getScoreboard().getDisplayObjective(DisplaySlot.BELOW_NAME) != null) {
            lift += LINE; // vanilla puts the below-name score under the name and moves the name up
        }

        Component title = line.text();
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(anchor.x, anchor.y + lift, anchor.z);
        pose.mulPose(dispatcher.cameraOrientation());
        float s = 0.025F * scale;
        pose.scale(s, -s, s);
        Matrix4f matrix = pose.last().pose();
        boolean seeThrough = !player.isDiscrete();
        int background = line.plated() ? 0 : (int) (Minecraft.getInstance().options.getBackgroundOpacity(0.25F) * 255.0F) << 24;
        Font font = e.getEntityRenderer().getFont();
        float x = -font.width(title) / 2.0F;
        font.drawInBatch(title, x, 0, 553648127, false, matrix, e.getMultiBufferSource(),
                seeThrough ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL, background, e.getPackedLight());
        if (seeThrough) {
            font.drawInBatch(title, x, 0, -1, false, matrix, e.getMultiBufferSource(), Font.DisplayMode.NORMAL, 0, e.getPackedLight());
        }
        pose.popPose();
    }
}
