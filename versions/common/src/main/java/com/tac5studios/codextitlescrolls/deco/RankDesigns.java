package com.tac5studios.codextitlescrolls.deco;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tac5studios.codextitlescrolls.TitleScrolls;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Rank tag designs for Elements: Nexus ranks, one file each in config/titlescrolls/ranks/<rank>.json:
 * {"display": "&6[VIP]", "plate": "gold", "icons": {...}}. Reloaded with /titlescroll reload.
 */
public final class RankDesigns {

    public record Design(String display, String plate, Map<String, Map<String, Paint>> icons) {
        public JsonObject toJson() {
            JsonObject o = new JsonObject();
            o.addProperty("display", display);
            if (!plate.isEmpty()) o.addProperty("plate", plate);
            if (!icons.isEmpty()) o.add("icons", Look.iconsJson(icons));
            return o;
        }

        public static Design fromJson(JsonObject o) {
            return new Design(o.get("display").getAsString(), o.has("plate") ? o.get("plate").getAsString() : "",
                    o.has("icons") ? Look.icons(o.getAsJsonObject("icons")) : Map.of());
        }

        public Look look() {
            PlateStyles.Style st = PlateStyles.get(plate);
            return new Look(display, st == null ? "" : st.template(), st == null ? Map.of() : st.colors(), icons, null);
        }
    }

    private static volatile Map<String, Design> designs = Map.of();

    private RankDesigns() {}

    public static Path folder() {
        return FMLPaths.CONFIGDIR.get().resolve(TitleScrolls.MOD_ID).resolve("ranks");
    }

    public static Path fileFor(String rank) {
        return folder().resolve(rank + ".json");
    }

    public static Map<String, Design> all() {
        return designs;
    }

    public static Design get(String rank) {
        return rank == null || rank.isEmpty() ? null : designs.get(rank);
    }

    public static void load() {
        Map<String, Design> map = new LinkedHashMap<>();
        Path root = folder();
        if (Files.isDirectory(root)) {
            List<Path> files = new ArrayList<>();
            try (Stream<Path> s = Files.list(root)) {
                s.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().forEach(files::add);
            } catch (IOException e) {
                TitleScrolls.LOGGER.error("[TitleScrolls] Could not read {}: {}", root, e.toString());
            }
            for (Path f : files) {
                try {
                    map.put(f.getFileName().toString().replaceAll("\\.json$", ""),
                            Design.fromJson(JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject()));
                } catch (Exception e) {
                    TitleScrolls.LOGGER.error("[TitleScrolls] Rank design ranks/{} has a problem: {}", f.getFileName(), e.getMessage());
                }
            }
        }
        designs = Collections.unmodifiableMap(map);
    }

    public static void save(String rank, Design d) throws IOException {
        Files.createDirectories(folder());
        Files.writeString(fileFor(rank), PlateStyles.PRETTY.toJson(d.toJson()) + "\n", StandardCharsets.UTF_8);
    }

    public static void delete(String rank) throws IOException {
        Files.deleteIfExists(fileFor(rank));
    }
}
