package com.tac5studios.codextitlescrolls.deco;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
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
 * Plate styles: a template plus its layer colours, one file each in config/titlescrolls/plates/<id>.json.
 * The first start writes one starter style per template. Reloaded with /titlescroll reload.
 */
public final class PlateStyles {

    /** @param colors colour per layer; layers left out use the template's own colour */
    public record Style(String template, Map<String, Paint> colors) {
        public JsonObject toJson() {
            JsonObject o = new JsonObject();
            o.addProperty("template", template);
            o.add("colors", Look.paints(colors));
            return o;
        }

        public static Style fromJson(JsonObject o) {
            return new Style(o.get("template").getAsString(), Look.paints(o.getAsJsonObject("colors")));
        }
    }

    static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static volatile Map<String, Style> styles = Map.of();

    private PlateStyles() {}

    public static Path folder() {
        return FMLPaths.CONFIGDIR.get().resolve(TitleScrolls.MOD_ID).resolve("plates");
    }

    public static Path fileFor(String id) {
        return folder().resolve(id + ".json");
    }

    public static boolean validId(String id) {
        return id.matches("[a-z0-9_.-]+") && !id.startsWith(".");
    }

    public static Map<String, Style> all() {
        return styles;
    }

    public static Style get(String id) {
        return id == null ? null : styles.get(id);
    }

    public static void load() {
        Path root = folder();
        Map<String, Style> map = new LinkedHashMap<>();
        try {
            if (!Files.exists(root)) writeStarters(root);
            List<Path> files = new ArrayList<>();
            try (Stream<Path> s = Files.list(root)) {
                s.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().forEach(files::add);
            }
            for (Path f : files) {
                String id = f.getFileName().toString().replaceAll("\\.json$", "");
                try {
                    Style st = Style.fromJson(JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject());
                    if (!DecoIndex.plates().containsKey(st.template())) {
                        TitleScrolls.LOGGER.warn("[TitleScrolls] Plate style {} uses an unknown template \"{}\".", id, st.template());
                    }
                    map.put(id, st);
                } catch (Exception e) {
                    TitleScrolls.LOGGER.error("[TitleScrolls] Plate style file plates/{} has a problem: {}", f.getFileName(), e.getMessage());
                }
            }
        } catch (IOException e) {
            TitleScrolls.LOGGER.error("[TitleScrolls] Could not read {}: {}", root, e.toString());
        }
        styles = Collections.unmodifiableMap(map);
        TitleScrolls.LOGGER.info("[TitleScrolls] Loaded {} plate style(s).", map.size());
    }

    private static void writeStarters(Path root) throws IOException {
        Files.createDirectories(root);
        for (DecoIndex.Art art : DecoIndex.plates().values()) {
            save(art.name(), new Style(art.name(), art.defaults()));
        }
    }

    public static void save(String id, Style style) throws IOException {
        Files.createDirectories(folder());
        Files.writeString(fileFor(id), PRETTY.toJson(style.toJson()) + "\n", StandardCharsets.UTF_8);
    }

    public static void delete(String id) throws IOException {
        Files.deleteIfExists(fileFor(id));
    }
}
