package com.tac5studios.codextitlescrolls.item;

import com.tac5studios.codextitlescrolls.TitleScrolls;
import com.tac5studios.codextitlescrolls.config.Feature;
import com.tac5studios.codextitlescrolls.config.Features;
import com.tac5studios.codextitlescrolls.data.PlayerTitleData;
import com.tac5studios.codextitlescrolls.data.TitleDefinition;
import com.tac5studios.codextitlescrolls.registry.ModAttachments;
import com.tac5studios.codextitlescrolls.registry.ModDataComponents;
import com.tac5studios.codextitlescrolls.config.Rarities;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.TextColor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * One reusable item for every title in the game. Which specific title a given
 * stack unlocks is decided entirely by the GRANTS_TITLE data component set on
 * that stack (see a loot table entry, or /give ... [titlescrolls:grants_title="kitsune"]).
 *
 * <ul>
 *   <li>New unlock: added to the player's collection, the scroll is used up, and the
 *   message goes to chat.</li>
 *   <li>A title the player already owns: the scroll is not used up, so it can be traded.</li>
 * </ul>
 */
public class TitleScrollItem extends Item {

    public TitleScrollItem(Properties properties) {
        super(properties);
    }

    /**
     * Keeps the hover text up to date: which title the scroll gives and its rarity.
     * Written by the server as normal item lore, so it shows for everyone, including scrolls from loot.
     * Checked once a second while the scroll is in an inventory.
     */
    @Override
    public void inventoryTick(@Nonnull ItemStack stack, @Nonnull Level level, @Nonnull Entity entity, int slot, boolean selected) {
        if (level.isClientSide || level.getGameTime() % 20 != 0 || !Features.on(Feature.SCROLL_TOOLTIP)) return;
        ItemLore want = lore(stack.getOrDefault(ModDataComponents.GRANTS_TITLE.get(), ""));
        if (!want.equals(stack.get(DataComponents.LORE))) stack.set(DataComponents.LORE, want);
    }

    /** The hover lines for a scroll that grants this title id. */
    public static ItemLore lore(String titleId) {
        List<Component> lines = new ArrayList<>();
        if (titleId.isEmpty()) {
            lines.add(plain(Component.literal("No title assigned").withStyle(ChatFormatting.RED)));
            return new ItemLore(lines);
        }
        Optional<TitleDefinition> def = TitleScrolls.TITLE_REGISTRY.get(titleId);
        if (def.isEmpty()) {
            lines.add(plain(Component.literal("Unknown title: " + titleId).withStyle(ChatFormatting.RED)));
            return new ItemLore(lines);
        }
        lines.add(plain(Component.literal("Title: ").withStyle(ChatFormatting.GRAY)
                .append(com.tac5studios.codextitlescrolls.deco.Deco.text(def.get().display(), def.get().icons()))));
        String rarity = def.get().rarity();
        if (!rarity.isBlank()) {
            lines.add(plain(Component.literal("Rarity: ").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(rarity.substring(0, 1).toUpperCase(Locale.ROOT) + rarity.substring(1))
                            .withStyle(s -> s.withColor(TextColor.fromRgb(Rarities.color(Rarities.current(), rarity)))))));
        }
        return new ItemLore(lines);
    }

    /** Lore is italic and purple by default; titles keep their own colors. */
    private static Component plain(MutableComponent c) {
        return Component.empty().withStyle(s -> s.withItalic(false).withColor(ChatFormatting.WHITE)).append(c);
    }

    @Override
    @Nonnull
    public InteractionResultHolder<ItemStack> use(@Nonnull Level level, @Nonnull Player player, @Nonnull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (level.isClientSide) {
            return InteractionResultHolder.success(stack);
        }

        if (!Features.on(Feature.TITLE_SCROLLS)) {
            player.displayClientMessage(Component.literal("Title Scrolls are turned off on this server.")
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(stack);
        }

        String titleId = stack.getOrDefault(ModDataComponents.GRANTS_TITLE.get(), "");
        if (titleId.isEmpty()) {
            player.displayClientMessage(
                    Component.literal("This scroll doesn't have a title assigned — tell an admin.")
                            .withStyle(ChatFormatting.RED),
                    false);
            return InteractionResultHolder.fail(stack);
        }

        Optional<TitleDefinition> definition = TitleScrolls.TITLE_REGISTRY.get(titleId);
        if (definition.isEmpty()) {
            player.displayClientMessage(
                    Component.literal("This scroll references an unknown title id: " + titleId)
                            .withStyle(ChatFormatting.RED),
                    false);
            return InteractionResultHolder.fail(stack);
        }

        PlayerTitleData data = player.getData(ModAttachments.PLAYER_TITLES.get());

        if (data.has(titleId)) {
            player.displayClientMessage(
                    Component.literal("You already have this title — this scroll can be given to someone else.")
                            .withStyle(ChatFormatting.GRAY),
                    false);
            // Not used up: duplicate scrolls stay in the inventory so they can be traded.
            return InteractionResultHolder.pass(stack);
        }

        player.setData(ModAttachments.PLAYER_TITLES.get(), data.withUnlocked(titleId));

        player.displayClientMessage(
                Component.literal("Title unlocked: ").withStyle(ChatFormatting.GOLD)
                        .append(com.tac5studios.codextitlescrolls.deco.Deco.text(definition.get().display(), definition.get().icons()))
                        .append(Component.literal("  (use /title to select it)").withStyle(ChatFormatting.DARK_GRAY)),
                false);

        stack.shrink(1);
        return InteractionResultHolder.success(stack);
    }
}
