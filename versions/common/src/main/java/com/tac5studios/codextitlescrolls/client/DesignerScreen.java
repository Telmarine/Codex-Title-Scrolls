package com.tac5studios.codextitlescrolls.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tac5studios.codextitlescrolls.compat.V;
import com.tac5studios.codextitlescrolls.config.ClientSettings;
import com.tac5studios.codextitlescrolls.deco.Animation;
import com.tac5studios.codextitlescrolls.deco.Deco;
import com.tac5studios.codextitlescrolls.deco.DecoIndex;
import com.tac5studios.codextitlescrolls.deco.Look;
import com.tac5studios.codextitlescrolls.deco.Paint;
import com.tac5studios.codextitlescrolls.network.DesignResultPayload;
import com.tac5studios.codextitlescrolls.network.SaveDesignPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * /titlescroll design: titles, Elements: Nexus rank tags and plate styles.
 *
 * <p>Titles and rank tags: text (colour codes, hex colours, ":icon:"), a plate style, icon colours and
 * (titles) an animation. Plates tab: a template and its layer colours. Every colour layer is a list of
 * colour stops: one stop = a single colour, more = a left-to-right gradient. The selected stop is set
 * from the hex box, the hue/shade picker or the palette.
 *
 * <p>Drawn with fill and text only. Mouse input changed in 1.21.9, so each version's subclass passes
 * clicks and drags to {@link #click} and {@link #drag}.
 */
public abstract class DesignerScreen extends Screen {

    private enum Tab { TITLES, RANKS, PLATES }

    private static final int W = 320, H = 220, ROW = 11, LIST_ROWS = 15, MAX_STOPS = 6;
    private static final int[] PALETTE = {
            0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
            0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF,
            0xFFD700, 0xFF8A1F, 0xE0393B, 0xF48FB1, 0xA35BE0, 0x3FA9F5, 0x3FD0E8, 0x2ECC71,
            0x8A5A2B, 0x2A1A08, 0x101014, 0x3A0A0E, 0x0B2340, 0x0E2A12, 0x1E0E33, 0xF2EAD3};
    private static final Pattern TOKEN = Pattern.compile(":([a-z0-9_]+):");

    private JsonObject data;
    private Tab tab = Tab.TITLES;
    private String selected = "";
    private boolean isNew;
    private int scroll;
    private String status = "";
    private int statusColor = 0xFFAAAAAA;
    private boolean confirmDelete, forceSave;

    // what's being edited
    private JsonObject original = new JsonObject();
    private String base = "";
    private String text = "", rarity = "common", flavor = "", plate = "", template = "classic";
    private Map<String, Map<String, Paint>> icons = new LinkedHashMap<>();
    private Map<String, Paint> plateColors = new LinkedHashMap<>();
    private Animation anim;

    // colour editing: target = "plate", an icon name or "anim"
    private String target = "";
    private String layer = "";
    private int stop;
    private float hue, sat = 1, val = 1;

    private EditBox textBox, hexBox;
    /** True while the code writes the hex box, so its responder doesn't treat that as typing. */
    private boolean writingHex;
    private int left, top;

    protected DesignerScreen(String json) {
        super(Component.literal("Title Designer"));
        this.data = JsonParser.parseString(json).getAsJsonObject();
        String focus = data.get("focus").getAsString();
        if (!focus.isEmpty() && titles().has(focus)) select(focus);
        else if (!titles().isEmpty()) select(titles().keySet().iterator().next());
        else startNew();
    }

    // ------------------------------------------------------------------ data

    private JsonObject titles() {
        return data.getAsJsonObject("titles");
    }

    private JsonObject plates() {
        return data.getAsJsonObject("plates");
    }

    private JsonObject rankDesigns() {
        return data.getAsJsonObject("rankDesigns");
    }

    private boolean nexus() {
        return data.get("nexus").getAsBoolean();
    }

    private List<String> listItems() {
        List<String> out = new ArrayList<>();
        switch (tab) {
            case TITLES -> out.addAll(titles().keySet());
            case PLATES -> out.addAll(plates().keySet());
            case RANKS -> {
                for (JsonElement r : data.getAsJsonArray("ranks")) out.add(r.getAsJsonObject().get("name").getAsString());
            }
        }
        return out;
    }

    private JsonObject rankInfo(String rank) {
        for (JsonElement r : data.getAsJsonArray("ranks")) {
            if (r.getAsJsonObject().get("name").getAsString().equals(rank)) return r.getAsJsonObject();
        }
        return null;
    }

    private void select(String id) {
        selected = id;
        isNew = false;
        confirmDelete = false;
        forceSave = false;
        JsonObject o = switch (tab) {
            case TITLES -> titles().has(id) ? titles().getAsJsonObject(id) : null;
            case PLATES -> plates().has(id) ? plates().getAsJsonObject(id) : null;
            case RANKS -> rankDesigns().has(id) ? rankDesigns().getAsJsonObject(id) : null;
        };
        base = o == null ? "" : o.toString();
        load(o == null ? new JsonObject() : o.deepCopy());
        if (tab == Tab.RANKS && o == null) {
            JsonObject info = rankInfo(id);
            text = info == null ? id : info.get("prefix").getAsString().trim();
            if (text.isEmpty()) text = (info == null ? "" : info.get("color").getAsString()) + id;
        }
        pickTarget();
    }

    private void startNew() {
        selected = "";
        isNew = true;
        base = "";
        confirmDelete = false;
        forceSave = false;
        load(new JsonObject());
        if (tab == Tab.TITLES) text = "&fNew Title";
        pickTarget();
    }

    private void load(JsonObject o) {
        original = o;
        text = str(o, "display", "");
        rarity = str(o, "rarity", "common");
        flavor = str(o, "flavor_text", "");
        plate = str(o, "plate", "");
        template = str(o, "template", DecoIndex.plates().keySet().stream().findFirst().orElse("classic"));
        icons = o.has("icons") && o.get("icons").isJsonObject() ? Look.icons(o.getAsJsonObject("icons")) : new LinkedHashMap<>();
        plateColors = o.has("colors") && o.get("colors").isJsonObject() ? Look.paints(o.getAsJsonObject("colors")) : new LinkedHashMap<>();
        anim = Animation.fromJson(o.get("animation"));
    }

    private static String str(JsonObject o, String key, String def) {
        return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : def;
    }

    /** The file as it will be saved. Fields this screen doesn't edit (e.g. chat_color) are kept. */
    private JsonObject work() {
        JsonObject o = original.deepCopy();
        switch (tab) {
            case PLATES -> {
                o.addProperty("template", template);
                o.add("colors", Look.paints(plateColors));
            }
            case TITLES, RANKS -> {
                o.addProperty("display", text);
                if (tab == Tab.TITLES) {
                    o.addProperty("rarity", rarity);
                    if (flavor.isEmpty()) o.remove("flavor_text");
                    else o.addProperty("flavor_text", flavor);
                    if (anim == null) o.remove("animation");
                    else o.add("animation", anim.toJson());
                }
                if (plate.isEmpty()) o.remove("plate");
                else o.addProperty("plate", plate);
                Map<String, Map<String, Paint>> used = new LinkedHashMap<>();
                for (String name : iconsInText()) if (icons.containsKey(name)) used.put(name, icons.get(name));
                if (used.isEmpty()) o.remove("icons");
                else o.add("icons", Look.iconsJson(used));
            }
        }
        return o;
    }

    private List<String> iconsInText() {
        Set<String> out = new LinkedHashSet<>();
        Matcher m = TOKEN.matcher(text);
        while (m.find()) if (DecoIndex.icons().containsKey(m.group(1))) out.add(m.group(1));
        return new ArrayList<>(out);
    }

    // ------------------------------------------------------------------ colour targets

    private DecoIndex.Art targetArt() {
        if (tab == Tab.PLATES || "plate".equals(target)) return DecoIndex.plates().get(template);
        return DecoIndex.icons().get(target);
    }

    private List<String> targetLayers() {
        if ("anim".equals(target)) return List.of("colors");
        DecoIndex.Art art = targetArt();
        return art == null ? List.of() : art.layers();
    }

    private List<Integer> stops(String l) {
        if ("anim".equals(target)) return anim == null ? List.of() : anim.colors();
        Map<String, Paint> map = colorsOfTarget();
        Paint p = map == null ? null : map.get(l);
        if (p == null && targetArt() != null) p = targetArt().defaults().get(l);
        return p == null ? List.of(0xFFFFFF) : p.stops();
    }

    private Map<String, Paint> colorsOfTarget() {
        if (tab == Tab.PLATES) return plateColors;
        return icons.computeIfAbsent(target, k -> new LinkedHashMap<>());
    }

    private void setStops(String l, List<Integer> s) {
        if ("anim".equals(target)) {
            anim = new Animation(anim == null ? "wave" : anim.type(), s, anim == null ? 3 : anim.speed());
            return;
        }
        colorsOfTarget().put(l, new Paint(s));
    }

    private void pickTarget() {
        if (tab == Tab.PLATES) target = "plate";
        else {
            List<String> used = iconsInText();
            if (!used.contains(target) && !("anim".equals(target) && anim != null)) target = used.isEmpty() ? (anim != null ? "anim" : "") : used.getFirst();
        }
        List<String> layers = targetLayers();
        if (!layers.contains(layer)) layer = layers.isEmpty() ? "" : layers.getFirst();
        stop = 0;
        syncPicker();
    }

    private int currentColor() {
        List<Integer> s = stops(layer);
        return s.isEmpty() ? 0xFFFFFF : s.get(Math.min(stop, s.size() - 1));
    }

    private void setCurrentColor(int rgb) {
        if (layer.isEmpty()) return;
        List<Integer> s = new ArrayList<>(stops(layer));
        if (s.isEmpty()) return;
        s.set(Math.min(stop, s.size() - 1), rgb & 0xFFFFFF);
        setStops(layer, s);
        if (hexBox != null && !hexBox.isFocused()) showHex(rgb);
    }

    private void syncPicker() {
        int c = currentColor();
        float[] hsv = rgbToHsv(c);
        hue = hsv[0];
        sat = hsv[1];
        val = hsv[2];
        showHex(c);
    }

    private void showHex(int rgb) {
        if (hexBox == null) return;
        writingHex = true;
        try {
            hexBox.setValue(Paint.hex(rgb));
        } finally {
            writingHex = false;
        }
    }

    // ------------------------------------------------------------------ layout

    @Override
    protected void init() {
        left = (this.width - W) / 2;
        top = Math.max(2, (this.height - H) / 2);
        int rx = left + 90;

        addRenderableWidget(Button.builder(Component.literal("Titles"), b -> switchTab(Tab.TITLES))
                .bounds(left + 4, top + 4, 40, 16).build());
        if (nexus()) {
            addRenderableWidget(Button.builder(Component.literal("Ranks"), b -> switchTab(Tab.RANKS))
                    .bounds(left + 46, top + 4, 40, 16).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Plates"), b -> switchTab(Tab.PLATES))
                .bounds(left + (nexus() ? 88 : 46), top + 4, 40, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Save"), b -> save())
                .bounds(left + W - 122, top + 4, 38, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Delete"), b -> delete())
                .bounds(left + W - 82, top + 4, 38, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose())
                .bounds(left + W - 42, top + 4, 38, 16).build());
        if (tab != Tab.RANKS) {
            addRenderableWidget(Button.builder(Component.literal("+ New"), b -> {
                startNew();
                rebuild();
            }).bounds(left + 4, top + H - 20, 82, 16).build());
        }

        int y = top + 54;
        if (isNew) {
            EditBox idBox = box(rx + 34, y, 80, "id", 64);
            idBox.setValue(selected);
            idBox.setResponder(v -> selected = v.trim().toLowerCase(java.util.Locale.ROOT));
        }
        y += 14;

        if (tab == Tab.PLATES) {
            addRenderableWidget(Button.builder(Component.literal("<"), b -> cycleTemplate(-1)).bounds(rx + 34, y, 14, 12).build());
            addRenderableWidget(Button.builder(Component.literal(">"), b -> cycleTemplate(1)).bounds(rx + 132, y, 14, 12).build());
            textBox = null;
        } else {
            textBox = box(rx + 34, y, 194, "text", 256);
            textBox.setValue(text);
            textBox.setResponder(v -> {
                text = v;
                pickTarget();
            });
            y += 14;
            if (tab == Tab.TITLES) {
                EditBox rarityBox = box(rx + 34, y, 60, "rarity", 32);
                rarityBox.setValue(rarity);
                rarityBox.setResponder(v -> rarity = v.trim());
                EditBox flavorBox = box(rx + 128, y, 100, "flavor", 128);
                flavorBox.setValue(flavor);
                flavorBox.setResponder(v -> flavor = v);
            }
            y += 14;
            addRenderableWidget(Button.builder(Component.literal("<"), b -> cyclePlate(-1)).bounds(rx + 34, y, 14, 12).build());
            addRenderableWidget(Button.builder(Component.literal(">"), b -> cyclePlate(1)).bounds(rx + 132, y, 14, 12).build());
            addRenderableWidget(Button.builder(Component.literal("Edit plate"), b -> editPlate()).bounds(rx + 150, y, 78, 12).build());
            if (tab == Tab.TITLES) {
                addRenderableWidget(Button.builder(Component.literal("Anim"), b -> cycleAnim()).bounds(rx + 150, top + 136, 40, 12).build());
                EditBox speedBox = box(rx + 194, top + 136, 34, "speed", 6);
                speedBox.setValue(anim == null ? "3" : trim(anim.speed()));
                speedBox.setResponder(v -> {
                    try {
                        double s = Double.parseDouble(v);
                        if (anim != null && s > 0) anim = new Animation(anim.type(), anim.colors(), s);
                    } catch (NumberFormatException ignored) {
                        // not a number yet
                    }
                });
            }
        }

        hexBox = box(rx + 140, top + H - 20, 56, "hex", 7);
        showHex(currentColor());
        hexBox.setResponder(v -> {
            if (!writingHex && v.matches("#?[0-9A-Fa-f]{6}")) {
                setCurrentColor(Paint.parseHex(v));
                float[] hsv = rgbToHsv(currentColor());
                hue = hsv[0];
                sat = hsv[1];
                val = hsv[2];
            }
        });
    }

    private static String trim(double d) {
        return d == Math.floor(d) ? String.valueOf((int) d) : String.valueOf(d);
    }

    private EditBox box(int x, int y, int w, String name, int max) {
        EditBox b = new EditBox(this.font, x, y, w, 12, Component.literal(name));
        b.setMaxLength(max);
        addRenderableWidget(b);
        return b;
    }

    private void rebuild() {
        clearWidgets();
        init();
    }

    private void switchTab(Tab t) {
        tab = t;
        scroll = 0;
        status = "";
        List<String> items = listItems();
        if (items.isEmpty()) startNew();
        else select(items.getFirst());
        rebuild();
    }

    private void cycleTemplate(int d) {
        List<String> names = new ArrayList<>(DecoIndex.plates().keySet());
        if (names.isEmpty()) return;
        int i = Math.max(0, names.indexOf(template));
        template = names.get(Math.floorMod(i + d, names.size()));
        pickTarget();
    }

    private void cyclePlate(int d) {
        List<String> names = new ArrayList<>();
        names.add("");
        names.addAll(plates().keySet());
        int i = Math.max(0, names.indexOf(plate));
        plate = names.get(Math.floorMod(i + d, names.size()));
    }

    private void cycleAnim() {
        List<String> types = new ArrayList<>(Animation.TYPES);
        if (anim == null) anim = new Animation("wave", List.of(0xFF5F6D, 0xFFC371), 3);
        else {
            int i = types.indexOf(anim.type());
            anim = i + 1 < types.size() ? new Animation(types.get(i + 1), anim.colors(), anim.speed()) : null;
        }
        if (anim != null) target = "anim";
        pickTarget();
    }

    private void editPlate() {
        String style = plate;
        tab = Tab.PLATES;
        scroll = 0;
        if (!style.isEmpty() && plates().has(style)) select(style);
        else startNew();
        rebuild();
    }

    // ------------------------------------------------------------------ saving

    private String kind() {
        return switch (tab) {
            case TITLES -> "title";
            case PLATES -> "plate";
            case RANKS -> "rank";
        };
    }

    private void save() {
        if (selected.isEmpty()) {
            message("Give it an id first.", 0xFFFF5555);
            return;
        }
        V.client().sendToServer(new SaveDesignPayload(kind(), selected, work().toString(), base, forceSave));
        message("Saving...", 0xFFAAAAAA);
    }

    private void delete() {
        if (isNew || base.isEmpty()) {
            message("Nothing saved to delete.", 0xFFFF5555);
            return;
        }
        if (!confirmDelete) {
            confirmDelete = true;
            message("Press Delete again to remove " + selected + ".", 0xFFFFAA00);
            return;
        }
        V.client().sendToServer(new SaveDesignPayload(kind(), selected, "", base, true));
    }

    /** The server's answer to a save or delete. */
    public void result(DesignResultPayload p) {
        if (p.conflict()) {
            forceSave = true;
            message(p.message(), 0xFFFFAA00);
            return;
        }
        message(p.message(), p.ok() ? 0xFF55FF55 : 0xFFFF5555);
        if (!p.ok()) return;
        data = JsonParser.parseString(p.data()).getAsJsonObject();
        String keep = selected;
        String msg = status;
        int col = statusColor;
        List<String> items = listItems();
        if (items.contains(keep)) select(keep);
        else if (!items.isEmpty()) select(items.getFirst());
        else startNew();
        status = msg;
        statusColor = col;
        rebuild();
    }

    private void message(String s, int color) {
        status = s;
        statusColor = color;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Star spots on the panel: x, y and brightness, the same every time the screen opens. */
    private static final int[] STARS = makeStars();

    private static int[] makeStars() {
        java.util.Random r = new java.util.Random(7);
        int[] s = new int[70 * 3];
        for (int i = 0; i < s.length; i += 3) {
            s[i] = r.nextInt(W + 12);
            s[i + 1] = r.nextInt(H + 12);
            s[i + 2] = new int[] {0x5A5A78, 0x8282A0, 0xBEBEDC}[r.nextInt(3)];
        }
        return s;
    }

    /** The blurred world, then the night sky panel behind the designer. */
    @Override
    public void renderBackground(@Nonnull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        if (!ClientSettings.designerBackground()) return;
        int x0 = left - 6, y0 = top - 6, x1 = left + W + 6, y1 = top + H + 12;
        int topC = ClientSettings.color(ClientSettings.DESIGNER_TOP, 0x0C1222);
        int botC = ClientSettings.color(ClientSettings.DESIGNER_BOTTOM, 0x12202C);
        int h = y1 - y0;
        for (int y = 0; y < h; y++) graphics.fill(x0, y0 + y, x1, y0 + y + 1, 0xFF000000 | mix(topC, botC, y / (float) (h - 1)));
        if (ClientSettings.designerStars()) {
            for (int i = 0; i < STARS.length; i += 3) {
                int sx = x0 + 1 + STARS[i], sy = y0 + 1 + STARS[i + 1];
                if (sx < x1 - 2 && sy < y1 - 2) graphics.fill(sx, sy, sx + 1, sy + 1, 0xFF000000 | STARS[i + 2]);
            }
        }
        int border = ClientSettings.color(ClientSettings.DESIGNER_BORDER, 0x2FC4B2);
        int inner = mix(border, 0x000000, 0.65f);
        frame(graphics, x0, y0, x1, y1, 0xFF000000 | border);
        frame(graphics, x0 + 1, y0 + 1, x1 - 1, y1 - 1, 0xFF000000 | inner);
    }

    private static void frame(GuiGraphics graphics, int x0, int y0, int x1, int y1, int argb) {
        graphics.fill(x0, y0, x1, y0 + 1, argb);
        graphics.fill(x0, y1 - 1, x1, y1, argb);
        graphics.fill(x0, y0, x0 + 1, y1, argb);
        graphics.fill(x1 - 1, y0, x1, y1, argb);
    }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    @Override
    public void render(@Nonnull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int rx = left + 90;
        graphics.fill(left, top, left + W, top + 2, 0xFF555555);
        graphics.fill(left + 87, top + 24, left + 88, top + H - 2, 0xFF555555);

        // list
        List<String> items = listItems();
        int ly = top + 26;
        for (int i = 0; i < LIST_ROWS && scroll + i < items.size(); i++) {
            String id = items.get(scroll + i);
            boolean sel = id.equals(selected) && !isNew;
            boolean hover = mouseX >= left + 4 && mouseX < left + 86 && mouseY >= ly && mouseY < ly + ROW;
            if (sel || hover) graphics.fill(left + 4, ly, left + 86, ly + ROW, sel ? 0xFF3A3A50 : 0xFF2A2A2A);
            String label = id;
            if (tab == Tab.RANKS && rankDesigns().has(id)) label = "* " + id;
            V.client().text(graphics, this.font, this.font.plainSubstrByWidth(label, 76), left + 6, ly + 2, 0xFFFFFFFF, false);
            ly += ROW;
        }
        if (scroll > 0) V.client().text(graphics, this.font, "^", left + 78, top + 26, 0xFFFFFF55, false);
        if (scroll + LIST_ROWS < items.size()) V.client().text(graphics, this.font, "v", left + 78, top + 26 + ROW * (LIST_ROWS - 1), 0xFFFFFF55, false);

        // preview
        graphics.fill(rx, top + 24, rx + 228, top + 50, 0xFF1C2433);
        Component preview = previewLine();
        graphics.drawCenteredString(this.font, preview, rx + 114, top + 33, 0xFFFFFFFF);
        if (!status.isEmpty()) V.client().text(graphics, this.font, status, left + 4, top + H + 2, statusColor, false);

        int y = top + 56;
        V.client().text(graphics, this.font, "Id", rx, y, 0xFFAAAAAA, false);
        if (!isNew) V.client().text(graphics, this.font, selected, rx + 34, y, 0xFFFFFFFF, false);
        y += 14;
        if (tab == Tab.PLATES) {
            V.client().text(graphics, this.font, "Base", rx, y + 2, 0xFFAAAAAA, false);
            graphics.drawCenteredString(this.font, template, rx + 90, y + 2, 0xFFFFFFFF);
        } else {
            V.client().text(graphics, this.font, "Text", rx, y + 2, 0xFFAAAAAA, false);
            y += 14;
            if (tab == Tab.TITLES) {
                V.client().text(graphics, this.font, "Rarity", rx, y + 2, 0xFFAAAAAA, false);
                V.client().text(graphics, this.font, "Note", rx + 100, y + 2, 0xFFAAAAAA, false);
            }
            y += 14;
            V.client().text(graphics, this.font, "Plate", rx, y + 2, 0xFFAAAAAA, false);
            graphics.drawCenteredString(this.font, plate.isEmpty() ? "none" : plate, rx + 90, y + 2, 0xFFFFFFFF);
            drawIconGrid(graphics, rx, top + 112, mouseX, mouseY);
            drawTargets(graphics, rx, top + 136);
        }
        drawLayers(graphics, rx, top + 152);
        drawPicker(graphics, rx + 140, top + 152);
    }

    private Component previewLine() {
        if (tab == Tab.PLATES) {
            Component inner = Component.literal("Sample Title");
            return Deco.plate(template, plateColors, inner, this.font.width(inner));
        }
        Look look = new Look(text, "", Map.of(), icons, anim);
        MutableComponent t = Render.text(look, true);
        JsonObject st = plate.isEmpty() || !plates().has(plate) ? null : plates().getAsJsonObject(plate);
        if (st == null) return t;
        return Deco.plate(st.get("template").getAsString(), Look.paints(st.getAsJsonObject("colors")), t, this.font.width(t));
    }

    /** All 30 icons; a click adds the icon at the end of the text (or at the cursor). */
    private void drawIconGrid(GuiGraphics graphics, int x, int y, int mouseX, int mouseY) {
        int i = 0;
        for (Map.Entry<String, DecoIndex.Art> e : DecoIndex.icons().entrySet()) {
            int ix = x + (i % 20) * 11, iy = y + (i / 20) * 11;
            boolean hover = mouseX >= ix && mouseX < ix + 10 && mouseY >= iy && mouseY < iy + 10;
            if (hover) graphics.fill(ix - 1, iy - 1, ix + 10, iy + 10, 0xFF555555);
            V.client().text(graphics, this.font, Deco.icon(e.getValue(), icons.getOrDefault(e.getKey(), Map.of())), ix, iy + 1, 0xFFFFFFFF, false);
            if (hover) V.client().text(graphics, this.font, ":" + e.getKey() + ":", x + 2, top + 41, 0xFFFFFF55, false);
            i++;
        }
    }

    /** What the colour rows edit: each icon in the text, and the animation. */
    private void drawTargets(GuiGraphics graphics, int x, int y) {
        V.client().text(graphics, this.font, "Colour", x, y + 2, 0xFFAAAAAA, false);
        int cx = x + 34;
        for (String name : iconsInText()) {
            if (name.equals(target)) graphics.fill(cx - 1, y, cx + 10, y + 11, 0xFFFFFFFF);
            graphics.fill(cx, y + 1, cx + 9, y + 10, 0xFF1C2433);
            V.client().text(graphics, this.font, Deco.icon(name, icons.getOrDefault(name, Map.of())), cx, y + 2, 0xFFFFFFFF, false);
            cx += 12;
        }
        if (anim != null) {
            int w = this.font.width(anim.type()) + 4;
            if ("anim".equals(target)) graphics.fill(cx - 1, y, cx + w + 1, y + 11, 0xFFFFFFFF);
            graphics.fill(cx, y + 1, cx + w, y + 10, 0xFF1C2433);
            V.client().text(graphics, this.font, anim.type(), cx + 2, y + 2, 0xFFFFFFFF, false);
        }
    }

    /** One row per layer: its name, its colour stops, and + / - to add or remove a stop. */
    private void drawLayers(GuiGraphics graphics, int x, int y) {
        for (String l : targetLayers()) {
            boolean selLayer = l.equals(layer);
            V.client().text(graphics, this.font, l, x, y + 1, selLayer ? 0xFFFFFF55 : 0xFFAAAAAA, false);
            List<Integer> s = stops(l);
            int sx = x + 40;
            for (int i = 0; i < s.size() && i < MAX_STOPS; i++) {
                if (selLayer && i == stop) graphics.fill(sx - 1, y - 1, sx + 10, y + 10, 0xFFFFFFFF);
                graphics.fill(sx, y, sx + 9, y + 9, 0xFF000000 | s.get(i));
                sx += 11;
            }
            V.client().text(graphics, this.font, "+", sx + 1, y + 1, 0xFF55FF55, false);
            V.client().text(graphics, this.font, "-", sx + 9, y + 1, 0xFFFF5555, false);
            y += ROW + 1;
        }
    }

    /** Hue bar, shade square and palette. */
    private void drawPicker(GuiGraphics graphics, int x, int y) {
        for (int i = 0; i < 88; i++) graphics.fill(x + i, y, x + i + 1, y + 6, 0xFF000000 | hsvToRgb(i / 88f, 1, 1));
        int hx = x + (int) (hue * 87);
        graphics.fill(hx, y - 1, hx + 1, y + 7, 0xFFFFFFFF);
        for (int i = 0; i < 88; i += 2) {
            for (int j = 0; j < 24; j += 2) {
                graphics.fill(x + i, y + 8 + j, x + i + 2, y + 10 + j, 0xFF000000 | hsvToRgb(hue, i / 87f, 1 - j / 23f));
            }
        }
        int px = x + (int) (sat * 86), py = y + 8 + (int) ((1 - val) * 22);
        graphics.fill(px, py, px + 2, py + 2, val > 0.5f ? 0xFF000000 : 0xFFFFFFFF);
        for (int i = 0; i < PALETTE.length; i++) {
            int sx = x + (i % 16) * 5 + (i % 16 >= 8 ? 8 : 0), sy = y + 34 + (i / 16) * 6;
            graphics.fill(sx, sy, sx + 5, sy + 5, 0xFF000000 | PALETTE[i]);
        }
        graphics.fill(x + 60, top + H - 20, x + 88, top + H - 8, 0xFF000000 | currentColor());
    }

    // ------------------------------------------------------------------ input

    /** A click at (x, y). Returns true when it hit something of this screen's own. */
    protected boolean click(double mx, double my) {
        int x = (int) mx, y = (int) my;
        int rx = left + 90;
        // list
        if (x >= left + 4 && x < left + 86 && y >= top + 26 && y < top + 26 + ROW * LIST_ROWS) {
            List<String> items = listItems();
            int row = (y - top - 26) / ROW;
            if (row == 0 && scroll > 0 && x >= left + 76) {
                scroll--;
                return true;
            }
            if (row == LIST_ROWS - 1 && scroll + LIST_ROWS < items.size() && x >= left + 76) {
                scroll++;
                return true;
            }
            if (scroll + row < items.size()) {
                select(items.get(scroll + row));
                rebuild();
            }
            return true;
        }
        if (tab != Tab.PLATES) {
            // icon grid
            int gx = x - rx, gy = y - (top + 112);
            if (gx >= 0 && gx < 20 * 11 && gy >= 0 && gy < 2 * 11) {
                int i = (gy / 11) * 20 + gx / 11;
                List<String> names = new ArrayList<>(DecoIndex.icons().keySet());
                if (i < names.size()) insertIcon(names.get(i));
                return true;
            }
            // colour targets
            if (y >= top + 136 && y < top + 147) {
                int cx = rx + 34;
                for (String name : iconsInText()) {
                    if (x >= cx && x < cx + 10) {
                        target = name;
                        pickTarget();
                        return true;
                    }
                    cx += 12;
                }
                if (anim != null && x >= cx && x < cx + this.font.width(anim.type()) + 4) {
                    target = "anim";
                    pickTarget();
                    return true;
                }
            }
        }
        // layers
        int ly = top + 152;
        for (String l : targetLayers()) {
            if (y >= ly && y < ly + ROW) {
                List<Integer> s = new ArrayList<>(stops(l));
                int sx = rx + 40;
                for (int i = 0; i < s.size() && i < MAX_STOPS; i++) {
                    if (x >= sx && x < sx + 10) {
                        layer = l;
                        stop = i;
                        syncPicker();
                        return true;
                    }
                    sx += 11;
                }
                if (x >= sx && x < sx + 8 && s.size() < MAX_STOPS) {
                    s.add(s.getLast());
                    setStops(l, s);
                    layer = l;
                    stop = s.size() - 1;
                    syncPicker();
                    return true;
                }
                if (x >= sx + 8 && x < sx + 16 && s.size() > ("anim".equals(target) ? 2 : 1)) {
                    int at = l.equals(layer) ? Math.min(stop, s.size() - 1) : s.size() - 1;
                    s.remove(at);
                    setStops(l, s);
                    layer = l;
                    stop = Math.max(0, at - 1);
                    syncPicker();
                    return true;
                }
                layer = l;
                stop = 0;
                syncPicker();
                return true;
            }
            ly += ROW + 1;
        }
        return pick(x, y);
    }

    /** Dragging across the hue bar or shade square. */
    protected boolean drag(double mx, double my) {
        return pick((int) mx, (int) my);
    }

    private boolean pick(int x, int y) {
        int px = left + 90 + 140, py = top + 152;
        if (layer.isEmpty()) return false;
        if (x >= px && x < px + 88 && y >= py - 1 && y < py + 7) {
            hue = Math.max(0, Math.min(1, (x - px) / 87f));
            setCurrentColor(hsvToRgb(hue, sat, val));
            return true;
        }
        if (x >= px && x < px + 88 && y >= py + 8 && y < py + 32) {
            sat = Math.max(0, Math.min(1, (x - px) / 87f));
            val = Math.max(0, Math.min(1, 1 - (y - py - 8) / 23f));
            setCurrentColor(hsvToRgb(hue, sat, val));
            return true;
        }
        for (int i = 0; i < PALETTE.length; i++) {
            int sx = px + (i % 16) * 5 + (i % 16 >= 8 ? 8 : 0), sy = py + 34 + (i / 16) * 6;
            if (x >= sx && x < sx + 5 && y >= sy && y < sy + 5) {
                setCurrentColor(PALETTE[i]);
                syncPicker();
                return true;
            }
        }
        return false;
    }

    private void insertIcon(String name) {
        String token = ":" + name + ":";
        if (textBox != null && textBox.isFocused()) textBox.insertText(token);
        else {
            text = text.isEmpty() ? token + " " : text + " " + token;
            if (textBox != null) textBox.setValue(text);
        }
        if (textBox != null) text = textBox.getValue();
        target = name;
        pickTarget();
    }

    // ------------------------------------------------------------------ colour maths

    public static int hsvToRgb(float h, float s, float v) {
        float r, g, b;
        int i = (int) Math.floor(h * 6) % 6;
        float f = h * 6 - (float) Math.floor(h * 6);
        float p = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
        switch (i) {
            case 0 -> { r = v; g = t; b = p; }
            case 1 -> { r = q; g = v; b = p; }
            case 2 -> { r = p; g = v; b = t; }
            case 3 -> { r = p; g = q; b = v; }
            case 4 -> { r = t; g = p; b = v; }
            default -> { r = v; g = p; b = q; }
        }
        return (Math.round(r * 255) << 16) | (Math.round(g * 255) << 8) | Math.round(b * 255);
    }

    public static float[] rgbToHsv(int rgb) {
        float r = ((rgb >> 16) & 255) / 255f, g = ((rgb >> 8) & 255) / 255f, b = (rgb & 255) / 255f;
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
        float h;
        if (d == 0) h = 0;
        else if (max == r) h = ((g - b) / d % 6 + 6) % 6 / 6f;
        else if (max == g) h = ((b - r) / d + 2) / 6f;
        else h = ((r - g) / d + 4) / 6f;
        return new float[]{h, max == 0 ? 0 : d / max, max};
    }
}
