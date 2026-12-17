package com.tac5studios.codextitlescrolls.client;

import com.tac5studios.codextitlescrolls.deco.Animation;
import com.tac5studios.codextitlescrolls.deco.Deco;
import com.tac5studios.codextitlescrolls.deco.Look;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Client-side text for titles: animation colours and plates (plates need the text's width). */
public final class Render {

    private static final long START = System.nanoTime();

    private Render() {}

    /** The title text with icons; with its animation colours at this moment when animate is set. */
    public static MutableComponent text(Look look, boolean animate) {
        MutableComponent text = Deco.text(look);
        Animation a = look.animation();
        return animate && a != null && a.valid() ? animate(text, a, (System.nanoTime() - START) / 1e9) : text;
    }

    /** The text on the look's plate. */
    public static MutableComponent plate(Look look, Component inner) {
        return Deco.plate(look.plate(), look.plateColors(), inner, Minecraft.getInstance().font.width(inner));
    }

    /** Icon, plate and spacing glyphs are all private-use characters (U+E000 - U+F8FF). */
    private static boolean isDeco(String str) {
        return !str.isEmpty() && str.codePoints().allMatch(c -> c >= 0xE000 && c <= 0xF8FF);
    }

    /** Recolours every letter (not the icons) along the animation. */
    public static MutableComponent animate(Component text, Animation a, double seconds) {
        List<String> parts = new ArrayList<>();
        List<Style> styles = new ArrayList<>();
        int[] letters = {0};
        text.visit((style, str) -> {
            parts.add(str);
            styles.add(style);
            if (!isDeco(str)) letters[0] += str.codePointCount(0, str.length());
            return Optional.empty();
        }, Style.EMPTY);
        MutableComponent out = Component.empty();
        int i = 0;
        for (int k = 0; k < parts.size(); k++) {
            String str = parts.get(k);
            Style st = styles.get(k);
            if (isDeco(str)) {
                out.append(Component.literal(str).setStyle(st));
                continue;
            }
            for (int off = 0; off < str.length(); ) {
                int cp = str.codePointAt(off);
                out.append(Component.literal(new String(Character.toChars(cp))).setStyle(st.withColor(a.colorAt(i++, letters[0], seconds))));
                off += Character.charCount(cp);
            }
        }
        return out;
    }
}
