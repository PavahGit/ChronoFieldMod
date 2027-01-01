package com.chronofield.item;

import com.chronofield.feature.SyncLinks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Sync Arrow: links the time of the two living things it hits, one after the other. */
public class SyncArrowItem extends ArrowItem {
    public SyncArrowItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipAdder, TooltipFlag flag) {
        tooltipAdder.add(Component.translatable("tooltip.chronofield.sync_arrow.desc1",
                SyncLinks.LINK_TICKS / 20).withStyle(ChatFormatting.AQUA));
        tooltipAdder.add(Component.translatable("tooltip.chronofield.sync_arrow.desc2")
                .withStyle(ChatFormatting.GRAY));
    }
}
