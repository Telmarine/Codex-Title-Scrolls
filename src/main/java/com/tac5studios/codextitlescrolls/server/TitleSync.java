package com.tac5studios.codextitlescrolls.server;

import com.tac5studios.codextitlescrolls.TitleScrolls;
import com.tac5studios.codextitlescrolls.config.Feature;
import com.tac5studios.codextitlescrolls.config.Features;
import com.tac5studios.codextitlescrolls.config.Settings;
import com.tac5studios.codextitlescrolls.deco.Looks;
import com.tac5studios.codextitlescrolls.deco.NexusRanks;
import com.tac5studios.codextitlescrolls.deco.RankDesigns;
import com.tac5studios.codextitlescrolls.network.NametagStylePayload;
import com.tac5studios.codextitlescrolls.network.PlayerTitlePayload;
import com.tac5studios.codextitlescrolls.registry.ModAttachments;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sends each player's active title (and Nexus rank tag) to the players who can see them, so their clients
 * can draw it. Sent when a player comes into view, when they change title or rank, and on reload.
 */
@EventBusSubscriber(modid = TitleScrolls.MOD_ID)
@SuppressWarnings("unused") // handlers are called by the event bus
public final class TitleSync {

    private TitleSync() {}

    public static NametagStylePayload style() {
        if (!Features.on(Feature.NAMETAG_TITLES)) return NametagStylePayload.OFF;
        return new NametagStylePayload(true, Settings.POSITION.get(), Settings.FORMAT.get(), Settings.SCALE.get().floatValue());
    }

    /** Each online player's rank when it was last sent, to notice rank changes. */
    private static final Map<UUID, String> SENT_RANK = new ConcurrentHashMap<>();
    private static int tick;

    private static PlayerTitlePayload titleOf(ServerPlayer player) {
        String title = Features.on(Feature.NAMETAG_TITLES)
                ? player.getData(ModAttachments.PLAYER_TITLES.get()).activeTitle()
                        .flatMap(TitleScrolls.TITLE_REGISTRY::get).map(def -> Looks.title(def).toJson()).orElse("")
                : "";
        return new PlayerTitlePayload(player.getUUID(), title, rankLook(player));
    }

    private static boolean rankTags() {
        return Features.on(Feature.RANK_TAGS) && NexusRanks.handsOver();
    }

    private static String rankLook(ServerPlayer player) {
        if (!rankTags()) return "";
        String rank = NexusRanks.rankOf(player.getUUID());
        SENT_RANK.put(player.getUUID(), rank);
        RankDesigns.Design d = RankDesigns.get(rank);
        return d == null ? "" : Looks.rank(d).toJson();
    }

    /** Rank changes come from Nexus, which doesn't tell us; check every few seconds. */
    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post e) {
        if (++tick < 100) return;
        tick = 0;
        if (!rankTags()) return;
        for (ServerPlayer p : e.getServer().getPlayerList().getPlayers()) {
            String now = NexusRanks.rankOf(p.getUUID());
            if (!now.equals(SENT_RANK.get(p.getUUID()))) titleChanged(p);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        SENT_RANK.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer player) PacketDistributor.sendToPlayer(player, style());
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof ServerPlayer target && e.getEntity() instanceof ServerPlayer viewer
                && (Features.on(Feature.NAMETAG_TITLES) || rankTags())) {
            PacketDistributor.sendToPlayer(viewer, titleOf(target));
        }
    }

    /** A player put on, changed or took off a title, or changed rank. */
    public static void titleChanged(ServerPlayer player) {
        if (Features.on(Feature.NAMETAG_TITLES) || rankTags()) PacketDistributor.sendToPlayersTrackingEntity(player, titleOf(player));
    }

    /** Settings or titles reloaded: send the style and every visible title again. */
    public static void resendAll(MinecraftServer server) {
        if (server == null) return;
        NametagStylePayload style = style();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            PacketDistributor.sendToPlayer(player, style);
            if (style.enabled() || rankTags()) PacketDistributor.sendToPlayersTrackingEntity(player, titleOf(player));
        }
    }
}
