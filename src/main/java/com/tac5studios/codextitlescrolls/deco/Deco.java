package com.tac5studios.codextitlescrolls.deco;

import com.tac5studios.codextitlescrolls.util.ColorCodes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.Map;

/**
 * Turns titles into text: ":name:" icons in their colours, and (on the client, which knows text widths)
 * the plate behind them. Plates and icons are glyphs of the titlescrolls:deco font, one glyph per
 * 1-pixel column per colour layer, so each column can take its own colour (gradients) and the result
 * draws anywhere normal text does.
 */
public final class Deco {

    /** The decoration font (assets/titlescrolls/font/deco.json). */
    public static final net.minecraft.resources.ResourceLocation FONT =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("titlescrolls", "deco");
    /** The same glyphs with plates 9 pixels tall, so a plate fits one chat line (font/deco_chat.json). */
    public static final net.minecraft.resources.ResourceLocation CHAT_FONT =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("titlescrolls", "deco_chat");

    /** Gap after an icon, like the gap after a letter. */
    private static final int ICON_GAP = 1;
    /** Plate end caps are 8 columns; the text starts 2 columns after the left cap. */
    private static final int CAP = 8, TILE = 16, MARGIN = 2;

    private Deco() {}

    /** The title text with its colour codes and its icons. */
    public static MutableComponent text(String display, Map<String, Map<String, Paint>> icons) {
        return ColorCodes.translate(display, name -> {
            DecoIndex.Art art = DecoIndex.icons().get(name);
            return art == null ? null : icon(art, icons.getOrDefault(name, Map.of()));
        });
    }

    public static MutableComponent text(Look look) {
        return text(look.display(), look.icons());
    }

    /** The text with its ":icon:" names taken out (colour codes stay), for plain-text placeholders. */
    public static String withoutIcons(String display) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(":([a-z0-9_]+):").matcher(display);
        StringBuilder out = new StringBuilder();
        while (m.find()) m.appendReplacement(out, DecoIndex.icons().containsKey(m.group(1)) ? "" : java.util.regex.Matcher.quoteReplacement(m.group()));
        m.appendTail(out);
        return out.toString().trim();
    }

    /** One icon, 9 columns plus a 1-column gap. */
    public static MutableComponent icon(DecoIndex.Art art, Map<String, Paint> colors) {
        Run run = new Run(false);
        int w = art.width();
        for (int x = 0; x < w; x++) run.column(art, x, x, w, colors);
        run.advance(ICON_GAP);
        return run.done();
    }

    public static MutableComponent icon(String name, Map<String, Paint> colors) {
        DecoIndex.Art art = DecoIndex.icons().get(name);
        return art == null ? Component.empty() : icon(art, colors);
    }

    /** Width of the plate around text of this width. */
    public static int plateWidth(int innerWidth) {
        return CAP * 2 + innerWidth + MARGIN * 2;
    }

    /**
     * The plate with the text on it. The text keeps its own colours; it starts 2 columns after the left cap.
     * Returns the text alone when the template doesn't exist.
     */
    public static MutableComponent plate(String template, Map<String, Paint> colors, Component inner, int innerWidth) {
        return plate(template, colors, inner, innerWidth, false);
    }

    /** Same, with chat = true for the chat-sized plate (one chat line tall). */
    public static MutableComponent plate(String template, Map<String, Paint> colors, Component inner, int innerWidth, boolean chat) {
        DecoIndex.Art art = DecoIndex.plates().get(template);
        if (art == null || art.width() != CAP * 2 + TILE) return Component.empty().append(inner);
        int total = plateWidth(innerWidth);
        Run run = new Run(chat);
        for (int x = 0; x < total; x++) {
            int src;
            if (x < CAP) src = x;
            else if (x >= total - CAP) src = CAP + TILE + (x - (total - CAP));
            else src = CAP + ((x - CAP) % TILE);
            run.column(art, src, x, total, colors);
        }
        run.advance(-(total - CAP - MARGIN));
        run.flush();
        run.out.append(inner);
        run.advance(total - CAP - MARGIN - innerWidth);
        return run.done();
    }

    /** Start of the chat plate marker: an empty piece of text whose insertion holds the plate as JSON. */
    public static final String CHAT_MARK = "titlescrolls:plate:";

    /**
     * Text for chat with its plate attached. The server doesn't know text widths, so the plate itself is
     * drawn by Title Scrolls on each player's game (ClientChat), which finds the marker in front of the
     * text. Without Title Scrolls on the game, the marker is empty and the text shows as it is.
     */
    public static MutableComponent chatText(Look look, MutableComponent text) {
        if (look.plate().isEmpty()) return text;
        com.google.gson.JsonObject o = new com.google.gson.JsonObject();
        o.addProperty("t", look.plate());
        o.add("c", Look.paints(look.plateColors()));
        return Component.empty()
                .append(Component.literal("").setStyle(Style.EMPTY.withInsertion(CHAT_MARK + o)))
                .append(text);
    }

    /** Builds glyph text, merging neighbouring glyphs of the same colour into one piece. */
    private static final class Run {
        final MutableComponent out = Component.empty();
        final StringBuilder piece = new StringBuilder();
        final boolean chat;
        int color = -1;
        int pending;

        Run(boolean chat) {
            this.chat = chat;
        }

        void column(DecoIndex.Art art, int src, int x, int w, Map<String, Paint> colors) {
            for (DecoIndex.Glyph g : art.columns().get(src)) {
                int rgb = 0xFFFFFF;
                if (!DecoIndex.FIXED.equals(g.layer())) {
                    Paint p = colors.get(g.layer());
                    if (p == null) p = art.defaults().get(g.layer());
                    if (p != null) rgb = p.at(x, w);
                }
                glyph(g.glyph(), rgb);
                if (g.highlight() != 0) glyph(g.highlight(), 0xFFFFFF);
            }
            advance(1);
        }

        /** A 1-column glyph moves 2 (its width + the gap), so step back over it. */
        void glyph(char c, int rgb) {
            spaces();
            if (rgb != color) {
                flush();
                color = rgb;
            }
            piece.append(c);
            pending -= 2;
        }

        void advance(int n) {
            pending += n;
        }

        /** Writes the pending movement as space glyphs (they carry the current colour so pieces merge). */
        void spaces() {
            int n = pending;
            pending = 0;
            char base = DecoIndex.space();
            while (n != 0) {
                int step = Math.min(Math.abs(n), 255);
                for (int bit = 0; bit < 8; bit++) {
                    if ((step & (1 << bit)) != 0) piece.append((char) (base + (n < 0 ? bit : 8 + bit)));
                }
                n += n < 0 ? step : -step;
            }
        }

        void flush() {
            spaces();
            if (piece.isEmpty()) return;
            out.append(Component.literal(piece.toString()).setStyle(style(color < 0 ? 0xFFFFFF : color, chat)));
            piece.setLength(0);
        }

        MutableComponent done() {
            flush();
            return out;
        }
    }

    /** Glyph style: the decoration font in one colour, with no bold/italic carried over from around it. */
    public static Style style(int rgb) {
        return style(rgb, false);
    }

    /** Same in the chat-sized font. */
    public static Style style(int rgb, boolean chat) {
        return Style.EMPTY.withFont(chat ? CHAT_FONT : FONT).withColor(rgb).withBold(false).withItalic(false)
                .withUnderlined(false).withStrikethrough(false).withObfuscated(false);
    }
}
