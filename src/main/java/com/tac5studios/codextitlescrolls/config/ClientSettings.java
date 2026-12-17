package com.tac5studios.codextitlescrolls.config;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;

/** config/titlescrolls-client.toml: each player's own choices. */
public final class ClientSettings {

    public static final ModConfigSpec SPEC;
    public static final BooleanValue SHOW_TITLES, SHOW_PLATES, ANIMATE_TITLES;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        SHOW_TITLES = b.comment("Show other players' titles on them.").define("show_titles", true);
        SHOW_PLATES = b.comment("Show plates behind titles. Off: the plain dark box.").define("show_plates", true);
        ANIMATE_TITLES = b.comment("Moving colours on animated titles. Off: still colours.").define("animate_titles", true);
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
}
