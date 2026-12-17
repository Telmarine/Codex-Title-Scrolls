package com.tac5studios.codextitlescrolls.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tac5studios.codextitlescrolls.deco.Animation;
import com.tac5studios.codextitlescrolls.deco.Paint;

import java.util.Map;
import java.util.Optional;

/**
 * One title, as defined by a server owner's own JSON file at
 * config/titlescrolls/titles/<id>.json. The mod ships with ZERO of these baked
 * in — every field here is content, not code. See docs/example_title.json.txt
 * for a fully-commented example of the file format.
 *
 * <p>Fields:
 *   display     - the exact text shown in chat/GUI, color codes allowed with
 *                 "&" (e.g. "&6Kitsune", "&#FFD700Kitsune") and icons as ":name:"
 *                 (e.g. ":fox: &6Kitsune"). Required.
 *   rarity      - freeform label ("common"/"uncommon"/"rare"/whatever a
 *                 server wants) - purely cosmetic/informational right now,
 *                 shown once a title is unlocked. Defaults to "common".
 *   flavor_text - a short line shown under the title once unlocked. Optional,
 *                 defaults to blank.
 *   chat_color  - color of the player's chat messages while this title is worn,
 *                 e.g. "&b" or "&#FFD700". Optional, defaults to blank (no change).
 *                 Read by chat mods (Elements: Nexus reads it as chatColor()).
 *                 Server side only: never sent to the /title menu.
 *   plate       - id of a plate style in config/titlescrolls/plates/. Optional, blank = no plate.
 *   icons       - colours of the icons in display: {"crown": {"main": "#FFD700", "second": ["#FF0000", "#0000FF"]}}.
 *                 Optional; icons and layers left out keep their own colours.
 *   animation   - moving colours on the nametag: {"type": "wave", "colors": ["#FF0000", "#FFFF00"], "speed": 3}.
 *                 Optional.
 */
public record TitleDefinition(String display, String rarity, String flavorText, String chatColor,
                              String plate, Map<String, Map<String, Paint>> icons, Optional<Animation> animation) {

    public TitleDefinition(String display, String rarity, String flavorText, String chatColor) {
        this(display, rarity, flavorText, chatColor, "", Map.of(), Optional.empty());
    }

    public static final Codec<Map<String, Map<String, Paint>>> ICONS =
            Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(Codec.STRING, Paint.CODEC));

    public static final Codec<TitleDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("display").forGetter(TitleDefinition::display),
            Codec.STRING.optionalFieldOf("rarity", "common").forGetter(TitleDefinition::rarity),
            Codec.STRING.optionalFieldOf("flavor_text", "").forGetter(TitleDefinition::flavorText),
            Codec.STRING.optionalFieldOf("chat_color", "").forGetter(TitleDefinition::chatColor),
            Codec.STRING.optionalFieldOf("plate", "").forGetter(TitleDefinition::plate),
            ICONS.optionalFieldOf("icons", Map.of()).forGetter(TitleDefinition::icons),
            Animation.CODEC.optionalFieldOf("animation").forGetter(TitleDefinition::animation)
    ).apply(instance, TitleDefinition::new));
}
