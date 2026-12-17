package com.tac5studios.codextitlescrolls.util;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.util.function.Function;

/**
 * & colour codes: the 16 colours, &l &o &n &m &k &r, and hex colours as &#RRGGBB or &x&R&R&G&G&B&B
 * (§ works in place of &). Format codes after a colour keep that colour.
 */
public final class ColorCodes {

    private ColorCodes() {}

    public static MutableComponent translate(String legacyText) {
        return translate(legacyText, null);
    }

    /**
     * Same as {@link #translate(String)}, and ":name:" is handed to {@code tokens}: what it returns goes in
     * that spot (the colour codes carry on after it), null leaves the text as typed.
     */
    public static MutableComponent translate(String text, Function<String, Component> tokens) {
        MutableComponent result = Component.empty();
        StringBuilder current = new StringBuilder();
        Style style = Style.EMPTY;

        int n = text.length();
        for (int i = 0; i < n; i++) {
            char c = text.charAt(i);
            if ((c == '&' || c == '§') && i + 1 < n) {
                int hexEnd = hexEnd(text, i);
                if (hexEnd > 0) {
                    flush(result, current, style);
                    style = Style.EMPTY.withColor(TextColor.fromRgb(hexValue(text, i)));
                    i = hexEnd - 1;
                    continue;
                }
                ChatFormatting formatting = ChatFormatting.getByCode(Character.toLowerCase(text.charAt(i + 1)));
                if (formatting != null) {
                    flush(result, current, style);
                    if (formatting == ChatFormatting.RESET) style = Style.EMPTY;
                    else if (isColor(formatting)) style = Style.EMPTY.withColor(formatting);
                    else style = applyFormatting(style, formatting);
                    i++;
                    continue;
                }
            }
            if (c == ':' && tokens != null) {
                int end = text.indexOf(':', i + 1);
                if (end > i + 1 && end - i <= 33) {
                    String name = text.substring(i + 1, end);
                    if (name.matches("[a-z0-9_]+")) {
                        Component token = tokens.apply(name);
                        if (token != null) {
                            flush(result, current, style);
                            result.append(token);
                            i = end;
                            continue;
                        }
                    }
                }
            }
            current.append(c);
        }
        flush(result, current, style);
        return result;
    }

    private static void flush(MutableComponent result, StringBuilder current, Style style) {
        if (current.isEmpty()) return;
        result.append(Component.literal(current.toString()).setStyle(style));
        current.setLength(0);
    }

    /** End index of a hex code starting at i (&#RRGGBB or &x&R&R&G&G&B&B), or -1. */
    private static int hexEnd(String s, int i) {
        char next = s.length() > i + 1 ? s.charAt(i + 1) : 0;
        if (next == '#' && i + 8 <= s.length() && s.substring(i + 2, i + 8).matches("[0-9A-Fa-f]{6}")) return i + 8;
        if ((next == 'x' || next == 'X') && i + 14 <= s.length()) {
            for (int k = 0; k < 6; k++) {
                char amp = s.charAt(i + 2 + k * 2);
                char d = s.charAt(i + 3 + k * 2);
                if ((amp != '&' && amp != '§') || Character.digit(d, 16) < 0) return -1;
            }
            return i + 14;
        }
        return -1;
    }

    private static int hexValue(String s, int i) {
        if (s.charAt(i + 1) == '#') return Integer.parseInt(s.substring(i + 2, i + 8), 16);
        StringBuilder h = new StringBuilder();
        for (int k = 0; k < 6; k++) h.append(s.charAt(i + 3 + k * 2));
        return Integer.parseInt(h.toString(), 16);
    }

    /** The text with every colour/format code and ":icon:" left out, e.g. for plain-text chat placeholders. */
    public static String strip(String text) {
        return translate(text, name -> com.tac5studios.codextitlescrolls.deco.DecoIndex.icons().containsKey(name)
                ? Component.empty() : null).getString();
    }

    /** The 16 colors come first in ChatFormatting, black to white. */
    public static boolean isColor(ChatFormatting formatting) {
        return formatting.ordinal() <= ChatFormatting.WHITE.ordinal();
    }

    /** {@code &} plus the code for a color name like "dark_red", or null when it isn't a color name. */
    public static String namedColor(String name) {
        for (ChatFormatting f : ChatFormatting.values()) {
            if (isColor(f) && f.name().equalsIgnoreCase(name)) return "&" + "0123456789abcdef".charAt(f.ordinal());
        }
        return null;
    }

    private static Style applyFormatting(Style style, ChatFormatting formatting) {
        return switch (formatting) {
            case BOLD -> style.withBold(true);
            case ITALIC -> style.withItalic(true);
            case UNDERLINE -> style.withUnderlined(true);
            case STRIKETHROUGH -> style.withStrikethrough(true);
            case OBFUSCATED -> style.withObfuscated(true);
            default -> style;
        };
    }
}
