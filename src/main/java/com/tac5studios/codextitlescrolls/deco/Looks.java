package com.tac5studios.codextitlescrolls.deco;

import com.tac5studios.codextitlescrolls.config.Feature;
import com.tac5studios.codextitlescrolls.config.Features;
import com.tac5studios.codextitlescrolls.data.TitleDefinition;

import java.util.Map;

/** Builds the {@link Look} of a title, with its plate style looked up and the feature switches applied. */
public final class Looks {

    private Looks() {}

    public static Look title(TitleDefinition def) {
        String template = "";
        Map<String, Paint> colors = Map.of();
        if (Features.on(Feature.PLATES)) {
            PlateStyles.Style st = PlateStyles.get(def.plate());
            if (st != null && DecoIndex.plates().containsKey(st.template())) {
                template = st.template();
                colors = st.colors();
            }
        }
        Animation anim = Features.on(Feature.ANIMATED_TITLES) ? def.animation().filter(Animation::valid).orElse(null) : null;
        return new Look(def.display(), template, colors, def.icons(), anim);
    }

    public static Look rank(RankDesigns.Design d) {
        Look l = d.look();
        return Features.on(Feature.PLATES) ? l : new Look(l.display(), "", Map.of(), l.icons(), null);
    }
}
