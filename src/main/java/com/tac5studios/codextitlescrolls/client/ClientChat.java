package com.tac5studios.codextitlescrolls.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tac5studios.codextitlescrolls.TitleScrolls;
import com.tac5studios.codextitlescrolls.config.ClientSettings;
import com.tac5studios.codextitlescrolls.deco.Deco;
import com.tac5studios.codextitlescrolls.deco.Look;
import com.tac5studios.codextitlescrolls.deco.Paint;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;

import java.util.List;
import java.util.Map;

/**
 * Draws plates behind titles and rank tags in chat. The server sends the text with an empty marker in
 * front of it that holds the plate (see {@link Deco#chatText}); here, where text widths are known, the
 * text is put on its chat-sized plate. Player chat and server messages both come through here.
 */
@EventBusSubscriber(modid = TitleScrolls.MOD_ID, value = Dist.CLIENT)
@SuppressWarnings("unused") // handlers are called by the event bus
public final class ClientChat {

    private ClientChat() {}

    @SubscribeEvent
    public static void onChat(ClientChatReceivedEvent event) {
        Component message = event.getMessage();
        if (!hasMarker(message)) return;
        event.setMessage(rewrite(message));
    }

    private static boolean hasMarker(Component c) {
        if (isMarker(c)) return true;
        for (Component s : c.getSiblings()) {
            if (hasMarker(s)) return true;
        }
        return false;
    }

    private static boolean isMarker(Component c) {
        return markerData(c) != null;
    }

    /** The plate data in a marked piece, or null when the piece isn't marked. */
    private static String markerData(Component c) {
        String ins = c.getStyle().getInsertion();
        return ins != null && ins.startsWith(Deco.CHAT_MARK) ? ins.substring(Deco.CHAT_MARK.length()) : null;
    }

    /** The same text with every marked piece put on its plate (or left plain when plates are off). */
    private static Component rewrite(Component c) {
        List<Component> sibs = c.getSiblings();
        String data = sibs.isEmpty() ? null : markerData(sibs.getFirst());
        if (data != null) {
            MutableComponent inner = Component.empty();
            for (int i = 1; i < sibs.size(); i++) inner.append(rewrite(sibs.get(i)));
            return plate(data, inner);
        }
        if (isMarker(c)) return Component.empty();
        MutableComponent out = c.plainCopy().setStyle(c.getStyle());
        for (Component s : sibs) out.append(rewrite(s));
        return out;
    }

    private static Component plate(String json, MutableComponent inner) {
        if (!ClientSettings.showPlates()) return inner;
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            String template = o.get("t").getAsString();
            Map<String, Paint> colors = Look.paints(o.getAsJsonObject("c"));
            return Deco.plate(template, colors, inner, Minecraft.getInstance().font.width(inner), true);
        } catch (RuntimeException e) {
            return inner;
        }
    }
}
