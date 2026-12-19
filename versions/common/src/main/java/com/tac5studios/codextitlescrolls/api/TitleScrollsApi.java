package com.tac5studios.codextitlescrolls.api;

import com.tac5studios.codextitlescrolls.TitleScrolls;
import com.tac5studios.codextitlescrolls.config.Feature;
import com.tac5studios.codextitlescrolls.config.Features;
import com.tac5studios.codextitlescrolls.deco.Deco;
import com.tac5studios.codextitlescrolls.deco.Looks;
import com.tac5studios.codextitlescrolls.deco.RankDesigns;
import com.tac5studios.codextitlescrolls.registry.ModAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * For chat and tab mods (Elements: Nexus reads these by reflection). Colours and icons, plus a marker
 * that lets Title Scrolls on each player's game draw the plate behind the text in chat.
 */
public final class TitleScrollsApi {

    private TitleScrollsApi() {}

    /** The player's active title as chat text, or null when they wear none. */
    @SuppressWarnings("unused") // called by Elements: Nexus through reflection
    public static Component chatTitle(ServerPlayer player) {
        return player.getData(ModAttachments.PLAYER_TITLES.get()).activeTitle()
                .flatMap(TitleScrolls.TITLE_REGISTRY::get)
                .map(def -> (Component) Deco.chatText(Looks.title(def), Deco.text(def.display(), def.icons())))
                .orElse(null);
    }

    /** True when this Nexus rank has a rank tag design and rank tags are on. */
    public static boolean hasRankDesign(String rank) {
        return Features.on(Feature.RANK_TAGS) && RankDesigns.get(rank) != null;
    }

    /** The rank's designed tag as chat text, or null when it has no design. */
    public static Component rankTag(String rank) {
        RankDesigns.Design d = hasRankDesign(rank) ? RankDesigns.get(rank) : null;
        return d == null ? null : Deco.chatText(Looks.rank(d), Deco.text(d.display(), d.icons()));
    }
}
