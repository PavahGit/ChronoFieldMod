package com.chronofield.item;

import com.chronofield.config.ChronoFieldConfig;
import com.chronofield.feature.ReturnPearls;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Teleports its thrower where it lands and pulls them back a few seconds later. Not used up. */
public class ReturnPearlItem extends Item {
    public ReturnPearlItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isValidRepairItem(ItemStack toRepair, ItemStack repair) {
        return repair.is(Items.ENDER_PEARL) || super.isValidRepairItem(toRepair, repair);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack chronofield$handStack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.sidedSuccess(chronofield$handStack, level.isClientSide());
        }
        ReturnPearls.use(serverPlayer, hand);
        // Always consumed, so a second pearl in the other hand does not act on the same click
        return InteractionResultHolder.consume(chronofield$handStack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipAdder, TooltipFlag flag) {
        ChronoFieldConfig cfg = ChronoFieldConfig.get();
        tooltipAdder.add(Component.translatable("tooltip.chronofield.return_pearl.desc1",
                cfg.returnPearlDelayTicks / 20).withStyle(ChatFormatting.AQUA));
        tooltipAdder.add(Component.translatable("tooltip.chronofield.return_pearl.desc2",
                cfg.returnPearlCooldownTicks / 20).withStyle(ChatFormatting.GRAY));
    }
}
