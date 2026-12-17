package com.tac5studios.codextitlescrolls.deco;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Moving colours for a title's text on the nametag.
 * wave = the colours slide across the text, cycle = the whole text steps through them, pulse = fades between them.
 */
public record Animation(String type, List<Integer> colors, double speed) {

    public static final List<String> TYPES = List.of("wave", "cycle", "pulse");

    public static final Codec<Animation> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("type").forGetter(Animation::type),
            Codec.STRING.listOf().fieldOf("colors").forGetter(a -> a.colors.stream().map(Paint::hex).toList()),
            Codec.DOUBLE.optionalFieldOf("speed", 3.0).forGetter(Animation::speed)
    ).apply(i, (t, c, s) -> new Animation(t, Paint.of(c).stops(), s)));

    public Animation {
        type = TYPES.contains(type.toLowerCase(Locale.ROOT)) ? type.toLowerCase(Locale.ROOT) : "wave";
        colors = List.copyOf(colors);
        speed = speed <= 0 ? 3.0 : speed;
    }

    public boolean valid() {
        return colors.size() >= 2;
    }

    /**
     * The colour of character i of n at time t (seconds). Each colour list loops back to its first colour,
     * so the movement has no jump.
     */
    public int colorAt(int i, int n, double t) {
        double phase = (t / speed) % 1.0;
        return switch (type) {
            case "cycle" -> loop(phase);
            case "pulse" -> Paint.lerp(colors.get(0), colors.get(1), 0.5 - 0.5 * Math.cos(phase * Math.PI * 2));
            default -> loop(((n <= 1 ? 0 : i / (double) n) - phase + 1.0) % 1.0);
        };
    }

    private int loop(double f) {
        double t = f * colors.size();
        int a = (int) t % colors.size();
        return Paint.lerp(colors.get(a), colors.get((a + 1) % colors.size()), t - Math.floor(t));
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("type", type);
        JsonArray c = new JsonArray();
        for (int x : colors) c.add(Paint.hex(x));
        o.add("colors", c);
        o.addProperty("speed", speed);
        return o;
    }

    public static Animation fromJson(JsonElement e) {
        try {
            if (e == null || !e.isJsonObject()) return null;
            JsonObject o = e.getAsJsonObject();
            List<String> c = new ArrayList<>();
            for (JsonElement x : o.getAsJsonArray("colors")) c.add(x.getAsString());
            double s = o.has("speed") ? o.get("speed").getAsDouble() : 3.0;
            Animation a = new Animation(o.get("type").getAsString(), Paint.of(c).stops(), s);
            return a.valid() ? a : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }
}
