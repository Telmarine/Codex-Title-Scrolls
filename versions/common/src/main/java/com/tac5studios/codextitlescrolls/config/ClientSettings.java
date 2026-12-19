package com.tac5studios.codextitlescrolls.config;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;

/** config/titlescrolls-client.toml: each player's own choices. */
public final class ClientSettings {

    public static final ModConfigSpec SPEC;
    public static final BooleanValue SHOW_TITLES, SHOW_PLATES, ANIMATE_TITLES, DESIGNER_BACKGROUND, DESIGNER_STARS;
    public static final ConfigValue<String> DESIGNER_TOP, DESIGNER_BOTTOM, DESIGNER_BORDER;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        SHOW_TITLES = b.comment("Show other players' titles on them.").define("show_titles", true);
        SHOW_PLATES = b.comment("Show plates behind titles. Off: the plain dark box.").define("show_plates", true);
        ANIMATE_TITLES = b.comment("Moving colours on animated titles. Off: still colours.").define("animate_titles", true);
        b.push("designer");
        DESIGNER_BACKGROUND = b.comment("Draw the night sky panel behind the designer. Off: the plain blurred world.").define("background", true);
        DESIGNER_STARS = b.comment("Stars on the designer panel.").define("stars", true);
        DESIGNER_TOP = b.comment("Panel colour at the top (hex).").define("top_color", "#0C1222");
        DESIGNER_BOTTOM = b.comment("Panel colour at the bottom (hex).").define("bottom_color", "#12202C");
        DESIGNER_BORDER = b.comment("Panel border colour (hex).").define("border_color", "#2FC4B2");
        b.pop();
        SPEC = b.build();
    }

    private ClientSettings() {}

    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, SPEC, "titlescrolls-client.toml");
    }

    public static boolean showPlates() {
        try {
            return SHOW_PLATES.get();
        } catch (IllegalStateException notLoaded) {
            return true;
        }
    }

    public static boolean animateTitles() {
        try {
            return ANIMATE_TITLES.get();
        } catch (IllegalStateException notLoaded) {
            return true;
        }
    }

    public static boolean showTitles() {
        try {
            return SHOW_TITLES.get();
        } catch (IllegalStateException notLoaded) {
            return true;
        }
    }

    public static boolean designerBackground() {
        try {
            return DESIGNER_BACKGROUND.get();
        } catch (IllegalStateException notLoaded) {
            return true;
        }
    }

    public static boolean designerStars() {
        try {
            return DESIGNER_STARS.get();
        } catch (IllegalStateException notLoaded) {
            return true;
        }
    }

    /** A hex colour setting as 0xRRGGBB, or the fallback when it's missing or not a colour. */
    public static int color(ConfigValue<String> value, int fallback) {
        try {
            String v = value.get().trim();
            if (v.startsWith("#")) v = v.substring(1);
            return v.length() == 6 ? Integer.parseInt(v, 16) : fallback;
        } catch (IllegalStateException | NumberFormatException bad) {
            return fallback;
        }
    }
}
