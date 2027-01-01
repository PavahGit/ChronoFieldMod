package com.chronofield.item;

import com.chronofield.core.ChronoField;
import com.chronofield.core.ChronoFieldManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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
 * Rift Barometer: passive read-only forecast instrument.
 * When held in either hand while standing inside a Chrono Anchor field, displays a top-left HUD
 * estimating the probability and average time until a Temporal Rift opens in that Anchor's field.
 * Does not modify any Rift randomness.
 */
public class RiftBarometerItem extends Item {
    public RiftBarometerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack chronofield$handStack = player.getItemInHand(hand);
        if (level.isClientSide()) return InteractionResultHolder.pass(chronofield$handStack);
        ServerLevel serverLevel = (ServerLevel) level;
        ChronoFieldManager manager = ChronoFieldManager.getIfPresent(serverLevel);
        boolean insideAnchor = false;
        if (manager != null && manager.hasAnyFields()) {
            double x = player.getX();
            double y = player.getY() + player.getBbHeight() * 0.5;
            double z = player.getZ();
            var candidates = manager.getSpatialIndex().getFieldsAtChunkOf(x, z);
            if (candidates != null) {
                for (int i = 0; i < candidates.size(); i++) {
                    ChronoField field = candidates.get(i);
                    if (field.getAnchorPos() != null && field.contains(x, y, z)) {
                        insideAnchor = true;
                        break;
                    }
                }
            }
        }
        if (!insideAnchor) {
            player.displayClientMessage(Component.translatable("message.chronofield.barometer_no_anchor"), true);
            return InteractionResultHolder.consume(chronofield$handStack);
        }
        return InteractionResultHolder.pass(chronofield$handStack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipAdder, TooltipFlag flag) {
        tooltipAdder.add(Component.translatable("tooltip.chronofield.rift_barometer.desc1").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltipAdder.add(Component.translatable("tooltip.chronofield.rift_barometer.desc2").withStyle(ChatFormatting.GRAY));
    }
}
