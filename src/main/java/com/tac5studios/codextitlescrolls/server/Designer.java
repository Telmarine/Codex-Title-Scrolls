package com.tac5studios.codextitlescrolls.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.tac5studios.codextitlescrolls.TitleScrolls;
import com.tac5studios.codextitlescrolls.config.Feature;
import com.tac5studios.codextitlescrolls.config.Features;
import com.tac5studios.codextitlescrolls.config.Settings;
import com.tac5studios.codextitlescrolls.data.TitleDefinition;
import com.tac5studios.codextitlescrolls.data.TitleStore;
import com.tac5studios.codextitlescrolls.deco.DecoIndex;
import com.tac5studios.codextitlescrolls.deco.NexusRanks;
import com.tac5studios.codextitlescrolls.deco.PlateStyles;
import com.tac5studios.codextitlescrolls.deco.RankDesigns;
import com.tac5studios.codextitlescrolls.network.DesignResultPayload;
import com.tac5studios.codextitlescrolls.network.OpenDesignerPayload;
import com.tac5studios.codextitlescrolls.network.SaveDesignPayload;
import com.tac5studios.codextitlescrolls.perms.Perm;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/** Server side of /titlescroll design: sends what the designer edits and saves what it sends back. */
public final class Designer {

    private Designer() {}

    public static void open(ServerPlayer player, String focus) {
        PacketDistributor.sendToPlayer(player, new OpenDesignerPayload(data(focus)));
    }

    /** Every title file, plate style, Nexus rank and rank design, as the designer reads them. */
    public static String data(String focus) {
        JsonObject o = new JsonObject();
        JsonObject titles = new JsonObject();
        TitleScrolls.TITLE_REGISTRY.getAll().forEach((id, def) -> {
            JsonElement file = readFile(TitleStore.fileFor(id));
            titles.add(id, file != null ? file : TitleDefinition.CODEC.encodeStart(JsonOps.INSTANCE, def).getOrThrow());
        });
        o.add("titles", titles);
        JsonObject plates = new JsonObject();
        PlateStyles.all().forEach((id, st) -> plates.add(id, st.toJson()));
        o.add("plates", plates);
        boolean nexus = Features.on(Feature.RANK_TAGS) && NexusRanks.available();
        o.addProperty("nexus", nexus);
        o.addProperty("handover", nexus && NexusRanks.handsOver());
        JsonArray ranks = new JsonArray();
        if (nexus) {
            for (NexusRanks.Info r : NexusRanks.all()) {
                JsonObject x = new JsonObject();
                x.addProperty("name", r.name());
                x.addProperty("prefix", r.prefix());
                x.addProperty("color", r.color());
                ranks.add(x);
            }
        }
        o.add("ranks", ranks);
        JsonObject designs = new JsonObject();
        RankDesigns.all().forEach((rank, d) -> designs.add(rank, d.toJson()));
        o.add("rankDesigns", designs);
        JsonArray rarities = new JsonArray();
        for (String r : Settings.RARITIES.get()) rarities.add(r);
        o.add("rarities", rarities);
        o.addProperty("focus", focus == null ? "" : focus);
        return o.toString();
    }

    private static JsonElement readFile(Path file) {
        try {
            return Files.exists(file) ? JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)) : null;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static JsonElement parse(String json) {
        if (json == null || json.isEmpty()) return null;
        try {
            return JsonParser.parseString(json);
        } catch (RuntimeException e) {
            return null;
        }
    }

    @SuppressWarnings("resource") // the server's levels stay open
    public static void save(ServerPlayer player, SaveDesignPayload p) {
        if (!Features.on(Feature.DESIGNER) || !Perm.has(player, Perm.DESIGN)) {
            reply(player, false, false, "You can't save designs.");
            return;
        }
        String kind = p.kind();
        String id = p.id();
        Path file;
        switch (kind) {
            case "title" -> {
                if (!TitleStore.validId(id)) {
                    reply(player, false, false, "Title ids use a-z, 0-9, _ - . (and one folder:name).");
                    return;
                }
                file = TitleStore.fileFor(id);
            }
            case "plate" -> {
                if (!PlateStyles.validId(id)) {
                    reply(player, false, false, "Plate style ids use a-z, 0-9, _ - .");
                    return;
                }
                file = PlateStyles.fileFor(id);
            }
            case "rank" -> {
                if (!id.matches("[a-z0-9_]{1,32}")) {
                    reply(player, false, false, "That isn't a Nexus rank name.");
                    return;
                }
                file = RankDesigns.fileFor(id);
            }
            default -> {
                return;
            }
        }

        JsonElement current = readFile(file);
        if (!p.force() && !Objects.equals(current, parse(p.base()))) {
            reply(player, false, true, "This was changed since you opened it. Save again to overwrite.");
            return;
        }

        try {
            if (p.json().isEmpty()) {
                Files.deleteIfExists(file);
            } else {
                JsonElement json = parse(p.json());
                if (json == null || !json.isJsonObject()) {
                    reply(player, false, false, "Nothing to save.");
                    return;
                }
                String problem = check(kind, json.getAsJsonObject());
                if (problem != null) {
                    reply(player, false, false, problem);
                    return;
                }
                Files.createDirectories(file.getParent());
                Files.writeString(file, PRETTY.toJson(json) + "\n", StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            reply(player, false, false, "Could not save: " + e.getMessage());
            return;
        }

        // Reload what changed; each reload sends titles on players again.
        switch (kind) {
            case "plate" -> {
                PlateStyles.load();
                TitleSync.resendAll(player.level().getServer());
            }
            case "rank" -> {
                RankDesigns.load();
                TitleSync.resendAll(player.level().getServer());
            }
            default -> TitleScrolls.TITLE_REGISTRY.load(player.level().getServer());
        }
        TitleScrolls.LOGGER.info("[TitleScrolls] {} {} {} {} in the designer.", player.getName().getString(),
                p.json().isEmpty() ? "deleted" : "saved", kind, id);
        reply(player, true, false, p.json().isEmpty() ? "Deleted." : "Saved.");
    }

    private static final com.google.gson.Gson PRETTY = new com.google.gson.GsonBuilder()
            .setPrettyPrinting().disableHtmlEscaping().create();

    /** What's wrong with the file, or null. */
    private static String check(String kind, JsonObject o) {
        try {
            switch (kind) {
                case "title" -> {
                    var r = TitleDefinition.CODEC.parse(JsonOps.INSTANCE, o);
                    if (r.error().isPresent()) return "Title problem: " + r.error().get().message();
                    if (o.get("display").getAsString().isBlank()) return "The title needs some text.";
                }
                case "plate" -> {
                    PlateStyles.Style st = PlateStyles.Style.fromJson(o);
                    if (!DecoIndex.plates().containsKey(st.template())) return "Unknown plate template " + st.template() + ".";
                }
                case "rank" -> {
                    RankDesigns.Design d = RankDesigns.Design.fromJson(o);
                    if (d.display().isBlank()) return "The rank tag needs some text.";
                }
                default -> {
                    return "Unknown kind.";
                }
            }
        } catch (RuntimeException e) {
            return "That file can't be read: " + e.getMessage();
        }
        return null;
    }

    private static void reply(ServerPlayer player, boolean ok, boolean conflict, String message) {
        PacketDistributor.sendToPlayer(player, new DesignResultPayload(ok, conflict, message, ok ? data("") : ""));
    }
}
