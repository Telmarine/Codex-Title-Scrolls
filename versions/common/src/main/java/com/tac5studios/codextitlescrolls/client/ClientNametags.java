package com.tac5studios.codextitlescrolls.client;

import com.tac5studios.codextitlescrolls.TitleScrolls;
import com.tac5studios.codextitlescrolls.compat.OverlapGuard;
import com.tac5studios.codextitlescrolls.compat.V;
import com.tac5studios.codextitlescrolls.config.ClientSettings;
import com.tac5studios.codextitlescrolls.config.Feature;
import com.tac5studios.codextitlescrolls.network.NametagStylePayload;
import com.tac5studios.codextitlescrolls.network.PlayerTitlePayload;
import com.tac5studios.codextitlescrolls.util.ColorCodes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Draws other players' active titles on them: as its own line above the name tag, or after the name.
 * The name tag itself is left alone, so rank prefixes from other mods still show.
 * Hides whenever the name tag hides (sneaking, invisible, spectator, too far away).
 */
@EventBusSubscriber(modid = TitleScrolls.MOD_ID, value = Dist.CLIENT)
@SuppressWarnings("unused") // handlers are called by the event bus
public final class ClientNametags {

    /** Title text as sent by the server, and the same text formatted with the server's format. */
    private static final Map<UUID, String> RAW = new ConcurrentHashMap<>();
    private static final Map<UUID, Component> TITLES = new ConcurrentHashMap<>();
    private static volatile NametagStylePayload style = NametagStylePayload.OFF;
    /** Titles waiting to be drawn above a name tag, by render state. */
    private static final Map<EntityRenderState, Component> ABOVE = Collections.synchronizedMap(new WeakHashMap<>());

    private ClientNametags() {}

    public static void onStyle(NametagStylePayload payload) {
        style = payload;
        if (!payload.enabled()) {
            RAW.clear();
            TITLES.clear();
            return;
        }
        RAW.forEach((id, display) -> TITLES.put(id, format(display)));
    }

    public static void onTitle(PlayerTitlePayload payload) {
        if (payload.display().isEmpty()) {
            RAW.remove(payload.player());
            TITLES.remove(payload.player());
        } else {
            RAW.put(payload.player(), payload.display());
            TITLES.put(payload.player(), format(payload.display()));
        }
    }

    /** The server's format with the title in place of {title}. The title keeps its own colors. */
    private static Component format(String display) {
        String fmt = style.format();
        int at = fmt.indexOf("{title}");
        if (at < 0) return ColorCodes.translate(display);
        MutableComponent out = Component.empty();
        out.append(ColorCodes.translate(fmt.substring(0, at)));
        out.append(ColorCodes.translate(display));
        out.append(ColorCodes.translate(fmt.substring(at + "{title}".length())));
        return out;
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        RAW.clear();
        TITLES.clear();
        ABOVE.clear();
        style = NametagStylePayload.OFF;
    }

    /**
     * Decides what the name tag shows. "beside" adds the title after the name; "above" remembers the
     * title for this render state, and it's drawn when the name tag itself is drawn.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onNameTag(RenderNameTagEvent.CanRender e) {
        Component title = e.getContent() == null ? null : titleFor(e.getEntity());
        if (title != null && "beside".equals(style.position())) {
            e.setContent(Component.empty().append(e.getContent()).append(" ").append(title));
            title = null;
        }
        // Render states are reused, so the entry is always overwritten or removed.
        if (title == null) ABOVE.remove(e.getEntityRenderState());
        else ABOVE.put(e.getEntityRenderState(), title);
    }

    /** Only fires when the name tag is actually drawn (not sneaking behind a wall, not too far away, ...). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDrawNameTag(RenderNameTagEvent.DoRender e) {
        EntityRenderState state = e.getEntityRenderState();
        if (e.getContent() != state.nameTag) return; // the below-name score line
        Component title = ABOVE.remove(state);
        Entity owner = title == null ? V.client().nameTagOwner(state) : null;
        if (owner != null) {
            title = titleFor(owner);
            if (title != null && "beside".equals(style.position())) {
                V.client().replaceName(e, Component.empty().append(e.getContent()).append(" ").append(title));
                return;
            }
        }
        if (title != null) V.client().drawAbove(e, title, style.scale());
    }

    private static Component titleFor(Entity entity) {
        if (!(entity instanceof AbstractClientPlayer player)) return null;
        if (!style.enabled() || !ClientSettings.showTitles() || OverlapGuard.blocks(Feature.NAMETAG_TITLES)) return null;
        if (player == Minecraft.getInstance().player) return null;
        return TITLES.get(player.getUUID());
    }
}
