package com.chronofield.item;

import com.chronofield.watch.ParadoxTwins;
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

/** Paradox Mirror: right-click to call up yourself as you were five seconds ago, who does it all again. */
public class ParadoxMirrorItem extends Item {
    public static final int COOLDOWN_TICKS = 600; // 30s

    public ParadoxMirrorItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack chronofield$handStack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.sidedSuccess(chronofield$handStack, level.isClientSide());
        }
        switch (ParadoxTwins.summon(serverPlayer)) {
            case SUMMONED -> {
                player.awardStat(Stats.ITEM_USED.get(this));
                if (!player.isCreative()) player.getCooldowns().addCooldown(player.getItemInHand(hand).getItem(), COOLDOWN_TICKS);
                return InteractionResultHolder.sidedSuccess(chronofield$handStack, level.isClientSide());
            }
            case NO_HISTORY -> player.displayClientMessage(Component.translatable("message.chronofield.mirror_no_history"), true);
            case ALREADY_ACTIVE -> player.displayClientMessage(Component.translatable("message.chronofield.mirror_active"), true);
        }
        return InteractionResultHolder.fail(chronofield$handStack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipAdder, TooltipFlag flag) {
        tooltipAdder.add(Component.translatable("tooltip.chronofield.paradox_mirror.desc1").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltipAdder.add(Component.translatable("tooltip.chronofield.paradox_mirror.desc2", COOLDOWN_TICKS / 20).withStyle(ChatFormatting.GRAY));
    }
}
