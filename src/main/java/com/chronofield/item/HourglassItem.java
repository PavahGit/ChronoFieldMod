package com.chronofield.item;

import com.chronofield.config.ChronoFieldConfig;
import com.chronofield.feature.HourglassBubbles;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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

/** Hourglass: right-click to slow everything around you for a few seconds while you keep your speed. */
public class HourglassItem extends Item {
    public HourglassItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack chronofield$handStack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.sidedSuccess(chronofield$handStack, level.isClientSide());
        }
        if (!HourglassBubbles.start(serverPlayer)) {
            return InteractionResultHolder.fail(chronofield$handStack);
        }
        ChronoFieldConfig cfg = ChronoFieldConfig.get();
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isCreative() && cfg.hourglassCooldownTicks > 0) {
            player.getCooldowns().addCooldown(stack.getItem(), cfg.hourglassCooldownTicks);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 0.6f);
        player.displayClientMessage(Component.translatable("message.chronofield.hourglass_started",
                Math.max(1, cfg.hourglassDurationTicks / 20)), true);
        return InteractionResultHolder.sidedSuccess(chronofield$handStack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipAdder, TooltipFlag flag) {
        ChronoFieldConfig cfg = ChronoFieldConfig.get();
        tooltipAdder.add(Component.translatable("tooltip.chronofield.hourglass.desc1",
                Math.max(1, cfg.hourglassDurationTicks / 20)).withStyle(ChatFormatting.AQUA));
        tooltipAdder.add(Component.translatable("tooltip.chronofield.hourglass.desc2",
                cfg.hourglassCooldownTicks / 20).withStyle(ChatFormatting.GRAY));
    }
}
