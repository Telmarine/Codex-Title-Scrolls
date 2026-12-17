package com.tac5studios.codextitlescrolls.deco;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * How a title (or a rank tag) looks, with its plate style already looked up: the text, the plate
 * template and colours, the icon colours and the animation. Sent to clients as JSON.
 *
 * @param plate      plate template name, or "" for none
 * @param plateColors colour per plate layer (missing layers use the template's own colour)
 * @param icons      colour per layer, per icon name (missing icons/layers use their own colours)
 * @param animation  null for still colours
 */
public record Look(String display, String plate, Map<String, Paint> plateColors,
                   Map<String, Map<String, Paint>> icons, Animation animation) {

    public static final Look NONE = new Look("", "", Map.of(), Map.of(), null);

    public boolean empty() {
        return display.isEmpty();
    }

    public String toJson() {
        if (empty()) return "";
        JsonObject o = new JsonObject();
        o.addProperty("d", display);
        if (!plate.isEmpty()) {
            JsonObject p = new JsonObject();
            p.addProperty("t", plate);
            p.add("c", paints(plateColors));
            o.add("p", p);
        }
        if (!icons.isEmpty()) o.add("i", iconsJson(icons));
        if (animation != null) o.add("a", animation.toJson());
        return o.toString();
    }

    public static Look fromJson(String json) {
        if (json == null || json.isEmpty()) return NONE;
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            String plate = "";
            Map<String, Paint> pc = Map.of();
            if (o.has("p")) {
                JsonObject p = o.getAsJsonObject("p");
                plate = p.get("t").getAsString();
                pc = paints(p.getAsJsonObject("c"));
            }
            return new Look(o.get("d").getAsString(), plate, pc,
                    o.has("i") ? icons(o.getAsJsonObject("i")) : Map.of(), Animation.fromJson(o.get("a")));
        } catch (RuntimeException e) {
            return NONE;
        }
    }

    public static JsonObject paints(Map<String, Paint> map) {
        JsonObject o = new JsonObject();
        map.forEach((k, v) -> o.add(k, v.toJson()));
        return o;
    }

    public static Map<String, Paint> paints(JsonObject o) {
        Map<String, Paint> out = new LinkedHashMap<>();
        if (o == null) return out;
        for (Map.Entry<String, JsonElement> e : o.entrySet()) {
            Paint p = Paint.fromJson(e.getValue());
            if (p != null) out.put(e.getKey(), p);
        }
        return out;
    }

    public static JsonObject iconsJson(Map<String, Map<String, Paint>> icons) {
        JsonObject o = new JsonObject();
        icons.forEach((k, v) -> o.add(k, paints(v)));
        return o;
    }

    public static Map<String, Map<String, Paint>> icons(JsonObject o) {
        Map<String, Map<String, Paint>> out = new LinkedHashMap<>();
        if (o == null) return out;
        for (Map.Entry<String, JsonElement> e : o.entrySet()) {
            if (e.getValue().isJsonObject()) out.put(e.getKey(), paints(e.getValue().getAsJsonObject()));
        }
        return out;
    }
}
