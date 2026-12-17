package com.tac5studios.codextitlescrolls.deco;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One colour layer's paint: a single colour ("#RRGGBB") or a gradient (2 or more colours,
 * left to right across whatever it paints).
 */
public record Paint(List<Integer> stops) {

    public static final Codec<Paint> CODEC = Codec.either(Codec.STRING, Codec.STRING.listOf()).comapFlatMap(
            e -> {
                List<String> list = e.map(List::of, l -> l);
                try {
                    return DataResult.success(of(list));
                } catch (IllegalArgumentException ex) {
                    return DataResult.error(ex::getMessage);
                }
            },
            p -> p.stops.size() == 1 ? Either.left(hex(p.stops.getFirst())) : Either.right(p.stops.stream().map(Paint::hex).toList()));

    public Paint {
        stops = List.copyOf(stops);
        if (stops.isEmpty()) throw new IllegalArgumentException("a colour needs at least one #RRGGBB");
    }

    public static Paint of(List<String> hexes) {
        List<Integer> out = new ArrayList<>();
        for (String h : hexes) out.add(parseHex(h));
        return new Paint(out);
    }

    public static int parseHex(String h) {
        String s = h.trim();
        if (s.startsWith("#")) s = s.substring(1);
        if (!s.matches("[0-9A-Fa-f]{6}")) throw new IllegalArgumentException("not a #RRGGBB colour: " + h);
        return Integer.parseInt(s, 16);
    }

    public static String hex(int rgb) {
        return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }

    public boolean gradient() {
        return stops.size() > 1;
    }

    /** The colour at column x of something w columns wide. */
    public int at(int x, int w) {
        if (stops.size() == 1 || w <= 1) return stops.getFirst();
        double t = Math.max(0, Math.min(1, x / (double) (w - 1))) * (stops.size() - 1);
        int i = Math.min((int) t, stops.size() - 2);
        return lerp(stops.get(i), stops.get(i + 1), t - i);
    }

    public static int lerp(int a, int b, double f) {
        int r = (int) Math.round(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * f);
        int g = (int) Math.round(((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * f);
        int bl = (int) Math.round((a & 255) + ((b & 255) - (a & 255)) * f);
        return (r << 16) | (g << 8) | bl;
    }

    public JsonElement toJson() {
        if (stops.size() == 1) return new JsonPrimitive(hex(stops.getFirst()));
        JsonArray a = new JsonArray();
        for (int c : stops) a.add(hex(c));
        return a;
    }

    /** Reads "#RRGGBB" or ["#..", "#.."]; null when it isn't a colour. */
    public static Paint fromJson(JsonElement e) {
        try {
            if (e == null || e.isJsonNull()) return null;
            if (e.isJsonPrimitive()) return of(List.of(e.getAsString()));
            if (e.isJsonArray()) {
                List<String> l = new ArrayList<>();
                for (JsonElement x : e.getAsJsonArray()) l.add(x.getAsString());
                return of(l);
            }
        } catch (RuntimeException ignored) {
            // not a colour
        }
        return null;
    }
}
