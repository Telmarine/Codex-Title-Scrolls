package com.tac5studios.codextitlescrolls.deco;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tac5studios.codextitlescrolls.TitleScrolls;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The plate templates and icons in the jar's decoration font (assets/titlescrolls/font/deco.json).
 * Each template or icon is a list of 1-pixel columns; each column holds one glyph per colour layer
 * (plus a white "highlight" glyph where that layer is lighter than its colour). Read on both sides.
 */
public final class DecoIndex {

    /** One glyph in a column: its layer, the glyph and the highlight glyph (0 = none). */
    public record Glyph(String layer, char glyph, char highlight) {}

    /** A plate template or an icon. */
    public record Art(String name, Map<String, Paint> defaults, List<List<Glyph>> columns, List<String> layers) {
        public int width() {
            return columns.size();
        }
    }

    public static final String FIXED = "fixed";
    /** Plate layer names, in the order the designer lists them. */
    public static final List<String> PLATE_LAYERS = List.of("frame", "fill", "accent", "trim");
    /** Icon layer names, in the order the designer lists them. */
    public static final List<String> ICON_LAYERS = List.of("main", "second", "detail");

    private static Map<String, Art> plates = Map.of();
    private static Map<String, Art> icons = Map.of();
    private static char space = '\uF800';
    private static boolean loaded;

    private DecoIndex() {}

    private static synchronized void load() {
        if (loaded) return;
        loaded = true;
        try (InputStream in = DecoIndex.class.getResourceAsStream("index.json")) {
            if (in == null) {
                TitleScrolls.LOGGER.error("[TitleScrolls] The decoration index is missing from the jar; plates and icons are off.");
                return;
            }
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            space = (char) root.get("space").getAsInt();
            plates = read(root.getAsJsonObject("plates"));
            icons = read(root.getAsJsonObject("icons"));
        } catch (Exception e) {
            TitleScrolls.LOGGER.error("[TitleScrolls] Could not read the decoration index: {}", e.toString());
        }
    }

    private static Map<String, Art> read(JsonObject obj) {
        Map<String, Art> out = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> e : obj.entrySet()) {
            JsonObject o = e.getValue().getAsJsonObject();
            Map<String, Paint> refs = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> r : o.getAsJsonObject("refs").entrySet()) {
                Paint p = Paint.fromJson(r.getValue());
                if (p != null) refs.put(r.getKey(), p);
            }
            List<List<Glyph>> cols = new ArrayList<>();
            Set<String> layers = new LinkedHashSet<>();
            for (JsonElement col : o.getAsJsonArray("columns")) {
                List<Glyph> glyphs = new ArrayList<>();
                for (JsonElement g : col.getAsJsonArray()) {
                    JsonArray a = g.getAsJsonArray();
                    String layer = a.get(0).getAsString();
                    glyphs.add(new Glyph(layer, (char) a.get(1).getAsInt(), (char) a.get(2).getAsInt()));
                    if (!FIXED.equals(layer)) layers.add(layer);
                }
                cols.add(List.copyOf(glyphs));
            }
            List<String> order = new ArrayList<>();
            for (String l : PLATE_LAYERS) if (layers.contains(l)) order.add(l);
            for (String l : ICON_LAYERS) if (layers.contains(l)) order.add(l);
            out.put(e.getKey(), new Art(e.getKey(), Collections.unmodifiableMap(refs), List.copyOf(cols), List.copyOf(order)));
        }
        return Collections.unmodifiableMap(out);
    }

    public static Map<String, Art> plates() {
        load();
        return plates;
    }

    public static Map<String, Art> icons() {
        load();
        return icons;
    }

    /** First space glyph: index 0-7 move back 1, 2, 4 ... 128 pixels, index 8-15 move forward the same. */
    public static char space() {
        load();
        return space;
    }
}
