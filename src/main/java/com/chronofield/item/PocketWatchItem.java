package com.chronofield.item;

import com.chronofield.config.ChronoFieldConfig;
import com.chronofield.watch.PocketWatchRewinder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Pocket Watch: right-click to play your last 5 seconds backwards, including the blocks you broke or placed.
 */
public class PocketWatchItem extends Item {
    public PocketWatchItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack chronofield$handStack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.sidedSuccess(chronofield$handStack, level.isClientSide());
        }
        ItemStack stack = player.getItemInHand(hand);
        int cooldown = Math.max(0, ChronoFieldConfig.get().pocketWatchCooldownTicks);

        // Sneak + Right-Click: Temporal Bookmark (15s Time Lock)
        if (player.isShiftKeyDown()) {
            switch (PocketWatchRewinder.toggleBookmark(serverPlayer)) {
                case LOCKED -> {
                    int seconds = Math.max(1, ChronoFieldConfig.get().temporalBookmarkTicks / 20);
                    player.displayClientMessage(Component.translatable("message.chronofield.watch_bookmark_set", seconds), true);
                    return InteractionResultHolder.sidedSuccess(chronofield$handStack, level.isClientSide());
                }
                case RETURNED -> {
                    player.awardStat(Stats.ITEM_USED.get(this));
                    if (!player.isCreative() && cooldown > 0) {
                        player.getCooldowns().addCooldown(stack.getItem(), cooldown);
                    }
                    player.displayClientMessage(Component.translatable("message.chronofield.watch_bookmark_returned"), true);
                    return InteractionResultHolder.sidedSuccess(chronofield$handStack, level.isClientSide());
                }
                case ALREADY_REWINDING -> {
                    return InteractionResultHolder.fail(chronofield$handStack);
                }
            }
        }

        switch (PocketWatchRewinder.start(serverPlayer)) {
            case STARTED -> {
                player.awardStat(Stats.ITEM_USED.get(this));
                if (!player.isCreative() && cooldown > 0) {
                    player.getCooldowns().addCooldown(stack.getItem(), cooldown);
                }
                return InteractionResultHolder.sidedSuccess(chronofield$handStack, level.isClientSide());
            }
            case NO_HISTORY -> player.displayClientMessage(Component.translatable("message.chronofield.watch_no_history"), true);
            case ALREADY_REWINDING -> {}
        }
        return InteractionResultHolder.fail(chronofield$handStack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipAdder, TooltipFlag flag) {
        int cdSecs = Math.max(0, ChronoFieldConfig.get().pocketWatchCooldownTicks) / 20;
        int lockSecs = Math.max(1, ChronoFieldConfig.get().temporalBookmarkTicks / 20);
        tooltipAdder.add(Component.translatable("tooltip.chronofield.pocket_watch.desc1").withStyle(ChatFormatting.AQUA));
        tooltipAdder.add(Component.translatable("tooltip.chronofield.pocket_watch.desc2", cdSecs).withStyle(ChatFormatting.GRAY));
        tooltipAdder.add(Component.translatable("tooltip.chronofield.pocket_watch.desc3", lockSecs).withStyle(ChatFormatting.GOLD));
    }
}
