package com.chronofield.item;

import com.chronofield.feature.EchoVials;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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
 * Echo Vial: portable bottle storing up to 4 recorded 5-second Echo clones.
 * Sneak + Right-Click records/stops (or double-taps to clear when 4/4 full).
 * Right-Click replays stored clones using the owner player's inventory.
 */
public class EchoVialItem extends Item {
    public EchoVialItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack chronofield$handStack = player.getItemInHand(hand);
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.sidedSuccess(chronofield$handStack, level.isClientSide());
        }
        if (player.isShiftKeyDown()) {
            EchoVials.handleSneakUse(serverPlayer, stack);
        } else {
            EchoVials.tryPlayVial(serverPlayer, stack);
        }
        return InteractionResultHolder.sidedSuccess(chronofield$handStack, level.isClientSide());
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return EchoVials.getTrackCount(stack) > 0 || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipAdder, TooltipFlag flag) {
        int count = EchoVials.getTrackCount(stack);
        tooltipAdder.add(Component.translatable("tooltip.chronofield.echo_vial.slots",
                count, EchoVials.MAX_SLOTS_PER_VIAL).withStyle(count > 0 ? ChatFormatting.AQUA : ChatFormatting.GRAY));
        tooltipAdder.add(Component.translatable("tooltip.chronofield.echo_vial.use").withStyle(ChatFormatting.GRAY));
        tooltipAdder.add(Component.translatable("tooltip.chronofield.echo_vial.record").withStyle(ChatFormatting.GRAY));
    }
}
