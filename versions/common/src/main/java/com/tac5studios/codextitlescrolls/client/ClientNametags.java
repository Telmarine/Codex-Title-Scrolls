package com.tac5studios.codextitlescrolls.client;

import com.tac5studios.codextitlescrolls.TitleScrolls;
import com.tac5studios.codextitlescrolls.compat.OverlapGuard;
import com.tac5studios.codextitlescrolls.compat.V;
import com.tac5studios.codextitlescrolls.config.ClientSettings;
import com.tac5studios.codextitlescrolls.config.Feature;
import com.tac5studios.codextitlescrolls.deco.Look;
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
 * Draws other players' active titles on them (its own line above the name tag, or after the name) and,
 * with Elements: Nexus, their designed rank tag before the name. Hides whenever the name tag hides
 * (sneaking, invisible, spectator, too far away).
 */
@EventBusSubscriber(modid = TitleScrolls.MOD_ID, value = Dist.CLIENT)
@SuppressWarnings("unused") // handlers are called by the event bus
public final class ClientNametags {

    private record Looks(Look title, Look rank) {}

    private static final Map<UUID, Looks> LOOKS = new ConcurrentHashMap<>();
    private static volatile NametagStylePayload style = NametagStylePayload.OFF;
    /** Titles waiting to be drawn above a name tag, by render state. */
    private static final Map<EntityRenderState, Line> ABOVE = Collections.synchronizedMap(new WeakHashMap<>());

    private record Line(Component text, boolean plated, float raise) {}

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
        return new Line(plated ? Render.plate(look, inner) : inner, plated, 0);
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
        ABOVE.clear();
        style = NametagStylePayload.OFF;
    }

    /**
     * Decides what the name tag shows: the rank tag goes before the name, "beside" adds the title after it,
     * "above" remembers the title for this render state so it's drawn when the name tag itself is drawn.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onNameTag(RenderNameTagEvent.CanRender e) {
        if (e.getContent() == null) {
            ABOVE.remove(e.getEntityRenderState());
            return;
        }
        Looks looks = looksFor(e.getEntity());
        Line title = looks == null ? null : titleOf(looks);
        Component name = withRank(e.getContent(), looks);
        if (title != null && "beside".equals(style.position())) {
            name = Component.empty().append(name).append(" ").append(title.text());
            title = null;
        }
        if (name != e.getContent()) e.setContent(name);
        // Render states are reused, so the entry is always overwritten or removed.
        if (title == null) ABOVE.remove(e.getEntityRenderState());
        else ABOVE.put(e.getEntityRenderState(), title);
    }

    /** Only fires when the name tag is actually drawn (not sneaking behind a wall, not too far away, ...). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDrawNameTag(RenderNameTagEvent.DoRender e) {
        EntityRenderState state = e.getEntityRenderState();
        if (e.getContent() != state.nameTag) return; // the below-name score line
        Line title = ABOVE.remove(state);
        Entity owner = title == null ? V.client().nameTagOwner(state) : null;
        if (owner != null) {
            // 1.21.9 - 1.21.10: no CanRender event, so the name is changed here.
            Looks looks = looksFor(owner);
            if (looks == null) return;
            title = titleOf(looks);
            Component name = withRank(e.getContent(), looks);
            if (title != null && "beside".equals(style.position())) {
                name = Component.empty().append(name).append(" ").append(title.text());
                title = null;
            }
            if (name != e.getContent()) V.client().replaceName(e, name);
        }
        if (title != null) V.client().drawAbove(e, title.text(), style.scale(), !title.plated(), title.raise());
    }

    private static Line titleOf(Looks looks) {
        if (looks.title().empty() || !style.enabled() || !ClientSettings.showTitles()
                || OverlapGuard.blocks(Feature.NAMETAG_TITLES)) return null;
        Line line = titleLine(looks.title());
        return new Line(line.text(), line.plated(), raise(line.plated(), looks.rank(), style.scale()));
    }

    private static Component withRank(Component name, Looks looks) {
        if (looks == null || looks.rank().empty()) return name;
        return Component.empty().append(rankTag(looks.rank())).append(" ").append(name);
    }

    private static Looks looksFor(Entity entity) {
        if (!(entity instanceof AbstractClientPlayer player)) return null;
        if (player == Minecraft.getInstance().player) return null;
        return LOOKS.get(player.getUUID());
    }
}
