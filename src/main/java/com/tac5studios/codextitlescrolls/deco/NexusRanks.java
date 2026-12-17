package com.tac5studios.codextitlescrolls.deco;

import com.tac5studios.codextitlescrolls.TitleScrolls;
import net.neoforged.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Reads ranks from Elements: Nexus by reflection, so Title Scrolls never needs Nexus to load.
 * Rank tags are only drawn on nametags when Nexus hands them over (Nexus versions that leave
 * designed ranks off their own nametag); the designer works with any Nexus version.
 */
public final class NexusRanks {

    private static boolean tried;
    private static Method names, rank, rankOf;
    private static Field prefix, color;
    private static Method handsOver;

    private NexusRanks() {}

    private static synchronized boolean setup() {
        if (tried) return names != null;
        tried = true;
        if (!ModList.get().isLoaded("elements_nexus")) return false;
        try {
            Class<?> ranks = Class.forName("com.tac5studios.elementsnexus.ranks.Ranks");
            Class<?> r = Class.forName("com.tac5studios.elementsnexus.ranks.Rank");
            names = ranks.getMethod("names");
            rank = ranks.getMethod("rank", String.class);
            rankOf = ranks.getMethod("rankOf", UUID.class);
            prefix = r.getField("prefix");
            color = r.getField("color");
            try {
                handsOver = Class.forName("com.tac5studios.elementsnexus.chat.TitleHook").getMethod("handsOverRankTags");
            } catch (ReflectiveOperationException older) {
                handsOver = null;
            }
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            TitleScrolls.LOGGER.warn("[TitleScrolls] Elements: Nexus found, but its ranks can't be read: {}", e.toString());
            names = null;
            return false;
        }
    }

    public static boolean available() {
        return setup();
    }

    /** True when Nexus leaves designed ranks off its own nametag, so Title Scrolls can draw them. */
    public static boolean handsOver() {
        if (!setup() || handsOver == null) return false;
        try {
            return (boolean) handsOver.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    /** One Nexus rank: its name, chat prefix and colour (both with & codes). */
    public record Info(String name, String prefix, String color) {}

    public static List<Info> all() {
        List<Info> out = new ArrayList<>();
        if (!setup()) return out;
        try {
            for (Object n : (List<?>) names.invoke(null)) {
                String name = String.valueOf(n);
                Object r = rank.invoke(null, name);
                out.add(new Info(name, r == null ? "" : String.valueOf(prefix.get(r)), r == null ? "" : String.valueOf(color.get(r))));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            TitleScrolls.LOGGER.warn("[TitleScrolls] Could not list Nexus ranks: {}", e.toString());
        }
        return out;
    }

    /** The player's Nexus rank, or "" when Nexus isn't there. */
    public static String rankOf(UUID player) {
        if (!setup()) return "";
        try {
            Object r = rankOf.invoke(null, player);
            return r == null ? "" : String.valueOf(r);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return "";
        }
    }
}
